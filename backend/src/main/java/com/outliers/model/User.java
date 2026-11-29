package com.outliers.model;

import com.outliers.util.enums.Language;
import com.outliers.util.enums.Role;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false, length = 60)
    private String firstName;

    @Column(nullable = false, length = 60)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Column(length = 120)
    private String headline;

    @Column(length = 2000)
    private String bio;

    @Column(length = 80)
    private String location;

    private String avatarUrl;
    private String coverUrl;
    private String linkedin;
    private String github;
    private String instagram;
    private String website;

    @Column(length = 5)
    @Builder.Default
    private String language = Language.EN.code();

    @Builder.Default
    private boolean emailReminders = true;

    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean emailVerified;

    @Column(length = 100)
    private String verifyCodeHash;

    private Instant verifyCodeSentAt;
    private Instant verifyCodeExpiresAt;

    @ColumnDefault("0")
    @Column(nullable = false)
    private int verifyAttempts;

    @Column(length = 100)
    private String resetCodeHash;

    private Instant resetCodeSentAt;
    private Instant resetCodeExpiresAt;

    @ColumnDefault("0")
    @Column(nullable = false)
    private int resetAttempts;

    @Builder.Default
    private Instant createdAt = Instant.now();

    public String fullName() {
        return String.join(" ", firstName, lastName);
    }
}
