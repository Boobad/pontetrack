package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Vente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface VenteRepository extends JpaRepository<Vente, Long> {
    List<Vente> findByFermeIdOrderByDateVenteDesc(Long fermeId);
    List<Vente> findByFermeIdAndClientIdOrderByDateVenteDesc(Long fermeId, Long clientId);
    List<Vente> findByFermeIdAndDateVenteBetweenOrderByDateVenteDesc(Long fermeId, Instant debut, Instant fin);
    Optional<Vente> findByIdAndFermeId(Long id, Long fermeId);
}
