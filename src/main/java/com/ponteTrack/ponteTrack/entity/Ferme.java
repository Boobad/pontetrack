package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "fermes", indexes = {
        @Index(name = "idx_fermes_statut", columnList = "statut")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ferme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nom;

    @Column(length = 255)
    private String localisation;

    @Column(length = 30)
    private String telephone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutFerme statut = StatutFerme.ACTIF;

    @Column(name = "nb_alveoles_par_carton", nullable = false)
    @Builder.Default
    private Integer nbAlveolesParCarton = 12;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation;

    @Column(name = "date_modification")
    private Instant dateModification;

    @PrePersist
    protected void onCreate() {
        this.dateCreation = Instant.now();
        this.dateModification = this.dateCreation;
    }

    @PreUpdate
    protected void onUpdate() {
        this.dateModification = Instant.now();
    }

    public boolean estActive() {
        return this.statut == StatutFerme.ACTIF;
    }
}

