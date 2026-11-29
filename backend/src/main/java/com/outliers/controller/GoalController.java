package com.outliers.controller;

import com.outliers.dto.request.GoalRequest;
import com.outliers.dto.request.GoalStatusRequest;
import com.outliers.dto.response.GoalResponse;
import com.outliers.service.GoalService;
import com.outliers.util.constants.ApiPaths;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.GOALS)
@RequiredArgsConstructor
public class GoalController {
    private final GoalService goalService;

    @GetMapping
    public ResponseEntity<List<GoalResponse>> list(@RequestParam(required = false) Long menteeId) {
        return ResponseEntity.ok(goalService.list(menteeId));
    }

    @PostMapping
    public ResponseEntity<GoalResponse> create(@Valid @RequestBody GoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(goalService.create(request));
    }

    @PutMapping(ApiPaths.BY_ID)
    public ResponseEntity<GoalResponse> update(@PathVariable Long id, @Valid @RequestBody GoalRequest request) {
        return ResponseEntity.ok(goalService.update(id, request));
    }

    @PatchMapping(ApiPaths.STATUS)
    public ResponseEntity<GoalResponse> updateStatus(@PathVariable Long id, @Valid @RequestBody GoalStatusRequest request) {
        return ResponseEntity.ok(goalService.updateStatus(id, request));
    }

    @DeleteMapping(ApiPaths.BY_ID)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        goalService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
