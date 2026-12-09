package com.learning.dictation.service;

import com.learning.dictation.config.DatasetSettings;
import com.learning.dictation.entity.Lesson;
import com.learning.dictation.exception.LessonNotFoundException;
import com.learning.dictation.repository.LessonRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LessonLookup {
    private final LessonRepository lessons;
    private final DatasetSettings settings;

    public Lesson findVisible(String id) {
        Lesson lesson = lessons.findById(id).orElseThrow(LessonNotFoundException::new);
        if (!settings.isIncludePending() && !"approved".equals(lesson.getReviewStatus())) {
            throw new LessonNotFoundException();
        }
        return lesson;
    }
}
