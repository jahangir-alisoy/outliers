package com.outliers.util;

import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;

public final class FileTypes {
    private FileTypes() {
    }

    public static String contentType(String fileName) {
        return MediaTypeFactory.getMediaType(fileName)
                .map(MediaType::toString)
                .orElse(MediaType.APPLICATION_OCTET_STREAM_VALUE);
    }
}
