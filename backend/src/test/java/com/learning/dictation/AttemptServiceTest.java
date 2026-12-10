package com.learning.dictation;

import static com.learning.dictation.TestDataset.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.learning.dictation.config.DatasetSettings;
import com.learning.dictation.entity.Lesson;
import com.learning.dictation.exception.InvalidAnswerException;
import com.learning.dictation.exception.LessonNotFoundException;
import com.learning.dictation.mapper.AttemptMapper;
import com.learning.dictation.repository.AttemptRepository;
import com.learning.dictation.repository.LessonRepository;
import com.learning.dictation.service.GradingService;
import com.learning.dictation.service.LessonLookup;
import com.learning.dictation.service.PracticeOwner;
import com.learning.dictation.service.impl.AttemptServiceImpl;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class AttemptServiceTest {
    private final AttemptRepository attempts = mock(AttemptRepository.class);
    private final LessonRepository lessons = mock(LessonRepository.class);
    private final DatasetSettings settings = new DatasetSettings("target", false, "HSK 3.0", "copyright", "https://www.chinesetest.cn/", "CTI");
    private final AttemptServiceImpl service = new AttemptServiceImpl(attempts, new LessonLookup(lessons, settings), new GradingService(), new AttemptMapper());

    private Lesson visible() {
        return new Lesson(VISIBLE_ID, ANSWER, "pinyin", "audio/test.wav", "sha", "short", 6, 1, "approved", "voice", 1, "3.0");
    }

    @Test void rejectsMissingLessonAndNormalizedEmptyAnswerBeforeAnyWrite() {
        when(lessons.findById(VISIBLE_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.submit(VISIBLE_ID, "，！", PracticeOwner.guest("session"))).isInstanceOf(LessonNotFoundException.class);
        when(lessons.findById(VISIBLE_ID)).thenReturn(Optional.of(visible()));
        assertThatThrownBy(() -> service.submit(VISIBLE_ID, "，！", PracticeOwner.guest("session"))).isInstanceOf(InvalidAnswerException.class);
        verifyNoInteractions(attempts);
    }

    @Test void doesNotSwallowPersistenceFailures() {
        when(lessons.findById(VISIBLE_ID)).thenReturn(Optional.of(visible()));
        DataIntegrityViolationException failure = new DataIntegrityViolationException("write failed");
        when(attempts.save(any())).thenThrow(failure);
        assertThatThrownBy(() -> service.submit(VISIBLE_ID, ANSWER, PracticeOwner.guest("session"))).isSameAs(failure);
    }

    @Test void colorsFollowEditAlignmentAndMarkTheMissingGapWithoutRevealingIt() {
        when(lessons.findById(VISIBLE_ID)).thenReturn(Optional.of(visible()));
        when(attempts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var result = service.submit(VISIBLE_ID, "我天去学效", PracticeOwner.guest("session"));
        assertThat(result.getGrading().getEditDistance()).isEqualTo(2);
        assertThat(result.getGrading().getCharacters()).extracting(item -> item.getType())
                .containsExactly("correct", "correct", "correct", "correct", "incorrect");
        assertThat(result.getGrading().getCharacters()).extracting(item -> item.isGapBefore())
                .containsExactly(false, true, false, false, false);
        assertThat(result.getGrading().getCharacters()).extracting(item -> item.getActual())
                .containsExactly("我", "天", "去", "学", "效");
        assertThat(result.getGrading().isGapAtEnd()).isFalse();
        assertThat(result.getAttempt().getSubmittedAnswer()).isEqualTo("我天去学效");
    }

    @Test void reportsMissingTailAsGapAtEndAndExtraCharactersAsIncorrect() {
        when(lessons.findById(VISIBLE_ID)).thenReturn(Optional.of(visible()));
        when(attempts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var shortAnswer = service.submit(VISIBLE_ID, "我今天", PracticeOwner.guest("session")).getGrading();
        assertThat(shortAnswer.getCharacters()).extracting(item -> item.getType()).containsOnly("correct");
        assertThat(shortAnswer.isGapAtEnd()).isTrue();
        var extra = service.submit(VISIBLE_ID, "我今天啊去学校", PracticeOwner.guest("session")).getGrading();
        assertThat(extra.getCharacters()).extracting(item -> item.getType())
                .containsExactly("correct", "correct", "correct", "incorrect", "correct", "correct", "correct");
        assertThat(extra.isGapAtEnd()).isFalse();
        assertThat(extra.getCharacters()).noneMatch(item -> item.isGapBefore());
    }
}
