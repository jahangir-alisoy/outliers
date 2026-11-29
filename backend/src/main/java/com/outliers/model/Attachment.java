package com.outliers.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Attachment {
    @Column(nullable = false, length = 300)
    private String url;

    @Column(nullable = false, length = 200)
    private String name;

    private long sizeBytes;

    @Column(length = 120)
    private String contentType;
}
