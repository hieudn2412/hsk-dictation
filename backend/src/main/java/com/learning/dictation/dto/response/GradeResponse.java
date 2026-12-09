package com.learning.dictation.dto.response;

import java.util.List;
import lombok.Value;

@Value
public class GradeResponse {
    int score;
    boolean correct;
    int editDistance;
    List<CharacterFeedbackResponse> characters;
}
