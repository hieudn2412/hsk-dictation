package com.learning.dictation.dto.response;

import java.util.List;
import lombok.Value;

@Value
public class LessonPageResponse {
    List<LessonResponse> items;
    long totalElements;
    int totalPages;
    int page;
}
