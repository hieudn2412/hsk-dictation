package com.learning.dictation.dto.response;

import lombok.Value;

@Value
public class AnswerResponse {
    String correctAnswer;
    String pinyin;
    String reviewStatus;
}
