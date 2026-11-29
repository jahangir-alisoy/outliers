package com.outliers.repo;

import com.outliers.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByMentee_IdOrderByCreatedAtDesc(Long menteeId);

    List<Task> findByMentor_IdOrderByCreatedAtDesc(Long mentorId);

    List<Task> findByMentor_IdAndMentee_IdOrderByCreatedAtDesc(Long mentorId, Long menteeId);

    List<Task> findByGoal_Id(Long goalId);

    List<Task> findByStatusInAndDueDateLessThanEqual(Collection<Task.Status> statuses, LocalDate date);

    List<Task> findByStatus(Task.Status status);

    long countByMentee_IdAndStatusIn(Long menteeId, Collection<Task.Status> statuses);

    long countByMentor_IdAndStatus(Long mentorId, Task.Status status);
}
