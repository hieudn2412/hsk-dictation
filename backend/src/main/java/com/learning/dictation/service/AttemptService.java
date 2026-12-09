package com.learning.dictation.service;

import com.learning.dictation.dto.response.AttemptResponse;
import com.learning.dictation.dto.response.SubmissionResponse;
import java.util.List;

public interface AttemptService {
    SubmissionResponse submit(String lessonId, String answer, String sessionId);
    List<AttemptResponse> history(String sessionId);
}
