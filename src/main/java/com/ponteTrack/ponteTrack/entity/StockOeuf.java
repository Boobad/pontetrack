package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "stocks_oeufs", uniqueConstraints = {
        @UniqueConstraint(name = "uk_stock_oeuf_ferme_cat", columnNames = {"ferme_id", "categorie"})
}, indexes = {
        @Index(name = "idx_stock_oeuf_ferme", columnList = "ferme_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockOeuf {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategorieOeuf categorie;

    @Column(name = "quantite_unites", nullable = false)
    @Builder.Default
    private Integer quantiteUnites = 0;

    @Column(name = "prix_unite", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal prixUnite = BigDecimal.ZERO;

    @Column(name = "prix_alveole_30", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal prixAlveole30 = BigDecimal.ZERO;

    @Column(name = "prix_carton", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal prixCarton = BigDecimal.ZERO;
}

