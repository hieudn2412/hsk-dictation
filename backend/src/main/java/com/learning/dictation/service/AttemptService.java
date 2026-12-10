package com.learning.dictation.service;

import com.learning.dictation.dto.response.AttemptPageResponse;
import com.learning.dictation.dto.response.SubmissionResponse;

public interface AttemptService {
    SubmissionResponse submit(String lessonId, String answer, PracticeOwner owner);

    /** Guest history is capped at the 20 latest attempts of the session; account history is complete. */
    int GUEST_HISTORY_LIMIT = 20;

    /** Newest first. page ≥ 0, size 1–50, otherwise InvalidPageException. */
    AttemptPageResponse history(PracticeOwner owner, int page, int size);

    /** Attaches this browser session's guest attempts to the account; returns how many moved. */
    int claimGuestAttempts(String guestKey, String userId);
}
