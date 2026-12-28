package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.JournalAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalAuditRepository extends JpaRepository<JournalAudit, Long> {
    @EntityGraph(attributePaths = {"utilisateur"})
    Page<JournalAudit> findByFermeIdOrderByDateActionDesc(Long fermeId, Pageable pageable);

    @EntityGraph(attributePaths = {"utilisateur"})
    Page<JournalAudit> findAllByOrderByDateActionDesc(Pageable pageable);
}
