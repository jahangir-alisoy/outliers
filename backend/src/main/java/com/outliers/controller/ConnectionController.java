package com.outliers.controller;

import com.outliers.dto.request.ConnectionRequest;
import com.outliers.dto.response.ConnectionListResponse;
import com.outliers.dto.response.ConnectionResponse;
import com.outliers.service.ConnectionService;
import com.outliers.util.constants.ApiPaths;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.CONNECTIONS)
@RequiredArgsConstructor
public class ConnectionController {
    private final ConnectionService connectionService;

    @GetMapping
    public ResponseEntity<ConnectionListResponse> list() {
        return ResponseEntity.ok(connectionService.list());
    }

    @PostMapping
    public ResponseEntity<ConnectionResponse> request(@Valid @RequestBody ConnectionRequest request) {
        return ResponseEntity.ok(connectionService.request(request));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ConnectionResponse> accept(@PathVariable Long id) {
        return ResponseEntity.ok(connectionService.accept(id));
    }

    @DeleteMapping(ApiPaths.BY_ID)
    public ResponseEntity<Void> remove(@PathVariable Long id) {
        connectionService.remove(id);
        return ResponseEntity.noContent().build();
    }
}
