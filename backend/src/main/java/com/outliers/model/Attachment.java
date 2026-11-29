package com.outliers.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A file attached to a submission. The file itself lives in the upload directory. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Attachment {
    @Column(nullable = false, length = 300)
    private String url;

    @Column(nullable = false, length = 200)
    private String name;

    private long sizeBytes;

    @Column(length = 120)
    private String contentType;
}
