package com.outliers.service;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.handler.exception.PayloadTooLargeException;
import com.outliers.handler.exception.StorageException;
import com.outliers.model.Attachment;
import com.outliers.model.StoredFile;
import com.outliers.repository.FileChunkRepository;
import com.outliers.repository.StoredFileRepository;
import com.outliers.util.FileTypes;
import com.outliers.util.constants.ApiPaths;
import com.outliers.util.enums.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class StorageService {
    static final int CHUNK_SIZE = (int) DataSize.ofMegabytes(1).toBytes();

    private static final long MAX_FILE_SIZE = DataSize.ofMegabytes(20).toBytes();
    private static final int MAX_NAME_LENGTH = 200;
    private static final Duration UNUSED_AFTER = Duration.ofDays(1);
    private static final Pattern CONTROL_CHARACTERS = Pattern.compile("\\p{Cntrl}");
    private static final String FILE_ID_FORMAT = "%s.%s";
    private static final String DEFAULT_IMAGE_NAME = "image.%s";
    private static final String DEFAULT_FILE_NAME = "file";
    private static final Map<String, String> IMAGE_EXTENSIONS = Map.of(
            MediaType.IMAGE_JPEG_VALUE, "jpg",
            MediaType.IMAGE_PNG_VALUE, "png",
            MediaType.IMAGE_GIF_VALUE, "gif",
            "image/webp", "webp");
    private static final Set<String> VIDEO_EXTENSIONS = Set.of("mp4", "webm", "mov", "m4v");
    private static final Set<String> FILE_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "txt", "md", "csv",
            "zip", "png", "jpg", "jpeg", "webp", "gif", "mp4", "webm", "mov", "m4v");

    private final StoredFileRepository storedFileRepository;
    private final FileChunkRepository fileChunkRepository;

    @Transactional
    public String saveImage(MultipartFile file) {
        requireContent(file);
        String extension = IMAGE_EXTENSIONS.get(file.getContentType());
        if (extension == null) {
            throw new BadRequestException(ErrorCode.UNSUPPORTED_TYPE);
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new PayloadTooLargeException();
        }
        String name = cleanName(file.getOriginalFilename(), DEFAULT_IMAGE_NAME.formatted(extension));
        return ApiPaths.FILE_PREFIX.concat(store(file, extension, name, file.getContentType()));
    }

    @Transactional
    public Attachment saveFile(MultipartFile file) {
        requireContent(file);
        String name = cleanName(file.getOriginalFilename(), DEFAULT_FILE_NAME);
        String extension = extensionOf(name);
        if (!FILE_EXTENSIONS.contains(extension)) {
            throw new BadRequestException(ErrorCode.UNSUPPORTED_FILE);
        }
        if (!VIDEO_EXTENSIONS.contains(extension) && file.getSize() > MAX_FILE_SIZE) {
            throw new PayloadTooLargeException();
        }
        String contentType = FileTypes.contentType(name);
        return Attachment.builder()
                .url(ApiPaths.FILE_PREFIX.concat(store(file, extension, name, contentType)))
                .name(name)
                .sizeBytes(file.getSize())
                .contentType(contentType)
                .build();
    }

    public StoredFileResource load(String id) {
        StoredFile file = storedFileRepository.findById(id).orElseThrow(NotFoundException::new);
        return new StoredFileResource(file, fileChunkRepository);
    }

    @Scheduled(cron = "${app.cleanup-cron}", zone = "${app.reminder-zone}")
    @Transactional
    public void removeUnused() {
        List<String> ids = storedFileRepository.findUnusedIds(Instant.now().minus(UNUSED_AFTER), ApiPaths.FILE_PREFIX);
        if (ids.isEmpty()) {
            return;
        }
        fileChunkRepository.deleteByFileIds(ids);
        storedFileRepository.deleteAllByIdInBatch(ids);
        log.info("Removed {} unused files", ids.size());
    }

    private String store(MultipartFile file, String extension, String name, String contentType) {
        String id = FILE_ID_FORMAT.formatted(UUID.randomUUID(), extension);
        storedFileRepository.save(StoredFile.builder()
                .id(id)
                .name(name)
                .contentType(contentType)
                .sizeBytes(file.getSize())
                .build());
        try (InputStream input = file.getInputStream()) {
            byte[] buffer = new byte[CHUNK_SIZE];
            int index = 0;
            int read;
            while ((read = input.readNBytes(buffer, 0, CHUNK_SIZE)) > 0) {
                fileChunkRepository.insert(id, index++, read == CHUNK_SIZE ? buffer : Arrays.copyOf(buffer, read));
            }
        } catch (IOException exception) {
            throw new StorageException(exception);
        }
        return id;
    }

    private static void requireContent(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException(ErrorCode.EMPTY_FILE);
        }
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String cleanName(String original, String fallback) {
        Path fileName = original == null ? null : Path.of(original).getFileName();
        String name = fileName == null ? "" : CONTROL_CHARACTERS.matcher(fileName.toString()).replaceAll("").strip();
        if (name.isEmpty()) {
            name = fallback;
        }
        return name.length() > MAX_NAME_LENGTH ? name.substring(name.length() - MAX_NAME_LENGTH) : name;
    }
}
