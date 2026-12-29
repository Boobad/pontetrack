package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.PaiementAbonnement;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface PaiementAbonnementRepository extends JpaRepository<PaiementAbonnement, Long> {

    @EntityGraph(attributePaths = {"ferme", "enregistrePar"})
    List<PaiementAbonnement> findAllByOrderByDatePaiementDesc();

    @EntityGraph(attributePaths = {"ferme", "enregistrePar"})
    List<PaiementAbonnement> findByFermeIdOrderByDatePaiementDesc(Long fermeId);

    List<PaiementAbonnement> findByDatePaiementBetween(Instant debut, Instant fin);
}
