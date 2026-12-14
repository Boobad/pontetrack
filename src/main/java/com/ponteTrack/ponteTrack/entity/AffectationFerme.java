package com.ponteTrack.ponteTrack.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "affectations_fermes", uniqueConstraints = {
        @UniqueConstraint(name = "uk_affectation_ferme_user", columnNames = {"ferme_id", "utilisateur_id"})
}, indexes = {
        @Index(name = "idx_affectation_user", columnList = "utilisateur_id"),
        @Index(name = "idx_affectation_ferme", columnList = "ferme_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AffectationFerme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    @Column(nullable = false)
    @Builder.Default
    private Boolean actif = true;

    @Column(name = "date_affectation", nullable = false, updatable = false)
    private Instant dateAffectation;

    @PrePersist
    protected void onCreate() {
        this.dateAffectation = Instant.now();
    }
}

