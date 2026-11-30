package com.example.waitlist;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Enrollment, drop and FIFO waitlist promotion for ONE course offering.
 *
 * <h2>Policy</h2>
 * <ul>
 *   <li>Eligible = learner has completed ALL prerequisites.</li>
 *   <li>Ineligible learners are rejected on enroll: never enrolled, never waitlisted.</li>
 *   <li>If a waitlisted learner is ineligible when a seat opens, they are SKIPPED BUT
 *       RETAINED: they keep their queue position; the next eligible learner is promoted.</li>
 * </ul>
 *
 * <h2>Concurrency</h2>
 * Every public method runs inside one {@link ReentrantLock}, so check-then-act sequences
 * (capacity check, duplicate check, promotion) are atomic.
 *
 * <h2>Invariants</h2>
 * <ol>
 *   <li>enrolled.size() &lt;= capacity</li>
 *   <li>a learner is in at most one of {enrolled, waitlist}, at most once</li>
 *   <li>if a seat is open, no eligible learner is waitlisted (no stranded seat)</li>
 * </ol>
 */
public final class CourseOffering {

    private final String courseId;
    private final int capacity;
    private final Set<String> prerequisites;
    private final LearnerDirectory directory;

    // LinkedHashSet: O(1) membership + insertion order (== FIFO order).
    private final Set<String> enrolled = new LinkedHashSet<>();
    private final Set<String> waitlist = new LinkedHashSet<>();
    private final ReentrantLock lock = new ReentrantLock();

    public CourseOffering(String courseId, int capacity, Set<String> prerequisites, LearnerDirectory directory) {
        if (courseId == null || courseId.isBlank()) {
            throw new IllegalArgumentException("courseId must not be blank");
        }
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1");
        }
        this.courseId = courseId;
        this.capacity = capacity;
        this.prerequisites = Set.copyOf(Objects.requireNonNull(prerequisites, "prerequisites"));
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    // ------------------------------------------------------------------ actions

    public Result enroll(String learnerId) {
        if (isBlank(learnerId)) {
            return invalidId();
        }
        final String id = learnerId.trim();
        lock.lock();
        try {
            Optional<Set<String>> completed = directory.completedCourses(id);
            if (completed.isEmpty()) {
                return Result.of(Status.UNKNOWN_LEARNER, "unknown learner '" + id + "'");
            }
            if (enrolled.contains(id)) {
                return Result.of(Status.ALREADY_ENROLLED, id + " is already enrolled");
            }
            if (waitlist.contains(id)) {
                return Result.of(Status.ALREADY_WAITLISTED,
                        id + " is already waitlisted at position " + position(id));
            }
            Set<String> missing = missingPrerequisites(completed.get());
            if (!missing.isEmpty()) {
                return Result.of(Status.INELIGIBLE, "missing prerequisites: " + String.join(", ", missing));
            }
            if (enrolled.size() < capacity) {
                enrolled.add(id);
                return Result.of(Status.ENROLLED, id + " enrolled");
            }
            waitlist.add(id);
            return Result.of(Status.WAITLISTED,
                    "course full; " + id + " waitlisted at position " + position(id));
        } finally {
            lock.unlock();
        }
    }

    public Result drop(String learnerId) {
        if (isBlank(learnerId)) {
            return invalidId();
        }
        final String id = learnerId.trim();
        lock.lock();
        try {
            if (enrolled.remove(id)) {
                List<String> promoted = fillOpenSeats();
                String first = promoted.isEmpty() ? null : promoted.get(0);
                String msg = id + " dropped" + (first == null ? "" : "; " + first + " promoted from waitlist");
                return new Result(Status.DROPPED, msg, first);
            }
            if (waitlist.remove(id)) {
                return Result.of(Status.LEFT_WAITLIST, id + " removed from waitlist");
            }
            return Result.of(Status.NOT_ENROLLED, id + " is not enrolled or waitlisted");
        } finally {
            lock.unlock();
        }
    }

    /**
     * Call after a learner's transcript changes. Promotes retained (previously ineligible)
     * learners into any open seats, in FIFO order. Returns the learners promoted.
     */
    public List<String> reevaluateWaitlist() {
        lock.lock();
        try {
            return fillOpenSeats();
        } finally {
            lock.unlock();
        }
    }

    // --------------------------------------------------------------- inspection

    public Snapshot snapshot() {
        lock.lock();
        try {
            return new Snapshot(courseId, capacity, new ArrayList<>(enrolled), new ArrayList<>(waitlist));
        } finally {
            lock.unlock();
        }
    }

    public String courseId() {
        return courseId;
    }

    public int capacity() {
        return capacity;
    }

    public Set<String> prerequisites() {
        return prerequisites;
    }

    // ----------------------------------------------------------------- internal
    // Helpers below require the caller to hold `lock`.

    private List<String> fillOpenSeats() {
        List<String> promoted = new ArrayList<>();
        while (enrolled.size() < capacity) {
            String next = null;
            for (String candidate : waitlist) {               // front-to-back = FIFO
                if (isEligible(candidate)) {
                    next = candidate;
                    break;
                }                                             // ineligible: skip, keep position
            }
            if (next == null) {
                break;
            }
            waitlist.remove(next);
            enrolled.add(next);
            promoted.add(next);
        }
        return promoted;
    }

    private boolean isEligible(String learnerId) {
        return directory.completedCourses(learnerId)
                .map(done -> missingPrerequisites(done).isEmpty())
                .orElse(false);
    }

    private Set<String> missingPrerequisites(Set<String> completed) {
        Set<String> missing = new TreeSet<>(prerequisites);
        missing.removeAll(completed);
        return missing;
    }

    private int position(String learnerId) {
        int i = 1;
        for (String id : waitlist) {
            if (id.equals(learnerId)) {
                return i;
            }
            i++;
        }
        return -1;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static Result invalidId() {
        return Result.of(Status.INVALID_REQUEST, "learnerId must not be blank");
    }
}
