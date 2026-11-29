package com.outliers.model;

import com.outliers.util.enums.TaskPriority;
import com.outliers.util.enums.TaskStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tasks")
@Getter
@Setter
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User mentor;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User mentee;

    @ManyToOne(fetch = FetchType.LAZY)
    private Goal goal;

    @Column(length = 36)
    private String batchId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 4000)
    private String description;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskStatus status = TaskStatus.TODO;

    @Column(length = 2000)
    private String feedback;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<Submission> submissions = new ArrayList<>();

    private Instant createdAt = Instant.now();
    private Instant completedAt;
    private Instant lastReminderAt;
}
