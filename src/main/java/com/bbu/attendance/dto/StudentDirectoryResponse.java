package com.bbu.attendance.dto;

import java.util.List;

/**
 * DTO សម្រាប់បង្ហាញបញ្ជីសិស្ស និងថ្នាក់រៀនដែលសិស្សកំពុងសិក្សា
 * - ADMIN: មើលឃើញគ្រប់សិស្ស និងគ្រប់ថ្នាក់ទាំងអស់
 * - TEACHER: មើលឃើញតែសិស្ស និងថ្នាក់ដែលគ្រូនោះជាអ្នកគ្រប់គ្រងប៉ុណ្ណោះ
 */
public record StudentDirectoryResponse(
        Long id,
        String name,
        String email,
        String phone,
        String studentCode,
        String status,
        List<EnrolledClassSummary> enrolledClasses
) {
    public record EnrolledClassSummary(
            Long classId,
            String classCode,
            String className,
            String teacherName,
            String enrollmentStatus
    ) {}
}
