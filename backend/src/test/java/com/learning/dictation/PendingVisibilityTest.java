package com.learning.dictation;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static com.learning.dictation.TestDataset.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:pending-visible", "spring.jpa.hibernate.ddl-auto=create-drop", "app.include-pending=true"})
@AutoConfigureMockMvc
class PendingVisibilityTest {
    private final MockMvc mvc;

    @Autowired PendingVisibilityTest(MockMvc mvc) { this.mvc = mvc; }

    @DynamicPropertySource static void fixture(DynamicPropertyRegistry properties) throws Exception {
        Path directory = TestDataset.create("pending-visible-");
        properties.add("app.dataset-directory", directory::toString);
    }

    @Test void includesPendingInCatalogBrowseDetailAndSubmissionWhenConfigured() throws Exception {
        mvc.perform(get("/api/catalog")).andExpect(status().isOk()).andExpect(jsonPath("$.totalLessons").value(3))
                .andExpect(jsonPath("$.includePending").value(true)).andExpect(jsonPath("$.hskLevels[0].count").value(1))
                .andExpect(jsonPath("$.hskLevels[1].count").value(2));
        mvc.perform(get("/api/lessons?hskLevel=2")).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/lessons/" + PENDING_ID)).andExpect(status().isOk());
        mvc.perform(post("/api/lessons/" + PENDING_ID + "/attempts").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answer\":\"我今天去学校\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.grading.correct").value(true));
    }
}
