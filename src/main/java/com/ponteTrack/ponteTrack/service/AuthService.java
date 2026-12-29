package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.auth.*;
import com.ponteTrack.ponteTrack.entity.AffectationFerme;
import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.RefreshToken;
import com.ponteTrack.ponteTrack.entity.RevokedToken;
import com.ponteTrack.ponteTrack.entity.Utilisateur;
import com.ponteTrack.ponteTrack.entity.enums.Role;
import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.AffectationFermeRepository;
import com.ponteTrack.ponteTrack.repository.FermeRepository;
import com.ponteTrack.ponteTrack.repository.RefreshTokenRepository;
import com.ponteTrack.ponteTrack.repository.RevokedTokenRepository;
import com.ponteTrack.ponteTrack.repository.UtilisateurRepository;
import com.ponteTrack.ponteTrack.security.ClientIpResolver;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final UtilisateurRepository utilisateurRepository;
    private final AffectationFermeRepository affectationFermeRepository;
    private final FermeRepository fermeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    @Value("${app.security.lockout.max-failed-attempts:5}")
    private int maxFailedAttempts;

    @Value("${app.security.lockout.duration-minutes:15}")
    private long lockoutDurationMinutes;

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        String ip = ClientIpResolver.resolve(httpRequest);
        String userAgent = ClientIpResolver.resolveUserAgent(httpRequest);
        String normalizedEmail = request.email().trim().toLowerCase();

        Utilisateur utilisateur = utilisateurRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);

        if (utilisateur == null) {
            auditService.enregistrerSecurite(null, "LOGIN_FAILED", "Email inconnu : " + normalizedEmail, ip);
            throw ApiException.unauthorized("Identifiants invalides.");
        }

        if (!Boolean.TRUE.equals(utilisateur.getActif())) {
            auditService.enregistrerSecurite(utilisateur, "LOGIN_BLOCKED_INACTIVE", "Compte désactivé", ip);
            throw ApiException.forbidden("Votre compte a été désactivé. Contactez votre administrateur.");
        }

        if (utilisateur.estVerrouille()) {
            long remainingMinutes = Math.max(1L, Duration.between(Instant.now(), utilisateur.getLockedUntil()).toMinutes() + 1);
            auditService.enregistrerSecurite(utilisateur, "LOGIN_BLOCKED_LOCKED", "Compte verrouillé", ip);
            throw ApiException.locked(
                    "Compte temporairement verrouillé suite à plusieurs tentatives échouées. Réessayez dans "
                            + remainingMinutes + " minute(s)."
            );
        }

        if (!passwordEncoder.matches(request.motDePasse(), utilisateur.getMotDePasseHash())) {
            int attempts = utilisateur.getFailedLoginAttempts() + 1;
            utilisateur.setFailedLoginAttempts(attempts);

            if (attempts >= maxFailedAttempts) {
                utilisateur.setLockedUntil(Instant.now().plus(Duration.ofMinutes(lockoutDurationMinutes)));
                utilisateurRepository.save(utilisateur);
                auditService.enregistrerSecurite(
                        utilisateur,
                        "ACCOUNT_LOCKED",
                        "Verrouillage après " + attempts + " tentatives échouées",
                        ip
                );
                throw ApiException.locked(
                        "Compte verrouillé pour " + lockoutDurationMinutes
                                + " minutes après trop de tentatives échouées."
                );
            }

            utilisateurRepository.save(utilisateur);
            auditService.enregistrerSecurite(
                    utilisateur,
                    "LOGIN_FAILED",
                    "Mot de passe incorrect (tentative " + attempts + "/" + maxFailedAttempts + ")",
                    ip
            );
            throw ApiException.unauthorized("Identifiants invalides.");
        }

        // Vérifier les expirations d'abonnements pour les fermes affectées
        List<AffectationFerme> allAff = utilisateur.getRole() == Role.SUPER_ADMIN
                ? List.of()
                : affectationFermeRepository.findByUtilisateurIdAndActifTrue(utilisateur.getId());
        for (AffectationFerme af : allAff) {
            Ferme f = af.getFerme();
            if (f.getStatut() == StatutFerme.ACTIF
                    && f.getStatutAbonnement() == com.ponteTrack.ponteTrack.entity.enums.StatutAbonnement.EXPIRE) {
                f.setStatut(StatutFerme.SUSPENDU);
                fermeRepository.save(f);
            }
        }

        // Vérifier l'accès à au moins une ferme affectée pour les non SUPER_ADMIN
        List<FermeResumeDto> activeFermes = loadUserFermes(utilisateur);
        if (utilisateur.getRole() != Role.SUPER_ADMIN && activeFermes.isEmpty()) {
            auditService.enregistrerSecurite(utilisateur, "LOGIN_BLOCKED_NO_ACTIVE_FARM", "Aucune ferme affectée", ip);
            throw ApiException.forbidden("Aucune ferme n'est associée à votre compte. Contactez l'administrateur PonteTrack.");
        }

        // Réinitialisation des compteurs d'échec
        utilisateur.setFailedLoginAttempts(0);
        utilisateur.setLockedUntil(null);
        utilisateur.setLastLoginAt(Instant.now());
        utilisateurRepository.save(utilisateur);

        List<Long> fermeIds = activeFermes.stream().map(FermeResumeDto::id).toList();
        String accessToken = jwtService.generateAccessToken(utilisateur, fermeIds);

        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();
        String tokenHash = jwtService.hashToken(rawRefreshToken);
        String familyId = UUID.randomUUID().toString();

        RefreshToken refreshToken = RefreshToken.builder()
                .utilisateur(utilisateur)
                .tokenHash(tokenHash)
                .tokenFamily(familyId)
                .revoked(false)
                .expiresAt(Instant.now().plusMillis(jwtService.getRefreshTokenExpirationMs()))
                .ipAddress(ip)
                .userAgent(userAgent)
                .build();
        refreshTokenRepository.save(refreshToken);

        auditService.enregistrerSecurite(utilisateur, "LOGIN_SUCCESS", "Connexion réussie (" + userAgent + ")", ip);

        return buildAuthResponse(utilisateur, accessToken, rawRefreshToken, activeFermes);
    }

    /**
     * Rotation sécurisée du Refresh Token avec détection de réutilisation (vol de token).
     * Si un Refresh Token déjà révoqué est présenté à nouveau, toute la famille de session est immédiatement révoquée.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse refresh(RefreshTokenRequest request, HttpServletRequest httpRequest) {
        String ip = ClientIpResolver.resolve(httpRequest);
        String userAgent = ClientIpResolver.resolveUserAgent(httpRequest);
        String presentedHash = jwtService.hashToken(request.refreshToken().trim());

        RefreshToken stored = refreshTokenRepository.findByTokenHash(presentedHash)
                .orElseThrow(() -> ApiException.unauthorized("Refresh token invalide."));

        Utilisateur utilisateur = stored.getUtilisateur();

        // Détection de réutilisation (Replay / Theft Detection)
        if (Boolean.TRUE.equals(stored.getRevoked())) {
            int revokedCount = refreshTokenRepository.revokeAllByTokenFamily(stored.getTokenFamily());
            log.warn("ALERTE SECURITE : réutilisation d'un refresh token révoqué pour {} (famille={}, révoqués={})",
                    utilisateur.getEmail(), stored.getTokenFamily(), revokedCount);
            auditService.enregistrerSecurite(
                    utilisateur,
                    "REFRESH_TOKEN_REUSE_DETECTED",
                    "Vol/réutilisation détecté sur famille " + stored.getTokenFamily() + " — toutes sessions révoquées",
                    ip
            );
            throw ApiException.unauthorized("Session compromise détectée. Veuillez vous reconnecter.");
        }

        if (stored.isExpired()) {
            stored.setRevoked(true);
            refreshTokenRepository.save(stored);
            throw ApiException.unauthorized("Refresh token expiré. Veuillez vous reconnecter.");
        }

        if (!Boolean.TRUE.equals(utilisateur.getActif()) || utilisateur.estVerrouille()) {
            refreshTokenRepository.revokeAllByUtilisateurId(utilisateur.getId());
            throw ApiException.forbidden("Compte désactivé ou verrouillé.");
        }

        List<FermeResumeDto> activeFermes = loadActiveFermes(utilisateur);
        if (utilisateur.getRole() != Role.SUPER_ADMIN && activeFermes.isEmpty()) {
            refreshTokenRepository.revokeAllByUtilisateurId(utilisateur.getId());
            throw ApiException.forbidden("Accès à votre ferme suspendu.");
        }

        // Rotation atomique dans la même famille
        String newRawRefreshToken = jwtService.generateOpaqueRefreshToken();
        String newHash = jwtService.hashToken(newRawRefreshToken);

        stored.setRevoked(true);
        stored.setReplacedByHash(newHash);
        refreshTokenRepository.save(stored);

        RefreshToken replacement = RefreshToken.builder()
                .utilisateur(utilisateur)
                .tokenHash(newHash)
                .tokenFamily(stored.getTokenFamily())
                .revoked(false)
                .expiresAt(Instant.now().plusMillis(jwtService.getRefreshTokenExpirationMs()))
                .ipAddress(ip)
                .userAgent(userAgent)
                .build();
        refreshTokenRepository.save(replacement);

        List<Long> fermeIds = activeFermes.stream().map(FermeResumeDto::id).toList();
        String newAccessToken = jwtService.generateAccessToken(utilisateur, fermeIds);

        return buildAuthResponse(utilisateur, newAccessToken, newRawRefreshToken, activeFermes);
    }

    @Transactional
    public void logout(
            CustomUserDetails currentUser,
            LogoutRequest request,
            String authHeader,
            HttpServletRequest httpRequest
    ) {
        String ip = ClientIpResolver.resolve(httpRequest);
        blacklistAccessToken(authHeader);

        if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
            String hash = jwtService.hashToken(request.refreshToken().trim());
            refreshTokenRepository.findByTokenHash(hash).ifPresent(rt -> {
                if (rt.getUtilisateur().getId().equals(currentUser.getId())) {
                    rt.setRevoked(true);
                    refreshTokenRepository.save(rt);
                }
            });
        }

        Utilisateur utilisateur = utilisateurRepository.findById(currentUser.getId()).orElse(null);
        auditService.enregistrerSecurite(utilisateur, "LOGOUT", "Déconnexion de l'appareil courant", ip);
    }

    @Transactional
    public void logoutAll(CustomUserDetails currentUser, String authHeader, HttpServletRequest httpRequest) {
        String ip = ClientIpResolver.resolve(httpRequest);
        blacklistAccessToken(authHeader);
        int count = refreshTokenRepository.revokeAllByUtilisateurId(currentUser.getId());

        Utilisateur utilisateur = utilisateurRepository.findById(currentUser.getId()).orElse(null);
        auditService.enregistrerSecurite(
                utilisateur,
                "LOGOUT_ALL",
                "Déconnexion globale (" + count + " session(s) révoquée(s))",
                ip
        );
    }

    @Transactional
    public void changePassword(
            CustomUserDetails currentUser,
            ChangePasswordRequest request,
            String authHeader,
            HttpServletRequest httpRequest
    ) {
        String ip = ClientIpResolver.resolve(httpRequest);
        Utilisateur utilisateur = utilisateurRepository.findById(currentUser.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));

        if (!passwordEncoder.matches(request.motDePasseActuel(), utilisateur.getMotDePasseHash())) {
            auditService.enregistrerSecurite(utilisateur, "PASSWORD_CHANGE_FAILED", "Mot de passe actuel erroné", ip);
            throw ApiException.badRequest("Le mot de passe actuel est incorrect.");
        }

        if (passwordEncoder.matches(request.nouveauMotDePasse(), utilisateur.getMotDePasseHash())) {
            throw ApiException.badRequest("Le nouveau mot de passe doit être différent de l'ancien.");
        }

        utilisateur.setMotDePasseHash(passwordEncoder.encode(request.nouveauMotDePasse()));
        utilisateur.setPasswordChangedAt(Instant.now());
        utilisateurRepository.save(utilisateur);

        // Invalider immédiatement toutes les sessions actives
        blacklistAccessToken(authHeader);
        refreshTokenRepository.revokeAllByUtilisateurId(utilisateur.getId());

        auditService.enregistrerSecurite(
                utilisateur,
                "PASSWORD_CHANGED",
                "Mot de passe modifié — toutes les sessions précédentes révoquées",
                ip
        );
    }

    @Transactional
    public UserProfileResponse getProfile(CustomUserDetails currentUser) {
        Utilisateur utilisateur = utilisateurRepository.findById(currentUser.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));
        List<FermeResumeDto> fermes = loadUserFermes(utilisateur);
        return toProfile(utilisateur, fermes);
    }

    private void blacklistAccessToken(String authHeader) {
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return;
        }
        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        try {
            Claims claims = jwtService.parseAndValidateToken(token);
            String jti = claims.getId();
            if (jti != null && !revokedTokenRepository.existsByJti(jti)) {
                RevokedToken revoked = RevokedToken.builder()
                        .jti(jti)
                        .expiresAt(claims.getExpiration().toInstant())
                        .build();
                revokedTokenRepository.save(revoked);
            }
        } catch (JwtException ignored) {
            // Token déjà expiré ou invalide
        }
    }

    private List<FermeResumeDto> loadActiveFermes(Utilisateur utilisateur) {
        return loadUserFermes(utilisateur);
    }

    /**
     * Retourne en priorité les fermes actives ; si toutes les fermes de l'utilisateur
     * sont suspendues / expirées, les retourne quand même afin que l'app mobile puisse
     * afficher l'écran dédié « Abonnement expiré » (TenantSecurity bloque toute requête métier).
     */
    private List<FermeResumeDto> loadUserFermes(Utilisateur utilisateur) {
        if (utilisateur.getRole() == Role.SUPER_ADMIN) {
            return List.of();
        }
        List<AffectationFerme> affectations = affectationFermeRepository.findByUtilisateurIdAndActifTrue(utilisateur.getId());
        List<Ferme> fermes = affectations.stream().map(AffectationFerme::getFerme).toList();
        List<Ferme> actives = fermes.stream().filter(f -> f.getStatut() == StatutFerme.ACTIF).toList();
        List<Ferme> target = !actives.isEmpty() ? actives : fermes;
        return target.stream().map(FermeResumeDto::from).toList();
    }

    private UserProfileResponse toProfile(Utilisateur u, List<FermeResumeDto> fermes) {
        return new UserProfileResponse(
                u.getId(),
                u.getNom(),
                u.getPrenom(),
                u.getEmail(),
                u.getTelephone(),
                u.getRole(),
                Boolean.TRUE.equals(u.getActif()),
                fermes
        );
    }

    private AuthResponse buildAuthResponse(
            Utilisateur utilisateur,
            String accessToken,
            String rawRefreshToken,
            List<FermeResumeDto> activeFermes
    ) {
        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessTokenExpirationMs() / 1000L,
                toProfile(utilisateur, activeFermes)
        );
    }
}
