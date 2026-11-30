package com.bbu.attendance.dto;

import jakarta.validation.constraints.NotBlank;

public record CardOcrParseRequest(
        @NotBlank(message = "អត្ថបទ OCR មិនអាចទទេបានទេ (rawText is required)")
        String rawText
) {}
