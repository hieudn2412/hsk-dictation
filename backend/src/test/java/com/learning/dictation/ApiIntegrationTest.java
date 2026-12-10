package com.learning.dictation;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import com.learning.dictation.repository.LessonRepository;
import com.learning.dictation.service.DatasetImporter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:api-test", "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
class ApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired LessonRepository lessons;
    @Autowired DatasetImporter importer;

    @DynamicPropertySource
    static void fixture(DynamicPropertyRegistry properties) throws Exception {
        Path directory = Files.createTempDirectory(Path.of("target").toAbsolutePath(), "dictation-api-fixture-");
        Files.createDirectories(directory.resolve("audio"));
        ByteBuffer wav = ByteBuffer.allocate(32044).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes()).putInt(32036).put("WAVEfmt ".getBytes()).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(16000).putInt(32000)
                .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(32000);
        while (wav.hasRemaining()) wav.putShort((short) 1000);
        Files.write(directory.resolve("audio/HSK3_L1_TEST_Q01_T01.wav"), wav.array());
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(wav.array()));
        Files.writeString(directory.resolve("lessons.json"), """
            {"lesson_count":1,"lessons":[{"id":"HSK3_L1_TEST_Q01_T01","transcript":"我今天去学校",
             "pinyin":"wǒ jīn tiān qù xué xiào","audio_url":"audio/HSK3_L1_TEST_Q01_T01.wav",
             "audio":{"sha256":"%s","duration_seconds":1},"length_band":"short",
             "character_count":6,"speaker_id":"female","review":{"status":"approved"},"hsk_level":1,"hsk_version":"3.0"}]}
            """.formatted(sha));
        properties.add("app.dataset-directory", directory::toString);
    }

    @Test
    void importsWithoutDuplicatesAndDoesNotDiscloseAnswersBeforeSubmission() throws Exception {
        importer.run(new DefaultApplicationArguments());
        assertThat(lessons.count()).isEqualTo(1);
        mvc.perform(get("/api/lessons")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].transcript").doesNotExist())
                .andExpect(jsonPath("$.items[0].pinyin").doesNotExist());
        mvc.perform(get("/api/lessons/HSK3_L1_TEST_Q01_T01"))
                .andExpect(jsonPath("$.transcript").doesNotExist());
    }

    @Test
    void gradesAndIsolatesHistoryBySession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/api/lessons/HSK3_L1_TEST_Q01_T01/attempts").with(csrf()).session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"我今天，去学校！\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.grading.score").value(100))
                .andExpect(jsonPath("$.grading.correct").value(true))
                .andExpect(jsonPath("$.correctAnswer").doesNotExist())
                .andExpect(jsonPath("$.pinyin").doesNotExist())
                .andExpect(jsonPath("$.grading.characters[0].type").value("correct"))
                .andExpect(jsonPath("$.grading.characters[0].expected").doesNotExist());
        mvc.perform(get("/api/attempts").session(session)).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/attempts").session(new MockHttpSession())).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void checksEachEnteredPositionWithoutRevealingTheAnswer() throws Exception {
        // Missing 今 is aligned like the score: later characters stay green, the gap is flagged, 今 is never sent.
        String response = mvc.perform(post("/api/lessons/HSK3_L1_TEST_Q01_T01/attempts").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"我天去学效\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grading.characters.length()").value(5))
                .andExpect(jsonPath("$.grading.characters[0].type").value("correct"))
                .andExpect(jsonPath("$.grading.characters[1].type").value("correct"))
                .andExpect(jsonPath("$.grading.characters[1].gapBefore").value(true))
                .andExpect(jsonPath("$.grading.characters[4].type").value("incorrect"))
                .andExpect(jsonPath("$.grading.characters[4].actual").value("效"))
                .andExpect(jsonPath("$.grading.gapAtEnd").value(false))
                .andExpect(jsonPath("$.correctAnswer").doesNotExist())
                .andExpect(jsonPath("$.pinyin").doesNotExist())
                .andExpect(jsonPath("$.grading.differences").doesNotExist())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(response).doesNotContain("今", "校", "expected", "wǒ");
        mvc.perform(get("/api/lessons/HSK3_L1_TEST_Q01_T01/answer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswer").value("我今天去学校"))
                .andExpect(jsonPath("$.pinyin").value("wǒ jīn tiān qù xué xiào"));
        mvc.perform(get("/api/lessons/missing/answer")).andExpect(status().isNotFound());
    }

    @Test
    void servesRealAudioAndSupportsByteRanges() throws Exception {
        byte[] body = mvc.perform(get("/api/lessons/HSK3_L1_TEST_Q01_T01/audio").header("Range", "bytes=0-31"))
                .andExpect(status().isPartialContent()).andExpect(header().string("Content-Type", "audio/wav"))
                .andExpect(header().string("Content-Range", "bytes 0-31/32044"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(body).hasSize(32);
        assertThat(new String(body, 0, 4)).isEqualTo("RIFF");
    }

    @Test
    void rejectsMissingNullAndBlankDtoAnswersWithoutCreatingHistory() throws Exception {
        MockHttpSession session = new MockHttpSession();
        for (String payload : new String[]{"{}", "{\"answer\":null}", "{\"answer\":\"\"}", "{\"answer\":\"  \"}"}) {
            mvc.perform(post("/api/lessons/HSK3_L1_TEST_Q01_T01/attempts").with(csrf()).session(session)
                            .contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().json("{\"message\":\"Câu trả lời cần từ 1 đến 256 ký tự\"}"));
        }
        mvc.perform(get("/api/attempts").session(session)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void rejectsInvalidInputAndMissingLessons() throws Exception {
        mvc.perform(get("/api/lessons?band=unknown")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/lessons?page=-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/lessons/missing")).andExpect(status().isNotFound());
        mvc.perform(post("/api/lessons/HSK3_L1_TEST_Q01_T01/attempts").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\":\"，！\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/lessons/HSK3_L1_TEST_Q01_T01/attempts").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\":\"" + "你".repeat(257) + "\"}")).andExpect(status().isBadRequest());
    }
}
