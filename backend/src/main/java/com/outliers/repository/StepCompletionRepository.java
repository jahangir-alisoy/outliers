package com.outliers.repository;

import com.outliers.model.StepCompletion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface StepCompletionRepository extends JpaRepository<StepCompletion, Long> {
    @Query("select c from StepCompletion c join fetch c.step s where s.event.id = :eventId")
    List<StepCompletion> findByEventId(@Param("eventId") Long eventId);

    Optional<StepCompletion> findFirstByStep_IdAndUser_Id(Long stepId, Long userId);

    Optional<StepCompletion> findByStep_IdAndUser_IdAndCompletedOn(Long stepId, Long userId, LocalDate completedOn);

    @Modifying
    @Transactional
    @Query("delete from StepCompletion c where c.step.id = :stepId")
    void deleteByStepId(@Param("stepId") Long stepId);

    @Modifying
    @Transactional
    @Query("delete from StepCompletion c where c.step.id in (select s.id from EventStep s where s.event.id = :eventId)")
    void deleteByEventId(@Param("eventId") Long eventId);
}
