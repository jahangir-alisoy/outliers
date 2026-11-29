package com.outliers.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Created by a mentor for a mentee. The mentee moves it TODO → IN_PROGRESS and submits work for review;
 * only the mentor can approve it (DONE) or send it back with feedback.
 */
@Entity
@Table(name = "tasks")
@Getter
@Setter
public class Task {
    public enum Status { TODO, IN_PROGRESS, SUBMITTED, DONE }
    public enum Priority { LOW, MEDIUM, HIGH }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User mentor;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User mentee;

    @ManyToOne(fetch = FetchType.LAZY)
    private Goal goal;

    /** Shared by tasks that were assigned to several mentees at once. */
    @Column(length = 36)
    private String batchId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 4000)
    private String description;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.TODO;

    /** Latest feedback from the mentor. */
    @Column(length = 2000)
    private String feedback;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<Submission> submissions = new ArrayList<>();

    private Instant createdAt = Instant.now();
    private Instant completedAt;
    private Instant lastReminderAt;
}
