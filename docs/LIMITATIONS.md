# Limitations & Follow-up Risks
- **In-memory only:** state is lost on restart; the lock is JVM-local, so it does not protect multiple instances.
- **Directory call under lock:** a slow or re-entrant remote transcript service would block/deadlock the offering.
  A real implementation should snapshot eligibility data first or use optimistic concurrency.
- **Eligibility is a string set:** no grades, equivalencies, co-requisites or waivers.
- **Silent promotion:** no notification or accept/decline window for promoted learners.
- **Skip-but-retain** can leave an ineligible learner queued indefinitely; consider expiry.
- **Concurrency tests are probabilistic**; correctness rests on the single-lock design, not on test outcomes.
- **Real Maven/JUnit run pending:** tests were verified here with a minimal JUnit stand-in (see README).
