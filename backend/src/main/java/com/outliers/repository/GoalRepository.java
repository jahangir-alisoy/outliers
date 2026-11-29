package com.outliers.repository;

import com.outliers.model.Goal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GoalRepository extends JpaRepository<Goal, Long> {
    List<Goal> findByMentee_IdOrderByCreatedAtDesc(Long menteeId);
}
