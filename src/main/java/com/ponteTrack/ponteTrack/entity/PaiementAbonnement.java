package com.ponteTrack.ponteTrack.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "paiements_abonnement", indexes = {
        @Index(name = "idx_paie_abo_ferme", columnList = "ferme_id"),
        @Index(name = "idx_paie_abo_date", columnList = "date_paiement")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaiementAbonnement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enregistre_par_id")
    private Utilisateur enregistrePar;

    @Column(name = "nombre_mois", nullable = false)
    private Integer nombreMois;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal montant;

    @Column(name = "mode_paiement", nullable = false, length = 40)
    private String modePaiement;

    @Column(name = "reference_transaction", length = 120)
    private String referenceTransaction;

    @Column(length = 300)
    private String note;

    @Column(name = "date_debut_periode", nullable = false)
    private LocalDate dateDebutPeriode;

    @Column(name = "date_fin_periode", nullable = false)
    private LocalDate dateFinPeriode;

    @Column(name = "date_paiement", nullable = false, updatable = false)
    private Instant datePaiement;

    @PrePersist
    protected void onCreate() {
        if (this.datePaiement == null) {
            this.datePaiement = Instant.now();
        }
    }
}
