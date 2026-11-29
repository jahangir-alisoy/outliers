package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.model.Attachment;
import com.outliers.service.StorageService;
import com.outliers.util.enums.ErrorCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;

import java.net.URI;
import java.util.List;

public final class Inputs {
    private Inputs() {}

    public record FileRef(@NotBlank @Size(max = 300) String url, @NotBlank @Size(max = 200) String name, long size) {}

    public static String link(String raw) {
        String v = raw.trim();
        if (!v.matches("(?i)^https?://.*")) v = "https://" + v;
        try {
            if (URI.create(v).getHost() == null) throw new BadRequestException(ErrorCode.BAD_LINK);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(ErrorCode.BAD_LINK);
        }
        return v;
    }

    public static List<String> links(List<String> raw) {
        return raw == null ? List.of() : raw.stream().map(Inputs::link).distinct().toList();
    }

    public static List<Attachment> files(List<FileRef> raw) {
        if (raw == null) return List.of();
        return raw.stream()
                .filter(f -> f.url().startsWith(StorageService.PREFIX) && !f.url().contains(".."))
                .map(f -> new Attachment(f.url(), f.name().trim(), Math.max(0, f.size()), type(f.url())))
                .toList();
    }

    public static String type(String name) {
        return MediaTypeFactory.getMediaType(name).map(MediaType::toString).orElse("application/octet-stream");
    }
}
