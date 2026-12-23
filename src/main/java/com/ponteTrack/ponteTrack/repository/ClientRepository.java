package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {
    List<Client> findByFermeIdOrderByNomAsc(Long fermeId);
    List<Client> findByFermeIdAndActifTrueOrderByNomAsc(Long fermeId);
    List<Client> findByFermeIdAndEncoursCreditGreaterThanOrderByEncoursCreditDesc(Long fermeId, BigDecimal zero);
    Optional<Client> findByIdAndFermeId(Long id, Long fermeId);
}
