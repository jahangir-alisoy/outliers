package com.outliers.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** What a mentee sends for review: a message, links and files. The mentor's answer is stored on it too. */
@Entity
@Table(name = "submissions")
@Getter
@Setter
public class Submission {
    public enum Outcome { APPROVED, CHANGES_REQUESTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Task task;

    @Column(length = 4000)
    private String note;

    @ElementCollection
    @CollectionTable(name = "submission_links", joinColumns = @JoinColumn(name = "submission_id"))
    @OrderColumn(name = "position")
    @Column(name = "url", nullable = false, length = 1000)
    private List<String> links = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "submission_files", joinColumns = @JoinColumn(name = "submission_id"))
    @OrderColumn(name = "position")
    private List<Attachment> files = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Outcome outcome;

    @Column(length = 2000)
    private String feedback;

    private Instant createdAt = Instant.now();
    private Instant reviewedAt;
}
