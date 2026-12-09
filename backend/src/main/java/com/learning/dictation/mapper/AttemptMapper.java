package com.learning.dictation.mapper;

import com.learning.dictation.dto.response.AttemptResponse;
import com.learning.dictation.entity.Attempt;
import org.springframework.stereotype.Component;

@Component
public class AttemptMapper {
    public AttemptResponse toResponse(Attempt attempt) {
        return new AttemptResponse(attempt.getId(), attempt.getLessonId(), attempt.getSubmittedAnswer(),
                attempt.getScore(), attempt.isCorrect(), attempt.getCreatedAt());
    }
}
