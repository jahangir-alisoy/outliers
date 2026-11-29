package com.outliers.model;

import com.outliers.security.EncryptedText;
import com.outliers.util.enums.TaskPriority;
import com.outliers.util.enums.TaskStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tasks")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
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

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String title;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String description;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private TaskStatus status = TaskStatus.TODO;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String feedback;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    @Builder.Default
    private List<Submission> submissions = new ArrayList<>();

    @Builder.Default
    private Instant createdAt = Instant.now();

    private Instant completedAt;
    private Instant lastReminderAt;

    public boolean isMentor(Long userId) {
        return mentor.getId().equals(userId);
    }

    public boolean isMentee(Long userId) {
        return mentee.getId().equals(userId);
    }
}
