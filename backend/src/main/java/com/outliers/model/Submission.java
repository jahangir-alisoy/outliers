package com.outliers.model;

import com.outliers.security.EncryptedText;
import com.outliers.util.enums.SubmissionOutcome;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "submissions")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Submission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Task task;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String note;

    @ElementCollection
    @CollectionTable(name = "submission_links", joinColumns = @JoinColumn(name = "submission_id"))
    @OrderColumn(name = "position")
    @Convert(converter = EncryptedText.class)
    @Column(name = "url", nullable = false, columnDefinition = "text")
    @Builder.Default
    private List<String> links = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "submission_files", joinColumns = @JoinColumn(name = "submission_id"))
    @OrderColumn(name = "position")
    @Builder.Default
    private List<Attachment> files = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SubmissionOutcome outcome;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String feedback;

    @Builder.Default
    private Instant createdAt = Instant.now();

    private Instant reviewedAt;
}
