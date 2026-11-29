package com.outliers.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "stored_file_chunks", uniqueConstraints = @UniqueConstraint(columnNames = {"file_id", "idx"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FileChunk {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_id", nullable = false, length = 64)
    private String fileId;

    @Column(nullable = false)
    private int idx;

    @Column(nullable = false)
    private byte[] data;
}
