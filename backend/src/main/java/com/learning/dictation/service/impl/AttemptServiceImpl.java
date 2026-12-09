package com.learning.dictation.service.impl;

import com.learning.dictation.dto.response.AttemptResponse;
import com.learning.dictation.dto.response.CharacterFeedbackResponse;
import com.learning.dictation.dto.response.GradeResponse;
import com.learning.dictation.dto.response.SubmissionResponse;
import com.learning.dictation.entity.Attempt;
import com.learning.dictation.entity.Lesson;
import com.learning.dictation.exception.InvalidAnswerException;
import com.learning.dictation.mapper.AttemptMapper;
import com.learning.dictation.repository.AttemptRepository;
import com.learning.dictation.service.AttemptService;
import com.learning.dictation.service.GradingService;
import com.learning.dictation.service.LessonLookup;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttemptServiceImpl implements AttemptService {
    private final AttemptRepository attempts;
    private final LessonLookup lookup;
    private final GradingService grading;
    private final AttemptMapper mapper;

    @Override
    @Transactional
    public SubmissionResponse submit(String lessonId, String answer, String sessionId) {
        Lesson lesson = lookup.findVisible(lessonId);
        if (grading.normalize(answer).isBlank()) {
            throw new InvalidAnswerException();
        }
        GradingService.Grade grade = grading.grade(lesson.getTranscript(), answer);
        Attempt attempt = attempts.save(new Attempt(sessionId, lessonId, answer, grade.score(), grade.correct()));
        // Position feedback deliberately differs from the edit alignment and never discloses expected characters.
        int[] expected = grading.normalize(lesson.getTranscript()).codePoints().toArray();
        int[] actual = grade.normalizedAnswer().codePoints().toArray();
        List<CharacterFeedbackResponse> characters = IntStream.range(0, actual.length)
                .mapToObj(index -> new CharacterFeedbackResponse(
                        index < expected.length && actual[index] == expected[index] ? "correct" : "incorrect",
                        new String(Character.toChars(actual[index]))))
                .toList();
        return new SubmissionResponse(mapper.toResponse(attempt), new GradeResponse(grade.score(), grade.correct(), grade.editDistance(), characters));
    }

    @Override
    public List<AttemptResponse> history(String sessionId) {
        return attempts.findTop20BySessionIdOrderByCreatedAtDesc(sessionId).stream().map(mapper::toResponse).toList();
    }
}
