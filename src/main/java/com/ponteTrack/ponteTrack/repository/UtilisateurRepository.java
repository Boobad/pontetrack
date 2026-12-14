package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.Utilisateur;
import com.ponteTrack.ponteTrack.entity.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {
    Optional<Utilisateur> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<Utilisateur> findByRole(Role role);
    boolean existsByRole(Role role);
}
