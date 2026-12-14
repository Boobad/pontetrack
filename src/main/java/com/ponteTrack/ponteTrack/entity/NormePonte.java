package com.ponteTrack.ponteTrack.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "normes_ponte", uniqueConstraints = {
        @UniqueConstraint(name = "uk_norme_souche_semaine", columnNames = {"souche_id", "semaine_age"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NormePonte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "souche_id", nullable = false)
    private Souche souche;

    @Column(name = "semaine_age", nullable = false)
    private Integer semaineAge;

    @Column(name = "taux_ponte_norme_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal tauxPonteNormePct;

    @Column(name = "conso_norme_g", nullable = false, precision = 6, scale = 2)
    private BigDecimal consoNormeG;

    @Column(name = "mortalite_max_pct", precision = 5, scale = 2)
    private BigDecimal mortaliteMaxPct;
}

