package com.learning.dictation.dto.response;

import java.util.List;
import lombok.Value;

/** Newest first. Same shape as {@link LessonPageResponse} plus the page size used. */
@Value
public class AttemptPageResponse {
    List<AttemptResponse> items;
    long totalElements;
    int totalPages;
    int page;
    int size;
}
