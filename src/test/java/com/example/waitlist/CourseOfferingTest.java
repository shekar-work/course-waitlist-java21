package com.example.waitlist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CourseOfferingTest {

    private InMemoryLearnerDirectory dir;

    @BeforeEach
    void setUp() {
        dir = new InMemoryLearnerDirectory();
    }

    private CourseOffering offering(int capacity, String... learners) {
        for (String l : learners) {
            dir.register(l, List.of("CS100"));
        }
        return new CourseOffering("CS101", capacity, Set.of("CS100"), dir);
    }

    private static void assertInvariants(CourseOffering c) {
        Snapshot s = c.snapshot();
        assertTrue(s.enrolled().size() <= s.capacity(), "over capacity");
        assertEquals(s.enrolled().size(), new HashSet<>(s.enrolled()).size(), "duplicate in enrolled");
        assertEquals(s.waitlist().size(), new HashSet<>(s.waitlist()).size(), "duplicate in waitlist");
        Set<String> both = new HashSet<>(s.enrolled());
        both.retainAll(s.waitlist());
        assertTrue(both.isEmpty(), "learner in both lists");
    }

    // ---------------------------------------------------------------- capacity

    @Test
    void enrollsWhenCapacityAvailable() {
        CourseOffering c = offering(2, "a");
        Result r = c.enroll("a");
        assertEquals(Status.ENROLLED, r.status());
        assertTrue(r.ok());
        assertEquals(List.of("a"), c.snapshot().enrolled());
    }

    @Test
    void waitlistsEligibleLearnerWhenFull() {
        CourseOffering c = offering(1, "a", "b");
        c.enroll("a");
        Result r = c.enroll("b");
        assertEquals(Status.WAITLISTED, r.status());
        assertEquals(List.of("a"), c.snapshot().enrolled());
        assertEquals(List.of("b"), c.snapshot().waitlist());
        assertInvariants(c);
    }

    @Test
    void rejectsUnknownAndBlankLearners() {
        CourseOffering c = offering(2);
        assertEquals(Status.UNKNOWN_LEARNER, c.enroll("ghost").status());
        for (String bad : new String[] {null, "", "   "}) {
            assertEquals(Status.INVALID_REQUEST, c.enroll(bad).status());
            assertEquals(Status.INVALID_REQUEST, c.drop(bad).status());
        }
        assertTrue(c.snapshot().enrolled().isEmpty());
    }

    @Test
    void rejectsInvalidConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new CourseOffering("X", 0, Set.of(), dir));
        assertThrows(IllegalArgumentException.class, () -> new CourseOffering(" ", 1, Set.of(), dir));
        assertThrows(NullPointerException.class, () -> new CourseOffering("X", 1, null, dir));
    }

    // -------------------------------------------------------------- duplicates

    @Test
    void duplicateEnrollCreatesNoSecondRecord() {
        CourseOffering c = offering(2, "a");
        c.enroll("a");
        assertEquals(Status.ALREADY_ENROLLED, c.enroll("a").status());
        assertEquals(List.of("a"), c.snapshot().enrolled());
    }

    @Test
    void duplicateWaitlistRequestKeepsPosition() {
        CourseOffering c = offering(1, "a", "b", "c");
        c.enroll("a");
        c.enroll("b");
        c.enroll("c");
        assertEquals(Status.ALREADY_WAITLISTED, c.enroll("b").status());
        assertEquals(List.of("b", "c"), c.snapshot().waitlist());
    }

    // --------------------------------------------------------------- promotion

    @Test
    void promotesInFifoOrder() {
        CourseOffering c = offering(1, "a", "b", "c", "d");
        for (String l : List.of("a", "b", "c", "d")) {
            c.enroll(l);
        }
        Result r = c.drop("a");
        assertEquals(Status.DROPPED, r.status());
        assertEquals("b", r.promotedLearnerId());
        assertEquals(List.of("b"), c.snapshot().enrolled());
        assertEquals(List.of("c", "d"), c.snapshot().waitlist());
        assertEquals("c", c.drop("b").promotedLearnerId());
        assertInvariants(c);
    }

    @Test
    void dropWithEmptyWaitlistJustFreesSeat() {
        CourseOffering c = offering(2, "a");
        c.enroll("a");
        Result r = c.drop("a");
        assertNull(r.promotedLearnerId());
        assertTrue(r.promoted().isEmpty());
        assertEquals(2, c.snapshot().openSeats());
    }

    @Test
    void leavingWaitlistFreesNoSeat() {
        CourseOffering c = offering(1, "a", "b");
        c.enroll("a");
        c.enroll("b");
        assertEquals(Status.LEFT_WAITLIST, c.drop("b").status());
        assertEquals(List.of("a"), c.snapshot().enrolled());
        assertTrue(c.snapshot().waitlist().isEmpty());
    }

    // ----------------------------------------------------------- prerequisites

    @Test
    void ineligibleLearnerIsNeitherEnrolledNorWaitlisted() {
        CourseOffering c = offering(2, "a");
        dir.register("nope", List.of());
        Result r = c.enroll("nope");
        assertEquals(Status.INELIGIBLE, r.status());
        assertTrue(r.message().contains("CS100"));
        assertFalse(r.ok());
        assertTrue(c.snapshot().enrolled().isEmpty());
        assertTrue(c.snapshot().waitlist().isEmpty());
    }

    @Test
    void ineligibleLearnerRejectedEvenWhenFull() {
        CourseOffering c = offering(1, "a");
        c.enroll("a");
        dir.register("nope", List.of());
        assertEquals(Status.INELIGIBLE, c.enroll("nope").status());
        assertTrue(c.snapshot().waitlist().isEmpty());
    }

    @Test
    void allPrerequisitesAreRequired() {
        dir.register("half", List.of("A"));
        dir.register("full", List.of("A", "B"));
        CourseOffering c = new CourseOffering("CS201", 5, Set.of("A", "B"), dir);
        assertEquals(Status.INELIGIBLE, c.enroll("half").status());
        assertEquals(Status.ENROLLED, c.enroll("full").status());
    }

    @Test
    void skipButRetainPolicyAtPromotion() {
        CourseOffering c = offering(1, "a", "b", "c");
        c.enroll("a");
        c.enroll("b");
        c.enroll("c");                                   // waitlist [b, c]
        dir.revokeCompletion("b", "CS100");              // b loses eligibility while waiting
        Result r = c.drop("a");
        assertEquals("c", r.promotedLearnerId());        // b skipped
        assertEquals(List.of("c"), c.snapshot().enrolled());
        assertEquals(List.of("b"), c.snapshot().waitlist()); // ...but retained

        dir.recordCompletion("b", "CS100");              // b eligible again
        assertEquals(List.of("b"), c.snapshot().waitlist());
        c.drop("c");
        assertEquals(List.of("b"), c.snapshot().enrolled());
    }

    @Test
    void reevaluatePromotesRetainedLearnerIntoOpenSeat() {
        CourseOffering c = offering(1, "a", "b");
        c.enroll("a");
        c.enroll("b");
        dir.revokeCompletion("b", "CS100");
        c.drop("a");                                     // nobody eligible: seat stays open
        assertTrue(c.snapshot().enrolled().isEmpty());
        assertEquals(List.of("b"), c.snapshot().waitlist());

        dir.recordCompletion("b", "CS100");
        assertEquals(List.of("b"), c.reevaluateWaitlist());
        assertEquals(List.of("b"), c.snapshot().enrolled());
    }

    // -------------------------------------------------------------------- drop

    @Test
    void repeatedDropIsClearAndHarmless() {
        CourseOffering c = offering(1, "a", "b");
        c.enroll("a");
        c.enroll("b");
        assertEquals(Status.DROPPED, c.drop("a").status());
        Snapshot before = c.snapshot();
        Result r = c.drop("a");
        assertEquals(Status.NOT_ENROLLED, r.status());
        assertFalse(r.ok());
        assertEquals(before, c.snapshot());              // b not promoted twice, nothing changed
    }

    @Test
    void dropOfUnknownLearnerChangesNothing() {
        CourseOffering c = offering(1, "a");
        c.enroll("a");
        Snapshot before = c.snapshot();
        assertEquals(Status.NOT_ENROLLED, c.drop("ghost").status());
        assertEquals(before, c.snapshot());
    }

    @Test
    void learnerIdsAreTrimmed() {
        CourseOffering c = offering(2, "a");
        assertEquals(Status.ENROLLED, c.enroll("  a ").status());
        assertEquals(Status.ALREADY_ENROLLED, c.enroll("a").status());
    }
}
