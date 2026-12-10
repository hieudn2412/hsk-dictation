package com.learning.dictation.security;

import com.learning.dictation.service.AttemptService;
import com.learning.dictation.web.PracticeOwners;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/** Session bookkeeping shared by e-mail/password sign-in and Google sign-in. */
@Component
@RequiredArgsConstructor
public class LoginSessions {
    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository csrfTokens;
    private final AttemptService attempts;

    /** Stores an already verified authentication the way Spring Security's own login filters do. */
    public void signIn(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        if (request.getSession(false) != null) {
            request.changeSessionId(); // session fixation protection; attributes (guest key) are kept
        }
        SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();
        SecurityContext context = holder.createEmptyContext();
        context.setAuthentication(authentication);
        holder.setContext(context);
        contexts.saveContext(context, request, response);
        csrfTokens.saveToken(null, request, response); // rotate: a fresh token is issued on the next request
        claimGuestHistory(authentication, request);
    }

    /** Moves attempts made as a guest in this browser session onto the signed-in account. */
    public void claimGuestHistory(Authentication authentication, HttpServletRequest request) {
        String userId = AccountPrincipal.idOf(authentication);
        if (userId != null) {
            attempts.claimGuestAttempts(PracticeOwners.guestKey(request.getSession()), userId);
        }
    }
}
