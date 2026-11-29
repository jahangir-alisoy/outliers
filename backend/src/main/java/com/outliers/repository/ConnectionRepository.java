package com.outliers.repository;

import com.outliers.model.Connection;
import com.outliers.util.enums.ConnectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConnectionRepository extends JpaRepository<Connection, Long> {
    @Query("select c from Connection c where c.userA.id = :userId or c.userB.id = :userId order by c.createdAt desc")
    List<Connection> findInvolving(@Param("userId") Long userId);

    Optional<Connection> findByUserA_IdAndUserB_Id(Long userAId, Long userBId);

    @Query("""
            select count(c) from Connection c
            where c.status = :status and (c.userA.id = :userId or c.userB.id = :userId) and c.requestedBy.id <> :userId
            """)
    long countIncoming(@Param("userId") Long userId, @Param("status") ConnectionStatus status);
}
