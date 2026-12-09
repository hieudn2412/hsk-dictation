package com.learning.dictation;

import static com.learning.dictation.TestDataset.*;
import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.learning.dictation.repository.LessonRepository;
import com.learning.dictation.service.DatasetImporter;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:importer-transaction", "spring.jpa.hibernate.ddl-auto=create-drop"})
class ImporterTransactionTest {
    static Path directory;
    static ObjectNode source;
    private final DatasetImporter importer;
    private final LessonRepository lessons;
    private final ObjectMapper mapper;

    @Autowired
    ImporterTransactionTest(DatasetImporter importer, LessonRepository lessons, ObjectMapper mapper) {
        this.importer = importer;
        this.lessons = lessons;
        this.mapper = mapper;
    }

    @DynamicPropertySource
    static void fixture(DynamicPropertyRegistry properties) throws Exception {
        directory = TestDataset.create("importer-transaction-");
        source = (ObjectNode) new ObjectMapper().readTree(directory.resolve("lessons.json").toFile());
        Files.writeString(directory.resolve("lessons.json"), "{\"lesson_count\":0,\"lessons\":[]}");
        properties.add("app.dataset-directory", directory::toString);
    }

    @BeforeEach void reset() { lessons.deleteAllInBatch(); }

    @Test void uncheckedChecksumFailureRollsBackEarlierRows() throws Exception {
        ObjectNode document = source.deepCopy();
        ((ObjectNode) document.at("/lessons/1/audio")).put("sha256", "0".repeat(64));
        mapper.writeValue(directory.resolve("lessons.json").toFile(), document);
        assertThatThrownBy(() -> importer.run(new DefaultApplicationArguments())).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("checksum mismatch");
        assertThat(lessons.count()).isZero();
    }

    @Test void checkedIoFailurePreservesExistingPartialCommitBehavior() throws Exception {
        mapper.writeValue(directory.resolve("lessons.json").toFile(), source);
        Path missing = directory.resolve("audio/" + SECOND_ID + ".wav");
        byte[] payload = Files.readAllBytes(missing);
        try {
            Files.delete(missing);
            assertThatThrownBy(() -> importer.run(new DefaultApplicationArguments())).isInstanceOf(NoSuchFileException.class);
            assertThat(lessons.findAll()).extracting(item -> item.getId()).containsExactly(VISIBLE_ID);
        } finally { Files.write(missing, payload); }
    }
}
