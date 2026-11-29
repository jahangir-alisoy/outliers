package com.outliers.web;

import com.outliers.handler.exception.NotFoundException;
import com.outliers.service.StorageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
public class FileController {
    private final StorageService storage;

    public FileController(StorageService storage) {
        this.storage = storage;
    }

    @GetMapping(StorageService.PREFIX + "{id}")
    public void file(@PathVariable String id, HttpServletRequest req, HttpServletResponse res) throws IOException {
        StorageService.Meta f = storage.meta(id).orElseThrow(NotFoundException::new);
        long size = f.size();
        long start = 0;
        long end = size - 1;
        String range = req.getHeader(HttpHeaders.RANGE);
        boolean partial = range != null && size > 0 && range.matches("bytes=\\d*-\\d*") && !range.equals("bytes=-");
        if (partial) {
            String[] parts = range.substring(6).split("-", -1);
            if (parts[0].isEmpty()) {
                start = Math.max(0, size - Long.parseLong(parts[1]));
            } else {
                start = Long.parseLong(parts[0]);
                if (!parts[1].isEmpty()) end = Math.min(end, Long.parseLong(parts[1]));
            }
            if (start > end) {
                res.setStatus(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE.value());
                res.setHeader(HttpHeaders.CONTENT_RANGE, "bytes */" + size);
                return;
            }
            res.setStatus(HttpStatus.PARTIAL_CONTENT.value());
            res.setHeader(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + size);
        }
        boolean inline = f.contentType().startsWith("image/") || f.contentType().startsWith("video/")
                || f.contentType().equals("application/pdf");
        res.setContentType(f.contentType());
        res.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");
        res.setHeader(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable");
        res.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.builder(inline ? "inline" : "attachment")
                .filename(f.name(), StandardCharsets.UTF_8).build().toString());
        res.setContentLengthLong(size == 0 ? 0 : end - start + 1);
        if (size == 0 || "HEAD".equals(req.getMethod())) return;
        try {
            storage.write(id, start, end, res.getOutputStream());
        } catch (IOException ignored) {
        }
    }
}
