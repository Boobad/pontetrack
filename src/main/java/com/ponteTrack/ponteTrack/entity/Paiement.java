package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.ModePaiement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "paiements", indexes = {
        @Index(name = "idx_paiements_ferme", columnList = "ferme_id"),
        @Index(name = "idx_paiements_vente", columnList = "vente_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vente_id", nullable = false)
    private Vente vente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enregistre_par_id", nullable = false)
    private Utilisateur enregistrePar;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal montant;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_paiement", nullable = false, length = 25)
    private ModePaiement modePaiement;

    @Column(name = "reference_transaction", length = 120)
    private String referenceTransaction;

    @Column(name = "date_paiement", nullable = false)
    private Instant datePaiement;

    @PrePersist
    protected void onCreate() {
        if (this.datePaiement == null) {
            this.datePaiement = Instant.now();
        }
    }
}

