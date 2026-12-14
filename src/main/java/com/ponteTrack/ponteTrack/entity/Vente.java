package com.ponteTrack.ponteTrack.entity;

import com.ponteTrack.ponteTrack.entity.enums.StatutVente;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ventes", uniqueConstraints = {
        @UniqueConstraint(name = "uk_vente_ferme_facture", columnNames = {"ferme_id", "numero_facture"})
}, indexes = {
        @Index(name = "idx_ventes_ferme_date", columnList = "ferme_id, date_vente"),
        @Index(name = "idx_ventes_client", columnList = "client_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ferme_id", nullable = false)
    private Ferme ferme;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "commercial_id", nullable = false)
    private Utilisateur commercial;

    @Column(name = "numero_facture", nullable = false, length = 60)
    private String numeroFacture;

    @Column(name = "date_vente", nullable = false)
    private Instant dateVente;

    @Column(name = "montant_brut", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal montantBrut = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal remise = BigDecimal.ZERO;

    @Column(name = "montant_net", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal montantNet = BigDecimal.ZERO;

    @Column(name = "montant_paye", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal montantPaye = BigDecimal.ZERO;

    @Column(name = "reste_a_payer", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal resteAPayer = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutVente statut = StatutVente.CREDIT;

    @OneToMany(mappedBy = "vente", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<LigneVente> lignes = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (this.dateVente == null) {
            this.dateVente = Instant.now();
        }
    }
}

