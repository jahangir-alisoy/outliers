package com.outliers.service;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.PayloadTooLargeException;
import com.outliers.handler.exception.StorageException;
import com.outliers.model.Attachment;
import com.outliers.util.enums.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class StorageService {
    public static final String PREFIX = "/api/files/";

    public record Meta(String name, String contentType, long size) {}

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);
    private static final int CHUNK = 1024 * 1024;
    private static final long MAX_FILE = 20L * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "image/gif", "gif");
    private static final Set<String> FILE_TYPES = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "txt", "md", "csv",
            "zip", "png", "jpg", "jpeg", "webp", "gif", "mp4", "webm", "mov", "m4v");
    private static final Set<String> VIDEO_TYPES = Set.of("mp4", "webm", "mov", "m4v");
    private static final String UNUSED = "select f.id from stored_files f where f.created_at < ?"
            + " and not exists (select 1 from users u where u.avatar_url = concat('" + PREFIX + "', f.id)"
            + " or u.cover_url = concat('" + PREFIX + "', f.id))"
            + " and not exists (select 1 from post_files p where p.url = concat('" + PREFIX + "', f.id))"
            + " and not exists (select 1 from submission_files s where s.url = concat('" + PREFIX + "', f.id))";

    private final JdbcTemplate jdbc;

    public StorageService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public String saveImage(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException(ErrorCode.EMPTY_FILE);
        String ext = TYPES.get(file.getContentType());
        if (ext == null) throw new BadRequestException(ErrorCode.UNSUPPORTED_TYPE);
        if (file.getSize() > MAX_FILE) throw tooLarge();
        String name = cleanName(file.getOriginalFilename(), "image." + ext);
        return PREFIX + store(file, ext, name, MediaTypeFactory.getMediaType("x." + ext).map(MediaType::toString).orElse("image/" + ext));
    }

    @Transactional
    public Attachment saveFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException(ErrorCode.EMPTY_FILE);
        String name = cleanName(file.getOriginalFilename(), "file");
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!FILE_TYPES.contains(ext)) throw new BadRequestException(ErrorCode.UNSUPPORTED_FILE);
        if (!VIDEO_TYPES.contains(ext) && file.getSize() > MAX_FILE) throw tooLarge();
        String type = MediaTypeFactory.getMediaType(name).map(MediaType::toString).orElse("application/octet-stream");
        return new Attachment(PREFIX + store(file, ext, name, type), name, file.getSize(), type);
    }

    public Optional<Meta> meta(String id) {
        return jdbc.query("select name, content_type, size_bytes from stored_files where id = ?",
                rs -> rs.next() ? Optional.of(new Meta(rs.getString(1), rs.getString(2), rs.getLong(3))) : Optional.<Meta>empty(),
                id);
    }

    public void write(String id, long start, long end, OutputStream out) throws IOException {
        int first = (int) (start / CHUNK);
        int last = (int) (end / CHUNK);
        for (int idx = first; idx <= last; idx++) {
            byte[] data = jdbc.queryForObject("select data from stored_file_chunks where file_id = ? and idx = ?",
                    byte[].class, id, idx);
            int from = idx == first ? (int) (start % CHUNK) : 0;
            int to = idx == last ? (int) (end % CHUNK) + 1 : data.length;
            out.write(data, from, to - from);
        }
    }

    @Scheduled(cron = "${app.cleanup-cron}", zone = "${app.reminder-zone}")
    @Transactional
    public void removeUnused() {
        List<String> ids = jdbc.queryForList(UNUSED, String.class, Timestamp.from(Instant.now().minus(Duration.ofDays(1))));
        for (String id : ids) {
            jdbc.update("delete from stored_file_chunks where file_id = ?", id);
            jdbc.update("delete from stored_files where id = ?", id);
        }
        if (!ids.isEmpty()) log.info("Removed {} unused files", ids.size());
    }

    private String store(MultipartFile file, String ext, String name, String type) {
        String id = UUID.randomUUID() + "." + ext;
        jdbc.update("insert into stored_files (id, name, content_type, size_bytes, created_at) values (?, ?, ?, ?, ?)",
                id, name, type, file.getSize(), Timestamp.from(Instant.now()));
        try (InputStream in = file.getInputStream()) {
            byte[] buf = new byte[CHUNK];
            int idx = 0;
            int n;
            while ((n = in.readNBytes(buf, 0, CHUNK)) > 0) {
                jdbc.update("insert into stored_file_chunks (file_id, idx, data) values (?, ?, ?)",
                        id, idx++, n == CHUNK ? buf : Arrays.copyOf(buf, n));
            }
        } catch (IOException e) {
            throw new StorageException(e);
        }
        return id;
    }

    private static String cleanName(String original, String fallback) {
        String name = original == null ? "" : Paths.get(original).getFileName().toString();
        name = name.replaceAll("[\\p{Cntrl}]", "").trim();
        if (name.isEmpty()) name = fallback;
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    private static PayloadTooLargeException tooLarge() {
        return new PayloadTooLargeException();
    }
}
