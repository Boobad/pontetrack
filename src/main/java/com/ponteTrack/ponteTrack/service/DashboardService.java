package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.dashboard.CourbePonteLotResponse;
import com.ponteTrack.ponteTrack.dto.dashboard.DashboardResumeResponse;
import com.ponteTrack.ponteTrack.entity.*;
import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;
import com.ponteTrack.ponteTrack.entity.enums.StatutVente;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final int OEUFS_PAR_ALVEOLE = 30;
    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private final FermeRepository fermeRepository;
    private final LotRepository lotRepository;
    private final ReleveQuotidienRepository releveRepository;
    private final NormePonteRepository normePonteRepository;
    private final StockOeufRepository stockOeufRepository;
    private final StockAlimentRepository stockAlimentRepository;
    private final AlerteRepository alerteRepository;
    private final VenteRepository venteRepository;
    private final ClientRepository clientRepository;
    private final ChargeExploitationRepository chargeRepository;

    @Transactional(readOnly = true)
    public DashboardResumeResponse getResumeFerme(Long fermeId) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        LocalDate today = LocalDate.now();
        List<Lot> lotsActifs = lotRepository.findByFermeIdAndPhaseNot(fermeId, PhaseLot.CLOTURE);
        int effectifTotal = lotsActifs.stream().mapToInt(Lot::getEffectifPresent).sum();

        // Relevés des 7 derniers jours pour KPIs lissés (et TP du jour si dispo)
        List<ReleveQuotidien> releves7j = releveRepository
                .findByFermeIdAndDateReleveBetweenOrderByDateReleveAsc(fermeId, today.minusDays(6), today);
        List<ReleveQuotidien> relevesJour = releves7j.stream()
                .filter(r -> r.getDateReleve().equals(today))
                .toList();
        List<ReleveQuotidien> sourceTp = !relevesJour.isEmpty() ? relevesJour : releves7j;

        BigDecimal tpMoyen = average(sourceTp.stream().map(ReleveQuotidien::getTauxPontePct).toList());
        BigDecimal tmMoyen7j = average(releves7j.stream().map(ReleveQuotidien::getTauxMortalitePct).toList());
        BigDecimal consoMoyenne = average(sourceTp.stream().map(ReleveQuotidien::getConsoParSujetG).toList());

        int oeufsCommUnites = stockOeufRepository.findByFermeIdAndCategorie(fermeId, CategorieOeuf.COMMERCIALISABLE)
                .map(StockOeuf::getQuantiteUnites)
                .orElse(0);

        long stocksCritiques = stockAlimentRepository.findByFermeIdOrderByTypeAlimentAsc(fermeId).stream()
                .filter(StockAliment::estCritique)
                .count();

        long alertesNonLues = alerteRepository.findByFermeIdAndLueFalseOrderByDateCreationDesc(fermeId).size();

        // Finances du mois en cours
        LocalDate debutMois = today.withDayOfMonth(1);
        Instant startInstant = debutMois.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant endInstant = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<Vente> ventesMois = venteRepository
                .findByFermeIdAndDateVenteBetweenOrderByDateVenteDesc(fermeId, startInstant, endInstant)
                .stream()
                .filter(v -> v.getStatut() != StatutVente.ANNULEE)
                .toList();

        BigDecimal caMois = ventesMois.stream()
                .map(Vente::getMontantNet)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal encaissementsMois = ventesMois.stream()
                .map(Vente::getMontantPaye)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalCreances = clientRepository
                .findByFermeIdAndEncoursCreditGreaterThanOrderByEncoursCreditDesc(fermeId, BigDecimal.ZERO)
                .stream()
                .map(Client::getEncoursCredit)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal chargesMois = chargeRepository
                .findByFermeIdAndDateDepenseBetweenOrderByDateDepenseDesc(fermeId, debutMois, today)
                .stream()
                .map(ChargeExploitation::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal margeNetteMois = caMois.subtract(chargesMois);

        return new DashboardResumeResponse(
                ferme.getId(),
                ferme.getNom(),
                today,
                lotsActifs.size(),
                effectifTotal,
                tpMoyen,
                tmMoyen7j,
                consoMoyenne,
                oeufsCommUnites,
                oeufsCommUnites / OEUFS_PAR_ALVEOLE,
                stocksCritiques,
                alertesNonLues,
                caMois,
                encaissementsMois,
                totalCreances,
                chargesMois,
                margeNetteMois
        );
    }

    @Transactional(readOnly = true)
    public CourbePonteLotResponse getCourbePonteLot(Long fermeId, Long lotId) {
        Lot lot = lotRepository.findByIdAndFermeId(lotId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));

        List<ReleveQuotidien> releves = releveRepository.findByLotIdAndFermeIdOrderByDateReleveDesc(lotId, fermeId);
        List<NormePonte> normes = normePonteRepository.findBySoucheIdOrderBySemaineAgeAsc(lot.getSouche().getId());

        // Grouper les relevés par semaine d'âge du lot
        Map<Integer, List<ReleveQuotidien>> parSemaine = new TreeMap<>();
        long totalOeufsProduits = 0L;
        int totalMorts = 0;

        for (ReleveQuotidien r : releves) {
            long weeks = Math.max(0L, ChronoUnit.WEEKS.between(lot.getDateArrivee(), r.getDateReleve()));
            int semaineAge = lot.getAgeInitialSemaines() + (int) weeks;
            parSemaine.computeIfAbsent(semaineAge, k -> new ArrayList<>()).add(r);

            totalOeufsProduits += (r.getOeufsCommercialisables()
                    + r.getOeufsFelesCasses()
                    + r.getOeufsSales()
                    + r.getOeufsPetits());
            totalMorts += r.getNbMorts();
        }

        // Construire les points comparatifs (Réel vs Norme de la souche)
        List<CourbePonteLotResponse.PointCourbeSemaine> points = new ArrayList<>();
        for (Map.Entry<Integer, List<ReleveQuotidien>> entry : parSemaine.entrySet()) {
            int sem = entry.getKey();
            List<ReleveQuotidien> list = entry.getValue();

            BigDecimal tpReel = average(list.stream().map(ReleveQuotidien::getTauxPontePct).toList());
            BigDecimal consoReelle = average(list.stream().map(ReleveQuotidien::getConsoParSujetG).toList());
            long oeufsSem = list.stream()
                    .mapToLong(r -> r.getOeufsCommercialisables() + r.getOeufsFelesCasses()
                            + r.getOeufsSales() + r.getOeufsPetits())
                    .sum();
            int mortsSem = list.stream().mapToInt(ReleveQuotidien::getNbMorts).sum();

            NormePonte norme = findClosestNorme(normes, sem);
            BigDecimal tpNorme = norme != null ? norme.getTauxPonteNormePct() : null;
            BigDecimal consoNorme = norme != null ? norme.getConsoNormeG() : null;
            BigDecimal ecart = tpNorme != null ? tpReel.subtract(tpNorme) : null;

            points.add(new CourbePonteLotResponse.PointCourbeSemaine(
                    sem,
                    tpReel,
                    tpNorme,
                    ecart,
                    consoReelle,
                    consoNorme,
                    oeufsSem,
                    mortsSem
            ));
        }

        BigDecimal mortaliteCumuleePct = lot.getEffectifInitial() > 0
                ? BigDecimal.valueOf(totalMorts).multiply(CENT)
                .divide(BigDecimal.valueOf(lot.getEffectifInitial()), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal totalChargesLot = chargeRepository.findByFermeIdAndLotIdOrderByDateDepenseDesc(fermeId, lotId)
                .stream()
                .map(ChargeExploitation::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal coutTotalLot = lot.getCoutAchat().add(totalChargesLot);
        BigDecimal coutRevientParOeuf = totalOeufsProduits > 0
                ? coutTotalLot.divide(BigDecimal.valueOf(totalOeufsProduits), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new CourbePonteLotResponse(
                lot.getId(),
                lot.getCodeLot(),
                lot.getSouche().getNom(),
                lot.getPhase(),
                lot.getEffectifInitial(),
                lot.getEffectifPresent(),
                mortaliteCumuleePct,
                totalOeufsProduits,
                lot.getCoutAchat(),
                totalChargesLot,
                coutTotalLot,
                coutRevientParOeuf,
                points
        );
    }

    private NormePonte findClosestNorme(List<NormePonte> normes, int semaineAge) {
        if (normes == null || normes.isEmpty()) {
            return null;
        }
        NormePonte best = normes.get(0);
        int bestDiff = Math.abs(best.getSemaineAge() - semaineAge);
        for (NormePonte n : normes) {
            int diff = Math.abs(n.getSemaineAge() - semaineAge);
            if (diff < bestDiff) {
                best = n;
                bestDiff = diff;
            }
        }
        return best;
    }

    private BigDecimal average(List<BigDecimal> values) {
        List<BigDecimal> nonNull = values.stream().filter(Objects::nonNull).toList();
        if (nonNull.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal sum = nonNull.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(nonNull.size()), 2, RoundingMode.HALF_UP);
    }
}
