package com.learning.dictation.dto.response;

import java.time.Instant;
import lombok.Value;

@Value
public class AttemptResponse {
    String id;
    String lessonId;
    String submittedAnswer;
    int score;
    boolean correct;
    Instant createdAt;
}
