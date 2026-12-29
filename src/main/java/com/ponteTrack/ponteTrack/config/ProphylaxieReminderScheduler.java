package com.ponteTrack.ponteTrack.config;

import com.ponteTrack.ponteTrack.service.AdminFermeService;
import com.ponteTrack.ponteTrack.service.ElevageService;
import com.ponteTrack.ponteTrack.service.ProphylaxieService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tâche planifiée quotidienne (06h00) générant les rappels sanitaires J-2 / Jour J,
 * les alertes de séparation / capacité des bâtiments et la suspension automatique
 * des fermes dont l'abonnement a dépassé la période de grâce (3 jours).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProphylaxieReminderScheduler {

    private final ProphylaxieService prophylaxieService;
    private final ElevageService elevageService;
    private final AdminFermeService adminFermeService;

    @Scheduled(cron = "0 0 6 * * *")
    public void verifierRappelsProphylaxie() {
        int count = prophylaxieService.genererRappelsAutomatiques(null);
        if (count > 0) {
            log.info("Rappels prophylaxie automatiques générés : {} alerte(s).", count);
        }

        int capAlertes = elevageService.verifierAlertesCapacite(null);
        if (capAlertes > 0) {
            log.info("Alertes de capacité / séparation poussins générées : {} alerte(s).", capAlertes);
        }

        int abosSuspendus = adminFermeService.verifierAbonnementsExpires();
        if (abosSuspendus > 0) {
            log.info("Abonnements expirés suspendus automatiquement : {} ferme(s).", abosSuspendus);
        }
    }
}
