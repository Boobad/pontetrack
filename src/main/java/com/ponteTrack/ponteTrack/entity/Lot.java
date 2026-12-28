package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "lots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_lot_ferme_code", columnNames = {"ferme_id", "code_lot"})
}, indexes = {
        @Index(name = "idx_lots_ferme", columnList = "ferme_id"),
        @Index(name = "idx_lots_batiment", columnList = "batiment_id"),
        @Index(name = "idx_lots_phase", columnList = "phase")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Lot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batiment_id", nullable = false)
    private Batiment batiment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "souche_id", nullable = false)
    private Souche souche;

    @Column(name = "code_lot", nullable = false, length = 60)
    private String codeLot;

    @Column(name = "date_arrivee", nullable = false)
    private LocalDate dateArrivee;

    @Column(name = "effectif_initial", nullable = false)
    private Integer effectifInitial;

    @Column(name = "effectif_present", nullable = false)
    private Integer effectifPresent;

    @Column(name = "age_initial_semaines", nullable = false)
    private Integer ageInitialSemaines;

    /**
     * Âge initial exact en jours à l'arrivée (ex: 1, 2, 3, 4, 6 jours pour des poussins d'un jour,
     * ou 126 jours pour 18 semaines). Nullable pour compatibilité avec les anciennes lignes en base.
     */
    @Column(name = "age_initial_jours")
    private Integer ageInitialJours;

    public int getAgeInitialJoursEffectif() {
        if (ageInitialJours != null) {
            return Math.max(0, ageInitialJours);
        }
        return ageInitialSemaines != null ? Math.max(0, ageInitialSemaines) * 7 : 0;
    }

    @Column(length = 150)
    private String fournisseur;

    @Column(name = "cout_achat", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal coutAchat = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private PhaseLot phase = PhaseLot.DEMARRAGE;

    @Column(name = "date_cloture")
    private LocalDate dateCloture;
}

