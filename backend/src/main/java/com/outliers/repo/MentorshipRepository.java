package com.outliers.repo;

import com.outliers.model.Mentorship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MentorshipRepository extends JpaRepository<Mentorship, Long> {
    @Query("select m from Mentorship m where m.mentor.id = :id or m.mentee.id = :id order by m.createdAt desc")
    List<Mentorship> findInvolving(@Param("id") Long id);

    Optional<Mentorship> findByMentor_IdAndMentee_Id(Long mentorId, Long menteeId);

    boolean existsByMentor_IdAndMentee_IdAndStatus(Long mentorId, Long menteeId, Mentorship.Status status);

    List<Mentorship> findByMentor_IdAndStatus(Long mentorId, Mentorship.Status status);

    @Query("select count(m) from Mentorship m where m.status = :status and "
            + "((m.mentor.id = :a and m.mentee.id = :b) or (m.mentor.id = :b and m.mentee.id = :a))")
    long countBetween(@Param("a") Long a, @Param("b") Long b, @Param("status") Mentorship.Status status);

    @Query("select count(m) from Mentorship m where m.status = :status and "
            + "(m.mentor.id = :me or m.mentee.id = :me) and m.requestedBy.id <> :me")
    long countIncoming(@Param("me") Long me, @Param("status") Mentorship.Status status);
}
