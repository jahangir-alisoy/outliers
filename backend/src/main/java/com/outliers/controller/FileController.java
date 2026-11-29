package com.outliers.controller;

import com.outliers.service.StorageService;
import com.outliers.service.StoredFileResource;
import com.outliers.util.constants.ApiPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping(ApiPaths.FILES)
@RequiredArgsConstructor
public class FileController {
    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

    private final StorageService storageService;

    @GetMapping(ApiPaths.BY_ID)
    public ResponseEntity<Resource> download(@PathVariable String id) {
        StoredFileResource file = storageService.load(id);
        return ResponseEntity.ok()
                .contentType(file.mediaType())
                .cacheControl(CACHE)
                .header(HttpHeaders.CONTENT_DISPOSITION, file.disposition().toString())
                .body(file);
    }
}
