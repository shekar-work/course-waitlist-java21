package com.example.waitlist;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Simple thread-safe directory used by the demo and the tests. */
public class InMemoryLearnerDirectory implements LearnerDirectory {

    private final Map<String, Set<String>> completed = new ConcurrentHashMap<>();

    public void register(String learnerId, Collection<String> completedCourses) {
        completed.put(learnerId, ConcurrentHashMap.newKeySet());
        completed.get(learnerId).addAll(completedCourses);
    }

    public void recordCompletion(String learnerId, String courseId) {
        requireKnown(learnerId).add(courseId);
    }

    public void revokeCompletion(String learnerId, String courseId) {
        requireKnown(learnerId).remove(courseId);
    }

    @Override
    public Optional<Set<String>> completedCourses(String learnerId) {
        Set<String> s = completed.get(learnerId);
        return s == null ? Optional.empty() : Optional.of(new HashSet<>(s));
    }

    private Set<String> requireKnown(String learnerId) {
        Set<String> s = completed.get(learnerId);
        if (s == null) {
            throw new IllegalArgumentException("unknown learner: " + learnerId);
        }
        return s;
    }
}
