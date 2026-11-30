package com.bbu.attendance.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request សម្រាប់និស្សិតដែលចុះឈ្មោះតាមលេខទូរស័ព្ទមុន ដើម្បីភ្ជាប់ Card UID (ឧ. TB00081) ពេលទទួលបានកាតសិស្សថ្មី
 */
public record LinkCardRequest(
        @NotBlank(message = "អត្តលេខកាតនិស្សិតមិនអាចទទេបានទេ (Card UID is required)")
        String studentCode,
        String name,
        String dateOfBirth,
        String faculty,
        String degree,
        String major
) {}
