package com.learning.dictation.security;

import com.learning.dictation.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.util.StringUtils;

/**
 * Session-cookie security for the SPA. Every page stays public (guests can practise); sign-in only decides
 * who owns the practice history. State-changing requests require the XSRF-TOKEN cookie echoed as a header.
 */
@Configuration
public class SecurityConfig {
    static final String GOOGLE_ID = "app.google.client-id";
    static final String GOOGLE_SECRET = "app.google.client-secret";

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new DelegatingSecurityContextRepository(new RequestAttributeSecurityContextRepository(),
                new HttpSessionSecurityContextRepository());
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
        return repository;
    }

    @Bean
    @SuppressWarnings("deprecation") // setters are the form available across Spring Security 6.x
    AuthenticationManager authenticationManager(AccountUserDetailsService users, PasswordEncoder passwords) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(users);
        provider.setPasswordEncoder(passwords);
        return new ProviderManager(provider);
    }

    @Bean
    @Conditional(GoogleConfigured.class)
    ClientRegistrationRepository clientRegistrationRepository(@Value("${" + GOOGLE_ID + "}") String clientId,
                                                              @Value("${" + GOOGLE_SECRET + "}") String clientSecret) {
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(clientId).clientSecret(clientSecret).scope("openid", "profile", "email").build());
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contexts,
                                            CsrfTokenRepository csrfTokens, AccountService accounts,
                                            LoginSessions sessions,
                                            ObjectProvider<ClientRegistrationRepository> google) throws Exception {
        http.cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens).csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
                .addFilterAfter(new CsrfCookieFilter(csrfTokens), BasicAuthenticationFilter.class)
                .securityContext(context -> context.securityContextRepository(contexts))
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                // Keep the previous caching behaviour for audio (ETag + byte ranges) instead of forcing no-store.
                .headers(headers -> headers.cacheControl(cache -> cache.disable()))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler(SecurityConfig::forbidden))
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)));
        if (google.getIfAvailable() != null) {
            http.oauth2Login(login -> login.loginPage("/")
                    .userInfoEndpoint(info -> info.oidcUserService(new GoogleOidcUserService(accounts)))
                    .successHandler((request, response, authentication) -> {
                        sessions.claimGuestHistory(authentication, request);
                        response.sendRedirect("/");
                    })
                    .failureHandler((request, response, failure) -> response.sendRedirect("/?auth_error=google")));
        }
        return http.build();
    }

    /** Missing or stale CSRF token: answer in the same JSON shape as other API errors. */
    static void forbidden(HttpServletRequest request, HttpServletResponse response, AccessDeniedException denied)
            throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"Phiên làm việc đã hết hạn. Hãy tải lại trang rồi thử lại.\"}");
    }

    static boolean googleConfigured(org.springframework.core.env.Environment environment) {
        return StringUtils.hasText(environment.getProperty(GOOGLE_ID))
                && StringUtils.hasText(environment.getProperty(GOOGLE_SECRET));
    }

    static class GoogleConfigured implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return googleConfigured(context.getEnvironment());
        }
    }
}
