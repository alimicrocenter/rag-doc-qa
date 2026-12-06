package com.ragdocqa.backend.dto;

public record Source(
    int number, 
    Long documentId,
    String filename,
    Integer page,
    Double score,
    String text
) {
    

    public static Source from(int number, SearchResult chunk) {  
        return new Source(  
            number,
            chunk.documentId(),
            chunk.filename(),
            chunk.page(), 
            chunk.score(),
            chunk.text().strip()
        );
    }
}
