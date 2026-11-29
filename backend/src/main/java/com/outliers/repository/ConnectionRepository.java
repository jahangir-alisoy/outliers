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
    @Query("select c from Connection c where c.userA.id = :id or c.userB.id = :id order by c.createdAt desc")
    List<Connection> findInvolving(@Param("id") Long id);

    Optional<Connection> findByUserA_IdAndUserB_Id(Long userAId, Long userBId);

    @Query("select count(c) from Connection c where c.status = :status and (c.userA.id = :me or c.userB.id = :me) and c.requestedBy.id <> :me")
    long countIncoming(@Param("me") Long me, @Param("status") ConnectionStatus status);
}
