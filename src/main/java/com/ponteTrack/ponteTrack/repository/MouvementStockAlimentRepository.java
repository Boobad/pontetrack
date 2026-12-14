package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.MouvementStockAliment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MouvementStockAlimentRepository extends JpaRepository<MouvementStockAliment, Long> {
    List<MouvementStockAliment> findByStockAlimentIdOrderByDateMouvementDesc(Long stockAlimentId);
}
