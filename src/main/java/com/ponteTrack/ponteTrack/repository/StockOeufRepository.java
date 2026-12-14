package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.StockOeuf;
import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StockOeufRepository extends JpaRepository<StockOeuf, Long> {
    List<StockOeuf> findByFermeId(Long fermeId);
    Optional<StockOeuf> findByFermeIdAndCategorie(Long fermeId, CategorieOeuf categorie);
}
