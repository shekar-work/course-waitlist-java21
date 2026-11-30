package com.example.waitlist;

import java.util.Optional;
import java.util.Set;

/**
 * Port to the (out-of-scope) identity / transcript system.
 * Returns empty if the learner does not exist.
 */
public interface LearnerDirectory {
    Optional<Set<String>> completedCourses(String learnerId);
}
