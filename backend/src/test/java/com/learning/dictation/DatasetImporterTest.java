package com.learning.dictation;

import com.learning.dictation.repository.LessonRepository;
import com.learning.dictation.service.DatasetImporter;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;

class DatasetImporterTest {
    @TempDir Path directory;

    private DatasetImporter importer(int level, String version, String hash) throws Exception {
        Files.createDirectories(directory.resolve("audio"));
        Files.write(directory.resolve("audio/HSK3_L1_TEST_Q01_T01.wav"), new byte[]{1, 2, 3});
        Files.writeString(directory.resolve("lessons.json"), """
            {"lesson_count":1,"lessons":[{"id":"HSK3_L1_TEST_Q01_T01",
             "hsk_level":%d,"hsk_version":"%s","audio_url":"audio/HSK3_L1_TEST_Q01_T01.wav",
             "audio":{"sha256":"%s"}}]}
            """.formatted(level, version, hash));
        return new DatasetImporter(mock(LessonRepository.class), new ObjectMapper(), directory.toString(), true);
    }

    @Test void rejectsAudioWhoseBytesDifferFromMetadata() throws Exception {
        DatasetImporter importer = importer(1, "3.0", "0".repeat(64));
        assertThatThrownBy(() -> importer.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("checksum mismatch");
    }

    @Test void rejectsUnsupportedVersionAndLevelOrIdMismatch() throws Exception {
        for (int level : new int[]{0, 2, 3}) {
            DatasetImporter importer = importer(level, "3.0", "");
            assertThatThrownBy(() -> importer.run(new DefaultApplicationArguments()))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("Invalid dataset");
        }
        DatasetImporter importer = importer(1, "2.0", "");
        assertThatThrownBy(() -> importer.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Invalid dataset");
    }

    @Test void disabledImportDoesNotReadFilesOrWriteTheRepository() throws Exception {
        LessonRepository lessons = mock(LessonRepository.class);
        new DatasetImporter(lessons, new ObjectMapper(), directory.resolve("missing").toString(), false)
                .run(new DefaultApplicationArguments());
        verifyNoInteractions(lessons);
    }

    @Test void rejectsWrongCountBeforeReadingAudio() throws Exception {
        Files.writeString(directory.resolve("lessons.json"), "{\"lesson_count\":1,\"lessons\":[]}");
        DatasetImporter importer = new DatasetImporter(mock(LessonRepository.class), new ObjectMapper(), directory.toString(), true);
        assertThatThrownBy(() -> importer.run(new DefaultApplicationArguments())).isInstanceOf(IllegalStateException.class)
                .hasMessage("Dataset lesson count mismatch");
    }

    @Test void verifiesAudioAgainBeforeSkippingExistingIds() throws Exception {
        Path source = TestDataset.create("existing-import-");
        LessonRepository lessons = mock(LessonRepository.class);
        when(lessons.existsById(anyString())).thenReturn(true);
        DatasetImporter importer = new DatasetImporter(lessons, new ObjectMapper(), source.toString(), true);
        importer.run(new DefaultApplicationArguments());
        verify(lessons, never()).save(any());
        Files.write(source.resolve("audio/" + TestDataset.VISIBLE_ID + ".wav"), new byte[]{1});
        assertThatThrownBy(() -> importer.run(new DefaultApplicationArguments())).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("checksum mismatch");
    }
}
