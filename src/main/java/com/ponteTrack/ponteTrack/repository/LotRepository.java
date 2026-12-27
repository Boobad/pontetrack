package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Lot;
import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LotRepository extends JpaRepository<Lot, Long> {
    List<Lot> findByFermeIdOrderByDateArriveeDesc(Long fermeId);
    List<Lot> findByFermeIdAndPhaseNot(Long fermeId, PhaseLot phase);
    List<Lot> findByBatimentIdAndPhaseNot(Long batimentId, PhaseLot phase);
    List<Lot> findByPhaseNot(PhaseLot phase);
    Optional<Lot> findByIdAndFermeId(Long id, Long fermeId);
    boolean existsByFermeIdAndCodeLotIgnoreCase(Long fermeId, String codeLot);
    boolean existsByBatimentIdAndPhaseNot(Long batimentId, PhaseLot phase);
}
