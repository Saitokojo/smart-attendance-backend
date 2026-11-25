package com.bbu.attendance.qr.service;

import com.bbu.attendance.qr.dto.GenerateQrResponse;
import com.bbu.attendance.qr.dto.VerifyQrRequest;
import com.bbu.attendance.qr.dto.VerifyQrResponse;

/**
 * Interface គ្រប់គ្រងដំណើរការ Dynamic QR Generation & Verification Orchestration
 * សុពលភាពកូដ ១៥ វិនាទី (Rolling Refresh)
 */
public interface DynamicQrService {

    /**
     * Generates a new cryptographically signed dynamic QR token for the specified classroom session.
     * Registers the random nonce into Redis with configured default TTL.
     */
    GenerateQrResponse generateRollingQr(Long sessionId);

    /**
     * Generates a new cryptographically signed dynamic QR token with a teacher-configured validity duration.
     *
     * @param sessionId the active classroom session ID
     * @param customValiditySeconds optional custom TTL in seconds (15 to 300s)
     */
    GenerateQrResponse generateRollingQr(Long sessionId, Integer customValiditySeconds);

    /**
     * Verifies student's scanned QR token against cryptographic signature and Redis nonce.
     */
    VerifyQrResponse verifyStudentScan(VerifyQrRequest request, String studentUsername);
}
