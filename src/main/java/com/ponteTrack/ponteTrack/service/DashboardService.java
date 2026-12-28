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

        BigDecimal tpMoyen = averageDailyTauxPonte(sourceTp);
        BigDecimal tmMoyen7j = averageDailyMortalite(releves7j);
        BigDecimal consoMoyenne = averageDailyConsoG(sourceTp);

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

        // Grouper les relevés par semaine d'âge ET par jour (pour courbes détaillées dès le 1er jour)
        Map<Integer, List<ReleveQuotidien>> parSemaine = new TreeMap<>();
        Map<LocalDate, List<ReleveQuotidien>> parJour = new TreeMap<>();
        long totalOeufsProduits = 0L;
        int totalMorts = 0;

        for (ReleveQuotidien r : releves) {
            long daysElapsed = Math.max(0L, ChronoUnit.DAYS.between(lot.getDateArrivee(), r.getDateReleve()));
            int semaineAge = (lot.getAgeInitialJoursEffectif() + (int) daysElapsed) / 7;
            parSemaine.computeIfAbsent(semaineAge, k -> new ArrayList<>()).add(r);
            parJour.computeIfAbsent(r.getDateReleve(), k -> new ArrayList<>()).add(r);

            totalOeufsProduits += (r.getOeufsCommercialisables()
                    + r.getOeufsFelesCasses()
                    + r.getOeufsSales()
                    + r.getOeufsPetits());
            totalMorts += r.getNbMorts();
        }

        // Construire les points comparatifs par semaine (Réel vs Norme)
        List<CourbePonteLotResponse.PointCourbeSemaine> points = new ArrayList<>();
        for (Map.Entry<Integer, List<ReleveQuotidien>> entry : parSemaine.entrySet()) {
            int sem = entry.getKey();
            List<ReleveQuotidien> list = entry.getValue();

            BigDecimal tpReel = averageDailyTauxPonte(list);
            BigDecimal consoReelle = averageDailyConsoG(list);
            long oeufsSem = list.stream()
                    .mapToLong(r -> r.getOeufsCommercialisables() + r.getOeufsFelesCasses()
                            + r.getOeufsSales() + r.getOeufsPetits())
                    .sum();
            int mortsSem = list.stream().mapToInt(ReleveQuotidien::getNbMorts).sum();

            NormePonte norme = findClosestNorme(normes, sem);
            BigDecimal tpNorme = norme != null
                    ? norme.getTauxPonteNormePct()
                    : normeStandardPondeusePct(sem);
            BigDecimal consoNorme = norme != null ? norme.getConsoNormeG() : BigDecimal.valueOf(115);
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

        // Construire les points journaliers (30 derniers jours de relevés)
        List<CourbePonteLotResponse.PointCourbeJour> allDayPoints = new ArrayList<>();
        for (Map.Entry<LocalDate, List<ReleveQuotidien>> entry : parJour.entrySet()) {
            LocalDate date = entry.getKey();
            List<ReleveQuotidien> list = entry.getValue();
            long daysElapsed = Math.max(0L, ChronoUnit.DAYS.between(lot.getDateArrivee(), date));
            int sem = (lot.getAgeInitialJoursEffectif() + (int) daysElapsed) / 7;

            long oeufsJour = list.stream()
                    .mapToLong(r -> r.getOeufsCommercialisables() + r.getOeufsFelesCasses()
                            + r.getOeufsSales() + r.getOeufsPetits())
                    .sum();
            int mortsJour = list.stream().mapToInt(ReleveQuotidien::getNbMorts).sum();
            BigDecimal tpReelJour = averageDailyTauxPonte(list);
            NormePonte norme = findClosestNorme(normes, sem);
            BigDecimal tpNormeJour = norme != null
                    ? norme.getTauxPonteNormePct()
                    : normeStandardPondeusePct(sem);

            allDayPoints.add(new CourbePonteLotResponse.PointCourbeJour(
                    date,
                    sem,
                    tpReelJour,
                    tpNormeJour,
                    oeufsJour,
                    mortsJour
            ));
        }
        List<CourbePonteLotResponse.PointCourbeJour> pointsJours = allDayPoints.size() > 30
                ? allDayPoints.subList(allDayPoints.size() - 30, allDayPoints.size())
                : allDayPoints;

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
                points,
                pointsJours
        );
    }

    /**
     * Norme de référence avicole standard utilisée lorsqu'un type de poulet libre
     * n'a pas encore de table `NormePonte` personnalisée en base.
     */
    private BigDecimal normeStandardPondeusePct(int semaineAge) {
        if (semaineAge < 18) return BigDecimal.ZERO;
        if (semaineAge == 18) return BigDecimal.valueOf(8);
        if (semaineAge == 19) return BigDecimal.valueOf(28);
        if (semaineAge == 20) return BigDecimal.valueOf(55);
        if (semaineAge == 21) return BigDecimal.valueOf(76);
        if (semaineAge == 22) return BigDecimal.valueOf(87);
        if (semaineAge == 23) return BigDecimal.valueOf(92);
        if (semaineAge <= 35) return BigDecimal.valueOf(94);
        if (semaineAge <= 45) return BigDecimal.valueOf(90);
        if (semaineAge <= 55) return BigDecimal.valueOf(85);
        if (semaineAge <= 65) return BigDecimal.valueOf(78);
        return BigDecimal.valueOf(72);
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

    /**
     * Agrège les passages multiples (Matin, Midi, Soir) d'un même lot sur la même journée
     * afin de calculer le vrai taux de ponte journalier cumulé.
     */
    private BigDecimal averageDailyTauxPonte(List<ReleveQuotidien> releves) {
        if (releves == null || releves.isEmpty()) return BigDecimal.ZERO;
        Map<String, List<ReleveQuotidien>> byLotDay = groupByLotAndDay(releves);
        List<BigDecimal> dailyRates = new ArrayList<>();
        for (List<ReleveQuotidien> dayEntries : byLotDay.values()) {
            long totalOeufs = dayEntries.stream()
                    .mapToLong(r -> r.getOeufsCommercialisables() + r.getOeufsFelesCasses()
                            + r.getOeufsSales() + r.getOeufsPetits())
                    .sum();
            int effectif = dayEntries.get(0).getLot().getEffectifPresent();
            if (effectif > 0) {
                dailyRates.add(BigDecimal.valueOf(totalOeufs).multiply(CENT)
                        .divide(BigDecimal.valueOf(effectif), 2, RoundingMode.HALF_UP));
            }
        }
        return average(dailyRates);
    }

    private BigDecimal averageDailyMortalite(List<ReleveQuotidien> releves) {
        if (releves == null || releves.isEmpty()) return BigDecimal.ZERO;
        Map<String, List<ReleveQuotidien>> byLotDay = groupByLotAndDay(releves);
        List<BigDecimal> dailyRates = new ArrayList<>();
        for (List<ReleveQuotidien> dayEntries : byLotDay.values()) {
            int totalMorts = dayEntries.stream().mapToInt(ReleveQuotidien::getNbMorts).sum();
            int effectif = dayEntries.get(0).getLot().getEffectifPresent();
            if (effectif > 0) {
                dailyRates.add(BigDecimal.valueOf(totalMorts).multiply(CENT)
                        .divide(BigDecimal.valueOf(effectif), 2, RoundingMode.HALF_UP));
            }
        }
        return average(dailyRates);
    }

    private BigDecimal averageDailyConsoG(List<ReleveQuotidien> releves) {
        if (releves == null || releves.isEmpty()) return BigDecimal.ZERO;
        Map<String, List<ReleveQuotidien>> byLotDay = groupByLotAndDay(releves);
        List<BigDecimal> dailyConso = new ArrayList<>();
        for (List<ReleveQuotidien> dayEntries : byLotDay.values()) {
            BigDecimal totalKg = dayEntries.stream()
                    .map(ReleveQuotidien::getQuantiteAlimentKg)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            int effectif = dayEntries.get(0).getLot().getEffectifPresent();
            if (effectif > 0) {
                dailyConso.add(totalKg.multiply(BigDecimal.valueOf(1000))
                        .divide(BigDecimal.valueOf(effectif), 2, RoundingMode.HALF_UP));
            }
        }
        return average(dailyConso);
    }

    private Map<String, List<ReleveQuotidien>> groupByLotAndDay(List<ReleveQuotidien> releves) {
        Map<String, List<ReleveQuotidien>> map = new LinkedHashMap<>();
        for (ReleveQuotidien r : releves) {
            String key = r.getLot().getId() + "|" + r.getDateReleve();
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        return map;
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
