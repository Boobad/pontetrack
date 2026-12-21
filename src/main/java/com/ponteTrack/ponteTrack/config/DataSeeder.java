package com.ponteTrack.ponteTrack.config;

import com.ponteTrack.ponteTrack.entity.NormePonte;
import com.ponteTrack.ponteTrack.entity.Souche;
import com.ponteTrack.ponteTrack.entity.Utilisateur;
import com.ponteTrack.ponteTrack.entity.enums.Role;
import com.ponteTrack.ponteTrack.repository.SoucheRepository;
import com.ponteTrack.ponteTrack.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Initialise les données essentielles au premier démarrage :
 * 1. Compte Super Admin plateforme (si aucun Super Admin n'existe)
 * 2. Souches de référence (ISA Brown & Lohmann Brown) avec normes de ponte de base
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UtilisateurRepository utilisateurRepository;
    private final SoucheRepository soucheRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.super-admin.email:admin@pontetrack.com}")
    private String superAdminEmail;

    @Value("${app.bootstrap.super-admin.password:Admin@PonteTrack2026!}")
    private String superAdminPassword;

    @Value("${app.bootstrap.super-admin.nom:Super}")
    private String superAdminNom;

    @Value("${app.bootstrap.super-admin.prenom:Admin}")
    private String superAdminPrenom;

    @Override
    @Transactional
    public void run(String... args) {
        seedSuperAdmin();
        seedSouchesReference();
    }

    private void seedSuperAdmin() {
        if (utilisateurRepository.existsByRole(Role.SUPER_ADMIN)) {
            return;
        }
        Utilisateur superAdmin = Utilisateur.builder()
                .nom(superAdminNom)
                .prenom(superAdminPrenom)
                .email(superAdminEmail.trim().toLowerCase())
                .motDePasseHash(passwordEncoder.encode(superAdminPassword))
                .role(Role.SUPER_ADMIN)
                .actif(true)
                .build();
        utilisateurRepository.save(superAdmin);
        log.info("Compte SUPER_ADMIN initial créé ({}). Changez le mot de passe en production !", superAdmin.getEmail());
    }

    private void seedSouchesReference() {
        seedSouche("ISA Brown", "Souche pondeuse rousse à haute productivité et grande rusticité.", List.of(
                new double[]{18, 5.0, 90.0, 0.5},
                new double[]{20, 50.0, 105.0, 0.8},
                new double[]{24, 92.0, 114.0, 1.2},
                new double[]{30, 95.5, 116.0, 1.8},
                new double[]{40, 92.0, 115.0, 2.5},
                new double[]{55, 85.0, 114.0, 3.8},
                new double[]{72, 76.0, 113.0, 5.5}
        ));

        seedSouche("Lohmann Brown", "Souche pondeuse rousse reconnue pour la persistance de ponte et la qualité de coquille.", List.of(
                new double[]{18, 4.0, 88.0, 0.5},
                new double[]{20, 48.0, 104.0, 0.8},
                new double[]{24, 91.5, 113.0, 1.2},
                new double[]{30, 95.0, 115.0, 1.7},
                new double[]{40, 91.5, 115.0, 2.4},
                new double[]{55, 84.5, 114.0, 3.6},
                new double[]{72, 75.5, 113.0, 5.2}
        ));
    }

    private void seedSouche(String nom, String description, List<double[]> points) {
        if (soucheRepository.existsByNomIgnoreCase(nom)) {
            return;
        }
        Souche souche = Souche.builder()
                .nom(nom)
                .description(description)
                .build();

        for (double[] pt : points) {
            NormePonte norme = NormePonte.builder()
                    .souche(souche)
                    .semaineAge((int) pt[0])
                    .tauxPonteNormePct(BigDecimal.valueOf(pt[1]))
                    .consoNormeG(BigDecimal.valueOf(pt[2]))
                    .mortaliteMaxPct(BigDecimal.valueOf(pt[3]))
                    .build();
            souche.getNormes().add(norme);
        }
        soucheRepository.save(souche);
    }
}
