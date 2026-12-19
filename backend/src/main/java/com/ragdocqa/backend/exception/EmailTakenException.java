package com.ragdocqa.backend.exception;

public class EmailTakenException extends RuntimeException{
    
    public EmailTakenException(String email) {  
        super("An account with " + email + " already exists");
    }
}
