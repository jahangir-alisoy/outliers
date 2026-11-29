package com.outliers.web;

import com.outliers.security.CurrentUser;
import com.outliers.service.StorageService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/** Generic image upload (used for post photos). Returns {"url": "/uploads/..."}. */
@RestController
@RequestMapping("/api/uploads")
public class UploadController {
    private final CurrentUser current;
    private final StorageService storage;

    public UploadController(CurrentUser current, StorageService storage) {
        this.current = current;
        this.storage = storage;
    }

    @PostMapping
    public Map<String, String> upload(@RequestParam("file") MultipartFile file) {
        current.id();
        return Map.of("url", storage.saveImage(file));
    }
}
