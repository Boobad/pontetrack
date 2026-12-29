package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.StatutAbonnement;
import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "fermes", indexes = {
        @Index(name = "idx_fermes_statut", columnList = "statut"),
        @Index(name = "idx_fermes_fin_abo", columnList = "date_fin_abonnement")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ferme {

    public static final int JOURS_RAPPEL_EXPIRATION = 5;
    public static final int JOURS_GRACE_APRES_EXPIRATION = 3;
    public static final BigDecimal TARIF_MENSUEL_DEFAUT = new BigDecimal("15000.00");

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

    @Column(name = "date_debut_abonnement")
    private LocalDate dateDebutAbonnement;

    @Column(name = "date_fin_abonnement")
    private LocalDate dateFinAbonnement;

    @Column(name = "en_essai_gratuit")
    @Builder.Default
    private Boolean enEssaiGratuit = true;

    @Column(name = "montant_mensuel_abonnement", precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal montantMensuelAbonnement = TARIF_MENSUEL_DEFAUT;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation;

    @Column(name = "date_modification")
    private Instant dateModification;

    @PrePersist
    protected void onCreate() {
        this.dateCreation = Instant.now();
        this.dateModification = this.dateCreation;
        if (this.dateDebutAbonnement == null) {
            this.dateDebutAbonnement = LocalDate.now();
        }
        if (this.dateFinAbonnement == null) {
            this.dateFinAbonnement = this.dateDebutAbonnement.plusDays(14);
        }
        if (this.enEssaiGratuit == null) {
            this.enEssaiGratuit = true;
        }
        if (this.montantMensuelAbonnement == null) {
            this.montantMensuelAbonnement = TARIF_MENSUEL_DEFAUT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.dateModification = Instant.now();
    }

    public boolean estActive() {
        return this.statut == StatutFerme.ACTIF;
    }

    public BigDecimal getMontantMensuelEffectif() {
        return this.montantMensuelAbonnement != null ? this.montantMensuelAbonnement : TARIF_MENSUEL_DEFAUT;
    }

    public long getJoursRestantsAbonnement() {
        if (this.dateFinAbonnement == null) {
            return 30L;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(), this.dateFinAbonnement);
    }

    public StatutAbonnement getStatutAbonnement() {
        if (this.dateFinAbonnement == null) {
            return StatutAbonnement.ACTIF;
        }
        long jours = getJoursRestantsAbonnement();
        if (jours < -JOURS_GRACE_APRES_EXPIRATION) {
            return StatutAbonnement.EXPIRE;
        }
        if (jours < 0) {
            return StatutAbonnement.GRACE;
        }
        if (jours <= JOURS_RAPPEL_EXPIRATION) {
            return StatutAbonnement.EXPIRE_BIENTOT;
        }
        return Boolean.TRUE.equals(this.enEssaiGratuit)
                ? StatutAbonnement.ESSAI
                : StatutAbonnement.ACTIF;
    }
}
