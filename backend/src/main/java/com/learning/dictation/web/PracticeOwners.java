package com.learning.dictation.web;

import com.learning.dictation.security.AccountPrincipal;
import com.learning.dictation.service.PracticeOwner;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;

/** Resolves who owns practice history for an HTTP request. */
public final class PracticeOwners {
    static final String GUEST_KEY = "tingxie.practiceKey";

    private PracticeOwners() {}

    /**
     * A key stored as a session attribute. Unlike the session id it survives the id change made at sign-in
     * (session-fixation protection), so guest attempts can be moved to the account afterwards. The first key
     * reuses the current session id so history from sessions started before this change stays visible.
     */
    public static String guestKey(HttpSession session) {
        Object key = session.getAttribute(GUEST_KEY);
        if (key instanceof String value && !value.isBlank()) return value;
        String created = session.getId();
        session.setAttribute(GUEST_KEY, created);
        return created;
    }

    public static PracticeOwner resolve(HttpSession session, Authentication authentication) {
        return new PracticeOwner(guestKey(session), AccountPrincipal.idOf(authentication));
    }
}
