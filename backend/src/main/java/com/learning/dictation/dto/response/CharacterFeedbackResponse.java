package com.learning.dictation.dto.response;

import lombok.Value;

@Value
public class CharacterFeedbackResponse {
    String type;
    String actual;
}
