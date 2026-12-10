package com.learning.dictation;

import static com.learning.dictation.TestDataset.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.learning.dictation.dto.response.UserResponse;
import com.learning.dictation.security.AccountOidcUser;
import com.learning.dictation.service.AccountService;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// Google is forced off so a developer's local backend/.env cannot change these expectations.
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:auth-test", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.google.client-id=", "app.google.client-secret="})
@AutoConfigureMockMvc
class AuthIntegrationTest {
    private static final String ATTEMPTS = "/api/lessons/" + VISIBLE_ID + "/attempts";
    @Autowired MockMvc mvc;
    @Autowired AccountService accounts;

    @DynamicPropertySource
    static void fixture(DynamicPropertyRegistry properties) throws Exception {
        Path directory = TestDataset.create("auth-api-");
        properties.add("app.dataset-directory", directory::toString);
    }

    private ResultActions postJson(String path, MockHttpSession session, String body) throws Exception {
        return mvc.perform(post(path).with(csrf()).session(session).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions practise(MockHttpSession session) throws Exception {
        return postJson(ATTEMPTS, session, "{\"answer\":\"我今天去学校\"}").andExpect(status().isOk());
    }

    private static String credentials(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void guestsHaveNoUserAndGoogleIsOffWithoutCredentials() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isOk())
                .andExpect(jsonPath("$.user").isEmpty())
                .andExpect(jsonPath("$.googleEnabled").value(false));
        mvc.perform(get("/oauth2/authorization/google")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsStateChangingRequestsWithoutCsrfToken() throws Exception {
        mvc.perform(post(ATTEMPTS).contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"我\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Phiên làm việc đã hết hạn. Hãy tải lại trang rồi thử lại."));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(credentials("nobody@example.com", "matkhau123"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/catalog")).andExpect(status().isOk()).andExpect(cookie().exists("XSRF-TOKEN"));
    }

    @Test
    void registrationSignsInRotatesSessionAndClaimsGuestHistoryAcrossDevices() throws Exception {
        MockHttpSession browser = new MockHttpSession();
        practise(browser);
        String guestSessionId = browser.getId();

        postJson("/api/auth/register", browser,
                "{\"email\":\"Hoc.Vien@Example.com\",\"password\":\"matkhau123\",\"displayName\":\"Học viên\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("hoc.vien@example.com"))
                .andExpect(jsonPath("$.user.displayName").value("Học viên"))
                .andExpect(jsonPath("$.user.passwordLogin").value(true))
                .andExpect(jsonPath("$.user.googleLinked").value(false))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
        assertThat(browser.getId()).isNotEqualTo(guestSessionId);

        mvc.perform(get("/api/auth/me").session(browser)).andExpect(jsonPath("$.user.email").value("hoc.vien@example.com"));
        mvc.perform(get("/api/attempts").session(browser)).andExpect(jsonPath("$.totalElements").value(1));
        practise(browser);
        mvc.perform(get("/api/attempts").session(browser)).andExpect(jsonPath("$.totalElements").value(2));

        MockHttpSession phone = new MockHttpSession();
        mvc.perform(get("/api/attempts").session(phone)).andExpect(jsonPath("$.totalElements").value(0));
        postJson("/api/auth/login", phone, credentials("HOC.VIEN@example.com", "matkhau123")).andExpect(status().isOk());
        mvc.perform(get("/api/attempts").session(phone)).andExpect(jsonPath("$.totalElements").value(2));

        mvc.perform(post("/api/auth/logout").with(csrf()).session(browser)).andExpect(status().isNoContent());
        MockHttpSession afterLogout = new MockHttpSession();
        mvc.perform(get("/api/auth/me").session(afterLogout)).andExpect(jsonPath("$.user").isEmpty());
        mvc.perform(get("/api/attempts").session(afterLogout)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void accountHistoryIsIsolatedAndGuestAttemptsAreNotStolenLater() throws Exception {
        MockHttpSession first = new MockHttpSession();
        postJson("/api/auth/register", first, credentials("first@example.com", "matkhau123")).andExpect(status().isOk());
        practise(first);
        MockHttpSession second = new MockHttpSession();
        postJson("/api/auth/register", second, credentials("second@example.com", "matkhau123")).andExpect(status().isOk());
        mvc.perform(get("/api/attempts").session(second)).andExpect(jsonPath("$.totalElements").value(0));
        // A signed-in attempt is never re-claimed by another account signing in from the same browser.
        postJson("/api/auth/login", first, credentials("second@example.com", "matkhau123")).andExpect(status().isOk());
        mvc.perform(get("/api/attempts").session(first)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void accountHistoryIsCompleteAndPagedNewestFirst() throws Exception {
        MockHttpSession session = new MockHttpSession();
        postJson("/api/auth/register", session, credentials("pages@example.com", "matkhau123")).andExpect(status().isOk());
        for (int index = 0; index < 23; index++) practise(session);
        mvc.perform(get("/api/attempts").session(session))
                .andExpect(jsonPath("$.totalElements").value(23))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.items.length()").value(10));
        mvc.perform(get("/api/attempts?page=2&size=10").session(session))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.items.length()").value(3));
        mvc.perform(get("/api/attempts?page=9").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(get("/api/attempts?size=51").session(session)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Trang không hợp lệ: page ≥ 0, size từ 1 đến 50"));
    }

    @Test
    void rejectsDuplicateInvalidAndWrongCredentialsWithClearMessages() throws Exception {
        postJson("/api/auth/register", new MockHttpSession(), credentials("dup@example.com", "matkhau123")).andExpect(status().isOk());
        postJson("/api/auth/register", new MockHttpSession(), credentials("DUP@EXAMPLE.COM", "matkhau456"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("Email này đã được đăng ký"));
        postJson("/api/auth/register", new MockHttpSession(), credentials("weak@example.com", "short"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Mật khẩu cần từ 8 đến 72 ký tự"));
        postJson("/api/auth/register", new MockHttpSession(), credentials("not-an-email", "matkhau123"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Email không hợp lệ"));
        postJson("/api/auth/register", new MockHttpSession(), credentials("long@example.com", "ă".repeat(40)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Mật khẩu quá dài (tối đa 72 byte)"));
        postJson("/api/auth/register", new MockHttpSession(), "{")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Thông tin chưa hợp lệ"));
        for (String body : new String[]{credentials("dup@example.com", "sai-mat-khau"), credentials("unknown@example.com", "matkhau123")}) {
            postJson("/api/auth/login", new MockHttpSession(), body)
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Email hoặc mật khẩu không đúng"));
        }
        // Answer validation messages are unchanged by the auth error handler.
        postJson(ATTEMPTS, new MockHttpSession(), "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Câu trả lời cần từ 1 đến 256 ký tự"));
    }

    @Test
    void googleSignInPrincipalOwnsHistoryAndCannotUseARevokedPassword() throws Exception {
        accounts.register("linked@example.com", "matkhau123", null);
        UserResponse linked = accounts.signInWithGoogle("google-sub-linked", "Linked@Example.com", true, "Linked");
        assertThat(linked.isGoogleLinked()).isTrue();
        assertThat(linked.isPasswordLogin()).isFalse();
        var principal = new AccountOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")),
                new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60), Map.of("sub", "google-sub-linked")),
                null, linked.getId());
        // The same token type Spring's oauth2Login stores after a real Google sign-in.
        var google = authentication(new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google"));
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/api/auth/me").with(google))
                .andExpect(jsonPath("$.user.id").value(linked.getId()))
                .andExpect(jsonPath("$.user.googleLinked").value(true));
        mvc.perform(post(ATTEMPTS).with(google).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"我今天去学校\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/attempts").with(google)).andExpect(jsonPath("$.totalElements").value(1));
        postJson("/api/auth/login", new MockHttpSession(), credentials("linked@example.com", "matkhau123"))
                .andExpect(status().isUnauthorized());
    }
}
