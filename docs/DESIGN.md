# Design Specification – Course Waitlist (Java)

## 1. Service boundary
`CourseOffering` owns the roster and waitlist of **one** offering. It depends on one port,
`LearnerDirectory` (`Optional<Set<String>> completedCourses(id)`), which stands in for the transcript /
identity system. Out of scope: catalog, payments, UI, multi-term, real DB, notifications.

```
caller ──enroll/drop/reevaluateWaitlist/snapshot──▶ CourseOffering ──completedCourses──▶ LearnerDirectory
                                                     (lock, roster, waitlist)
```

## 2. Data / API design
| Type | Purpose |
|---|---|
| `CourseOffering(courseId, capacity ≥ 1, prerequisites, directory)` | service; constructor validates args |
| `LinkedHashSet<String> enrolled / waitlist` | O(1) membership + insertion order = FIFO |
| `Result(status, message, promotedLearnerId)` | outcome of enroll/drop; `ok()` for success |
| `Status` | ENROLLED, WAITLISTED, DROPPED, LEFT_WAITLIST (success); ALREADY_ENROLLED, ALREADY_WAITLISTED, INELIGIBLE, NOT_ENROLLED, UNKNOWN_LEARNER, INVALID_REQUEST (rejected) |
| `Snapshot` | immutable consistent copy of state (`openSeats()` derived) |

Expected business outcomes are returned as `Result`s; exceptions are reserved for programmer errors
(bad constructor arguments, unknown learner in the test directory helper).

## 3. Invariants (asserted by `assertInvariants` in tests)
1. `enrolled.size() ≤ capacity`.
2. A learner appears at most once in each collection and never in both.
3. Only learners eligible at join time are ever enrolled or waitlisted.
4. **No stranded seat:** after any `drop` or `reevaluateWaitlist`, if a seat is open then no eligible learner is
   waitlisted.
5. Every non-success `Result` leaves state unchanged.

## 4. Assumptions (prerequisite and waitlist policy)
- **Eligibility:** learner has completed *all* prerequisites (empty set ⇒ everyone eligible).
- **Enroll time:** ineligible ⇒ `INELIGIBLE`; not enrolled and **not waitlisted**, even if the course is full.
- **Promotion time – skip-but-retain:** if a waitlisted learner is ineligible when a seat opens (e.g. their
  record changed after joining), they are skipped, **keep their queue position**, and the next eligible
  learner is promoted. They are re-evaluated on every later opening and on `reevaluateWaitlist()`.
  Rationale: a transcript change may be temporary/corrected; deleting their place silently would be
  surprising, and FIFO order among eligible learners is preserved.
- Dropping a waitlisted learner removes them from the queue (`LEFT_WAITLIST`), freeing no seat.
- IDs are trimmed; null/blank ⇒ `INVALID_REQUEST`; unknown to directory ⇒ `UNKNOWN_LEARNER`.

## 5. Promotion rule
On dropping an enrolled learner: remove them, then `fillOpenSeats()` scans the waitlist front-to-back,
promotes the first eligible learner, and repeats while seats remain and eligible learners exist. A repeated
drop returns `NOT_ENROLLED` and changes nothing, so a seat is never freed or filled twice.
`reevaluateWaitlist()` runs the same routine (used after a transcript update).

## 6. Concurrency
One `ReentrantLock` per offering guards every public method; each operation (validate → mutate → promote)
is a single critical section, so oversell, duplicate records and double promotion cannot occur.
`snapshot()` also takes the lock so readers see a consistent state. Lock is always released in `finally`.
Eligibility checks call the directory while holding the lock; the directory must therefore be fast and must
not call back into the offering (deadlock/latency risk – see limitations).

Tests: 60 threads enroll into 10 seats → exactly 10 enrolled, 50 waitlisted, no duplicates; 30 simultaneous
duplicate requests → one record; duplicate concurrent drops → exactly one promotion per seat, FIFO order.

## 7. Persistence (if added later)
One DB transaction per operation, `SELECT … FOR UPDATE` on the offering row, unique key
`(offering_id, learner_id)`, and a monotonically increasing `queued_seq` for FIFO ordering.

## 8. Tradeoffs
- Global per-offering lock: simple and obviously correct; limits throughput (fine for one offering).
- Linear scan for first eligible waitlisted learner: O(n), acceptable at this scale.
- Directory consulted at decision time rather than caching eligibility, so rules always use current data.
