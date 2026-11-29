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
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "mentee_groups")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MenteeGroup {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User owner;

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String name;

    @ManyToMany
    @JoinTable(name = "mentee_group_members",
            joinColumns = @JoinColumn(name = "group_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    @Builder.Default
    private Set<User> members = new HashSet<>();

    @Builder.Default
    private Instant createdAt = Instant.now();

    public boolean includes(Long userId) {
        return owner.getId().equals(userId) || members.stream().anyMatch(member -> member.getId().equals(userId));
    }
}
