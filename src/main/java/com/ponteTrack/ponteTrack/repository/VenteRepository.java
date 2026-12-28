package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Vente;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface VenteRepository extends JpaRepository<Vente, Long> {
    @EntityGraph(attributePaths = {"client", "commercial", "lignes"})
    List<Vente> findByFermeIdOrderByDateVenteDesc(Long fermeId);

    @EntityGraph(attributePaths = {"client", "commercial", "lignes"})
    List<Vente> findByFermeIdAndClientIdOrderByDateVenteDesc(Long fermeId, Long clientId);

    @EntityGraph(attributePaths = {"client", "commercial", "lignes"})
    List<Vente> findByFermeIdAndDateVenteBetweenOrderByDateVenteDesc(Long fermeId, Instant debut, Instant fin);

    @EntityGraph(attributePaths = {"client", "commercial", "lignes"})
    Optional<Vente> findByIdAndFermeId(Long id, Long fermeId);
}
