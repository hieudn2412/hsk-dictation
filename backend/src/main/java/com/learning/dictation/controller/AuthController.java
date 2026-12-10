package com.learning.dictation.controller;

import com.learning.dictation.dto.request.LoginRequest;
import com.learning.dictation.dto.request.RegisterRequest;
import com.learning.dictation.dto.response.SessionResponse;
import com.learning.dictation.dto.response.UserResponse;
import com.learning.dictation.security.AccountPrincipal;
import com.learning.dictation.security.LoginSessions;
import com.learning.dictation.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Sign-up and e-mail/password sign-in. Sign-out is POST /api/auth/logout (Spring Security logout filter). */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AccountService accounts;
    private final AuthenticationManager authenticationManager;
    private final LoginSessions sessions;
    private final ObjectProvider<ClientRegistrationRepository> google;

    @GetMapping("/me")
    public ResponseEntity<SessionResponse> me(Authentication authentication) {
        UserResponse user = accounts.find(AccountPrincipal.idOf(authentication)).orElse(null);
        return ResponseEntity.ok(new SessionResponse(user, google.getIfAvailable() != null));
    }

    @PostMapping("/register")
    public ResponseEntity<SessionResponse> register(@Valid @RequestBody RegisterRequest body,
                                                    HttpServletRequest request, HttpServletResponse response) {
        accounts.register(body.getEmail(), body.getPassword(), body.getDisplayName());
        return signIn(body.getEmail(), body.getPassword(), request, response);
    }

    @PostMapping("/login")
    public ResponseEntity<SessionResponse> login(@Valid @RequestBody LoginRequest body,
                                                 HttpServletRequest request, HttpServletResponse response) {
        return signIn(body.getEmail(), body.getPassword(), request, response);
    }

    private ResponseEntity<SessionResponse> signIn(String email, String password,
                                                   HttpServletRequest request, HttpServletResponse response) {
        if (!AccountService.passwordFits(password)) {
            throw new BadCredentialsException("Password longer than BCrypt input");
        }
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(AccountService.normalizeEmail(email), password));
        sessions.signIn(authentication, request, response);
        UserResponse user = accounts.find(AccountPrincipal.idOf(authentication)).orElseThrow();
        return ResponseEntity.ok(new SessionResponse(user, google.getIfAvailable() != null));
    }
}
