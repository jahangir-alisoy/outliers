package com.outliers.repo;

import com.outliers.model.Goal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GoalRepository extends JpaRepository<Goal, Long> {
    List<Goal> findByMentee_IdOrderByCreatedAtDesc(Long menteeId);
}
