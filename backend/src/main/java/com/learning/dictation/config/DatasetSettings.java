package com.learning.dictation.config;

import java.nio.file.Path;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Getter
public class DatasetSettings {
    private final Path directory;
    private final boolean includePending;
    private final String sourceName;
    private final String sourceLicense;
    private final String sourceUrl;
    private final String sourceAttribution;

    public DatasetSettings(@Value("${app.dataset-directory}") String directory,
            @Value("${app.include-pending}") boolean includePending,
            @Value("${app.dataset-name}") String sourceName,
            @Value("${app.dataset-license}") String sourceLicense,
            @Value("${app.dataset-source-url}") String sourceUrl,
            @Value("${app.dataset-attribution}") String sourceAttribution) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.includePending = includePending;
        this.sourceName = sourceName;
        this.sourceLicense = sourceLicense;
        this.sourceUrl = sourceUrl;
        this.sourceAttribution = sourceAttribution;
    }
}
