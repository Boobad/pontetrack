package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.stock.*;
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
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StockService {

    private static final int OEUFS_PAR_ALVEOLE = 30;

    private final FermeRepository fermeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final StockAlimentRepository stockAlimentRepository;
    private final MouvementStockAlimentRepository mouvementStockAlimentRepository;
    private final StockOeufRepository stockOeufRepository;
    private final MouvementStockOeufRepository mouvementStockOeufRepository;
    private final ChargeExploitationRepository chargeRepository;
    private final AlerteRepository alerteRepository;
    private final AuditService auditService;

    // =========================================================================
    // STOCKS D'ALIMENTS
    // =========================================================================

    @Transactional
    public StockAlimentResponse createStockAliment(
            Long fermeId,
            CreateStockAlimentRequest request,
            CustomUserDetails currentUser
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        String type = request.typeAliment().trim();
        if (stockAlimentRepository.findByFermeIdAndTypeAlimentIgnoreCase(fermeId, type).isPresent()) {
            throw ApiException.conflict("Le type d'aliment '" + type + "' existe déjà dans cette ferme.");
        }

        BigDecimal qteInit = request.quantiteInitialeKg() != null ? request.quantiteInitialeKg() : BigDecimal.ZERO;
        BigDecimal prixKg = request.prixUnitaireKg() != null ? request.prixUnitaireKg() : BigDecimal.ZERO;

        StockAliment stock = StockAliment.builder()
                .ferme(ferme)
                .typeAliment(type)
                .quantiteActuelleKg(qteInit)
                .seuilCritiqueKg(request.seuilCritiqueKg())
                .prixUnitaireKg(prixKg)
                .estMatierePremiere(Boolean.TRUE.equals(request.estMatierePremiere()))
                .build();
        stock = stockAlimentRepository.save(stock);

        if (qteInit.compareTo(BigDecimal.ZERO) > 0) {
            Utilisateur auteur = loadActor(currentUser);
            mouvementStockAlimentRepository.save(MouvementStockAliment.builder()
                    .stockAliment(stock)
                    .auteur(auteur)
                    .type(TypeMouvementAliment.ENTREE_ACHAT)
                    .quantiteKg(qteInit)
                    .coutTotal(qteInit.multiply(prixKg))
                    .motif("Stock initial")
                    .build());
        }

        checkAndAlertStockCritique(stock);
        return toStockAlimentResponse(stock);
    }

    @Transactional(readOnly = true)
    public List<StockAlimentResponse> listStocksAliments(Long fermeId) {
        return stockAlimentRepository.findByFermeIdOrderByTypeAlimentAsc(fermeId).stream()
                .map(this::toStockAlimentResponse)
                .toList();
    }

    @Transactional
    public StockAlimentResponse entreeStockAliment(
            Long fermeId,
            Long stockId,
            EntreeStockAlimentRequest request,
            CustomUserDetails currentUser
    ) {
        StockAliment stock = stockAlimentRepository.findByIdAndFermeId(stockId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Stock d'aliment introuvable dans cette ferme."));

        Utilisateur auteur = loadActor(currentUser);

        if (request.prixUnitaireKg() != null) {
            stock.setPrixUnitaireKg(request.prixUnitaireKg());
        }

        BigDecimal coutTotal = request.coutTotal() != null
                ? request.coutTotal()
                : request.quantiteKg().multiply(stock.getPrixUnitaireKg());

        stock.setQuantiteActuelleKg(stock.getQuantiteActuelleKg().add(request.quantiteKg()));
        stock = stockAlimentRepository.save(stock);

        String motif = (request.motif() != null && !request.motif().isBlank())
                ? request.motif().trim()
                : "Achat / réapprovisionnement aliment";

        mouvementStockAlimentRepository.save(MouvementStockAliment.builder()
                .stockAliment(stock)
                .auteur(auteur)
                .type(TypeMouvementAliment.ENTREE_ACHAT)
                .quantiteKg(request.quantiteKg())
                .coutTotal(coutTotal)
                .motif(motif)
                .build());

        boolean enregistrerCharge = request.enregistrerCharge() == null || Boolean.TRUE.equals(request.enregistrerCharge());
        if (enregistrerCharge && coutTotal.compareTo(BigDecimal.ZERO) > 0) {
            chargeRepository.save(ChargeExploitation.builder()
                    .ferme(stock.getFerme())
                    .auteur(auteur)
                    .categorie(CategorieCharge.ALIMENT)
                    .libelle("Achat aliment " + stock.getTypeAliment() + " (" + request.quantiteKg() + " kg)")
                    .montant(coutTotal)
                    .dateDepense(LocalDate.now())
                    .build());
        }

        return toStockAlimentResponse(stock);
    }

    @Transactional
    public StockAlimentResponse ajusterStockAliment(
            Long fermeId,
            Long stockId,
            AjustementStockAlimentRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        StockAliment stock = stockAlimentRepository.findByIdAndFermeId(stockId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Stock d'aliment introuvable dans cette ferme."));

        if (request.variationKg().compareTo(BigDecimal.ZERO) == 0) {
            throw ApiException.badRequest("La variation doit être différente de 0.");
        }

        BigDecimal ancienSolde = stock.getQuantiteActuelleKg();
        BigDecimal nouveauSolde = ancienSolde.add(request.variationKg());
        if (nouveauSolde.compareTo(BigDecimal.ZERO) < 0) {
            throw ApiException.badRequest("L'ajustement rendrait le stock négatif (solde actuel : " + ancienSolde + " kg).");
        }

        Utilisateur auteur = loadActor(currentUser);
        stock.setQuantiteActuelleKg(nouveauSolde);
        stock = stockAlimentRepository.save(stock);

        mouvementStockAlimentRepository.save(MouvementStockAliment.builder()
                .stockAliment(stock)
                .auteur(auteur)
                .type(TypeMouvementAliment.AJUSTEMENT)
                .quantiteKg(request.variationKg())
                .motif(request.motif().trim())
                .build());

        // Traçabilité obligatoire (CDC Module 1 : ajustement de stock)
        auditService.enregistrer(
                stock.getFerme(),
                auteur,
                "STOCK_ALIMENT_AJUSTE",
                "StockAliment",
                stock.getId(),
                stock.getTypeAliment() + " = " + ancienSolde + " kg",
                stock.getTypeAliment() + " = " + nouveauSolde + " kg (motif: " + request.motif().trim() + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        checkAndAlertStockCritique(stock);
        return toStockAlimentResponse(stock);
    }

    @Transactional
    public StockAlimentResponse fabriquerMelange(
            Long fermeId,
            FabriquerMelangeRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        List<FabriquerMelangeRequest.IngredientStockItem> ingStock =
                request.ingredientsStock() != null ? request.ingredientsStock() : List.of();
        List<FabriquerMelangeRequest.IngredientSupplementaireItem> ingExtra =
                request.ingredientsSupplementaires() != null ? request.ingredientsSupplementaires() : List.of();

        if (ingStock.isEmpty() && ingExtra.isEmpty()) {
            throw ApiException.badRequest("Sélectionnez au moins un ingrédient pour fabriquer un mélange.");
        }

        boolean hasTargetId = request.targetAlimentId() != null;
        boolean hasNewName = request.nouveauNomAliment() != null && !request.nouveauNomAliment().isBlank();
        if (!hasTargetId && !hasNewName) {
            throw ApiException.badRequest("Choisissez un aliment existant ou saisissez un nouveau nom d'aliment.");
        }

        Utilisateur auteur = loadActor(currentUser);
        BigDecimal totalFabriqueKg = BigDecimal.ZERO;
        StringBuilder details = new StringBuilder();

        // 1. Déduire chaque matière première prise dans le magasin
        for (FabriquerMelangeRequest.IngredientStockItem item : ingStock) {
            StockAliment mp = stockAlimentRepository.findByIdAndFermeId(item.alimentId(), fermeId)
                    .orElseThrow(() -> ApiException.notFound("Matière première introuvable (#" + item.alimentId() + ")."));

            if (mp.getQuantiteActuelleKg().compareTo(item.quantiteKg()) < 0) {
                throw ApiException.badRequest(
                        "Stock insuffisant pour '" + mp.getTypeAliment() + "' (disponible : "
                                + mp.getQuantiteActuelleKg() + " kg, demandé : " + item.quantiteKg() + " kg)."
                );
            }

            mp.setQuantiteActuelleKg(mp.getQuantiteActuelleKg().subtract(item.quantiteKg()));
            stockAlimentRepository.save(mp);

            mouvementStockAlimentRepository.save(MouvementStockAliment.builder()
                    .stockAliment(mp)
                    .auteur(auteur)
                    .type(TypeMouvementAliment.SORTIE_MELANGE)
                    .quantiteKg(item.quantiteKg().negate())
                    .motif("Prélèvement pour mélange maison")
                    .build());

            checkAndAlertStockCritique(mp);
            totalFabriqueKg = totalFabriqueKg.add(item.quantiteKg());
            if (!details.isEmpty()) details.append(", ");
            details.append(mp.getTypeAliment()).append(" -").append(item.quantiteKg()).append(" kg");
        }

        // 2. Additionner les éventuels ingrédients supplémentaires saisis librement
        for (FabriquerMelangeRequest.IngredientSupplementaireItem extra : ingExtra) {
            totalFabriqueKg = totalFabriqueKg.add(extra.quantiteKg());
            if (!details.isEmpty()) details.append(", ");
            details.append(extra.nom().trim()).append(" (").append(extra.quantiteKg()).append(" kg)");
        }

        // 3. Créditer l'aliment prêt existant ou créer le nouvel aliment prêt
        final BigDecimal poidsTotalFinal = totalFabriqueKg;
        StockAliment cible;
        if (hasTargetId) {
            cible = stockAlimentRepository.findByIdAndFermeId(request.targetAlimentId(), fermeId)
                    .orElseThrow(() -> ApiException.notFound("Aliment cible introuvable dans cette ferme."));
            cible.setQuantiteActuelleKg(cible.getQuantiteActuelleKg().add(poidsTotalFinal));
            cible = stockAlimentRepository.save(cible);
        } else {
            String nouveauNom = request.nouveauNomAliment().trim();
            cible = stockAlimentRepository.findByFermeIdAndTypeAlimentIgnoreCase(fermeId, nouveauNom)
                    .map(existing -> {
                        existing.setQuantiteActuelleKg(existing.getQuantiteActuelleKg().add(poidsTotalFinal));
                        return stockAlimentRepository.save(existing);
                    })
                    .orElseGet(() -> stockAlimentRepository.save(StockAliment.builder()
                            .ferme(ferme)
                            .typeAliment(nouveauNom)
                            .quantiteActuelleKg(poidsTotalFinal)
                            .seuilCritiqueKg(request.seuilCritiqueKg() != null
                                    ? request.seuilCritiqueKg()
                                    : BigDecimal.valueOf(300))
                            .prixUnitaireKg(BigDecimal.ZERO)
                            .estMatierePremiere(false)
                            .build()));
        }

        mouvementStockAlimentRepository.save(MouvementStockAliment.builder()
                .stockAliment(cible)
                .auteur(auteur)
                .type(TypeMouvementAliment.ENTREE_MELANGE)
                .quantiteKg(totalFabriqueKg)
                .motif("Mélange maison : " + details)
                .build());

        auditService.enregistrer(
                ferme,
                auteur,
                "MELANGE_ALIMENT_FABRIQUE",
                "StockAliment",
                cible.getId(),
                details.toString(),
                cible.getTypeAliment() + " +" + totalFabriqueKg + " kg (solde : " + cible.getQuantiteActuelleKg() + " kg)",
                ClientIpResolver.resolve(httpRequest)
        );

        return toStockAlimentResponse(cible);
    }

    @Transactional(readOnly = true)
    public List<MouvementStockAlimentResponse> listMouvementsAliment(Long fermeId, Long stockId) {
        StockAliment stock = stockAlimentRepository.findByIdAndFermeId(stockId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Stock d'aliment introuvable dans cette ferme."));

        return mouvementStockAlimentRepository.findByStockAlimentIdOrderByDateMouvementDesc(stock.getId())
                .stream()
                .map(m -> new MouvementStockAlimentResponse(
                        m.getId(),
                        stock.getId(),
                        stock.getTypeAliment(),
                        m.getType(),
                        m.getQuantiteKg(),
                        m.getCoutTotal(),
                        m.getReleve() != null ? m.getReleve().getId() : null,
                        m.getAuteur() != null ? m.getAuteur().getPrenom() + " " + m.getAuteur().getNom() : null,
                        m.getMotif(),
                        m.getDateMouvement()
                ))
                .toList();
    }

    // =========================================================================
    // STOCKS D'OEUFS & TARIFS
    // =========================================================================

    @Transactional(readOnly = true)
    public List<StockOeufResponse> listStocksOeufs(Long fermeId) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));
        int alvParCarton = ferme.getNbAlveolesParCarton() != null ? ferme.getNbAlveolesParCarton() : 12;

        return stockOeufRepository.findByFermeId(fermeId).stream()
                .map(s -> toStockOeufResponse(s, alvParCarton))
                .toList();
    }

    @Transactional
    public StockOeufResponse updatePrixOeuf(
            Long fermeId,
            CategorieOeuf categorie,
            UpdatePrixOeufRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        StockOeuf stock = stockOeufRepository.findByFermeIdAndCategorie(fermeId, categorie)
                .orElseGet(() -> stockOeufRepository.save(StockOeuf.builder()
                        .ferme(ferme)
                        .categorie(categorie)
                        .quantiteUnites(0)
                        .build()));

        String oldPrices = "unite=" + stock.getPrixUnite()
                + ", alveole=" + stock.getPrixAlveole30()
                + ", carton=" + stock.getPrixCarton();

        stock.setPrixUnite(request.prixUnite());
        stock.setPrixAlveole30(request.prixAlveole30());
        stock.setPrixCarton(request.prixCarton());
        stock = stockOeufRepository.save(stock);

        String newPrices = "unite=" + stock.getPrixUnite()
                + ", alveole=" + stock.getPrixAlveole30()
                + ", carton=" + stock.getPrixCarton();

        auditService.enregistrer(
                ferme,
                loadActor(currentUser),
                "PRIX_OEUFS_MODIFIE",
                "StockOeuf",
                stock.getId(),
                categorie.name() + " (" + oldPrices + ")",
                categorie.name() + " (" + newPrices + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        int alvParCarton = ferme.getNbAlveolesParCarton() != null ? ferme.getNbAlveolesParCarton() : 12;
        return toStockOeufResponse(stock, alvParCarton);
    }

    @Transactional
    public StockOeufResponse ajusterCasseOeufs(
            Long fermeId,
            CategorieOeuf categorie,
            AjustementStockOeufRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        if (request.variationUnites() == 0) {
            throw ApiException.badRequest("La variation en unités doit être différente de 0.");
        }

        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        StockOeuf stock = stockOeufRepository.findByFermeIdAndCategorie(fermeId, categorie)
                .orElseThrow(() -> ApiException.notFound("Stock d'œufs introuvable pour la catégorie " + categorie + "."));

        int ancienSolde = stock.getQuantiteUnites();
        int nouveauSolde = ancienSolde + request.variationUnites();
        if (nouveauSolde < 0) {
            throw ApiException.badRequest(
                    "L'ajustement rendrait le stock d'œufs négatif (stock actuel : " + ancienSolde + " unités)."
            );
        }

        Utilisateur auteur = loadActor(currentUser);
        stock.setQuantiteUnites(nouveauSolde);
        stock = stockOeufRepository.save(stock);

        mouvementStockOeufRepository.save(MouvementStockOeuf.builder()
                .stockOeuf(stock)
                .auteur(auteur)
                .type(TypeMouvementOeuf.AJUSTEMENT_CASSE)
                .quantiteUnites(request.variationUnites())
                .motif(request.motif().trim())
                .build());

        auditService.enregistrer(
                ferme,
                auteur,
                "STOCK_OEUF_AJUSTE",
                "StockOeuf",
                stock.getId(),
                categorie.name() + " = " + ancienSolde + " unités",
                categorie.name() + " = " + nouveauSolde + " unités (motif: " + request.motif().trim() + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        int alvParCarton = ferme.getNbAlveolesParCarton() != null ? ferme.getNbAlveolesParCarton() : 12;
        return toStockOeufResponse(stock, alvParCarton);
    }

    @Transactional(readOnly = true)
    public List<MouvementStockOeufResponse> listMouvementsOeuf(Long fermeId, CategorieOeuf categorie) {
        StockOeuf stock = stockOeufRepository.findByFermeIdAndCategorie(fermeId, categorie)
                .orElseThrow(() -> ApiException.notFound("Stock d'œufs introuvable pour la catégorie " + categorie + "."));

        return mouvementStockOeufRepository.findByStockOeufIdOrderByDateMouvementDesc(stock.getId())
                .stream()
                .map(m -> new MouvementStockOeufResponse(
                        m.getId(),
                        stock.getId(),
                        stock.getCategorie(),
                        m.getType(),
                        m.getQuantiteUnites(),
                        m.getReleve() != null ? m.getReleve().getId() : null,
                        m.getVente() != null ? m.getVente().getId() : null,
                        m.getAuteur() != null ? m.getAuteur().getPrenom() + " " + m.getAuteur().getNom() : null,
                        m.getMotif(),
                        m.getDateMouvement()
                ))
                .toList();
    }

    private void checkAndAlertStockCritique(StockAliment stock) {
        if (stock.estCritique()) {
            alerteRepository.save(Alerte.builder()
                    .ferme(stock.getFerme())
                    .type(TypeAlerte.STOCK_CRITIQUE)
                    .titre("Stock critique : " + stock.getTypeAliment())
                    .message("Solde actuel de " + stock.getQuantiteActuelleKg() + " kg (seuil critique : "
                            + stock.getSeuilCritiqueKg() + " kg).")
                    .severite(SeveriteAlerte.CRITICAL)
                    .lue(false)
                    .build());
        }
    }

    private Utilisateur loadActor(CustomUserDetails details) {
        return utilisateurRepository.findById(details.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));
    }

    private StockAlimentResponse toStockAlimentResponse(StockAliment s) {
        return new StockAlimentResponse(
                s.getId(),
                s.getFerme().getId(),
                s.getTypeAliment(),
                s.getQuantiteActuelleKg(),
                s.getSeuilCritiqueKg(),
                s.getPrixUnitaireKg(),
                s.isEstMatierePremiere(),
                s.estCritique()
        );
    }

    private StockOeufResponse toStockOeufResponse(StockOeuf s, int alveolesParCarton) {
        int unites = s.getQuantiteUnites();
        int alveoles = unites / OEUFS_PAR_ALVEOLE;
        int reste = unites % OEUFS_PAR_ALVEOLE;
        int unitesParCarton = OEUFS_PAR_ALVEOLE * Math.max(alveolesParCarton, 1);
        int cartons = unites / unitesParCarton;

        return new StockOeufResponse(
                s.getId(),
                s.getFerme().getId(),
                s.getCategorie(),
                unites,
                alveoles,
                reste,
                cartons,
                s.getPrixUnite(),
                s.getPrixAlveole30(),
                s.getPrixCarton()
        );
    }
}
