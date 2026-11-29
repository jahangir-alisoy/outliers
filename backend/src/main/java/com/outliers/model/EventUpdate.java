package com.outliers.model;

import com.outliers.security.EncryptedText;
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
@Table(name = "event_updates")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class EventUpdate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Event event;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User author;

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(nullable = false)
    private LocalDate postedOn;

    @ElementCollection
    @CollectionTable(name = "event_update_files", joinColumns = @JoinColumn(name = "update_id"))
    @OrderColumn(name = "position")
    @Builder.Default
    private List<Attachment> files = new ArrayList<>();

    @Builder.Default
    private Instant createdAt = Instant.now();
}
