package com.outliers.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "stored_files")
@Getter
@Setter
public class StoredFile {
    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 120)
    private String contentType;

    private long sizeBytes;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();
}
