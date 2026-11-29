package com.outliers.service;

import com.outliers.dto.request.FileReference;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.model.Attachment;
import com.outliers.util.FileTypes;
import com.outliers.util.constants.ApiPaths;
import com.outliers.util.enums.ErrorCode;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class AttachmentService {
    private static final Pattern HTTP_URL = Pattern.compile("https?://.*", Pattern.CASE_INSENSITIVE);
    private static final String DEFAULT_SCHEME = "https://";
    private static final String PARENT_PATH = "..";

    public List<String> links(List<String> rawLinks) {
        if (rawLinks == null) {
            return List.of();
        }
        return rawLinks.stream().map(this::link).distinct().toList();
    }

    public List<Attachment> files(List<FileReference> references) {
        if (references == null) {
            return List.of();
        }
        return references.stream()
                .filter(reference -> reference.url().startsWith(ApiPaths.FILE_PREFIX))
                .filter(reference -> !reference.url().contains(PARENT_PATH))
                .map(reference -> Attachment.builder()
                        .url(reference.url())
                        .name(reference.name().strip())
                        .sizeBytes(Math.max(0, reference.size()))
                        .contentType(FileTypes.contentType(reference.url()))
                        .build())
                .toList();
    }

    private String link(String rawLink) {
        String value = rawLink.strip();
        String url = HTTP_URL.matcher(value).matches() ? value : DEFAULT_SCHEME.concat(value);
        try {
            if (URI.create(url).getHost() == null) {
                throw new BadRequestException(ErrorCode.BAD_LINK);
            }
        } catch (IllegalArgumentException _) {
            throw new BadRequestException(ErrorCode.BAD_LINK);
        }
        return url;
    }
}
