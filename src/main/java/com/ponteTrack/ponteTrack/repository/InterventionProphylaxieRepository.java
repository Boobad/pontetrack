package com.ponteTrack.ponteTrack.repository;

import com.ponteTrack.ponteTrack.entity.InterventionProphylaxie;
import com.ponteTrack.ponteTrack.entity.enums.StatutIntervention;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InterventionProphylaxieRepository extends JpaRepository<InterventionProphylaxie, Long> {
    List<InterventionProphylaxie> findByFermeIdOrderByDatePrevueAsc(Long fermeId);
    List<InterventionProphylaxie> findByLotIdAndFermeIdOrderByDatePrevueAsc(Long lotId, Long fermeId);
    Optional<InterventionProphylaxie> findByIdAndFermeId(Long id, Long fermeId);
    List<InterventionProphylaxie> findByDatePrevueInAndStatutNotIn(Collection<LocalDate> dates, Collection<StatutIntervention> excludedStatuts);
}
