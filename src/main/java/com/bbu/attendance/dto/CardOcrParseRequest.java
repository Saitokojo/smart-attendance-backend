package com.bbu.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CardOcrParseRequest(
        @NotBlank(message = "អត្ថបទ OCR មិនអាចទទេបានទេ (rawText is required)")
        @Size(max = 8000, message = "អត្ថបទ OCR វែងពេក (អតិបរមា 8000 តួអក្សរ)")
        String rawText
) {}
