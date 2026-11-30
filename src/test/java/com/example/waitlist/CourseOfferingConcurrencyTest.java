package com.example.waitlist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class CourseOfferingConcurrencyTest {

    /** Runs all tasks as simultaneously as possible and waits for them. */
    private static void runConcurrently(List<Runnable> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (Runnable t : tasks) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                t.run();
            }));
        }
        ready.await();
        go.countDown();
        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);       // rethrows task exceptions
        }
        pool.shutdown();
    }

    private static CourseOffering setup(int capacity, int learners, InMemoryLearnerDirectory dir) {
        for (int i = 0; i < learners; i++) {
            dir.register("l" + i, List.of("CS100"));
        }
        return new CourseOffering("CS101", capacity, Set.of("CS100"), dir);
    }

    @Test
    void concurrentEnrollNeverOversells() throws Exception {
        int n = 60;
        int cap = 10;
        CourseOffering c = setup(cap, n, new InMemoryLearnerDirectory());
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String id = "l" + i;
            tasks.add(() -> c.enroll(id));
        }
        runConcurrently(tasks);
        Snapshot s = c.snapshot();
        assertEquals(cap, s.enrolled().size());
        assertEquals(n - cap, s.waitlist().size());
        Set<String> all = new HashSet<>(s.enrolled());
        all.addAll(s.waitlist());
        assertEquals(n, all.size(), "every learner appears exactly once");
    }

    @Test
    void concurrentDuplicateRequestsCreateOneRecord() throws Exception {
        CourseOffering c = setup(5, 1, new InMemoryLearnerDirectory());
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            tasks.add(() -> c.enroll("l0"));
        }
        runConcurrently(tasks);
        assertEquals(List.of("l0"), c.snapshot().enrolled());
        assertTrue(c.snapshot().waitlist().isEmpty());
    }

    @Test
    void concurrentRepeatedDropsPromoteExactlyOncePerSeatInFifoOrder() throws Exception {
        int n = 40;
        int cap = 5;
        CourseOffering c = setup(cap, n, new InMemoryLearnerDirectory());
        for (int i = 0; i < n; i++) {
            c.enroll("l" + i);                  // l0..l4 enrolled, l5..l39 waitlisted in order
        }
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < cap; i++) {
            String id = "l" + i;
            tasks.add(() -> c.drop(id));
            tasks.add(() -> c.drop(id));        // deliberate duplicate drop
        }
        runConcurrently(tasks);
        Snapshot s = c.snapshot();
        assertEquals(List.of("l5", "l6", "l7", "l8", "l9"), s.enrolled());
        assertEquals(n - 2 * cap, s.waitlist().size());
        assertEquals("l10", s.waitlist().get(0));
    }
}
