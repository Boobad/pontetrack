package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.AffectationFerme;
import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AffectationFermeRepository extends JpaRepository<AffectationFerme, Long> {

    Optional<AffectationFerme> findByFermeIdAndUtilisateurId(Long fermeId, Long utilisateurId);

    boolean existsByFermeIdAndUtilisateurIdAndActifTrue(Long fermeId, Long utilisateurId);

    @EntityGraph(attributePaths = {"utilisateur"})
    List<AffectationFerme> findByFermeId(Long fermeId);

    @EntityGraph(attributePaths = {"utilisateur"})
    List<AffectationFerme> findByFermeIdAndActifTrue(Long fermeId);

    @EntityGraph(attributePaths = {"ferme"})
    List<AffectationFerme> findByUtilisateurIdAndActifTrue(Long utilisateurId);

    @Query("""
            SELECT a.ferme.id FROM AffectationFerme a
            WHERE a.utilisateur.id = :userId
              AND a.actif = true
              AND a.ferme.statut = :statut
            """)
    List<Long> findActiveFermeIdsByUtilisateurId(@Param("userId") Long userId, @Param("statut") StatutFerme statut);

    @Query("""
            SELECT COUNT(a) > 0 FROM AffectationFerme a
            WHERE a.ferme.id = :fermeId
              AND a.utilisateur.id = :userId
              AND a.actif = true
              AND a.ferme.statut = com.ponteTrack.ponteTrack.entity.enums.StatutFerme.ACTIF
            """)
    boolean hasActiveAccess(@Param("fermeId") Long fermeId, @Param("userId") Long userId);
}
