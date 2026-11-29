package com.outliers.service;

import com.outliers.model.StoredFile;
import com.outliers.repository.FileChunkRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.core.io.AbstractResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public class StoredFileResource extends AbstractResource {
    private static final String INLINE = "inline";
    private static final String ATTACHMENT = "attachment";
    private static final String DESCRIPTION = "Stored file %s";

    private final StoredFile file;
    private final FileChunkRepository fileChunkRepository;

    public MediaType mediaType() {
        return MediaType.parseMediaType(file.getContentType());
    }

    public ContentDisposition disposition() {
        MediaType type = mediaType();
        boolean inline = "image".equals(type.getType()) || "video".equals(type.getType())
                || MediaType.APPLICATION_PDF.equalsTypeAndSubtype(type);
        return ContentDisposition.builder(inline ? INLINE : ATTACHMENT)
                .filename(file.getName(), StandardCharsets.UTF_8)
                .build();
    }

    @Override
    public @NonNull String getDescription() {
        return DESCRIPTION.formatted(file.getId());
    }

    @Override
    public @NonNull InputStream getInputStream() {
        return new ChunkInputStream(fileChunkRepository, file.getId(), file.getSizeBytes(), StorageService.CHUNK_SIZE);
    }

    @Override
    public @NonNull String getFilename() {
        return file.getName();
    }

    @Override
    public long contentLength() {
        return file.getSizeBytes();
    }

    @Override
    public boolean exists() {
        return true;
    }
}
