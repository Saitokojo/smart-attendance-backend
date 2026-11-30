package com.bbu.attendance.user;

import com.bbu.attendance.dto.CardOcrParseResponse;
import com.bbu.attendance.service.BbuCardOcrParserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Tests for Standard Offline BBU Student ID Card OCR Parser")
class BbuCardOcrParserServiceTest {

    private final BbuCardOcrParserService parserService = new BbuCardOcrParserService();

    @Test
    @DisplayName("1. parseRawOcrText should extract all BBU Student ID card fields accurately")
    void testParseRawOcrText_shouldExtractAllFields() {
        String rawOcrText = """
                សាកលវិទ្យាល័យ បៀលប្រាយ
                BUILD BRIGHT UNIVERSITY
                បណ្ណសម្គាល់ខ្លួននិស្សិត
                ឈ្មោះ : ខី វណ្ណារ៉ុង
                ថ្ងៃខែឆ្នាំកំណើត : ១៧ វិច្ឆិកា ២០០៤
                មហាវិទ្យាល័យ : វិទ្យាសាស្ត្រ និងបច្ចេកវិទ្យា
                កម្រិតសិក្សា : បរិញ្ញាបត្រ
                ID : TB00081
                ឯកទេស : បច្ចេកវិទ្យាព័ត៌មាន
                """;

        CardOcrParseResponse result = parserService.parseRawOcrText(rawOcrText);

        assertEquals("TB00081", result.studentCode());
        assertEquals("ខី វណ្ណារ៉ុង", result.name());
        assertEquals("១៧ វិច្ឆិកា ២០០៤", result.dateOfBirth());
        assertEquals("វិទ្យាសាស្ត្រ និងបច្ចេកវិទ្យា", result.faculty());
        assertEquals("បរិញ្ញាបត្រ", result.degree());
        assertEquals("បច្ចេកវិទ្យាព័ត៌មាន", result.major());
    }
}
