package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.MotifMortalite;
import com.ponteTrack.ponteTrack.entity.enums.StatutSync;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "releves_quotidiens", uniqueConstraints = {
        @UniqueConstraint(name = "uk_releve_client_uuid", columnNames = "client_uuid")
}, indexes = {
        @Index(name = "idx_releves_ferme_date", columnList = "ferme_id, date_releve"),
        @Index(name = "idx_releves_lot_date", columnList = "lot_id, date_releve")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleveQuotidien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_uuid", nullable = false, length = 36)
    private String clientUuid;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lot_id", nullable = false)
    private Lot lot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auteur_id", nullable = false)
    private Utilisateur auteur;

    @Column(name = "date_releve", nullable = false)
    private LocalDate dateReleve;

    @Column(name = "nb_morts", nullable = false)
    @Builder.Default
    private Integer nbMorts = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "motif_mortalite", length = 25)
    private MotifMortalite motifMortalite;

    @Column(name = "nb_reformes", nullable = false)
    @Builder.Default
    private Integer nbReformes = 0;

    @Column(name = "quantite_aliment_kg", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal quantiteAlimentKg = BigDecimal.ZERO;

    @Column(name = "type_aliment", length = 100)
    private String typeAliment;

    @Column(name = "oeufs_commercialisables", nullable = false)
    @Builder.Default
    private Integer oeufsCommercialisables = 0;

    @Column(name = "oeufs_feles_casses", nullable = false)
    @Builder.Default
    private Integer oeufsFelesCasses = 0;

    @Column(name = "oeufs_sales", nullable = false)
    @Builder.Default
    private Integer oeufsSales = 0;

    @Column(name = "oeufs_petits", nullable = false)
    @Builder.Default
    private Integer oeufsPetits = 0;

    @Column(name = "taux_ponte_pct", precision = 6, scale = 2)
    private BigDecimal tauxPontePct;

    @Column(name = "taux_mortalite_pct", precision = 6, scale = 2)
    private BigDecimal tauxMortalitePct;

    @Column(name = "conso_par_sujet_g", precision = 8, scale = 2)
    private BigDecimal consoParSujetG;

    @Column(length = 500)
    private String commentaire;

    @Enumerated(EnumType.STRING)
    @Column(name = "sync_statut", nullable = false, length = 20)
    @Builder.Default
    private StatutSync syncStatut = StatutSync.SYNCHRONISE;

    @Column(name = "date_saisie_locale")
    private Instant dateSaisieLocale;

    @Column(name = "date_synchronisation", nullable = false)
    private Instant dateSynchronisation;

    @PrePersist
    protected void onCreate() {
        this.dateSynchronisation = Instant.now();
        if (this.dateSaisieLocale == null) {
            this.dateSaisieLocale = this.dateSynchronisation;
        }
    }
}

