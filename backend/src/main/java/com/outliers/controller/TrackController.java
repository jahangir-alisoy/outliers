package com.outliers.controller;

import com.outliers.dto.response.MenteeCardResponse;
import com.outliers.dto.response.TrackResponse;
import com.outliers.service.TrackService;
import com.outliers.util.constants.ApiPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.TRACK)
@RequiredArgsConstructor
public class TrackController {
    private final TrackService trackService;

    @GetMapping
    public ResponseEntity<TrackResponse> track(@RequestParam(required = false) Long menteeId) {
        return ResponseEntity.ok(trackService.track(menteeId));
    }

    @GetMapping("/mentees")
    public ResponseEntity<List<MenteeCardResponse>> mentees() {
        return ResponseEntity.ok(trackService.mentees());
    }
}
