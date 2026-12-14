package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.StatutBatiment;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "batiments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_batiment_ferme_code", columnNames = {"ferme_id", "code"})
}, indexes = {
        @Index(name = "idx_batiments_ferme", columnList = "ferme_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Batiment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String nom;

    @Column(name = "capacite_max", nullable = false)
    private Integer capaciteMax;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutBatiment statut = StatutBatiment.LIBRE;
}

