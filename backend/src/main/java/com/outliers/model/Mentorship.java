package com.outliers.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** A mentor-mentee connection. Created as PENDING by either side, becomes ACTIVE when the other side accepts. */
@Entity
@Table(name = "mentorships", uniqueConstraints = @UniqueConstraint(columnNames = {"mentor_id", "mentee_id"}))
@Getter
@Setter
public class Mentorship {
    public enum Status { PENDING, ACTIVE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User mentor;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User mentee;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.PENDING;

    private Instant createdAt = Instant.now();
}
