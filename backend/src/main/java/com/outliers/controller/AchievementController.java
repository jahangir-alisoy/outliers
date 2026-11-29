package com.outliers.controller;

import com.outliers.dto.request.AchievementRequest;
import com.outliers.dto.response.AchievementResponse;
import com.outliers.service.AchievementService;
import com.outliers.util.constants.ApiPaths;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.ACHIEVEMENTS)
@RequiredArgsConstructor
public class AchievementController {
    private final AchievementService achievementService;

    @PostMapping
    public ResponseEntity<AchievementResponse> award(@Valid @RequestBody AchievementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(achievementService.award(request));
    }

    @DeleteMapping(ApiPaths.BY_ID)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        achievementService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
