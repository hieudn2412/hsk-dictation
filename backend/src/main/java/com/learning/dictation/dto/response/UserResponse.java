package com.learning.dictation.dto.response;

import lombok.Value;

@Value
public class UserResponse {
    String id;
    String email;
    String displayName;
    boolean passwordLogin;
    boolean googleLinked;
}
