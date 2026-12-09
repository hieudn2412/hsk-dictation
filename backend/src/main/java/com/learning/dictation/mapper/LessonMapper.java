package com.learning.dictation.mapper;

import com.learning.dictation.dto.response.AnswerResponse;
import com.learning.dictation.dto.response.LessonResponse;
import com.learning.dictation.entity.Lesson;
import org.springframework.stereotype.Component;

@Component
public class LessonMapper {
    public LessonResponse toResponse(Lesson lesson) {
        return new LessonResponse(lesson.getId(), "/api/lessons/" + lesson.getId() + "/audio",
                lesson.getCharacterCount(), lesson.getLengthBand(), lesson.getDurationSeconds(),
                lesson.getReviewStatus(), lesson.getHskLevel(), lesson.getHskVersion());
    }

    public AnswerResponse toAnswerResponse(Lesson lesson) {
        return new AnswerResponse(lesson.getTranscript(), lesson.getPinyin(), lesson.getReviewStatus());
    }
}
