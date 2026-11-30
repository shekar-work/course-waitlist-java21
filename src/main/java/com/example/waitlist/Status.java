package com.example.waitlist;

/** Outcome codes for every operation. Failures never mutate state. */
public enum Status {
    // success
    ENROLLED(true),
    WAITLISTED(true),
    DROPPED(true),
    LEFT_WAITLIST(true),
    // rejected
    ALREADY_ENROLLED(false),
    ALREADY_WAITLISTED(false),
    INELIGIBLE(false),
    NOT_ENROLLED(false),
    UNKNOWN_LEARNER(false),
    INVALID_REQUEST(false);

    private final boolean success;

    Status(boolean success) {
        this.success = success;
    }

    public boolean isSuccess() {
        return success;
    }
}
