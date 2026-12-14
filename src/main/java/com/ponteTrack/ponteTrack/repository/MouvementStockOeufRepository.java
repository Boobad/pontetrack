package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.MouvementStockOeuf;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MouvementStockOeufRepository extends JpaRepository<MouvementStockOeuf, Long> {
    List<MouvementStockOeuf> findByStockOeufIdOrderByDateMouvementDesc(Long stockOeufId);
}
