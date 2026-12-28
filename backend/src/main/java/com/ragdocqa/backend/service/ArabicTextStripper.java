package com.ragdocqa.backend.service;

import java.io.IOException;
import java.text.Bidi;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

class ArabicTextStripper extends PDFTextStripper {
    
    @Override 
    protected void writePage() throws IOException {  

        List<TextPosition> letters = charactersByArticle.stream().flatMap(List::stream)
        .filter(letter -> !letter.getUnicode().matches("\\p{Mn}+")).toList();

        String text = letters.stream().map(TextPosition::getUnicode).collect(Collectors.joining());
        if(count("\\p{IsArabic}", text) * 5 <= count("\\p{L}", text)){
            super.writePage();
        return;
        }
        List<TextPosition> line = new ArrayList<>();
    for(TextPosition letter : letters) {  
        if(!line.isEmpty() && !sameLine(line.getLast(), letter)) { 
            writeLine(line);
            line.clear();
        }
        line.add(letter);
    }
    writeLine(line);

    }

    private static int count(String letters, String text) {  
        return text.replaceAll("[^" + letters + "]", "").length();
    }

    private static boolean sameLine(TextPosition a, TextPosition b) {  
        TextPosition lower = a.getYDirAdj() > b.getYDirAdj() ? a : b;
        return Math.abs(a.getYDirAdj() - b.getYDirAdj()) <=lower.getHeightDir();
    }

    private void writeLine(List<TextPosition> letters) throws IOException {
        // From left to right, by the middle of each letter: some letters reach under the next one
        letters.sort(Comparator.comparing(letter -> letter.getXDirAdj() + letter.getWidthDirAdj() / 2));
        StringBuilder line = new StringBuilder();
        float end = letters.getFirst().getXDirAdj();
        for (TextPosition letter : letters) {
            float gap = letter.getXDirAdj() - end;
            if (gap > letter.getHeightDir()) {
                line.append('\t'); // the next column of a table
            } else if (gap > letter.getWidthOfSpace() / 2) {
                line.append(' ');
            }
            // With no-break spaces, Bidi keeps a number such as 10 000 together
            line.append(letter.getVisuallyOrderedUnicode().replace(' ', '\u00A0'));
            end = Math.max(end, letter.getXDirAdj() + letter.getWidthDirAdj());
        }
        if (!line.isEmpty()) { // some letters have no text
            output.write(readingOrder(line.toString()) + "\n");
        }
    }

     /** Reads a line from its right end. Numbers and English text inside it keep their direction. */
    private static String readingOrder(String line) {
        // 202A and 202C tell Bidi where an English column starts and ends
        line = Arrays.stream(line.split("\t", -1))
                .map(column -> isEnglish(column) ? "\u202A" + column + "\u202C" : column)
                .collect(Collectors.joining("\t"));
        Bidi bidi = new Bidi(line, Bidi.DIRECTION_RIGHT_TO_LEFT);
        String[] parts = new String[bidi.getRunCount()];
        byte[] levels = new byte[parts.length];
        for (int i = 0; i < parts.length; i++) {
            parts[i] = line.substring(bidi.getRunStart(i), bidi.getRunLimit(i));
            levels[i] = (byte) bidi.getRunLevel(i);
            if (levels[i] % 2 == 1) { // from right to left
                parts[i] = new StringBuilder(parts[i]).reverse().toString();
            }
        }
        Bidi.reorderVisually(levels, 0, parts, 0, parts.length);
        // Some PDFs store special letter forms. NFKC turns them into normal letters.
        return Normalizer.normalize(String.join("", parts), Normalizer.Form.NFKC)
                .replaceAll("[\\p{Mn}\u202A\u202C]", "").strip();
    } 

    private static boolean isEnglish(String text) {  
        return count("\\p{IsArabic}", text) * 2 < count("\\p{L}", text) && !text.matches(".*\\p{IsArabic}\\P{L}*");
    }
}
