package com.outliers.service;

import com.outliers.security.DataEncryptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Component
@RequiredArgsConstructor
public class EncryptionMigration implements SmartInitializingSingleton {
    private static final List<Target> TARGETS = List.of(
            new Target("users", List.of("id"), List.of("email", "first_name", "last_name", "headline", "bio", "location",
                    "linkedin", "github", "instagram", "website")),
            new Target("messages", List.of("id"), List.of("content")),
            new Target("comments", List.of("id"), List.of("content")),
            new Target("posts", List.of("id"), List.of("content", "highlight_title")),
            new Target("post_links", List.of("post_id", "position"), List.of("url")),
            new Target("post_files", List.of("post_id", "position"), List.of("name")),
            new Target("submissions", List.of("id"), List.of("note", "feedback")),
            new Target("submission_links", List.of("submission_id", "position"), List.of("url")),
            new Target("submission_files", List.of("submission_id", "position"), List.of("name")),
            new Target("tasks", List.of("id"), List.of("title", "description", "feedback")),
            new Target("goals", List.of("id"), List.of("title", "description")),
            new Target("achievements", List.of("id"), List.of("title", "description")),
            new Target("mentee_groups", List.of("id"), List.of("name")),
            new Target("events", List.of("id"), List.of("title", "description")),
            new Target("event_steps", List.of("id"), List.of("title", "description")),
            new Target("event_updates", List.of("id"), List.of("content")),
            new Target("event_update_files", List.of("update_id", "position"), List.of("name")),
            new Target("stored_files", List.of("id"), List.of("name")));
    private static final String TEXT = "text";
    private static final String COLUMN_TYPE = "select data_type from information_schema.columns where table_name = ? and column_name = ?";
    private static final String ALTER = "alter table %s alter column %s type text";
    private static final String SELECT_PENDING = "select %s from %s where %s is not null and %s not like ?";
    private static final String SELECT_VALUE = "select %s from %s where %s";
    private static final String UPDATE = "update %s set %s = ? where %s and %s = ?";
    private static final String KEY_CONDITION = "%s = ?";
    private static final String AND = " and ";
    private static final String KEY_SEPARATOR = ", ";
    private static final String LIKE_ANY = "%";
    private static final String SELECT_USERS = "select id, email, email_hash from users";
    private static final String UPDATE_EMAIL_HASH = "update users set email_hash = ? where id = ?";
    private static final String SELECT_PENDING_CHUNKS = "select id from stored_file_chunks where substring(data from 1 for ?) <> ?";
    private static final String SELECT_CHUNK = "select data from stored_file_chunks where id = ?";
    private static final String UPDATE_CHUNK = "update stored_file_chunks set data = ? where id = ?";
    private static final String ID = "id";
    private static final String EMAIL = "email";
    private static final String EMAIL_HASH = "email_hash";

    private final JdbcTemplate jdbcTemplate;
    private final DataEncryptor encryptor;

    @Override
    public void afterSingletonsInstantiated() {
        if (encryptor.usesDevelopmentKey()) {
            log.warn("Encryption: ENCRYPTION_KEY is not set, personal data is encrypted with the public development key");
        }
        int[] text = {0, 0};
        for (Target target : TARGETS) {
            for (String column : target.columns()) {
                try {
                    widen(target.table(), column);
                    int[] result = migrate(target, column);
                    text[0] += result[0];
                    text[1] += result[1];
                } catch (DataAccessException exception) {
                    log.warn("Encryption: skipped {}.{}: {}", target.table(), column, exception.getMessage());
                }
            }
        }
        int hashes = indexEmails();
        int[] chunks = migrateChunks();
        if (text[0] + hashes + chunks[0] > 0) {
            log.info("Encryption: {} values encrypted, {} email lookups updated, {} file parts encrypted",
                    text[0], hashes, chunks[0]);
        }
        if (text[1] + chunks[1] > 0) {
            log.error("Encryption: {} values and {} file parts were encrypted with a different key. Check ENCRYPTION_KEY",
                    text[1], chunks[1]);
        }
    }

    private void widen(String table, String column) {
        List<String> types = jdbcTemplate.queryForList(COLUMN_TYPE, String.class, table, column);
        if (!types.isEmpty() && !TEXT.equals(types.getFirst())) {
            jdbcTemplate.execute(ALTER.formatted(table, column));
        }
    }

    private int[] migrate(Target target, String column) {
        String keys = String.join(KEY_SEPARATOR, target.keys());
        String condition = target.keys().stream().map(KEY_CONDITION::formatted).collect(Collectors.joining(AND));
        List<Object[]> pending = jdbcTemplate.query(SELECT_PENDING.formatted(keys, target.table(), column, column),
                (row, number) -> {
                    Object[] values = new Object[target.keys().size()];
                    for (int index = 0; index < values.length; index++) {
                        values[index] = row.getObject(index + 1);
                    }
                    return values;
                }, encryptor.currentTextPrefix().concat(LIKE_ANY));
        int migrated = 0;
        int unreadable = 0;
        for (Object[] key : pending) {
            List<String> values = jdbcTemplate.queryForList(SELECT_VALUE.formatted(column, target.table(), condition),
                    String.class, key);
            String stored = values.isEmpty() ? null : values.getFirst();
            if (stored == null) {
                continue;
            }
            String plain = encryptor.decrypt(stored);
            if (stored.startsWith(DataEncryptor.TEXT_PREFIX) && plain.equals(stored)) {
                unreadable++;
                continue;
            }
            Object[] arguments = Stream.of(new Object[]{encryptor.encrypt(plain)}, key, new Object[]{stored})
                    .flatMap(Arrays::stream)
                    .toArray();
            migrated += jdbcTemplate.update(UPDATE.formatted(target.table(), column, condition, column), arguments);
        }
        return new int[]{migrated, unreadable};
    }

    private int indexEmails() {
        int updated = 0;
        for (Map<String, Object> user : jdbcTemplate.queryForList(SELECT_USERS)) {
            String email = encryptor.decrypt((String) user.get(EMAIL));
            if (email == null || email.startsWith(DataEncryptor.TEXT_PREFIX)) {
                continue;
            }
            String hash = encryptor.emailIndex(email);
            if (!hash.equals(user.get(EMAIL_HASH))) {
                updated += jdbcTemplate.update(UPDATE_EMAIL_HASH, hash, user.get(ID));
            }
        }
        return updated;
    }

    private int[] migrateChunks() {
        byte[] header = encryptor.currentFileHeader();
        int migrated = 0;
        int unreadable = 0;
        for (Long id : jdbcTemplate.queryForList(SELECT_PENDING_CHUNKS, Long.class, header.length, header)) {
            byte[] stored = jdbcTemplate.queryForObject(SELECT_CHUNK, byte[].class, id);
            try {
                migrated += jdbcTemplate.update(UPDATE_CHUNK, encryptor.encrypt(encryptor.decrypt(stored)), id);
            } catch (IllegalStateException exception) {
                unreadable++;
            }
        }
        return new int[]{migrated, unreadable};
    }

    private record Target(String table, List<String> keys, List<String> columns) {
    }
}
