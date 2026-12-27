package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Alerte;
import com.ponteTrack.ponteTrack.entity.enums.TypeAlerte;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlerteRepository extends JpaRepository<Alerte, Long> {
    List<Alerte> findByFermeIdOrderByDateCreationDesc(Long fermeId);
    List<Alerte> findByFermeIdAndLueFalseOrderByDateCreationDesc(Long fermeId);
    Optional<Alerte> findByIdAndFermeId(Long id, Long fermeId);
    boolean existsByFermeIdAndTypeAndTitreAndLueFalse(Long fermeId, TypeAlerte type, String titre);
}
