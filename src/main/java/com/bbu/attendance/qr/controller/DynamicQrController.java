package com.bbu.attendance.qr.controller;

import com.bbu.attendance.dto.ApiResponse;
import com.bbu.attendance.qr.dto.GenerateQrResponse;
import com.bbu.attendance.qr.dto.VerifyQrRequest;
import com.bbu.attendance.qr.dto.VerifyQrResponse;
import com.bbu.attendance.qr.service.DynamicQrService;
import com.bbu.attendance.security.SessionAccessGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/qr")
@RequiredArgsConstructor
public class DynamicQrController {

    private final DynamicQrService dynamicQrService;
    @Autowired(required = false)
    private SessionAccessGuard sessionAccessGuard;

    @GetMapping("/session/{sessionId}/generate")
    @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
    public ResponseEntity<ApiResponse<GenerateQrResponse>> generateQr(
            @PathVariable Long sessionId,
            @RequestParam(required = false) Integer ttlSeconds,
            Authentication authentication) {
        if (sessionAccessGuard != null) {
            sessionAccessGuard.requireAccessibleSession(sessionId, authentication);
        }
        GenerateQrResponse response = (ttlSeconds == null)
                ? dynamicQrService.generateRollingQr(sessionId)
                : dynamicQrService.generateRollingQr(sessionId, ttlSeconds);
        return ResponseEntity.ok(ApiResponse.success("Dynamic QR generated successfully", response));
    }

    @PostMapping("/verify")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ApiResponse<VerifyQrResponse>> verifyQr(
            @Valid @RequestBody VerifyQrRequest request,
            Authentication authentication) {
        String studentUsername = authentication.getName();
        VerifyQrResponse response = dynamicQrService.verifyStudentScan(request, studentUsername);
        return ResponseEntity.ok(ApiResponse.success("Attendance QR verified", response));
    }
}
