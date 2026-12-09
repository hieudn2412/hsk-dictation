package com.learning.dictation.service;

import com.learning.dictation.entity.Lesson;
import com.learning.dictation.repository.LessonRepository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Slf4j
public class DatasetImporter implements ApplicationRunner {
    private final LessonRepository lessons;
    private final ObjectMapper mapper;
    private final Path directory;
    private final boolean enabled;

    public DatasetImporter(LessonRepository lessons, ObjectMapper mapper,
            @Value("${app.dataset-directory}") String directory,
            @Value("${app.import-enabled}") boolean enabled) {
        this.lessons = lessons;
        this.mapper = mapper;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.enabled = enabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (!enabled) return;
        JsonNode rows = readRows();
        int imported = 0;
        for (JsonNode row : rows) {
            String id = row.required("id").asText();
            String relativeAudio = row.required("audio_url").asText();
            int hskLevel = row.required("hsk_level").asInt();
            String hskVersion = row.required("hsk_version").asText();
            if ((hskLevel != 1 && hskLevel != 2) || !"3.0".equals(hskVersion)
                    || !id.startsWith("HSK3_L" + hskLevel + "_")
                    || !id.matches("HSK3_L[12]_[A-Z0-9]+_Q\\d{2}_T\\d{2}")
                    || !relativeAudio.equals("audio/" + id + ".wav")) {
                throw new IllegalStateException("Invalid dataset audio path: " + id);
            }
            String hash = verifyAudio(id, relativeAudio, row);
            // Preserve editorial changes and import each source ID only once.
            if (lessons.existsById(id)) continue;
            lessons.save(new Lesson(id, row.required("transcript").asText(), row.required("pinyin").asText(),
                    relativeAudio, hash, row.required("length_band").asText(),
                    row.required("character_count").asInt(), row.required("audio").required("duration_seconds").asDouble(),
                    row.required("review").required("status").asText(), row.required("speaker_id").asText(),
                    hskLevel, hskVersion));
            imported++;
        }
        log.info("Imported {} lessons; {} lessons in database", imported, lessons.count());
    }

    private JsonNode readRows() throws IOException {
        JsonNode document = mapper.readTree(directory.resolve("lessons.json").toFile());
        JsonNode rows = document.required("lessons");
        if (!rows.isArray() || rows.size() != document.required("lesson_count").asInt()) {
            throw new IllegalStateException("Dataset lesson count mismatch");
        }
        return rows;
    }

    private String verifyAudio(String id, String relativeAudio, JsonNode row) throws IOException, NoSuchAlgorithmException {
        Path audio = directory.resolve(relativeAudio).toRealPath();
        if (!audio.startsWith(directory.toRealPath())) throw new IllegalStateException("Unsafe audio path");
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(audio)));
        if (!hash.equals(row.required("audio").required("sha256").asText())) {
            throw new IllegalStateException("Audio checksum mismatch: " + id);
        }
        return hash;
    }
}
