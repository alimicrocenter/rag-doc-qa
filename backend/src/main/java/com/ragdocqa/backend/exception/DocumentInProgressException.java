package com.ragdocqa.backend.exception;

public class DocumentInProgressException extends RuntimeException{
public DocumentInProgressException(Long id) {
    super("Document " + id + " is still being processed. Delete it when it is ready or has failed");
}
}
