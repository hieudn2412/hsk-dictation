package com.learning.dictation.dto.response;

import lombok.Value;

/**
 * Feedback for one character the learner typed. {@code gapBefore} marks that the edit alignment found
 * missing characters right before this one; the missing characters themselves are never disclosed.
 */
@Value
public class CharacterFeedbackResponse {
    String type;
    String actual;
    boolean gapBefore;
}
