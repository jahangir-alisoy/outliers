package com.outliers.controller;

import com.outliers.dto.request.ReminderRequest;
import com.outliers.dto.request.ReviewRequest;
import com.outliers.dto.request.SubmissionRequest;
import com.outliers.dto.request.TaskRequest;
import com.outliers.dto.request.TaskStatusRequest;
import com.outliers.dto.response.ReminderResponse;
import com.outliers.dto.response.TaskResponse;
import com.outliers.service.TaskService;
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
@RequestMapping(ApiPaths.TASKS)
@RequiredArgsConstructor
public class TaskController {
    private final TaskService taskService;

    @GetMapping
    public ResponseEntity<List<TaskResponse>> list(@RequestParam(required = false) Long menteeId) {
        return ResponseEntity.ok(taskService.list(menteeId));
    }

    @PostMapping
    public ResponseEntity<List<TaskResponse>> create(@Valid @RequestBody TaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.create(request));
    }

    @PutMapping(ApiPaths.BY_ID)
    public ResponseEntity<TaskResponse> update(@PathVariable Long id, @Valid @RequestBody TaskRequest request) {
        return ResponseEntity.ok(taskService.update(id, request));
    }

    @PatchMapping(ApiPaths.STATUS)
    public ResponseEntity<TaskResponse> updateStatus(@PathVariable Long id, @Valid @RequestBody TaskStatusRequest request) {
        return ResponseEntity.ok(taskService.updateStatus(id, request));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<TaskResponse> submit(@PathVariable Long id, @Valid @RequestBody SubmissionRequest request) {
        return ResponseEntity.ok(taskService.submit(id, request));
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<TaskResponse> review(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.ok(taskService.review(id, request));
    }

    @PostMapping(ApiPaths.REMIND)
    public ResponseEntity<ReminderResponse> remind(@PathVariable Long id, @Valid @RequestBody ReminderRequest request) {
        return ResponseEntity.ok(taskService.remind(id, request));
    }

    @DeleteMapping(ApiPaths.BY_ID)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
