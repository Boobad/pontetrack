package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.JournalAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalAuditRepository extends JpaRepository<JournalAudit, Long> {
    Page<JournalAudit> findByFermeIdOrderByDateActionDesc(Long fermeId, Pageable pageable);
    Page<JournalAudit> findAllByOrderByDateActionDesc(Pageable pageable);
}
