package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.NormePonte;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NormePonteRepository extends JpaRepository<NormePonte, Long> {
    List<NormePonte> findBySoucheIdOrderBySemaineAgeAsc(Long soucheId);
    Optional<NormePonte> findBySoucheIdAndSemaineAge(Long soucheId, Integer semaineAge);
}
