package com.bbu.attendance.service;

import com.bbu.attendance.dto.CardOcrParseResponse;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Standard Offline Regex Parser សម្រាប់អត្ថបទ OCR ពីបណ្ណសម្គាល់ខ្លួននិស្សិត BBU (មិនប្រើ External API Key)
 */
@Service
public class BbuCardOcrParserService {

    private static final Pattern ID_PATTERN = Pattern.compile("(?i)\\bID\\s*[:：]?\\s*([A-Z]{1,5}\\d{3,10}|BBU[-A-Z0-9]+)");
    private static final Pattern NAME_PATTERN = Pattern.compile("ឈ្មោះ\\s*[:：]?\\s*(.+)");
    private static final Pattern DOB_PATTERN = Pattern.compile("ថ្ងៃខែឆ្នាំកំណើត\\s*[:：]?\\s*(.+)");
    private static final Pattern FACULTY_PATTERN = Pattern.compile("មហាវិទ្យាល័យ\\s*[:：]?\\s*(.+)");
    private static final Pattern DEGREE_PATTERN = Pattern.compile("កម្រិតសិក្សា\\s*[:：]?\\s*(.+)");
    private static final Pattern MAJOR_PATTERN = Pattern.compile("ឯកទេស\\s*[:：]?\\s*(.+)");

    public CardOcrParseResponse parseRawOcrText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return CardOcrParseResponse.builder().build();
        }

        String studentCode = extractFirstGroup(ID_PATTERN, rawText);
        if (studentCode != null) {
            studentCode = studentCode.trim().toUpperCase();
        }

        return CardOcrParseResponse.builder()
                .studentCode(studentCode)
                .name(cleanValue(extractFirstGroup(NAME_PATTERN, rawText)))
                .dateOfBirth(cleanValue(extractFirstGroup(DOB_PATTERN, rawText)))
                .faculty(cleanValue(extractFirstGroup(FACULTY_PATTERN, rawText)))
                .degree(cleanValue(extractFirstGroup(DEGREE_PATTERN, rawText)))
                .major(cleanValue(extractFirstGroup(MAJOR_PATTERN, rawText)))
                .build();
    }

    private String extractFirstGroup(Pattern pattern, String input) {
        Matcher matcher = pattern.matcher(input);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private String cleanValue(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        // Cut off if OCR put another label on the same line
        for (String stopLabel : new String[]{"ថ្ងៃខែឆ្នាំកំណើត", "មហាវិទ្យាល័យ", "កម្រិតសិក្សា", "ឯកទេស", "ID"}) {
            int idx = trimmed.indexOf(stopLabel);
            if (idx > 0) {
                trimmed = trimmed.substring(0, idx).trim();
            }
        }
        return trimmed.isEmpty() ? null : trimmed;
    }
}
