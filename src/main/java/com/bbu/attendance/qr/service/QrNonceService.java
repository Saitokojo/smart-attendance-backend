package com.bbu.attendance.qr.service;

/**
 * Interface សម្រាប់ Nonce Lifecycle & Anti-Replay Verification Service
 * បង្កើតគ្រោងទុកជាមុនដោយ Team Leader: ខី វណ្ណារ៉ុង
 * ទទួលខុសត្រូវបំពេញកូដដោយ៖ និស្សិត ស្រិល ម៉េងទី (ថ្ងៃពុធ)
 */
public interface QrNonceService {
    void registerNonce(String nonce, Long sessionId, long ttlSeconds);
    void assertNonceActive(String nonce);
    void validateAndConsumeNonce(String nonce);
    void validateAndConsumeNonceForStudent(String nonce, String studentIdentifier, long ttlSeconds);
}
