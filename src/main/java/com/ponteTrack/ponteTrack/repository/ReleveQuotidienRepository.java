package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.ReleveQuotidien;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReleveQuotidienRepository extends JpaRepository<ReleveQuotidien, Long> {
    boolean existsByClientUuid(String clientUuid);
    Optional<ReleveQuotidien> findByClientUuid(String clientUuid);

    @EntityGraph(attributePaths = {"lot", "auteur"})
    List<ReleveQuotidien> findByLotIdAndFermeIdOrderByDateReleveDesc(Long lotId, Long fermeId);

    @EntityGraph(attributePaths = {"lot", "auteur"})
    List<ReleveQuotidien> findByFermeIdAndDateReleveBetweenOrderByDateReleveAsc(Long fermeId, LocalDate debut, LocalDate fin);
}
