package com.ragdocqa.backend.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PdfTextExtractor {

    private final int maxPages;

    public PdfTextExtractor(@Value("${app.upload.max-pages}") int maxPages) {
        this.maxPages = maxPages;
    }

    public List<String> extractPages(byte[] file) throws IOException {

        try (PDDocument pdf = Loader.loadPDF(file)){
            long end = System.currentTimeMillis() + 120_000;
            PDFTextStripper stripper = new ArabicTextStripper() {  
                @Override 
                protected void processOperator(Operator operator, List<COSBase> operands)
                throws IOException {  
                    if(System.currentTimeMillis() > end) {  
                        throw new IllegalStateException("Reading this PDF takes too long");
                    }
                    super.processOperator(operator, operands);
                };
            };
            int pageCount = pdf.getNumberOfPages();
            // Check before reading any text: counting is instant, but reading 100,000 tiny pages takes hours
            // on the only processing thread. DocumentProcessor shows this message on the FAILED document.
            if (pageCount > maxPages) {
                throw new IllegalStateException("This PDF has " + pageCount + " pages. The limit is " + maxPages);
            }
            List<String> pages = new ArrayList<>(pageCount);

            for(int page = 1; page <= pageCount; page++){
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                pages.add(stripper.getText(pdf).replace('\0', ' ').strip());
            }
            return pages;
        }


    }

}
