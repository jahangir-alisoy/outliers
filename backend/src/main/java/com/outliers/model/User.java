package com.outliers.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {
    public enum Role { MENTEE, MENTOR }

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
    private String language = "en";

    private boolean emailReminders = true;

    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean emailVerified = false;

    @Column(length = 100)
    private String verifyCodeHash;

    private Instant verifyCodeSentAt;
    private Instant verifyCodeExpiresAt;

    @ColumnDefault("0")
    @Column(nullable = false)
    private int verifyAttempts = 0;

    @Column(length = 100)
    private String resetCodeHash;

    private Instant resetCodeSentAt;
    private Instant resetCodeExpiresAt;

    @ColumnDefault("0")
    @Column(nullable = false)
    private int resetAttempts = 0;

    private Instant createdAt = Instant.now();

    public String fullName() {
        return firstName + " " + lastName;
    }
}
