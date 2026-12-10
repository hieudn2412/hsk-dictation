package com.learning.dictation.service;

/** Who a practice attempt belongs to: always a guest key, plus the account id once signed in. */
public record PracticeOwner(String guestKey, String userId) {
    public PracticeOwner {
        if (guestKey == null || guestKey.isBlank()) throw new IllegalArgumentException("guestKey is required");
    }

    public static PracticeOwner guest(String guestKey) {
        return new PracticeOwner(guestKey, null);
    }

    public boolean signedIn() {
        return userId != null;
    }
}
