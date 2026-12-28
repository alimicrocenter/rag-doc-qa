package com.ragdocqa.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PdfTextExtractorTest {

    @Test
    void arabicLinesAreInReadingOrder() throws Exception {  
        byte[] pdf = getClass().getResourceAsStream("/arabic-manual.pdf").readAllBytes();

        String page = new PdfTextExtractor(300).extractPages(pdf).getFirst();

        assertThat(page).contains(  
            "مدة الضمان 36 شهرا من تاريخ الشراء",
            "كل 6 أشهر أو بعد 3,000 لتر من الماء"
        );
    }
    
}
