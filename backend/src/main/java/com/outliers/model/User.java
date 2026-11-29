package com.outliers.model;

import com.outliers.security.EncryptedText;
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

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String email;

    @Column(length = 64, unique = true)
    private String emailHash;

    @Column(nullable = false)
    private String passwordHash;

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String firstName;

    @Convert(converter = EncryptedText.class)
    @Column(nullable = false, columnDefinition = "text")
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String headline;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String bio;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String location;

    private String avatarUrl;
    private String coverUrl;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String linkedin;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String github;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
    private String instagram;

    @Convert(converter = EncryptedText.class)
    @Column(columnDefinition = "text")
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
