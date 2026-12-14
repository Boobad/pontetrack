package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Batiment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BatimentRepository extends JpaRepository<Batiment, Long> {
    List<Batiment> findByFermeIdOrderByCodeAsc(Long fermeId);
    Optional<Batiment> findByIdAndFermeId(Long id, Long fermeId);
    boolean existsByFermeIdAndCodeIgnoreCase(Long fermeId, String code);
}
