package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {
    List<Paiement> findByVenteIdAndFermeIdOrderByDatePaiementDesc(Long venteId, Long fermeId);
    List<Paiement> findByFermeIdOrderByDatePaiementDesc(Long fermeId);
}
