package com.outliers.repository;

import com.outliers.model.EventUpdate;
import com.outliers.repository.projection.UserDay;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventUpdateRepository extends JpaRepository<EventUpdate, Long> {
    List<EventUpdate> findByEvent_IdOrderByIdDesc(Long eventId, Limit limit);

    List<EventUpdate> findByEvent_IdAndIdLessThanOrderByIdDesc(Long eventId, Long before, Limit limit);

    @Query("""
            select distinct new com.outliers.repository.projection.UserDay(u.author.id, u.postedOn)
            from EventUpdate u where u.event.id = :eventId
            """)
    List<UserDay> findPostingDays(@Param("eventId") Long eventId);

    void deleteByEvent_Id(Long eventId);
}
