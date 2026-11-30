package com.bbu.attendance.attendance.service.impl;

import com.bbu.attendance.attendance.dto.AttendanceCheckInRequest;
import com.bbu.attendance.attendance.dto.AttendanceCheckInResponse;
import com.bbu.attendance.attendance.entity.AttendanceRecord;
import com.bbu.attendance.attendance.repository.AttendanceRepository;
import com.bbu.attendance.attendance.service.AttendanceService;
import com.bbu.attendance.common.exception.InvalidQrException;
import com.bbu.attendance.common.exception.QrExpiredException;
import com.bbu.attendance.common.util.GeoUtils;
import com.bbu.attendance.device.entity.Device;
import com.bbu.attendance.device.repository.DeviceRepository;
import com.bbu.attendance.entity.User;
import com.bbu.attendance.qr.dto.DynamicQrPayload;
import com.bbu.attendance.qr.service.QrCryptoService;
import com.bbu.attendance.qr.service.QrNonceService;
import com.bbu.attendance.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * THE 10-STEP ATTENDANCE VERIFICATION PIPELINE IMPLEMENTATION
 * ច្របាច់បញ្ចូលគ្រប់កត្តាផ្ទៀងផ្ទាត់ (QR + Device + GPS + Redis Nonce) ទៅជា Engine តែមួយ!
 * ទទួលខុសត្រូវដោយ៖ និស្សិត មុត ភិរាក់នាន់ (ថ្ងៃព្រហស្បតិ៍)
 */
@Slf4j
@Service
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final QrCryptoService qrCryptoService;
    private final QrNonceService qrNonceService;
    private final UserRepository userRepository;
    private final DeviceRepository deviceRepository;

    @Value("${app.qr.validity-seconds:15}")
    private int validitySeconds;

    @Value("${app.qr.clock-skew-seconds:2}")
    private int clockSkewSeconds;

    private static final BigDecimal ROOM_LAT = new BigDecimal("11.55637380");
    private static final BigDecimal ROOM_LON = new BigDecimal("104.92820990");
    private static final BigDecimal ROOM_RADIUS = new BigDecimal("40.00");

    @Autowired
    public AttendanceServiceImpl(
            AttendanceRepository attendanceRepository,
            QrCryptoService qrCryptoService,
            QrNonceService qrNonceService,
            @Autowired(required = false) UserRepository userRepository,
            @Autowired(required = false) DeviceRepository deviceRepository) {
        this.attendanceRepository = attendanceRepository;
        this.qrCryptoService = qrCryptoService;
        this.qrNonceService = qrNonceService;
        this.userRepository = userRepository;
        this.deviceRepository = deviceRepository;
    }

    public AttendanceServiceImpl(
            AttendanceRepository attendanceRepository,
            QrCryptoService qrCryptoService,
            QrNonceService qrNonceService) {
        this(attendanceRepository, qrCryptoService, qrNonceService, null, null);
    }

    @Override
    @Transactional
    public AttendanceCheckInResponse checkInStudent(AttendanceCheckInRequest request, String studentUsername, String clientIp) {
        log.info("Processing 10-Step Check-in Pipeline for student: {}", studentUsername);

        // ជំហានទី ១៖ ផ្ទៀងផ្ទាត់ Student Identity (តាម Email, Card UID, ឬ លេខទូរស័ព្ទ)
        Long studentId = 1L;
        if (userRepository != null && studentUsername != null) {
            User student = userRepository.findByIdentifier(studentUsername)
                    .or(() -> userRepository.findByEmail(studentUsername))
                    .orElseThrow(() -> new IllegalArgumentException("រកមិនឃើញគណនីនិស្សិតក្នុងប្រព័ន្ធឡើយ!"));
            studentId = student.getId();
        }

        // ជំហានទី ២៖ Decode QR Payload & ផ្ទៀងផ្ទាត់ Session
        DynamicQrPayload payload = qrCryptoService.decodePayloadFromString(request.getQrToken());
        if (!payload.getSessionId().equals(request.getSessionId())) {
            throw new InvalidQrException("កូដ QR នេះមិនត្រូវគ្នានឹង Session ថ្នាក់រៀនបច្ចុប្បន្នឡើយ!");
        }

        // ជំហានទី ៣៖ Cryptographic HMAC-SHA256 Digital Signature Verification
        if (!qrCryptoService.verifySignature(payload)) {
            throw new InvalidQrException("ការផ្ទៀងផ្ទាត់ហត្ថលេខាឌីជីថលបានបរាជ័យ! QR ត្រូវបានគេកែបន្លំ។");
        }

        // ជំហានទី ៤៖ Dynamic QR Time-to-Live Verification (តាមការកំណត់របស់គ្រូ ឬ Default)
        int effectiveValidity = (payload.getTtlSeconds() != null) ? payload.getTtlSeconds() : validitySeconds;
        long currentSec = Instant.now().getEpochSecond();
        if (payload.getTimestamp() > (currentSec + clockSkewSeconds)) {
            throw new InvalidQrException("កូដ QR មានពេលវេលាមិនត្រឹមត្រូវ (Future timestamp)!");
        }
        if ((currentSec - payload.getTimestamp()) > (effectiveValidity + clockSkewSeconds)) {
            throw new QrExpiredException("កូដ QR នេះបានផុតកំណត់សុពលភាពហើយ (> " + effectiveValidity + " វិនាទី)!");
        }

        // ជំហានទី ៥៖ Redis Nonce Per-Student Atomic Burn (សិស្ស ៤០ នាក់ស្កេន QR តែមួយបាន តែម្នាក់ស្កេនបានតែ ១ ដង)
        String studentKey = (studentUsername != null && !studentUsername.isBlank()) ? studentUsername : String.valueOf(studentId);
        qrNonceService.validateAndConsumeNonceForStudent(payload.getNonce(), studentKey, effectiveValidity + clockSkewSeconds);

        // ជំហានទី ៦៖ GPS Geofence Range Verification (Haversine Formula <= 40 ម៉ែត្រ)
        double distance = GeoUtils.calculateDistanceMeters(request.getLatitude(), request.getLongitude(), ROOM_LAT, ROOM_LON);
        if (distance > ROOM_RADIUS.doubleValue()) {
            throw new RuntimeException("អ្នកស្ថិតនៅក្រៅបរិវេណបន្ទប់រៀន! ចម្ងាយបច្ចុប្បន្ន " + String.format("%.2f", distance) + "m លើសពីកម្រិតកំណត់ 40.0m។");
        }

        // ជំហានទី ៧៖ ពិនិត្យ Duplicate Check-in Guard (មិនឱ្យកត់វត្តមានជាន់គ្នា)
        if (attendanceRepository.existsBySessionIdAndStudentId(request.getSessionId(), studentId)) {
            throw new RuntimeException("អ្នកបានកត់វត្តមានក្នុង Session នេះរួចរាល់ហើយ!");
        }

        // ជំហានទី ៨៖ Anti-Proxy Device UUID Verification (ត្រូវគ្នានឹងទូរស័ព្ទដែលបាន Bind)
        if (deviceRepository != null) {
            Device boundDevice = deviceRepository.findByUserIdAndIsActiveTrue(studentId)
                    .orElseThrow(() -> new RuntimeException("សូមចងភ្ជាប់ឧបករណ៍ទូរស័ព្ទ (Bind Device) ជាមុនសិនមុនពេលស្កេនវត្តមាន!"));
            if (!boundDevice.getDeviceUuid().equalsIgnoreCase(request.getDeviceUuid().trim())) {
                throw new RuntimeException("ឧបករណ៍ទូរស័ព្ទនេះមិនត្រូវគ្នានឹងទូរស័ព្ទដែលបានចុះឈ្មោះឡើយ! (Anti-Proxy Guard)");
            }
        }

        // ជំហានទី ៩ & ១០៖ បង្កើត និងរក្សាទុកកំណត់ត្រាវត្តមានផ្លូវការ & ឆ្លើយតប
        AttendanceRecord record = AttendanceRecord.builder()
                .sessionId(request.getSessionId())
                .studentId(studentId)
                .studentUsername(studentUsername)
                .deviceUuid(request.getDeviceUuid())
                .studentLatitude(request.getLatitude())
                .studentLongitude(request.getLongitude())
                .distanceMeters(distance)
                .ipAddress(clientIp)
                .verificationMethod("MULTI_FACTOR_DYNAMIC_QR_GPS_DEVICE")
                .status("PRESENT")
                .build();

        AttendanceRecord saved = attendanceRepository.save(record);

        return AttendanceCheckInResponse.builder()
                .attendanceId(saved.getId())
                .sessionId(saved.getSessionId())
                .studentUsername(studentUsername)
                .status(saved.getStatus())
                .distanceMeters(distance)
                .verificationSummary("10-STEP VERIFICATION PASSED: QR (HMAC+Nonce) + Device + GPS (" + String.format("%.1fm", distance) + ")")
                .verifiedAt(saved.getVerifiedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceRecord> getSessionRoster(Long sessionId) {
        return attendanceRepository.findBySessionIdOrderByVerifiedAtDesc(sessionId);
    }
}
