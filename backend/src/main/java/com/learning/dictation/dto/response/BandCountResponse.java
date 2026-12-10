package com.learning.dictation.dto.response;

import lombok.Value;

@Value
public class BandCountResponse {
    int hskLevel;
    String band;
    long count;
}
