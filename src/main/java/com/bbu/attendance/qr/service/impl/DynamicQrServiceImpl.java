package com.bbu.attendance.qr.service.impl;

import com.bbu.attendance.common.exception.InvalidQrException;
import com.bbu.attendance.common.exception.QrExpiredException;
import com.bbu.attendance.qr.dto.DynamicQrPayload;
import com.bbu.attendance.qr.dto.GenerateQrResponse;
import com.bbu.attendance.qr.dto.VerifyQrRequest;
import com.bbu.attendance.qr.dto.VerifyQrResponse;
import com.bbu.attendance.qr.service.DynamicQrService;
import com.bbu.attendance.qr.service.QrCryptoService;
import com.bbu.attendance.qr.service.QrNonceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Implementation សម្រាប់ DynamicQrService
 * គ្រប់គ្រងការបង្កើត Rolling QR Token រៀងរាល់ ១៥ វិនាទី និងផ្ទៀងផ្ទាត់ហត្ថលេខាឌីជីថល + Nonce
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicQrServiceImpl implements DynamicQrService {

    private final QrCryptoService qrCryptoService;
    private final QrNonceService qrNonceService;

    private static final int MIN_VALIDITY_SECONDS = 15;
    private static final int MAX_VALIDITY_SECONDS = 900; // Up to 15 minutes

    @Value("${app.qr.validity-seconds:15}")
    private int validitySeconds;

    @Value("${app.qr.clock-skew-seconds:2}")
    private int clockSkewSeconds;

    @Override
    public GenerateQrResponse generateRollingQr(Long sessionId) {
        return generateRollingQr(sessionId, null);
    }

    @Override
    public GenerateQrResponse generateRollingQr(Long sessionId, Integer customValiditySeconds) {
        int effectiveValidity = resolveEffectiveValidity(customValiditySeconds);
        long now = Instant.now().getEpochSecond();
        String nonce = UUID.randomUUID().toString();
        String courseCode = "CS-" + sessionId; // Dynamic course identifier

        String signature = (customValiditySeconds == null)
                ? qrCryptoService.generateSignature(sessionId, courseCode, now, nonce)
                : qrCryptoService.generateSignature(sessionId, courseCode, now, nonce, effectiveValidity);

        DynamicQrPayload payload = DynamicQrPayload.builder()
                .sessionId(sessionId)
                .courseCode(courseCode)
                .timestamp(now)
                .ttlSeconds(customValiditySeconds == null ? null : effectiveValidity)
                .nonce(nonce)
                .signature(signature)
                .build();

        String token = qrCryptoService.encodePayloadToString(payload);

        // Register Nonce in Redis with TTL + clockSkewSeconds so last-second scans stay valid
        qrNonceService.registerNonce(nonce, sessionId, effectiveValidity + clockSkewSeconds);

        log.info("Generated Dynamic QR Token for Session {} with Nonce {} (TTL={}s)", sessionId, nonce, effectiveValidity);

        return GenerateQrResponse.builder()
                .qrToken(token)
                .sessionId(sessionId)
                .courseCode(courseCode)
                .generatedAt(now)
                .expiresInSeconds(effectiveValidity)
                .nonce(nonce)
                .build();
    }

    private int resolveEffectiveValidity(Integer customValiditySeconds) {
        int candidate = (customValiditySeconds == null) ? validitySeconds : customValiditySeconds;
        if (customValiditySeconds != null && (candidate < MIN_VALIDITY_SECONDS || candidate > MAX_VALIDITY_SECONDS)) {
            throw new InvalidQrException(
                    "រយៈពេលសុពលភាព QR ត្រូវតែនៅចន្លោះពី " + MIN_VALIDITY_SECONDS + " ទៅ " + MAX_VALIDITY_SECONDS + " វិនាទី!"
            );
        }
        return Math.max(MIN_VALIDITY_SECONDS, Math.min(MAX_VALIDITY_SECONDS, candidate));
    }

    @Override
    public VerifyQrResponse verifyStudentScan(VerifyQrRequest request, String studentUsername) {
        DynamicQrPayload payload = qrCryptoService.decodePayloadFromString(request.getQrToken());

        // 1. Check Session matching
        if (!payload.getSessionId().equals(request.getSessionId())) {
            throw new InvalidQrException("QR Code belongs to a different class session");
        }

        // 2. Cryptographic HMAC Signature Verification
        if (!qrCryptoService.verifySignature(payload)) {
            throw new InvalidQrException("Cryptographic signature check failed! QR has been tampered with.");
        }

        // 3. Timestamp Window Verification (Teacher-configured or default TTL + Allowed Skew, reject future timestamps)
        int effectiveValidity = (payload.getTtlSeconds() != null) ? payload.getTtlSeconds() : validitySeconds;
        long currentSec = Instant.now().getEpochSecond();
        if (payload.getTimestamp() > (currentSec + clockSkewSeconds)) {
            throw new InvalidQrException("QR Token timestamp is in the future!");
        }
        if ((currentSec - payload.getTimestamp()) > (effectiveValidity + clockSkewSeconds)) {
            throw new QrExpiredException("QR Token timestamp has expired (> " + effectiveValidity + "s)");
        }

        // 4. Redis Nonce Per-Student Consumption (Allows whole class to scan, blocks per-student replay)
        qrNonceService.validateAndConsumeNonceForStudent(payload.getNonce(), studentUsername, effectiveValidity + clockSkewSeconds);

        log.info("Student {} successfully verified QR for Session {}", studentUsername, request.getSessionId());

        return VerifyQrResponse.builder()
                .verified(true)
                .sessionId(request.getSessionId())
                .studentUsername(studentUsername)
                .verifiedAt(LocalDateTime.now())
                .message("Dynamic QR Code verified successfully!")
                .build();
    }
}
