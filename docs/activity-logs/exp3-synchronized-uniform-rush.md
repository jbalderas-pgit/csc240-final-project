# Kotlin Activity Log 3: Synchronized Uniform Rushes (100 Runs + Timing)

**Date:** Dec 9

## NOTES
Use whatever helps: commands, code, errors, screenshots, links, observations, questions, diagrams, "this was weird," or things you want to remember.

Criterion 1 compile check (language claim, not a scenario requirement). Predictions:
- `synchronized(lock) { delay(1) }` → compile error. `kotlinc` has a built-in check that forbids suspension points inside `synchronized` blocks.
- `lock.withLock { delay(1) }` → compiles cleanly. `withLock` is a regular `inline` function with no compiler ban on suspension, so Criterion 1 does not protect it. If a coroutine suspends inside `withLock` and resumes on a different thread, `unlock()` can throw `IllegalMonitorStateException` at runtime.
- Plan: test both, and use `synchronized` for the actual Exp 3 and 4 runs so Criterion 1 holds.


### Plan (due Thu Dec 3)
- Question this experiment answers: Does adding synchronization eliminate overselling under real contention while still allowing different customers to win from run to run, and how long does each rush take?
- What I will implement: Add synchronization (`synchronized(lock) { ... }` or `ReentrantLock.withLock { ... }`) and run the two uniform rushes 100 times each, with a timer per rush. Collect outcomes from `ExecutorService.invokeAll()` (no shared mutable list) and assert `outcomes.size == requests.size`. Winner variation is logged (count of distinct winner sets), not asserted.
- Requirements it covers (see docs/coverage.md): 1, 2, 3, 4, 7, 9, 10, 11, 13, 14, 16
- Test cases, with expected results written BEFORE running:

| Case type | Input | Expected |
|---|---|---|
| Normal | TODO | TODO |
| Boundary / near-miss | TODO | TODO |
| Invalid / conflicting | TODO | TODO |

### Results (due Tue Dec 8)
- Code location and how to run: `experiments/exp3-synchronized-uniform-rush/`
- Actual results next to expected:
- Errors, sources, surprises:

## DEBRIEF
1. What actually happened?
2. What did you learn?
3. What would you tell another developer so they do not have to rediscover this?
4. What should you try next?
