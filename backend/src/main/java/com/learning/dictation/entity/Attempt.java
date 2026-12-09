package com.learning.dictation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Attempt {
    @Id
    private String id;
    @Column(nullable = false)
    private String sessionId;
    private String lessonId;
    @Column(length = 512)
    private String submittedAnswer;
    private int score;
    private boolean correct;
    private Instant createdAt;

    public Attempt(String sessionId, String lessonId, String answer, int score, boolean correct) {
        this.id = UUID.randomUUID().toString();
        this.sessionId = sessionId;
        this.lessonId = lessonId;
        this.submittedAnswer = answer;
        this.score = score;
        this.correct = correct;
        this.createdAt = Instant.now();
    }
}
