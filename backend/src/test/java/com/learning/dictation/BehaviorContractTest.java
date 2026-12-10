package com.learning.dictation;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static com.learning.dictation.TestDataset.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.dictation.repository.AttemptRepository;
import com.learning.dictation.repository.LessonRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:behavior-contract", "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
class BehaviorContractTest {
    static Path directory;
    private final MockMvc mvc;
    private final ObjectMapper mapper;
    private final AttemptRepository attempts;
    private final LessonRepository lessons;
    private final JdbcTemplate jdbc;

    @Autowired
    BehaviorContractTest(MockMvc mvc, ObjectMapper mapper, AttemptRepository attempts, LessonRepository lessons, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mapper = mapper;
        this.attempts = attempts;
        this.lessons = lessons;
        this.jdbc = jdbc;
    }

    @DynamicPropertySource
    static void fixture(DynamicPropertyRegistry properties) throws Exception {
        directory = TestDataset.create("behavior-contract-");
        properties.add("app.dataset-directory", directory::toString);
    }

    @Test void preservesQueryDefaultsInvalidFiltersAndOutOfRangePages() throws Exception {
        String defaults = mvc.perform(get("/api/lessons")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/lessons?page=&size=")).andExpect(status().isOk()).andExpect(content().json(defaults));
        for (String query : new String[]{"band=", "band=invalid", "hskLevel=", "hskLevel=01", "size=0", "size=51", "page=-1"}) {
            mvc.perform(get("/api/lessons?" + query)).andExpect(status().isBadRequest())
                    .andExpect(content().json("{\"message\":\"Bộ lọc hoặc phân trang không hợp lệ\"}"));
        }
        mvc.perform(get("/api/lessons").param("hskLevel", " 1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/lessons?page=text")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/lessons?size=text")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/lessons?page=99&size=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0)).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2)).andExpect(jsonPath("$.page").value(99));
    }

    @Test void preservesValidationBeforeLookupAndLookupBeforeNormalizedAnswerCheck() throws Exception {
        long previous = attempts.count();
        for (String id : new String[]{"missing", PENDING_ID}) {
            mvc.perform(post("/api/lessons/" + id + "/attempts").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Câu trả lời cần từ 1 đến 256 ký tự"));
            for (String answer : new String[]{"，！", ANSWER}) {
                mvc.perform(post("/api/lessons/" + id + "/attempts").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                                .content(mapper.writeValueAsString(java.util.Map.of("answer", answer))))
                        .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Không tìm thấy bài"));
            }
        }
        mvc.perform(post("/api/lessons/" + VISIBLE_ID + "/attempts").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"，！\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Hãy nhập ít nhất một chữ"));
        for (String payload : new String[]{"{", "null", "{\"answer\":[]}"}) {
            mvc.perform(post("/api/lessons/" + VISIBLE_ID + "/attempts").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isBadRequest());
        }
        assertThat(attempts.count()).isEqualTo(previous);
    }

    @Test void preservesHistoryLimitOrderIsolationAndPublicJsonFields() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Instant start = Instant.parse("2020-01-01T00:00:00Z");
        for (int index = 0; index < 21; index++) {
            JsonNode result = mapper.readTree(mvc.perform(post("/api/lessons/" + VISIBLE_ID + "/attempts").with(csrf()).session(session)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"我今天去学校\"}"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
            assertThat(fields(result)).containsExactlyInAnyOrder("attempt", "grading");
            assertThat(fields(result.get("grading"))).containsExactlyInAnyOrder("score", "correct", "editDistance", "characters", "gapAtEnd");
            assertThat(fields(result.at("/grading/characters/0"))).containsExactlyInAnyOrder("type", "actual", "gapBefore");
            jdbc.update("update attempt set created_at = ? where id = ?", Timestamp.from(start.plusSeconds(index)), result.at("/attempt/id").asText());
        }
        JsonNode page = mapper.readTree(mvc.perform(get("/api/attempts?size=50").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(fields(page)).containsExactlyInAnyOrder("items", "totalElements", "totalPages", "page", "size");
        assertThat(page.get("totalElements").asLong()).isEqualTo(20);
        JsonNode history = page.get("items");
        assertThat(history.size()).isEqualTo(20);
        for (int index = 0; index < 20; index++) {
            assertThat(fields(history.get(index))).containsExactlyInAnyOrder("id", "lessonId", "submittedAnswer", "score", "correct", "createdAt");
            assertThat(Instant.parse(history.get(index).get("createdAt").asText())).isEqualTo(start.plusSeconds(20 - index));
        }
        // Guest history pages through the same capped 20 attempts.
        JsonNode second = mapper.readTree(mvc.perform(get("/api/attempts?page=1&size=8").session(session))
                .andReturn().getResponse().getContentAsString());
        assertThat(second.get("items").size()).isEqualTo(8);
        assertThat(second.get("totalPages").asInt()).isEqualTo(3);
        assertThat(Instant.parse(second.at("/items/0/createdAt").asText())).isEqualTo(start.plusSeconds(12));
        for (String invalid : new String[]{"page=-1", "size=0", "size=51", "page=x"}) {
            mvc.perform(get("/api/attempts?" + invalid).session(session)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/attempts").session(new MockHttpSession())).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test void preservesAudioRangeEtagAndMissingFileResponse() throws Exception {
        String path = "/api/lessons/" + VISIBLE_ID + "/audio";
        String hash = lessons.findById(VISIBLE_ID).orElseThrow().getAudioSha256();
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(header().string("ETag", "\"" + hash + "\""))
                .andExpect(header().string("Content-Type", "audio/wav"));
        mvc.perform(get(path).header("Range", "bytes=0-31")).andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 0-31/32044"));
        mvc.perform(get(path).header("Range", "bytes=999999-")).andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(header().string("Content-Range", "bytes */32044"));
        Path audio = directory.resolve("audio/" + VISIBLE_ID + ".wav");
        byte[] payload = Files.readAllBytes(audio);
        try {
            Files.delete(audio);
            mvc.perform(get(path)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Không tìm thấy audio"));
        } finally { Files.write(audio, payload); }
    }

    @Test void rejectsAudioPathsEscapingTheDataset() throws Exception {
        try {
            jdbc.update("update lesson set audio_file = ? where id = ?", "../outside.wav", VISIBLE_ID);
            mvc.perform(get("/api/lessons/" + VISIBLE_ID + "/audio")).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy audio"));
        } finally { jdbc.update("update lesson set audio_file = ? where id = ?", "audio/" + VISIBLE_ID + ".wav", VISIBLE_ID); }
    }

    @Test void rejectsSymlinksPointingOutsideDatasetWhenSupported() throws Exception {
        Path outside = Files.createTempFile(Path.of("target").toAbsolutePath(), "outside-audio-", ".wav");
        Path link = directory.resolve("audio/link.wav");
        try {
            try { Files.createSymbolicLink(link, outside); }
            catch (IOException | UnsupportedOperationException failure) {
                Assumptions.assumeTrue(false, "OS does not permit symlinks: " + failure.getMessage());
            }
            jdbc.update("update lesson set audio_file = ? where id = ?", "audio/link.wav", VISIBLE_ID);
            mvc.perform(get("/api/lessons/" + VISIBLE_ID + "/audio")).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy audio"));
        } finally {
            jdbc.update("update lesson set audio_file = ? where id = ?", "audio/" + VISIBLE_ID + ".wav", VISIBLE_ID);
            Files.deleteIfExists(link);
            Files.deleteIfExists(outside);
        }
    }

    @Test void preservesZeroCountsAndLevelEntriesForEmptyCatalog() throws Exception {
        var saved = lessons.findAll();
        try {
            lessons.deleteAllInBatch();
            mvc.perform(get("/api/catalog")).andExpect(status().isOk()).andExpect(jsonPath("$.totalLessons").value(0))
                    .andExpect(jsonPath("$.hskLevels[0].level").value(1)).andExpect(jsonPath("$.hskLevels[0].count").value(0))
                    .andExpect(jsonPath("$.hskLevels[1].level").value(2)).andExpect(jsonPath("$.hskLevels[1].count").value(0))
                    .andExpect(jsonPath("$.bandCounts.length()").value(6))
                    .andExpect(jsonPath("$.bandCounts[*].count", org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is(0))));
        } finally { lessons.saveAll(saved); }
    }

    private Set<String> fields(JsonNode node) {
        Set<String> names = new HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
