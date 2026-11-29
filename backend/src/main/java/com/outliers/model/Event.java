package com.outliers.model;

import com.outliers.security.EncryptedText;
import com.outliers.util.enums.EventStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "events")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Event {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User owner;

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String title;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false, length = 24)
    private String icon;

    @Column(nullable = false)
    private LocalDate startDate;

    private LocalDate endDate;

    @Builder.Default
    private boolean dailyReminder = true;

    @Builder.Default
    private boolean awardAchievement = true;

    @ColumnDefault("true")
    @Column(nullable = false)
    @Builder.Default
    private boolean openToJoin = true;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("joinedAt ASC, id ASC")
    @Builder.Default
    private List<EventParticipant> participants = new ArrayList<>();

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC, id ASC")
    @Builder.Default
    private List<EventStep> steps = new ArrayList<>();

    @Builder.Default
    private Instant createdAt = Instant.now();

    private Instant lastReminderAt;

    public boolean isOwner(Long userId) {
        return owner.getId().equals(userId);
    }

    public Optional<EventParticipant> participant(Long userId) {
        return participants.stream().filter(participant -> participant.getUser().getId().equals(userId)).findFirst();
    }

    public boolean hasParticipant(Long userId) {
        return participant(userId).isPresent();
    }

    public EventStatus status(LocalDate today) {
        if (today.isBefore(startDate)) {
            return EventStatus.UPCOMING;
        }
        if (endDate != null && today.isAfter(endDate)) {
            return EventStatus.ENDED;
        }
        return EventStatus.ACTIVE;
    }
}
