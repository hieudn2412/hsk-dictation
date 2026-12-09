package com.learning.dictation.dto.response;

import lombok.Value;

@Value
public class SubmissionResponse {
    AttemptResponse attempt;
    GradeResponse grading;
}
