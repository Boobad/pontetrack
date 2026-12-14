package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FermeRepository extends JpaRepository<Ferme, Long> {
    List<Ferme> findByStatut(StatutFerme statut);
    boolean existsByNomIgnoreCase(String nom);
}
