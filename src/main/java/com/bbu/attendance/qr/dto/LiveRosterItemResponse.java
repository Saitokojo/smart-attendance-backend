package com.bbu.attendance.qr.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Safe DTO សម្រាប់បង្ហាញបញ្ជីវត្តមាន Live លើ Projector ដោយមិនបញ្ចេញទិន្នន័យរសើប (Raw UUID, IP, GPS)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LiveRosterItemResponse {
    private String studentUsername;
    private String maskedDeviceUuid;
    private String status;
    private LocalDateTime verifiedAt;
}
