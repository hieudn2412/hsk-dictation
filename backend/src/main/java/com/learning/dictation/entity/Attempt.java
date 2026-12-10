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
    /** Guest practice key of the browser session (column name kept for existing databases). */
    @Column(nullable = false)
    private String sessionId;
    /** Account that owns the attempt; null while practising as a guest. */
    private String userId;
    private String lessonId;
    @Column(length = 512)
    private String submittedAnswer;
    private int score;
    private boolean correct;
    private Instant createdAt;

    public Attempt(String sessionId, String userId, String lessonId, String answer, int score, boolean correct) {
        this.id = UUID.randomUUID().toString();
        this.sessionId = sessionId;
        this.userId = userId;
        this.lessonId = lessonId;
        this.submittedAnswer = answer;
        this.score = score;
        this.correct = correct;
        this.createdAt = Instant.now();
    }
}
