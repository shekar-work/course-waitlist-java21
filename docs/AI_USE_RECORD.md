# AI Prompt & Use Record

> **TEMPLATE / SAMPLE.** These entries describe how AI was used to produce this sample. If you submit this
> project as your own, replace them with your real prompts, responses and decisions – the assessment requires
> an honest record. Never put secrets or personal data in prompts.

| # | Activity | Prompt (summary) | AI response (summary) | Decision | Informed | Verification |
|---|---|---|---|---|---|---|
| 1 | Requirements | "Extract acceptance criteria, scope limits and ambiguities from this brief; I am a Java developer." | 7 criteria; flagged skip-vs-retain ambiguity and whether ineligible users may join the waitlist. | **Accepted** list; **I decided** policy: reject at join, skip-but-retain at promotion. | DESIGN §4 | Re-read brief against list. |
| 2 | Design | "Design a minimal Java service for one offering, FIFO waitlist, thread-safe, in-memory." | Single class, LinkedHashSet roster/queue, ReentrantLock, Result objects. | **Accepted, edited:** extracted `LearnerDirectory` port and added `reevaluateWaitlist()` so retained learners can be promoted after transcript changes. | `CourseOffering`, `LearnerDirectory` | Invariant helper in tests. |
| 3 | Code review | "Review for races, lock misuse, and leaking mutable state." | Suggested immutable `Snapshot`, lock in `finally`, trim IDs. | **Accepted** all three. | `Snapshot`, `CourseOffering` | Tests: `snapshot` equality, trimming test. |
| 4 | Test design | "List edge cases: capacity, duplicates, FIFO, prerequisites, invalid/repeated drops, concurrency." | ~20 cases incl. latch-synchronised threads. | **Accepted, edited:** added skip-but-retain test; concurrent-drop test asserts FIFO order. | test classes | Ran suite (below); reasoned that removing the lock or dedupe check would break tests 'oversell' / 'duplicate'. |

## Verification evidence
```
Tests run: 20, Failures: 0
```
Full per-test output: `docs/test_output.txt`; manual walkthrough: `docs/cli_demo_output.txt`.
Executed with JDK compiler + minimal JUnit stand-in in a sandbox; **re-run with `mvn test`** locally.
