package com.bbu.attendance.qr.controller;

import com.bbu.attendance.attendance.entity.AttendanceSession;
import com.bbu.attendance.attendance.service.AttendanceService;
import com.bbu.attendance.dto.ApiResponse;
import com.bbu.attendance.qr.dto.GenerateQrResponse;
import com.bbu.attendance.qr.dto.LiveRosterItemResponse;
import com.bbu.attendance.qr.dto.ProjectorQrResponse;
import com.bbu.attendance.qr.service.DynamicQrService;
import com.bbu.attendance.qr.service.QrCodeImageGenerator;
import com.bbu.attendance.security.SessionAccessGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/qr/projector")
public class ProjectorViewController {

    private final DynamicQrService dynamicQrService;
    private final QrCodeImageGenerator qrCodeImageGenerator;
    private final AttendanceService attendanceService;
    private final SessionAccessGuard sessionAccessGuard;

    @Autowired
    public ProjectorViewController(
            DynamicQrService dynamicQrService,
            QrCodeImageGenerator qrCodeImageGenerator,
            AttendanceService attendanceService,
            @Autowired(required = false) SessionAccessGuard sessionAccessGuard) {
        this.dynamicQrService = dynamicQrService;
        this.qrCodeImageGenerator = qrCodeImageGenerator;
        this.attendanceService = attendanceService;
        this.sessionAccessGuard = sessionAccessGuard;
    }

    public ProjectorViewController(
            DynamicQrService dynamicQrService,
            QrCodeImageGenerator qrCodeImageGenerator,
            AttendanceService attendanceService) {
        this(dynamicQrService, qrCodeImageGenerator, attendanceService, null);
    }

    @GetMapping("/{sessionId}")
    @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
    public ResponseEntity<ApiResponse<ProjectorQrResponse>> getProjectorQr(
            @PathVariable Long sessionId,
            @RequestParam(required = false) Integer ttlSeconds) {
        String className = "Session #" + sessionId;
        String roomCode = "N/A";
        if (sessionAccessGuard != null) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            AttendanceSession session = sessionAccessGuard.requireAccessibleSession(sessionId, auth);
            if (session != null) {
                if (session.getClassEntity() != null) {
                    className = session.getClassEntity().getCode() + ": " + session.getClassEntity().getName();
                }
                if (session.getRoom() != null) {
                    roomCode = session.getRoom().getRoomCode();
                }
            }
        }

        GenerateQrResponse qr = (ttlSeconds == null)
                ? dynamicQrService.generateRollingQr(sessionId)
                : dynamicQrService.generateRollingQr(sessionId, ttlSeconds);
        String base64Image = qrCodeImageGenerator.generateBase64QrImage(qr.getQrToken(), 450, 450);

        ProjectorQrResponse response = ProjectorQrResponse.builder()
                .sessionId(sessionId)
                .className(className)
                .roomCode(roomCode)
                .qrBase64Image(base64Image)
                .qrToken(qr.getQrToken())
                .countdownSeconds(qr.getExpiresInSeconds())
                .refreshIntervalMs(qr.getExpiresInSeconds() * 1000L)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Projector QR payload retrieved", response));
    }

    @GetMapping("/{sessionId}/live-roster")
    @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<LiveRosterItemResponse>>> getLiveRoster(@PathVariable Long sessionId) {
        if (sessionAccessGuard != null) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            sessionAccessGuard.requireAccessibleSession(sessionId, auth);
        }
        List<LiveRosterItemResponse> roster = attendanceService.getSessionRoster(sessionId).stream()
                .map(record -> LiveRosterItemResponse.builder()
                        .studentUsername(record.getStudentUsername())
                        .maskedDeviceUuid(maskDeviceUuid(record.getDeviceUuid()))
                        .status(record.getStatus())
                        .verifiedAt(record.getVerifiedAt())
                        .build())
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Live Roster Stream", roster));
    }

    private String maskDeviceUuid(String deviceUuid) {
        if (deviceUuid == null || deviceUuid.isBlank()) {
            return "N/A";
        }
        return deviceUuid.length() <= 8 ? deviceUuid : deviceUuid.substring(0, 8) + "...";
    }
}
