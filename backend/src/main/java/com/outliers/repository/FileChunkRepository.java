package com.outliers.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;

@Repository
@RequiredArgsConstructor
public class FileChunkRepository {
    private static final String INSERT = "insert into stored_file_chunks (file_id, idx, data) values (?, ?, ?)";
    private static final String SELECT = "select data from stored_file_chunks where file_id = ? and idx = ?";
    private static final String DELETE = "delete from stored_file_chunks where file_id = ?";

    private final JdbcTemplate jdbcTemplate;

    public void insert(String fileId, int index, byte[] data) {
        jdbcTemplate.update(INSERT, fileId, index, data);
    }

    public byte[] find(String fileId, int index) {
        return jdbcTemplate.queryForObject(SELECT, byte[].class, fileId, index);
    }

    public void deleteByFileIds(Collection<String> fileIds) {
        jdbcTemplate.batchUpdate(DELETE, fileIds.stream().map(id -> new Object[]{id}).toList());
    }
}
