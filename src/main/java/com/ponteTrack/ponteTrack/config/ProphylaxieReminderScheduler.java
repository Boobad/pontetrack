package com.ponteTrack.ponteTrack.config;

import com.ponteTrack.ponteTrack.service.ProphylaxieService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tâche planifiée quotidienne (06h00) générant les rappels sanitaires J-2 et Jour J (Module 4).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProphylaxieReminderScheduler {

    private final ProphylaxieService prophylaxieService;

    @Scheduled(cron = "0 0 6 * * *")
    public void verifierRappelsProphylaxie() {
        int count = prophylaxieService.genererRappelsAutomatiques(null);
        if (count > 0) {
            log.info("Rappels prophylaxie automatiques générés : {} alerte(s).", count);
        }
    }
}
