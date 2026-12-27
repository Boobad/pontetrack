package com.ponteTrack.ponteTrack.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "stocks_aliments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_stock_alim_ferme_type", columnNames = {"ferme_id", "type_aliment"})
}, indexes = {
        @Index(name = "idx_stock_alim_ferme", columnList = "ferme_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAliment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @Column(name = "type_aliment", nullable = false, length = 100)
    private String typeAliment;

    @Column(name = "quantite_actuelle_kg", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal quantiteActuelleKg = BigDecimal.ZERO;

    @Column(name = "seuil_critique_kg", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal seuilCritiqueKg = BigDecimal.ZERO;

    @Column(name = "prix_unitaire_kg", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal prixUnitaireKg = BigDecimal.ZERO;

    @Column(name = "est_matiere_premiere", nullable = false)
    @Builder.Default
    private boolean estMatierePremiere = false;

    public boolean estCritique() {
        return this.quantiteActuelleKg.compareTo(this.seuilCritiqueKg) <= 0;
    }
}

