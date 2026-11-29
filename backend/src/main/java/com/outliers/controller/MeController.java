package com.outliers.controller;

import com.outliers.dto.request.DeleteAccountRequest;
import com.outliers.dto.request.PasswordChangeRequest;
import com.outliers.dto.request.ProfileUpdateRequest;
import com.outliers.dto.request.VerificationCodeRequest;
import com.outliers.dto.response.MeResponse;
import com.outliers.dto.response.SummaryResponse;
import com.outliers.dto.response.VerificationResponse;
import com.outliers.service.MeService;
import com.outliers.util.constants.ApiPaths;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping(ApiPaths.ME)
@RequiredArgsConstructor
public class MeController {
    private static final String AVATAR = "/avatar";
    private static final String COVER = "/cover";

    private final MeService meService;

    @GetMapping
    public ResponseEntity<MeResponse> get() {
        return ResponseEntity.ok(meService.get());
    }

    @PutMapping
    public ResponseEntity<MeResponse> update(@Valid @RequestBody ProfileUpdateRequest request) {
        return ResponseEntity.ok(meService.update(request));
    }

    @PostMapping(AVATAR)
    public ResponseEntity<MeResponse> updateAvatar(@RequestParam(ApiPaths.FILE_PART) MultipartFile file) {
        return ResponseEntity.ok(meService.updateAvatar(file));
    }

    @DeleteMapping(AVATAR)
    public ResponseEntity<MeResponse> removeAvatar() {
        return ResponseEntity.ok(meService.removeAvatar());
    }

    @PostMapping(COVER)
    public ResponseEntity<MeResponse> updateCover(@RequestParam(ApiPaths.FILE_PART) MultipartFile file) {
        return ResponseEntity.ok(meService.updateCover(file));
    }

    @DeleteMapping(COVER)
    public ResponseEntity<MeResponse> removeCover() {
        return ResponseEntity.ok(meService.removeCover());
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        meService.changePassword(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/delete")
    public ResponseEntity<Void> deleteAccount(@Valid @RequestBody DeleteAccountRequest request) {
        meService.deleteAccount(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verification")
    public ResponseEntity<VerificationResponse> sendVerificationCode() {
        return ResponseEntity.ok(meService.sendVerificationCode());
    }

    @PostMapping("/verification/confirm")
    public ResponseEntity<MeResponse> confirmVerification(@Valid @RequestBody VerificationCodeRequest request) {
        return ResponseEntity.ok(meService.confirmVerification(request));
    }

    @GetMapping("/summary")
    public ResponseEntity<SummaryResponse> summary() {
        return ResponseEntity.ok(meService.summary());
    }
}
