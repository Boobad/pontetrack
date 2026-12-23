package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.admin.UpdateStatutCompteRequest;
import com.ponteTrack.ponteTrack.dto.vente.*;
import com.ponteTrack.ponteTrack.entity.*;
import com.ponteTrack.ponteTrack.entity.enums.*;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import com.ponteTrack.ponteTrack.security.ClientIpResolver;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class VenteService {

    private static final int OEUFS_PAR_ALVEOLE = 30;
    private static final DateTimeFormatter FACTURE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final FermeRepository fermeRepository;
    private final ClientRepository clientRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final StockOeufRepository stockOeufRepository;
    private final MouvementStockOeufRepository mouvementStockOeufRepository;
    private final VenteRepository venteRepository;
    private final PaiementRepository paiementRepository;
    private final FacturePdfService facturePdfService;
    private final AuditService auditService;

    // =========================================================================
    // CLIENTS
    // =========================================================================

    @Transactional
    public ClientResponse createClient(Long fermeId, ClientRequest request) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        Client client = Client.builder()
                .ferme(ferme)
                .nom(request.nom().trim())
                .telephone(request.telephone() != null ? request.telephone().trim() : null)
                .adresse(request.adresse() != null ? request.adresse().trim() : null)
                .typeClient(request.typeClient())
                .encoursCredit(BigDecimal.ZERO)
                .actif(true)
                .build();
        client = clientRepository.save(client);
        return toClientResponse(client);
    }

    @Transactional(readOnly = true)
    public List<ClientResponse> listClients(Long fermeId, boolean inclureArchives) {
        List<Client> list = inclureArchives
                ? clientRepository.findByFermeIdOrderByNomAsc(fermeId)
                : clientRepository.findByFermeIdAndActifTrueOrderByNomAsc(fermeId);
        return list.stream().map(this::toClientResponse).toList();
    }

    @Transactional
    public ClientResponse updateClient(Long fermeId, Long clientId, ClientRequest request) {
        Client client = clientRepository.findByIdAndFermeId(clientId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Client introuvable dans cette ferme."));

        client.setNom(request.nom().trim());
        client.setTelephone(request.telephone() != null ? request.telephone().trim() : null);
        client.setAdresse(request.adresse() != null ? request.adresse().trim() : null);
        client.setTypeClient(request.typeClient());
        client = clientRepository.save(client);
        return toClientResponse(client);
    }

    @Transactional
    public ClientResponse updateStatutClient(Long fermeId, Long clientId, UpdateStatutCompteRequest request) {
        Client client = clientRepository.findByIdAndFermeId(clientId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Client introuvable dans cette ferme."));
        client.setActif(request.actif());
        client = clientRepository.save(client);
        return toClientResponse(client);
    }

    // =========================================================================
    // VENTES & FACTURATION
    // =========================================================================

    @Transactional
    public VenteResponse createVente(Long fermeId, CreateVenteRequest request, CustomUserDetails currentUser) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        Client client = clientRepository.findByIdAndFermeId(request.clientId(), fermeId)
                .orElseThrow(() -> ApiException.notFound("Client introuvable dans cette ferme."));
        if (!Boolean.TRUE.equals(client.getActif())) {
            throw ApiException.conflict("Impossible d'enregistrer une vente pour un client archivé/désactivé.");
        }

        Utilisateur commercial = utilisateurRepository.findById(currentUser.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));

        int alvParCarton = ferme.getNbAlveolesParCarton() != null ? ferme.getNbAlveolesParCarton() : 12;

        // 1. Agréger les quantités demandées par catégorie et vérifier la disponibilité du stock
        Map<CategorieOeuf, Integer> demandesParCategorie = new EnumMap<>(CategorieOeuf.class);
        Map<CategorieOeuf, StockOeuf> stocksParCategorie = new EnumMap<>(CategorieOeuf.class);

        for (CreateVenteRequest.LigneVenteRequest lReq : request.lignes()) {
            int eqUnites = convertirEnUnites(lReq.format(), lReq.quantiteFormat(), alvParCarton);
            demandesParCategorie.merge(lReq.categorieOeuf(), eqUnites, Integer::sum);
        }

        for (Map.Entry<CategorieOeuf, Integer> entry : demandesParCategorie.entrySet()) {
            CategorieOeuf cat = entry.getKey();
            int besoin = entry.getValue();
            StockOeuf stock = stockOeufRepository.findByFermeIdAndCategorie(fermeId, cat)
                    .orElseThrow(() -> ApiException.conflict("Aucun stock d'œufs disponible pour la catégorie " + cat + "."));
            if (stock.getQuantiteUnites() < besoin) {
                throw ApiException.conflict(
                        "Stock d'œufs insuffisant pour " + cat + " : demandé " + besoin
                                + " unités, disponible " + stock.getQuantiteUnites() + " unités."
                );
            }
            stocksParCategorie.put(cat, stock);
        }

        // 2. Construire la vente et calculer les lignes
        Vente vente = Vente.builder()
                .ferme(ferme)
                .client(client)
                .commercial(commercial)
                .numeroFacture(genererNumeroFacture())
                .dateVente(Instant.now())
                .build();

        BigDecimal montantBrut = BigDecimal.ZERO;
        for (CreateVenteRequest.LigneVenteRequest lReq : request.lignes()) {
            StockOeuf stock = stocksParCategorie.get(lReq.categorieOeuf());
            int eqUnites = convertirEnUnites(lReq.format(), lReq.quantiteFormat(), alvParCarton);
            BigDecimal prixUnit = lReq.prixUnitaire() != null
                    ? lReq.prixUnitaire()
                    : resolvePrixConfigure(stock, lReq.format());

            if (prixUnit == null || prixUnit.compareTo(BigDecimal.ZERO) <= 0) {
                throw ApiException.badRequest(
                        "Prix non configuré pour " + lReq.categorieOeuf() + " / " + lReq.format()
                                + ". Configurez le tarif ou fournissez prixUnitaire."
                );
            }

            BigDecimal sousTotal = prixUnit.multiply(BigDecimal.valueOf(lReq.quantiteFormat()));
            montantBrut = montantBrut.add(sousTotal);

            LigneVente ligne = LigneVente.builder()
                    .vente(vente)
                    .categorieOeuf(lReq.categorieOeuf())
                    .format(lReq.format())
                    .quantiteFormat(lReq.quantiteFormat())
                    .equivalentUnites(eqUnites)
                    .prixUnitaire(prixUnit)
                    .sousTotal(sousTotal)
                    .build();
            vente.getLignes().add(ligne);
        }

        BigDecimal remise = request.remise() != null ? request.remise() : BigDecimal.ZERO;
        if (remise.compareTo(montantBrut) > 0) {
            throw ApiException.badRequest("La remise (" + remise + ") ne peut pas dépasser le montant brut (" + montantBrut + ").");
        }

        BigDecimal montantNet = montantBrut.subtract(remise);
        BigDecimal montantPaye = request.montantPayeInitial() != null ? request.montantPayeInitial() : BigDecimal.ZERO;
        if (montantPaye.compareTo(montantNet) > 0) {
            throw ApiException.badRequest("Le montant payé (" + montantPaye + ") dépasse le montant net (" + montantNet + ").");
        }

        if (montantPaye.compareTo(BigDecimal.ZERO) > 0 && (request.modePaiement() == null || request.modePaiement() == ModePaiement.CREDIT)) {
            throw ApiException.badRequest("Précisez un mode de paiement effectif (ESPECES, MOBILE_MONEY ou VIREMENT) pour le montant payé.");
        }

        BigDecimal resteAPayer = montantNet.subtract(montantPaye);
        StatutVente statut;
        if (resteAPayer.compareTo(BigDecimal.ZERO) == 0) {
            statut = StatutVente.PAYEE;
        } else if (montantPaye.compareTo(BigDecimal.ZERO) > 0) {
            statut = StatutVente.PARTIELLE;
        } else {
            statut = StatutVente.CREDIT;
        }

        vente.setMontantBrut(montantBrut);
        vente.setRemise(remise);
        vente.setMontantNet(montantNet);
        vente.setMontantPaye(montantPaye);
        vente.setResteAPayer(resteAPayer);
        vente.setStatut(statut);
        vente = venteRepository.save(vente);

        // 3. Décrémenter le stock d'œufs & tracer les mouvements
        for (Map.Entry<CategorieOeuf, Integer> entry : demandesParCategorie.entrySet()) {
            StockOeuf stock = stocksParCategorie.get(entry.getKey());
            int qteSortie = entry.getValue();
            stock.setQuantiteUnites(stock.getQuantiteUnites() - qteSortie);
            stockOeufRepository.save(stock);

            mouvementStockOeufRepository.save(MouvementStockOeuf.builder()
                    .stockOeuf(stock)
                    .vente(vente)
                    .auteur(commercial)
                    .type(TypeMouvementOeuf.SORTIE_VENTE)
                    .quantiteUnites(-qteSortie)
                    .motif("Vente " + vente.getNumeroFacture() + " - Client " + client.getNom())
                    .build());
        }

        // 4. Paiement initial éventuel
        if (montantPaye.compareTo(BigDecimal.ZERO) > 0) {
            paiementRepository.save(Paiement.builder()
                    .ferme(ferme)
                    .vente(vente)
                    .enregistrePar(commercial)
                    .montant(montantPaye)
                    .modePaiement(request.modePaiement())
                    .referenceTransaction(request.referenceTransaction() != null ? request.referenceTransaction().trim() : null)
                    .datePaiement(Instant.now())
                    .build());
        }

        // 5. Mettre à jour l'encours crédit du client si reste à payer > 0
        if (resteAPayer.compareTo(BigDecimal.ZERO) > 0) {
            client.setEncoursCredit(client.getEncoursCredit().add(resteAPayer));
            clientRepository.save(client);
        }

        return toVenteResponse(vente);
    }

    @Transactional(readOnly = true)
    public List<VenteResponse> listVentes(Long fermeId, Long clientId) {
        List<Vente> ventes = clientId != null
                ? venteRepository.findByFermeIdAndClientIdOrderByDateVenteDesc(fermeId, clientId)
                : venteRepository.findByFermeIdOrderByDateVenteDesc(fermeId);
        return ventes.stream().map(this::toVenteResponse).toList();
    }

    @Transactional(readOnly = true)
    public VenteResponse getVente(Long fermeId, Long venteId) {
        Vente vente = venteRepository.findByIdAndFermeId(venteId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Vente introuvable dans cette ferme."));
        return toVenteResponse(vente);
    }

    @Transactional
    public VenteResponse annulerVente(
            Long fermeId,
            Long venteId,
            AnnulerVenteRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Vente vente = venteRepository.findByIdAndFermeId(venteId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Vente introuvable dans cette ferme."));

        if (vente.getStatut() == StatutVente.ANNULEE) {
            throw ApiException.conflict("Cette vente est déjà annulée.");
        }

        Utilisateur acteur = utilisateurRepository.findById(currentUser.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));

        Ferme ferme = vente.getFerme();
        String ancienEtat = "statut=" + vente.getStatut() + ", net=" + vente.getMontantNet() + ", reste=" + vente.getResteAPayer();

        // 1. Remettre les œufs en stock
        for (LigneVente ligne : vente.getLignes()) {
            StockOeuf stock = stockOeufRepository.findByFermeIdAndCategorie(fermeId, ligne.getCategorieOeuf())
                    .orElseGet(() -> stockOeufRepository.save(StockOeuf.builder()
                            .ferme(ferme)
                            .categorie(ligne.getCategorieOeuf())
                            .quantiteUnites(0)
                            .build()));
            stock.setQuantiteUnites(stock.getQuantiteUnites() + ligne.getEquivalentUnites());
            stockOeufRepository.save(stock);

            mouvementStockOeufRepository.save(MouvementStockOeuf.builder()
                    .stockOeuf(stock)
                    .vente(vente)
                    .auteur(acteur)
                    .type(TypeMouvementOeuf.ANNULATION_VENTE)
                    .quantiteUnites(ligne.getEquivalentUnites())
                    .motif("Annulation vente " + vente.getNumeroFacture() + " : " + request.motif().trim())
                    .build());
        }

        // 2. Réduire la créance client du reste non payé
        if (vente.getResteAPayer().compareTo(BigDecimal.ZERO) > 0) {
            Client client = vente.getClient();
            BigDecimal nouvelEncours = client.getEncoursCredit().subtract(vente.getResteAPayer());
            if (nouvelEncours.compareTo(BigDecimal.ZERO) < 0) {
                nouvelEncours = BigDecimal.ZERO;
            }
            client.setEncoursCredit(nouvelEncours);
            clientRepository.save(client);
        }

        vente.setResteAPayer(BigDecimal.ZERO);
        vente.setStatut(StatutVente.ANNULEE);
        vente = venteRepository.save(vente);

        // 3. Audit obligatoire (CDC Module 1 : modification / annulation de vente)
        auditService.enregistrer(
                vente.getFerme(),
                acteur,
                "VENTE_ANNULEE",
                "Vente",
                vente.getId(),
                ancienEtat,
                "ANNULEE (facture=" + vente.getNumeroFacture() + ", motif=" + request.motif().trim() + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        return toVenteResponse(vente);
    }

    @Transactional(readOnly = true)
    public byte[] genererFacturePdf(Long fermeId, Long venteId) {
        Vente vente = venteRepository.findByIdAndFermeId(venteId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Vente introuvable dans cette ferme."));
        return facturePdfService.genererFacturePdf(vente);
    }

    // =========================================================================
    // ENCAISSEMENTS & CREANCES
    // =========================================================================

    @Transactional
    public PaiementResponse enregistrerPaiement(
            Long fermeId,
            Long venteId,
            CreatePaiementRequest request,
            CustomUserDetails currentUser
    ) {
        if (request.modePaiement() == ModePaiement.CREDIT) {
            throw ApiException.badRequest("Un encaissement doit utiliser ESPECES, MOBILE_MONEY ou VIREMENT.");
        }

        Vente vente = venteRepository.findByIdAndFermeId(venteId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Vente introuvable dans cette ferme."));

        if (vente.getStatut() == StatutVente.ANNULEE) {
            throw ApiException.conflict("Impossible d'encaisser sur une vente annulée.");
        }
        if (vente.getResteAPayer().compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.conflict("Cette vente est déjà entièrement soldée.");
        }
        if (request.montant().compareTo(vente.getResteAPayer()) > 0) {
            throw ApiException.badRequest(
                    "Le montant saisi (" + request.montant() + ") dépasse le reste à payer (" + vente.getResteAPayer() + ")."
            );
        }

        Utilisateur acteur = utilisateurRepository.findById(currentUser.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));

        Paiement paiement = Paiement.builder()
                .ferme(vente.getFerme())
                .vente(vente)
                .enregistrePar(acteur)
                .montant(request.montant())
                .modePaiement(request.modePaiement())
                .referenceTransaction(request.referenceTransaction() != null ? request.referenceTransaction().trim() : null)
                .datePaiement(Instant.now())
                .build();
        paiement = paiementRepository.save(paiement);

        vente.setMontantPaye(vente.getMontantPaye().add(request.montant()));
        vente.setResteAPayer(vente.getResteAPayer().subtract(request.montant()));
        vente.setStatut(vente.getResteAPayer().compareTo(BigDecimal.ZERO) == 0 ? StatutVente.PAYEE : StatutVente.PARTIELLE);
        venteRepository.save(vente);

        Client client = vente.getClient();
        BigDecimal nouvelEncours = client.getEncoursCredit().subtract(request.montant());
        if (nouvelEncours.compareTo(BigDecimal.ZERO) < 0) {
            nouvelEncours = BigDecimal.ZERO;
        }
        client.setEncoursCredit(nouvelEncours);
        clientRepository.save(client);

        return toPaiementResponse(paiement);
    }

    @Transactional(readOnly = true)
    public List<PaiementResponse> listPaiementsVente(Long fermeId, Long venteId) {
        venteRepository.findByIdAndFermeId(venteId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Vente introuvable dans cette ferme."));
        return paiementRepository.findByVenteIdAndFermeIdOrderByDatePaiementDesc(venteId, fermeId)
                .stream()
                .map(this::toPaiementResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CreancesSummaryResponse getCreances(Long fermeId) {
        List<ClientResponse> debiteurs = clientRepository
                .findByFermeIdAndEncoursCreditGreaterThanOrderByEncoursCreditDesc(fermeId, BigDecimal.ZERO)
                .stream()
                .map(this::toClientResponse)
                .toList();

        BigDecimal total = debiteurs.stream()
                .map(ClientResponse::encoursCredit)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CreancesSummaryResponse(total, debiteurs.size(), debiteurs);
    }

    private int convertirEnUnites(FormatVente format, int quantite, int alveolesParCarton) {
        return switch (format) {
            case UNITE -> quantite;
            case ALVEOLE_30 -> quantite * OEUFS_PAR_ALVEOLE;
            case CARTON -> quantite * OEUFS_PAR_ALVEOLE * Math.max(alveolesParCarton, 1);
        };
    }

    private BigDecimal resolvePrixConfigure(StockOeuf stock, FormatVente format) {
        return switch (format) {
            case UNITE -> stock.getPrixUnite();
            case ALVEOLE_30 -> stock.getPrixAlveole30();
            case CARTON -> stock.getPrixCarton();
        };
    }

    private String genererNumeroFacture() {
        String datePart = LocalDate.now().format(FACTURE_DATE_FMT);
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "FAC-" + datePart + "-" + suffix;
    }

    private ClientResponse toClientResponse(Client c) {
        return new ClientResponse(
                c.getId(),
                c.getFerme().getId(),
                c.getNom(),
                c.getTelephone(),
                c.getAdresse(),
                c.getTypeClient(),
                c.getEncoursCredit(),
                Boolean.TRUE.equals(c.getActif()),
                c.getDateCreation()
        );
    }

    private PaiementResponse toPaiementResponse(Paiement p) {
        return new PaiementResponse(
                p.getId(),
                p.getVente().getId(),
                p.getVente().getNumeroFacture(),
                p.getMontant(),
                p.getModePaiement(),
                p.getReferenceTransaction(),
                p.getEnregistrePar().getPrenom() + " " + p.getEnregistrePar().getNom(),
                p.getDatePaiement()
        );
    }

    private VenteResponse toVenteResponse(Vente v) {
        List<VenteResponse.LigneVenteDto> lignesDto = v.getLignes().stream()
                .map(l -> new VenteResponse.LigneVenteDto(
                        l.getId(),
                        l.getCategorieOeuf(),
                        l.getFormat(),
                        l.getQuantiteFormat(),
                        l.getEquivalentUnites(),
                        l.getPrixUnitaire(),
                        l.getSousTotal()
                ))
                .toList();

        List<PaiementResponse> paiementsDto = paiementRepository
                .findByVenteIdAndFermeIdOrderByDatePaiementDesc(v.getId(), v.getFerme().getId())
                .stream()
                .map(this::toPaiementResponse)
                .toList();

        return new VenteResponse(
                v.getId(),
                v.getFerme().getId(),
                v.getNumeroFacture(),
                v.getClient().getId(),
                v.getClient().getNom(),
                v.getCommercial().getId(),
                v.getCommercial().getPrenom() + " " + v.getCommercial().getNom(),
                v.getDateVente(),
                v.getMontantBrut(),
                v.getRemise(),
                v.getMontantNet(),
                v.getMontantPaye(),
                v.getResteAPayer(),
                v.getStatut(),
                lignesDto,
                paiementsDto
        );
    }
}
