package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.TypeMouvementAliment;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "mouvements_stock_aliments", indexes = {
        @Index(name = "idx_mv_alim_stock", columnList = "stock_aliment_id"),
        @Index(name = "idx_mv_alim_date", columnList = "date_mouvement")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MouvementStockAliment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_aliment_id", nullable = false)
    private StockAliment stockAliment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "releve_id")
    private ReleveQuotidien releve;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "auteur_id")
    private Utilisateur auteur;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TypeMouvementAliment type;

    @Column(name = "quantite_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantiteKg;

    @Column(name = "cout_total", precision = 14, scale = 2)
    private BigDecimal coutTotal;

    @Column(length = 255)
    private String motif;

    @Column(name = "date_mouvement", nullable = false, updatable = false)
    private Instant dateMouvement;

    @PrePersist
    protected void onCreate() {
        this.dateMouvement = Instant.now();
    }
}

