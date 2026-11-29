package com.outliers.repository;

import com.outliers.model.MenteeGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface MenteeGroupRepository extends JpaRepository<MenteeGroup, Long> {
    List<MenteeGroup> findByOwner_IdOrderByNameAsc(Long ownerId);

    @Query("select distinct g from MenteeGroup g join g.members m where m.id = :userId order by g.name")
    List<MenteeGroup> findWithMember(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query(value = "delete from mentee_group_members where user_id = :member"
            + " and group_id in (select id from mentee_groups where owner_id = :owner)", nativeQuery = true)
    void removeMember(@Param("owner") Long owner, @Param("member") Long member);
}
