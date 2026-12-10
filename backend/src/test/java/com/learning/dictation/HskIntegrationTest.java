package com.learning.dictation;

import com.learning.dictation.repository.LessonRepository;
import com.learning.dictation.service.DatasetImporter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:hsk-test", "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
class HskIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired DatasetImporter importer;
    @Autowired LessonRepository lessons;

    @DynamicPropertySource
    static void fixture(DynamicPropertyRegistry properties) throws Exception {
        Path directory = Files.createTempDirectory(Path.of("target").toAbsolutePath(), "hsk-api-fixture-");
        Files.createDirectories(directory.resolve("audio"));
        ByteBuffer wav = ByteBuffer.allocate(48044).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes()).putInt(48036).put("WAVEfmt ".getBytes()).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(24000).putInt(48000)
                .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(48000);
        while (wav.hasRemaining()) wav.putShort((short) 1000);
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(wav.array()));
        StringBuilder rows = new StringBuilder();
        for (int index = 1; index <= 5; index++) {
            int level = index <= 2 ? 1 : 2;
            String id = "HSK3_L%d_TEST_Q%02d_T01".formatted(level, index);
            Files.write(directory.resolve("audio/" + id + ".wav"), wav.array());
            if (index > 1) rows.append(',');
            rows.append("""
                {"id":"%s","transcript":"我今天去学校。","pinyin":"wǒ jīn tiān qù xué xiào",
                 "audio_url":"audio/%s.wav","audio":{"sha256":"%s","duration_seconds":1},
                 "length_band":"%s","character_count":6,"speaker_id":"female",
                 "hsk_level":%d,"hsk_version":"3.0","review":{"status":"%s"}}
                """.formatted(id, id, sha, index == 4 ? "long" : "short", level, index == 5 ? "pending" : "approved"));
        }
        Files.writeString(directory.resolve("lessons.json"), "{\"lesson_count\":5,\"lessons\":[" + rows + "]}");
        properties.add("app.dataset-directory", directory::toString);
    }

    @Test
    void defaultProfileReportsBothLevelsAndOnlyVisibleLessons() throws Exception {
        importer.run(new DefaultApplicationArguments());
        assertThat(lessons.count()).isEqualTo(5);
        mvc.perform(get("/api/catalog")).andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("HSK 3.0"))
                .andExpect(jsonPath("$.totalLessons").value(4))
                .andExpect(jsonPath("$.hskVersion").value("3.0"))
                .andExpect(jsonPath("$.hskLevels[0].level").value(1))
                .andExpect(jsonPath("$.hskLevels[0].count").value(2))
                .andExpect(jsonPath("$.hskLevels[1].count").value(2))
                .andExpect(jsonPath("$.transcriptOrigin").value("project_transcription"))
                // Every level × band pair is reported (zeros included) and pending lessons are not counted.
                .andExpect(jsonPath("$.bandCounts.length()").value(6))
                .andExpect(jsonPath("$.bandCounts[0].hskLevel").value(1))
                .andExpect(jsonPath("$.bandCounts[0].band").value("short"))
                .andExpect(jsonPath("$.bandCounts[0].count").value(2))
                .andExpect(jsonPath("$.bandCounts[2].band").value("long"))
                .andExpect(jsonPath("$.bandCounts[2].count").value(0))
                .andExpect(jsonPath("$.bandCounts[3].hskLevel").value(2))
                .andExpect(jsonPath("$.bandCounts[3].count").value(1))
                .andExpect(jsonPath("$.bandCounts[5].band").value("long"))
                .andExpect(jsonPath("$.bandCounts[5].count").value(1));
    }

    @Test
    void combinesHskLengthAndPaginationFiltersWithoutLeakingAnswers() throws Exception {
        mvc.perform(get("/api/lessons?hskLevel=1&size=1&page=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].id").value("HSK3_L1_TEST_Q02_T01"))
                .andExpect(jsonPath("$.items[0].hskLevel").value(1))
                .andExpect(jsonPath("$.items[0].hskVersion").value("3.0"))
                .andExpect(jsonPath("$.items[0].transcript").doesNotExist())
                .andExpect(jsonPath("$.items[0].pinyin").doesNotExist());
        mvc.perform(get("/api/lessons?hskLevel=2&band=long"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value("HSK3_L2_TEST_Q04_T01"));
        mvc.perform(get("/api/lessons?hskLevel=1&band=long"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(get("/api/lessons"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void rejectsUnsupportedLevelsAndHidesPendingAndRemovedIds() throws Exception {
        for (String level : new String[]{"", "0", "3", "-1", "text", "1.0"}) {
            mvc.perform(get("/api/lessons?hskLevel=" + level)).andExpect(status().isBadRequest());
        }
        for (String suffix : new String[]{"", "/answer", "/audio"}) {
            mvc.perform(get("/api/lessons/HSK3_L2_TEST_Q05_T01" + suffix)).andExpect(status().isNotFound());
            mvc.perform(get("/api/lessons/BZNSYP000001" + suffix)).andExpect(status().isNotFound());
        }
    }
}
