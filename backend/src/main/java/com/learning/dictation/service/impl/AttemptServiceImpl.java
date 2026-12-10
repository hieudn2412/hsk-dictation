package com.learning.dictation.service.impl;

import com.learning.dictation.dto.response.AttemptPageResponse;
import com.learning.dictation.dto.response.AttemptResponse;
import com.learning.dictation.dto.response.CharacterFeedbackResponse;
import com.learning.dictation.dto.response.GradeResponse;
import com.learning.dictation.dto.response.SubmissionResponse;
import com.learning.dictation.entity.Attempt;
import com.learning.dictation.entity.Lesson;
import com.learning.dictation.exception.InvalidAnswerException;
import com.learning.dictation.exception.InvalidPageException;
import com.learning.dictation.mapper.AttemptMapper;
import com.learning.dictation.repository.AttemptRepository;
import com.learning.dictation.service.AttemptService;
import com.learning.dictation.service.GradingService;
import com.learning.dictation.service.LessonLookup;
import com.learning.dictation.service.PracticeOwner;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
    public SubmissionResponse submit(String lessonId, String answer, PracticeOwner owner) {
        Lesson lesson = lookup.findVisible(lessonId);
        if (grading.normalize(answer).isBlank()) {
            throw new InvalidAnswerException();
        }
        GradingService.Grade grade = grading.grade(lesson.getTranscript(), answer);
        Attempt attempt = attempts.save(new Attempt(owner.guestKey(), owner.userId(), lessonId, answer,
                grade.score(), grade.correct()));
        return new SubmissionResponse(mapper.toResponse(attempt), feedback(grade));
    }

    /**
     * Colours follow the same edit alignment as the score, so one missing character no longer turns every
     * later character red. Only typed characters are returned; a missing run is reported as a gap flag on
     * the next typed character (or {@code gapAtEnd}) without disclosing which characters are missing.
     */
    static GradeResponse feedback(GradingService.Grade grade) {
        List<CharacterFeedbackResponse> characters = new ArrayList<>();
        boolean gap = false;
        for (GradingService.Difference difference : grade.differences()) {
            if ("missing".equals(difference.type())) {
                gap = true;
                continue;
            }
            characters.add(new CharacterFeedbackResponse(
                    "correct".equals(difference.type()) ? "correct" : "incorrect", difference.actual(), gap));
            gap = false;
        }
        return new GradeResponse(grade.score(), grade.correct(), grade.editDistance(), List.copyOf(characters), gap);
    }

    @Override
    public AttemptPageResponse history(PracticeOwner owner, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidPageException();
        }
        if (owner.signedIn()) {
            // id breaks ties between attempts saved in the same instant, so pages never overlap.
            Page<Attempt> rows = attempts.findByUserId(owner.userId(), PageRequest.of(page, size,
                    Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
            return new AttemptPageResponse(rows.map(mapper::toResponse).getContent(), rows.getTotalElements(),
                    rows.getTotalPages(), page, size);
        }
        List<AttemptResponse> latest = attempts
                .findTop20BySessionIdAndUserIdIsNullOrderByCreatedAtDesc(owner.guestKey())
                .stream().map(mapper::toResponse).toList();
        int from = (int) Math.min((long) page * size, latest.size());
        int to = Math.min(from + size, latest.size());
        return new AttemptPageResponse(latest.subList(from, to), latest.size(),
                (latest.size() + size - 1) / size, page, size);
    }

    @Override
    @Transactional
    public int claimGuestAttempts(String guestKey, String userId) {
        if (guestKey == null || guestKey.isBlank() || userId == null) return 0;
        return attempts.assignGuestAttempts(guestKey, userId);
    }
}
