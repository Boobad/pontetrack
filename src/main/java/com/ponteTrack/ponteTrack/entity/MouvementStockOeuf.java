package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.TypeMouvementOeuf;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "mouvements_stock_oeufs", indexes = {
        @Index(name = "idx_mv_oeuf_stock", columnList = "stock_oeuf_id"),
        @Index(name = "idx_mv_oeuf_date", columnList = "date_mouvement")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MouvementStockOeuf {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_oeuf_id", nullable = false)
    private StockOeuf stockOeuf;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "releve_id")
    private ReleveQuotidien releve;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vente_id")
    private Vente vente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "auteur_id")
    private Utilisateur auteur;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TypeMouvementOeuf type;

    @Column(name = "quantite_unites", nullable = false)
    private Integer quantiteUnites;

    @Column(length = 255)
    private String motif;

    @Column(name = "date_mouvement", nullable = false, updatable = false)
    private Instant dateMouvement;

    @PrePersist
    protected void onCreate() {
        this.dateMouvement = Instant.now();
    }
}

