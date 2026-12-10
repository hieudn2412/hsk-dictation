package com.learning.dictation.dto.response;

import java.util.List;
import lombok.Value;

@Value
public class CatalogResponse {
    long totalLessons;
    boolean includePending;
    String source;
    String license;
    String sourceUrl;
    String attribution;
    String hskVersion;
    List<HskLevelResponse> hskLevels;
    String transcriptOrigin;
    List<BandCountResponse> bandCounts;
}
