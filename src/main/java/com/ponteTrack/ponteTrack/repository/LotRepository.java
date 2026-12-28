package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Lot;
import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LotRepository extends JpaRepository<Lot, Long> {
    @EntityGraph(attributePaths = {"batiment", "souche"})
    List<Lot> findByFermeIdOrderByDateArriveeDesc(Long fermeId);

    @EntityGraph(attributePaths = {"batiment", "souche"})
    List<Lot> findByFermeIdAndPhaseNot(Long fermeId, PhaseLot phase);

    List<Lot> findByBatimentIdAndPhaseNot(Long batimentId, PhaseLot phase);
    List<Lot> findByPhaseNot(PhaseLot phase);

    @EntityGraph(attributePaths = {"batiment", "souche"})
    Optional<Lot> findByIdAndFermeId(Long id, Long fermeId);

    boolean existsByFermeIdAndCodeLotIgnoreCase(Long fermeId, String codeLot);
    boolean existsByBatimentIdAndPhaseNot(Long batimentId, PhaseLot phase);
}
