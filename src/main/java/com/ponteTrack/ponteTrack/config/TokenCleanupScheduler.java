package com.ponteTrack.ponteTrack.config;

import com.ponteTrack.ponteTrack.repository.RefreshTokenRepository;
import com.ponteTrack.ponteTrack.repository.RevokedTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Purge périodiquement les refresh tokens et JWT blacklistés déjà expirés.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class n TokenCleanupScheduler {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RevokedTokenRepository revokedTokenRepository;

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void purgeExpiredTokens() {
        Instant now = Instant.now();
        int deletedRefresh = refreshTokenRepository.deleteExpired(now);
        int deletedRevoked = revokedTokenRepository.deleteExpired(now);
        if (deletedRefresh > 0 || deletedRevoked > 0) {
            log.info("Purge sécurité : {} refresh token(s) et {} JWT révoqué(s) expirés supprimés.",
                    deletedRefresh, deletedRevoked);
        }
    }
}
