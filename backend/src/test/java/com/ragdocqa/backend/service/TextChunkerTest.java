// package com.ragdocqa.backend.service;

// import static org.assertj.core.api.Assertions.assertThat;

// import java.util.List;

// import org.junit.jupiter.api.Test;
// import org.springframework.ai.document.Document;

// import com.knuddels.jtokkit.Encodings;
// import com.knuddels.jtokkit.api.Encoding;
// import com.knuddels.jtokkit.api.EncodingType;

// class TextChunkerTest {

//     private final TextChunker chunker = new TextChunker();

//     @Test
//     void shortPageBecomesOneChunkWithMetadata() {
//         List<Document> chunks = chunker.chunk(42L, "manual.pdf",
//                 List.of("Descale the boiler every three months."));

//         assertThat(chunks).hasSize(1);
//         Document chunk = chunks.get(0);
//         assertThat(chunk.getText()).isEqualTo("Descale the boiler every three months.");
//         assertThat(chunk.getMetadata())
//                 .containsEntry("documentId", 42L)
//                 .containsEntry("filename", "manual.pdf")
//                 .containsEntry("page", 1);
//     }

//     @Test
//     void blankPagesAreSkippedButPageNumbersStayCorrect() {
//         List<Document> chunks = chunker.chunk(1L, "doc.pdf",
//                 List.of("Text on page one.", "   ", "Text on page three."));

//         assertThat(chunks)
//                 .extracting(c -> c.getMetadata().get("page"))
//                 .containsExactly(1, 3);
//     }

//     @Test
//     void noPagesOrOnlyBlankPagesGiveNoChunks() {
//         assertThat(chunker.chunk(1L, "empty.pdf", List.of())).isEmpty();
//         assertThat(chunker.chunk(1L, "scanned.pdf", List.of("", " ", "\n"))).isEmpty();
//     }

//     @Test
//     void pageWithOnlyAPageNumberGivesNoChunk() {
//         assertThat(chunker.chunk(1L, "doc.pdf", List.of("12"))).isEmpty();
//     }

//     @Test
//     void longPageIsSplitIntoChunksOfAtMost500Tokens() {
//         List<Document> chunks = chunker.chunk(7L, "long.pdf", List.of(sentences(300)));

//         Encoding tokenizer = Encodings.newDefaultEncodingRegistry()
//                 .getEncoding(EncodingType.CL100K_BASE);

//         assertThat(chunks).hasSizeGreaterThan(1);
//         assertThat(chunks).allSatisfy(c -> {
//             assertThat(tokenizer.countTokens(c.getText())).isLessThanOrEqualTo(500);
//             assertThat(c.getMetadata()).containsEntry("page", 1);
//         });
//     }

//     @Test
//     void chunksEndAtFullStopAndNoTextIsLost() {
//         String page = sentences(300);

//         List<Document> chunks = chunker.chunk(7L, "long.pdf", List.of(page));

//         assertThat(chunks).allSatisfy(c -> assertThat(c.getText()).endsWith("."));
//         String joined = String.join(" ", chunks.stream().map(Document::getText).toList());
//         assertThat(joined).isEqualTo(page);
//     }

//     // ~11 tokens per sentence, so 300 sentences ≈ 3,300 tokens ≈ 8 chunks
//     private static String sentences(int count) {
//         StringBuilder sb = new StringBuilder();
//         for (int i = 1; i <= count; i++) {
//             sb.append("This is sentence number ").append(i).append(" of the test page. ");
//         }
//         return sb.toString().strip();
//     }
// }
