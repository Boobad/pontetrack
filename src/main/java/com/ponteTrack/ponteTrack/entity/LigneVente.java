package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import com.ponteTrack.ponteTrack.entity.enums.FormatVente;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "lignes_vente", indexes = {
        @Index(name = "idx_ligne_vente", columnList = "vente_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LigneVente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vente_id", nullable = false)
    private Vente vente;

    @Enumerated(EnumType.STRING)
    @Column(name = "categorie_oeuf", nullable = false, length = 30)
    private CategorieOeuf categorieOeuf;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FormatVente format;

    @Column(name = "quantite_format", nullable = false)
    private Integer quantiteFormat;

    @Column(name = "equivalent_unites", nullable = false)
    private Integer equivalentUnites;

    @Column(name = "prix_unitaire", nullable = false, precision = 12, scale = 2)
    private BigDecimal prixUnitaire;

    @Column(name = "sous_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal sousTotal;
}

