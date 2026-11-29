package com.outliers.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "connections", uniqueConstraints = @UniqueConstraint(columnNames = {"user_a_id", "user_b_id"}))
@Getter
@Setter
public class Connection {
    public enum Status { PENDING, ACTIVE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_a_id")
    private User userA;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_b_id")
    private User userB;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.PENDING;

    private Instant createdAt = Instant.now();

    public User other(Long me) {
        return userA.getId().equals(me) ? userB : userA;
    }

    public boolean involves(Long userId) {
        return userA.getId().equals(userId) || userB.getId().equals(userId);
    }
}
