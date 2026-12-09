package com.learning.dictation;

import com.learning.dictation.service.GradingService;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GradingServiceTest {
    private final GradingService service = new GradingService();

    @Test
    void ignoresPunctuationSpacingAndCompatibilityWidth() {
        assertThat(service.grade("你好世界", " 你好，世界！\n").correct()).isTrue();
        assertThat(service.normalize("２０　个")).isEqualTo("20个");
        assertThat(service.grade("他", "她").correct()).isFalse();
        assertThat(service.grade("二十", "20").correct()).isFalse();
    }

    @Test
    void alignsMissingCharacterInsteadOfMarkingRemainingCharactersWrong() {
        var result = service.grade("我今天去学校", "我天去学校");
        assertThat(result.editDistance()).isEqualTo(1);
        assertThat(result.score()).isEqualTo(83);
        assertThat(result.differences()).contains(new GradingService.Difference("missing", "今", ""));
        assertThat(result.differences().stream().filter(item -> "correct".equals(item.type())).count()).isEqualTo(5);
    }

    @Test
    void distinguishesExtraCharactersAndSubstitutions() {
        assertThat(service.grade("你好", "你真好").differences())
                .contains(new GradingService.Difference("extra", "", "真"));
        assertThat(service.grade("学校", "学效").differences())
                .contains(new GradingService.Difference("substitution", "校", "效"));
    }

    @Test
    void preservesTieBreakingForRepeatedAndReorderedCharacters() {
        assertThat(service.grade("你你", "你").differences()).containsExactly(
                new GradingService.Difference("missing", "你", ""),
                new GradingService.Difference("correct", "你", "你"));
        assertThat(service.grade("你好", "好你").differences()).containsExactly(
                new GradingService.Difference("substitution", "你", "好"),
                new GradingService.Difference("substitution", "好", "你"));
    }

    @Test
    void treatsSupplementaryUnicodeAsOneCharacterAndKeepsScoresBounded() {
        assertThat(service.grade("𠮷你好", "你好").editDistance()).isEqualTo(1);
        assertThat(service.grade("你好", "").score()).isZero();
        assertThat(service.grade("", "").score()).isEqualTo(100);
    }
}
