package com.outliers.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.outliers.model.Attachment;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Stores uploaded images and files on disk and serves them under /uploads/**. */
@Service
public class StorageService {
    private static final Map<String, String> TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "image/gif", "gif");

    /** Files mentees can attach to a submission. No html/svg/scripts, so nothing can run in the browser. */
    private static final Set<String> FILE_TYPES = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "txt", "md", "csv",
            "zip", "png", "jpg", "jpeg", "webp", "gif");

    private final Path root;

    public StorageService(@Value("${app.upload-dir}") String dir) throws IOException {
        this.root = Paths.get(dir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public Path root() {
        return root;
    }

    public String saveImage(MultipartFile file) {
        if (file == null || file.isEmpty()) throw Access.bad("empty_file");
        String ext = TYPES.get(file.getContentType());
        if (ext == null) throw Access.bad("unsupported_type");
        return store(file, ext);
    }

    public Attachment saveFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw Access.bad("empty_file");
        String original = file.getOriginalFilename() == null ? "file" : Paths.get(file.getOriginalFilename()).getFileName().toString();
        original = original.replaceAll("[\\p{Cntrl}]", "").trim();
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!FILE_TYPES.contains(ext)) throw Access.bad("unsupported_file");
        String name = original.length() > 200 ? original.substring(original.length() - 200) : original;
        return new Attachment(store(file, ext), name, file.getSize(), file.getContentType());
    }

    private String store(MultipartFile file, String ext) {
        String name = UUID.randomUUID() + "." + ext;
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, root.resolve(name));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "upload_failed");
        }
        return "/uploads/" + name;
    }
}
