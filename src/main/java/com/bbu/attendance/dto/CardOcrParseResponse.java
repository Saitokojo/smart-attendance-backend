package com.bbu.attendance.dto;

import lombok.Builder;

/**
 * លទ្ធផលដែលដកស្រង់ចេញពីកាតសិស្ស BBU តាម Standard Offline OCR (សម្រាប់ឱ្យនិស្សិតពិនិត្យ និងកែតម្រូវមុន Submit)
 */
@Builder
public record CardOcrParseResponse(
        String studentCode,
        String name,
        String dateOfBirth,
        String faculty,
        String degree,
        String major
) {}
