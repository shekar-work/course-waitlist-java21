# Course Waitlist (Java) – enrollment / drop / FIFO promotion for one offering

Java 17+, Maven, JUnit 5. In-memory store (no starter project was supplied, so this is the brief's
minimal-service fallback). No frameworks.

## Layout
```
pom.xml
src/main/java/com/example/waitlist/
  CourseOffering.java          core service (all business rules, one lock)
  LearnerDirectory.java        port to the transcript/identity system (out of scope)
  InMemoryLearnerDirectory.java  demo/test implementation
  Status.java  Result.java  Snapshot.java   result / state types
  Main.java                    REPL demo
src/test/java/com/example/waitlist/
  CourseOfferingTest.java            17 functional tests
  CourseOfferingConcurrencyTest.java  3 concurrency tests
docs/  DESIGN.md  AI_USE_RECORD.md  LIMITATIONS.md  test_output.txt  cli_demo_output.txt
```

## Build, test, run
```bash
mvn test                                   # run all tests
mvn -q compile exec:java -Dexec.mainClass=com.example.waitlist.Main   # needs exec plugin (auto-resolved)
# or without exec plugin:
mvn -q package -DskipTests && java -cp target/classes com.example.waitlist.Main
```
Demo script:
`printf 'register a CS100\nenroll a\nstatus\n' | java -cp target/classes com.example.waitlist.Main`

## Usage
```java
var dir = new InMemoryLearnerDirectory();
dir.register("a", List.of("CS100"));
var course = new CourseOffering("CS101", 2, Set.of("CS100"), dir);
Result r = course.enroll("a");     // r.status(), r.message(), r.promotedLearnerId()
course.drop("a");                  // promotes earliest ELIGIBLE waitlisted learner
dir.recordCompletion("b", "CS100");
course.reevaluateWaitlist();       // call after transcript changes
course.snapshot();                 // consistent immutable view
```

## Verification note
In the sandbox where this was produced Maven and JUnit were not available (no network), so the tests were
compiled and executed with the JDK compiler plus a minimal stand-in for the few JUnit 5 APIs used
(`@Test`, `@BeforeEach`, `assertEquals/True/False/Null/Throws`). Result: 20 run, 0 failures
(`docs/test_output.txt`). **Please run `mvn test` on your machine to confirm with real JUnit.**
