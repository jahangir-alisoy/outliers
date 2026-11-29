package com.outliers.controller;

import com.outliers.service.LiveService;
import com.outliers.util.constants.ApiPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
public class LiveController {
    private static final String PROXY_BUFFERING = "X-Accel-Buffering";
    private static final String NO_BUFFERING = "no";

    private final LiveService liveService;

    @GetMapping(value = ApiPaths.LIVE, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> connect() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(PROXY_BUFFERING, NO_BUFFERING)
                .body(liveService.connect());
    }
}
