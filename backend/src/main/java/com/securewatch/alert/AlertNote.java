package com.securewatch.alert;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "alert_notes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlertNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long alertId;
    private String author;
    private String body;
    private Instant createdAt;

    public AlertNote(Long alertId, String author, String body) {
        this.alertId = alertId;
        this.author = author;
        this.body = body;
        this.createdAt = Instant.now();
    }
}
