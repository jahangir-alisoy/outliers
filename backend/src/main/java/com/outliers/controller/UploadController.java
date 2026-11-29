package com.outliers.controller;

import com.outliers.dto.response.FileResponse;
import com.outliers.service.StorageService;
import com.outliers.util.constants.ApiPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping(ApiPaths.UPLOADS)
@RequiredArgsConstructor
public class UploadController {
    private final StorageService storageService;

    @PostMapping("/file")
    public ResponseEntity<FileResponse> upload(@RequestParam(ApiPaths.FILE_PART) MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(FileResponse.from(storageService.saveFile(file)));
    }
}
