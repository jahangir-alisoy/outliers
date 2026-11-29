package com.outliers.repository;

import com.outliers.model.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {
    @Query("""
            select distinct e from Event e left join e.participants p
            where e.owner.id in :userIds or p.user.id in :userIds
            order by e.startDate desc, e.id desc
            """)
    List<Event> findInvolving(@Param("userIds") Collection<Long> userIds);

    @Query("""
            select e from Event e
            where e.openToJoin = true and e.owner.id in :ownerIds and (e.endDate is null or e.endDate >= :today)
            order by e.startDate desc, e.id desc
            """)
    List<Event> findOpen(@Param("ownerIds") Collection<Long> ownerIds, @Param("today") LocalDate today);

    @Query("""
            select e from Event e
            where e.dailyReminder = true and e.startDate <= :today and (e.endDate is null or e.endDate >= :today)
            """)
    List<Event> findActiveWithReminders(@Param("today") LocalDate today);
}
