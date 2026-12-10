package com.learning.dictation.dto.response;

import lombok.Value;

/** Current sign-in state; {@code user} is null for guests. */
@Value
public class SessionResponse {
    UserResponse user;
    boolean googleEnabled;
}
