package com.learning.dictation.dto.response;

import lombok.Value;

@Value
public class LessonResponse {
    String id;
    String audioUrl;
    int characterCount;
    String lengthBand;
    double durationSeconds;
    String reviewStatus;
    int hskLevel;
    String hskVersion;
}
