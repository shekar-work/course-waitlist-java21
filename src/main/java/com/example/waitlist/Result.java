package com.example.waitlist;

import java.util.Optional;

/**
 * Result of enroll/drop.
 *
 * @param promotedLearnerId learner promoted from the waitlist as a side effect of this
 *                          operation, or {@code null} if nobody was promoted
 */
public record Result(Status status, String message, String promotedLearnerId) {

    public static Result of(Status status, String message) {
        return new Result(status, message, null);
    }

    public boolean ok() {
        return status.isSuccess();
    }

    public Optional<String> promoted() {
        return Optional.ofNullable(promotedLearnerId);
    }
}
