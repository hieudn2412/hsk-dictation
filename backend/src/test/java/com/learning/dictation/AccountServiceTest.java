package com.learning.dictation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.learning.dictation.exception.EmailAlreadyUsedException;
import com.learning.dictation.exception.GoogleAccountRejectedException;
import com.learning.dictation.repository.UserAccountRepository;
import com.learning.dictation.service.AccountService;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:account-test", "spring.jpa.hibernate.ddl-auto=create-drop"})
class AccountServiceTest {
    @Autowired AccountService accounts;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder passwords;

    @DynamicPropertySource
    static void fixture(DynamicPropertyRegistry properties) throws Exception {
        Path directory = TestDataset.create("accounts-");
        properties.add("app.dataset-directory", directory::toString);
    }

    @Test void storesOnlyAHashAndNormalizesEmail() {
        var user = accounts.register("  Mai@Example.COM ", "matkhau123", "  ");
        assertThat(user.getEmail()).isEqualTo("mai@example.com");
        assertThat(user.getDisplayName()).isEqualTo("mai");
        var stored = users.findByEmail("mai@example.com").orElseThrow();
        assertThat(stored.getPasswordHash()).doesNotContain("matkhau123").startsWith("{bcrypt}");
        assertThat(passwords.matches("matkhau123", stored.getPasswordHash())).isTrue();
        assertThatThrownBy(() -> accounts.register("MAI@example.com", "khac12345", null)).isInstanceOf(EmailAlreadyUsedException.class);
    }

    @Test void createsGoogleOnlyAccountAndReusesItBySubject() {
        var created = accounts.signInWithGoogle("sub-new", "New.Learner@gmail.com", true, "New Learner");
        assertThat(created.getEmail()).isEqualTo("new.learner@gmail.com");
        assertThat(created.isPasswordLogin()).isFalse();
        assertThat(created.isGoogleLinked()).isTrue();
        // Same subject → same account, even if Google later reports another address.
        var again = accounts.signInWithGoogle("sub-new", "renamed@gmail.com", true, "Renamed");
        assertThat(again.getId()).isEqualTo(created.getId());
        assertThatThrownBy(() -> accounts.register("new.learner@gmail.com", "matkhau123", null))
                .isInstanceOf(EmailAlreadyUsedException.class);
    }

    @Test void autoLinksVerifiedGoogleEmailAndRevokesThePasswordOfAnUnverifiedAccount() {
        var local = accounts.register("owner@example.com", "matkhau123", "Owner");
        assertThat(local.isPasswordLogin()).isTrue();
        var linked = accounts.signInWithGoogle("sub-owner", "OWNER@example.com", true, "Owner G");
        assertThat(linked.getId()).isEqualTo(local.getId());
        assertThat(linked.isGoogleLinked()).isTrue();
        // Whoever registered the address first never proved they own it, so that password stops working.
        assertThat(linked.isPasswordLogin()).isFalse();
        assertThat(linked.getDisplayName()).isEqualTo("Owner");
    }

    @Test void rejectsUnverifiedOrMissingGoogleIdentityWithoutCreatingAccounts() {
        long before = users.count();
        assertThatThrownBy(() -> accounts.signInWithGoogle("sub-x", "x@example.com", false, "X"))
                .isInstanceOf(GoogleAccountRejectedException.class);
        assertThatThrownBy(() -> accounts.signInWithGoogle("sub-y", null, true, "Y"))
                .isInstanceOf(GoogleAccountRejectedException.class);
        assertThatThrownBy(() -> accounts.signInWithGoogle(" ", "z@example.com", true, "Z"))
                .isInstanceOf(GoogleAccountRejectedException.class);
        assertThat(users.count()).isEqualTo(before);
    }
}
