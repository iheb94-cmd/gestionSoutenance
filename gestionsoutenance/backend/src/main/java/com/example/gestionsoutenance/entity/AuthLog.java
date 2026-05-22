package com.example.gestionsoutenance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "auth_log")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime timestamp;

    private String ipAddress;

    /** Null when the user was not found (failed login with unknown email). */
    private Long userId;

    /** "SUCCESS" or "FAILURE" */
    private String statut;

    @PrePersist
    void prePersist() {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
    }
}
