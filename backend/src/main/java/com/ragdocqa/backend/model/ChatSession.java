package com.ragdocqa.backend.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity 
@Table(name = "chat_sessions")
@Getter 
@Setter 
@NoArgsConstructor 
public class ChatSession {
    

    @Id 
    @GeneratedValue(strategy= GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable =false)
    private String title;

    @Column(nullable =false, updatable=false)
    private Instant createdAt;

    @Column(nullable =false)
    private Instant updatedAt;

    @Column(nullable=false, updatable=false)
    private Long userId;

    @PrePersist 
    void onCreate() {  
        Instant now = Instant.now();
        if(createdAt == null){  
            createdAt = now;
        }
        if(updatedAt == null) {  
            updatedAt = now;
        }
    }


}
