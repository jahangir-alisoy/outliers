package com.outliers.repository;

import com.outliers.model.Task;
import com.outliers.repository.projection.BatchCount;
import com.outliers.util.enums.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByMentee_IdOrderByCreatedAtDesc(Long menteeId);

    List<Task> findByMentor_IdOrderByCreatedAtDesc(Long mentorId);

    List<Task> findByMentor_IdAndMentee_IdOrderByCreatedAtDesc(Long mentorId, Long menteeId);

    List<Task> findByGoal_Id(Long goalId);

    List<Task> findByBatchId(String batchId);

    long countByBatchId(String batchId);

    @Query("""
            select new com.outliers.repository.projection.BatchCount(t.batchId, count(t))
            from Task t where t.batchId in :batchIds group by t.batchId
            """)
    List<BatchCount> countByBatchIds(@Param("batchIds") Collection<String> batchIds);

    List<Task> findByStatusInAndDueDateLessThanEqual(Collection<TaskStatus> statuses, LocalDate date);

    List<Task> findByStatus(TaskStatus status);

    long countByMentee_IdAndStatusIn(Long menteeId, Collection<TaskStatus> statuses);

    long countByMentor_IdAndStatus(Long mentorId, TaskStatus status);
}
