package com.outliers.model;

import com.outliers.security.EncryptedText;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.PostVisibility;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "posts")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Post {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User author;

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @ElementCollection
    @CollectionTable(name = "post_files", joinColumns = @JoinColumn(name = "post_id"))
    @OrderColumn(name = "position")
    @Builder.Default
    private List<Attachment> files = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "post_links", joinColumns = @JoinColumn(name = "post_id"))
    @OrderColumn(name = "position")
    @Convert(converter = EncryptedText.class)
    @Column(name = "url", nullable = false, columnDefinition = "text")
    @Builder.Default
    private List<String> links = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private PostVisibility visibility = PostVisibility.PUBLIC;

    @ManyToOne(fetch = FetchType.LAZY)
    private MenteeGroup group;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @ColumnDefault("'POST'")
    @Builder.Default
    private PostKind kind = PostKind.POST;

    private Long sourceId;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String highlightTitle;

    @Column(length = 24)
    private String highlightIcon;

    @ManyToOne(fetch = FetchType.LAZY)
    private User highlightBy;

    @ManyToMany
    @JoinTable(name = "post_viewers",
            joinColumns = @JoinColumn(name = "post_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    @Builder.Default
    private Set<User> viewers = new HashSet<>();

    @ManyToMany
    @JoinTable(name = "post_likes",
            joinColumns = @JoinColumn(name = "post_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    @Builder.Default
    private Set<User> likes = new HashSet<>();

    @Builder.Default
    private Instant createdAt = Instant.now();

    private Instant editedAt;

    public boolean isAuthor(Long userId) {
        return author.getId().equals(userId);
    }
}
