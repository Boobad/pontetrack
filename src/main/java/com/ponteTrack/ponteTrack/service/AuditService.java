package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.JournalAudit;
import com.ponteTrack.ponteTrack.entity.Utilisateur;
import com.ponteTrack.ponteTrack.repository.JournalAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final JournalAuditRepository journalAuditRepository;

    @Transactional
    public void enregistrer(
            Ferme ferme,
            Utilisateur utilisateur,
            String action,
            String entite,
            Long entiteId,
            String ancienneValeur,
            String nouvelleValeur,
            String ipAddress
    ) {
        JournalAudit entry = JournalAudit.builder()
                .ferme(ferme)
                .utilisateur(utilisateur)
                .action(action)
                .entite(entite)
                .entiteId(entiteId)
                .ancienneValeur(ancienneValeur)
                .nouvelleValeur(nouvelleValeur)
                .ipAddress(ipAddress)
                .build();
        journalAuditRepository.save(entry);
    }

    @Transactional
    public void enregistrerSecurite(Utilisateur utilisateur, String action, String details, String ipAddress) {
        enregistrer(
                null,
                utilisateur,
                action,
                "SECURITE",
                utilisateur != null ? utilisateur.getId() : null,
                null,
                details,
                ipAddress
        );
    }
}
