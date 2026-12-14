package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.StatutIntervention;
import com.ponteTrack.ponteTrack.entity.enums.TypeProphylaxie;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "interventions_prophylaxie", indexes = {
        @Index(name = "idx_proph_ferme_date", columnList = "ferme_id, date_prevue"),
        @Index(name = "idx_proph_lot", columnList = "lot_id"),
        @Index(name = "idx_proph_statut", columnList = "statut")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterventionProphylaxie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lot_id", nullable = false)
    private Lot lot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TypeProphylaxie type;

    @Column(nullable = false, length = 150)
    private String produit;

    @Column(length = 120)
    private String dosage;

    @Column(name = "date_prevue", nullable = false)
    private LocalDate datePrevue;

    @Column(name = "date_execution")
    private LocalDate dateExecution;

    @Column(precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal cout = BigDecimal.ZERO;

    @Column(length = 150)
    private String intervenant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private StatutIntervention statut = StatutIntervention.PLANIFIE;

    @Column(length = 500)
    private String notes;
}

