package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.StockAliment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StockAlimentRepository extends JpaRepository<StockAliment, Long> {
    List<StockAliment> findByFermeIdOrderByTypeAlimentAsc(Long fermeId);
    Optional<StockAliment> findByIdAndFermeId(Long id, Long fermeId);
    Optional<StockAliment> findByFermeIdAndTypeAlimentIgnoreCase(Long fermeId, String typeAliment);
}
