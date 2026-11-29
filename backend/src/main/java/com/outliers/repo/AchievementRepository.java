package com.outliers.repo;

import com.outliers.model.Achievement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AchievementRepository extends JpaRepository<Achievement, Long> {
    List<Achievement> findByMentee_IdOrderByCreatedAtDesc(Long menteeId);
}
