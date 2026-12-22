package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.releve.*;
import com.ponteTrack.ponteTrack.entity.*;
import com.ponteTrack.ponteTrack.entity.enums.*;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReleveQuotidienService {

    private static final int OEUFS_PAR_ALVEOLE = 30;
    private static final BigDecimal CENT = BigDecimal.valueOf(100);
    private static final BigDecimal MILLE = BigDecimal.valueOf(1000);
    private static final BigDecimal SEUIL_MORTALITE_ANORMALE_PCT = new BigDecimal("1.00");

    private final ReleveQuotidienRepository releveRepository;
    private final LotRepository lotRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final StockOeufRepository stockOeufRepository;
    private final MouvementStockOeufRepository mouvementStockOeufRepository;
    private final StockAlimentRepository stockAlimentRepository;
    private final MouvementStockAlimentRepository mouvementStockAlimentRepository;
    private final AlerteRepository alerteRepository;

    @Transactional
    public ReleveResponse createReleve(Long fermeId, CreateReleveRequest request, CustomUserDetails currentUser) {
        String clientUuid = resolveClientUuid(request.clientUuid());

        // Idempotence Offline-First : si le clientUuid existe déjà pour cette ferme, retourner l'existant
        Optional<ReleveQuotidien> existing = releveRepository.findByClientUuid(clientUuid);
        if (existing.isPresent()) {
            ReleveQuotidien found = existing.get();
            if (!found.getFerme().getId().equals(fermeId)) {
                throw ApiException.conflict("Conflit d'identifiant de relevé (clientUuid).");
            }
            return toResponse(found);
        }

        return persistNewReleve(fermeId, clientUuid, request, currentUser);
    }

    /**
     * Synchronisation batch Offline-First (ex: Agent Terrain qui revient en zone couverte).
     * Chaque relevé est traité de manière idempotente via son clientUuid.
     */
    @Transactional
    public SyncRelevesResponse syncBatch(Long fermeId, SyncRelevesRequest request, CustomUserDetails currentUser) {
        int synchronises = 0;
        int dejaExistants = 0;
        int erreurs = 0;
        List<SyncRelevesResponse.SyncItemResult> results = new ArrayList<>();

        for (CreateReleveRequest item : request.releves()) {
            String uuid = resolveClientUuid(item.clientUuid());
            try {
                Optional<ReleveQuotidien> existing = releveRepository.findByClientUuid(uuid);
                if (existing.isPresent()) {
                    ReleveQuotidien found = existing.get();
                    if (!found.getFerme().getId().equals(fermeId)) {
                        erreurs++;
                        results.add(new SyncRelevesResponse.SyncItemResult(
                                uuid, "ERREUR", "clientUuid appartient à une autre ferme.", null
                        ));
                    } else {
                        dejaExistants++;
                        results.add(new SyncRelevesResponse.SyncItemResult(
                                uuid, "DEJA_EXISTANT", "Relevé déjà synchronisé (idempotent).", toResponse(found)
                        ));
                    }
                    continue;
                }

                ReleveResponse saved = persistNewReleve(fermeId, uuid, item, currentUser);
                synchronises++;
                results.add(new SyncRelevesResponse.SyncItemResult(
                        uuid, "SYNCHRONISE", "Relevé synchronisé avec succès.", saved
                ));
            } catch (ApiException ex) {
                erreurs++;
                results.add(new SyncRelevesResponse.SyncItemResult(uuid, "ERREUR", ex.getMessage(), null));
            }
        }

        return new SyncRelevesResponse(request.releves().size(), synchronises, dejaExistants, erreurs, results);
    }

    @Transactional(readOnly = true)
    public List<ReleveResponse> listByLot(Long fermeId, Long lotId) {
        // Vérifier que le lot appartient bien à cette ferme
        lotRepository.findByIdAndFermeId(lotId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));
        return releveRepository.findByLotIdAndFermeIdOrderByDateReleveDesc(lotId, fermeId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReleveResponse> listByPeriode(Long fermeId, LocalDate debut, LocalDate fin) {
        LocalDate start = debut != null ? debut : LocalDate.now().minusDays(30);
        LocalDate end = fin != null ? fin : LocalDate.now();
        return releveRepository.findByFermeIdAndDateReleveBetweenOrderByDateReleveAsc(fermeId, start, end)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private ReleveResponse persistNewReleve(
            Long fermeId,
            String clientUuid,
            CreateReleveRequest request,
            CustomUserDetails currentUser
    ) {
        Lot lot = lotRepository.findByIdAndFermeId(request.lotId(), fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));

        if (lot.getPhase() == PhaseLot.CLOTURE) {
            throw ApiException.conflict("Impossible d'enregistrer un relevé sur un lot clôturé.");
        }

        Utilisateur auteur = utilisateurRepository.findById(currentUser.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));

        int nbMorts = safeInt(request.nbMorts());
        int nbReformes = safeInt(request.nbReformes());
        if (nbMorts > 0 && request.motifMortalite() == null) {
            throw ApiException.badRequest("Le motif de mortalité est obligatoire lorsque nbMorts > 0.");
        }

        if (nbMorts + nbReformes > lot.getEffectifPresent()) {
            throw ApiException.badRequest(
                    "La somme mortalité + réformes (" + (nbMorts + nbReformes)
                            + ") dépasse l'effectif présent du lot (" + lot.getEffectifPresent() + ")."
            );
        }

        BigDecimal qteAlimentKg = request.quantiteAlimentKg() != null ? request.quantiteAlimentKg() : BigDecimal.ZERO;

        int alveolesComm = safeInt(request.alveolesCommercialisables());
        int oeufsComm = safeInt(request.oeufsCommercialisables()) + (alveolesComm * OEUFS_PAR_ALVEOLE);
        int oeufsFeles = safeInt(request.oeufsFelesCasses());
        int oeufsSales = safeInt(request.oeufsSales());
        int oeufsPetits = safeInt(request.oeufsPetits());

        // 1. Mise à jour Effectif Présent = Effectif Initial - Σ(Mortalité + Réformes)
        int effectifPresent = lot.getEffectifPresent() - (nbMorts + nbReformes);
        lot.setEffectifPresent(effectifPresent);
        lotRepository.save(lot);

        // 2. Calculs zootechniques automatiques (Formules CDC Module 3)
        BigDecimal tauxMortalitePct = BigDecimal.ZERO;
        BigDecimal tauxPontePct = BigDecimal.ZERO;
        BigDecimal consoParSujetG = BigDecimal.ZERO;

        if (effectifPresent > 0) {
            BigDecimal eff = BigDecimal.valueOf(effectifPresent);
            tauxMortalitePct = BigDecimal.valueOf(nbMorts)
                    .multiply(CENT)
                    .divide(eff, 2, RoundingMode.HALF_UP);
            tauxPontePct = BigDecimal.valueOf(oeufsComm)
                    .multiply(CENT)
                    .divide(eff, 2, RoundingMode.HALF_UP);
            consoParSujetG = qteAlimentKg
                    .multiply(MILLE)
                    .divide(eff, 2, RoundingMode.HALF_UP);
        }

        ReleveQuotidien releve = ReleveQuotidien.builder()
                .clientUuid(clientUuid)
                .ferme(lot.getFerme())
                .lot(lot)
                .auteur(auteur)
                .dateReleve(request.dateReleve())
                .nbMorts(nbMorts)
                .motifMortalite(nbMorts > 0 ? request.motifMortalite() : null)
                .nbReformes(nbReformes)
                .quantiteAlimentKg(qteAlimentKg)
                .typeAliment(request.typeAliment() != null ? request.typeAliment().trim() : null)
                .oeufsCommercialisables(oeufsComm)
                .oeufsFelesCasses(oeufsFeles)
                .oeufsSales(oeufsSales)
                .oeufsPetits(oeufsPetits)
                .tauxPontePct(tauxPontePct)
                .tauxMortalitePct(tauxMortalitePct)
                .consoParSujetG(consoParSujetG)
                .commentaire(request.commentaire() != null ? request.commentaire().trim() : null)
                .syncStatut(StatutSync.SYNCHRONISE)
                .dateSaisieLocale(request.dateSaisieLocale() != null ? request.dateSaisieLocale() : Instant.now())
                .build();
        releve = releveRepository.save(releve);

        // 3. Entrées automatiques dans le Stock d'Œufs (Module 5)
        crediterStockOeuf(lot.getFerme(), CategorieOeuf.COMMERCIALISABLE, oeufsComm, releve, auteur);
        crediterStockOeuf(lot.getFerme(), CategorieOeuf.FELE_CASSE, oeufsFeles, releve, auteur);
        crediterStockOeuf(lot.getFerme(), CategorieOeuf.SALE, oeufsSales, releve, auteur);
        crediterStockOeuf(lot.getFerme(), CategorieOeuf.PETIT_HORS_CALIBRE, oeufsPetits, releve, auteur);

        // 4. Sortie automatique du Stock d'Aliment + Alerte stock critique (Module 5)
        if (qteAlimentKg.compareTo(BigDecimal.ZERO) > 0 && releve.getTypeAliment() != null && !releve.getTypeAliment().isBlank()) {
            debiterStockAliment(lot.getFerme(), releve.getTypeAliment(), qteAlimentKg, releve, auteur);
        }

        // 5. Alerte automatique Mortalité Anormale (>= 1% dans la journée)
        if (tauxMortalitePct.compareTo(SEUIL_MORTALITE_ANORMALE_PCT) >= 0) {
            alerteRepository.save(Alerte.builder()
                    .ferme(lot.getFerme())
                    .type(TypeAlerte.MORTALITE_ANORMALE)
                    .titre("Mortalité anormale sur le lot " + lot.getCodeLot())
                    .message("Taux de mortalité de " + tauxMortalitePct + "% (" + nbMorts + " sujets, motif : "
                            + request.motifMortalite() + ") enregistré le " + request.dateReleve() + ".")
                    .severite(SeveriteAlerte.CRITICAL)
                    .lue(false)
                    .build());
        }

        return toResponse(releve);
    }

    private void crediterStockOeuf(
            Ferme ferme,
            CategorieOeuf categorie,
            int unites,
            ReleveQuotidien releve,
            Utilisateur auteur
    ) {
        if (unites <= 0) {
            return;
        }
        StockOeuf stock = stockOeufRepository.findByFermeIdAndCategorie(ferme.getId(), categorie)
                .orElseGet(() -> stockOeufRepository.save(StockOeuf.builder()
                        .ferme(ferme)
                        .categorie(categorie)
                        .quantiteUnites(0)
                        .build()));

        stock.setQuantiteUnites(stock.getQuantiteUnites() + unites);
        stockOeufRepository.save(stock);

        mouvementStockOeufRepository.save(MouvementStockOeuf.builder()
                .stockOeuf(stock)
                .releve(releve)
                .auteur(auteur)
                .type(TypeMouvementOeuf.ENTREE_RECOLTE)
                .quantiteUnites(unites)
                .motif("Récolte quotidienne lot " + releve.getLot().getCodeLot() + " (" + releve.getDateReleve() + ")")
                .build());
    }

    private void debiterStockAliment(
            Ferme ferme,
            String typeAliment,
            BigDecimal quantiteKg,
            ReleveQuotidien releve,
            Utilisateur auteur
    ) {
        stockAlimentRepository.findByFermeIdAndTypeAlimentIgnoreCase(ferme.getId(), typeAliment)
                .ifPresent(stock -> {
                    BigDecimal nouveauSolde = stock.getQuantiteActuelleKg().subtract(quantiteKg);
                    if (nouveauSolde.compareTo(BigDecimal.ZERO) < 0) {
                        nouveauSolde = BigDecimal.ZERO;
                    }
                    stock.setQuantiteActuelleKg(nouveauSolde);
                    stockAlimentRepository.save(stock);

                    mouvementStockAlimentRepository.save(MouvementStockAliment.builder()
                            .stockAliment(stock)
                            .releve(releve)
                            .auteur(auteur)
                            .type(TypeMouvementAliment.SORTIE_RELEVE)
                            .quantiteKg(quantiteKg)
                            .motif("Distribution lot " + releve.getLot().getCodeLot() + " (" + releve.getDateReleve() + ")")
                            .build());

                    if (stock.estCritique()) {
                        alerteRepository.save(Alerte.builder()
                                .ferme(ferme)
                                .type(TypeAlerte.STOCK_CRITIQUE)
                                .titre("Stock critique : " + stock.getTypeAliment())
                                .message("Il reste " + stock.getQuantiteActuelleKg() + " kg de "
                                        + stock.getTypeAliment() + " (seuil critique : "
                                        + stock.getSeuilCritiqueKg() + " kg).")
                                .severite(SeveriteAlerte.CRITICAL)
                                .lue(false)
                                .build());
                    }
                });
    }

    private String resolveClientUuid(String provided) {
        return (provided != null && !provided.isBlank()) ? provided.trim() : UUID.randomUUID().toString();
    }

    private int safeInt(Integer v) {
        return v != null ? v : 0;
    }

    private ReleveResponse toResponse(ReleveQuotidien r) {
        int totalOeufs = r.getOeufsCommercialisables()
                + r.getOeufsFelesCasses()
                + r.getOeufsSales()
                + r.getOeufsPetits();

        return new ReleveResponse(
                r.getId(),
                r.getClientUuid(),
                r.getFerme().getId(),
                r.getLot().getId(),
                r.getLot().getCodeLot(),
                r.getAuteur().getId(),
                r.getAuteur().getPrenom() + " " + r.getAuteur().getNom(),
                r.getDateReleve(),
                r.getNbMorts(),
                r.getMotifMortalite(),
                r.getNbReformes(),
                r.getLot().getEffectifPresent(),
                r.getQuantiteAlimentKg(),
                r.getTypeAliment(),
                r.getOeufsCommercialisables(),
                r.getOeufsFelesCasses(),
                r.getOeufsSales(),
                r.getOeufsPetits(),
                totalOeufs,
                r.getTauxPontePct(),
                r.getTauxMortalitePct(),
                r.getConsoParSujetG(),
                r.getCommentaire(),
                r.getSyncStatut(),
                r.getDateSaisieLocale(),
                r.getDateSynchronisation()
        );
    }
}
