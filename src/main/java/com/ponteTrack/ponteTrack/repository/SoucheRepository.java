package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Souche;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SoucheRepository extends JpaRepository<Souche, Long> {
    Optional<Souche> findByNomIgnoreCase(String nom);
    boolean existsByNomIgnoreCase(String nom);
}
