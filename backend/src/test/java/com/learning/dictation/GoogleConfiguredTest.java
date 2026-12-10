package com.learning.dictation;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:google-test", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.google.client-id=test-client-id", "app.google.client-secret=test-secret"})
@AutoConfigureMockMvc
class GoogleConfiguredTest {
    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void fixture(DynamicPropertyRegistry properties) throws Exception {
        Path directory = TestDataset.create("google-");
        properties.add("app.dataset-directory", directory::toString);
    }

    @Test void advertisesGoogleAndStartsTheAuthorizationCodeFlow() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(jsonPath("$.googleEnabled").value(true));
        mvc.perform(get("/oauth2/authorization/google").header("Host", "localhost:5173"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", allOf(
                        startsWith("https://accounts.google.com/o/oauth2/v2/auth"),
                        containsString("client_id=test-client-id"),
                        containsString("scope=openid%20profile%20email"),
                        containsString("redirect_uri="),
                        containsString("/login/oauth2/code/google"))));
    }
}
