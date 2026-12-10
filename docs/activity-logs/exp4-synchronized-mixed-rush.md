# Kotlin Activity Log 4: Synchronized Mixed-Quantity Rush (100 Runs + Timing)

**Date:** Dec 9

## NOTES
Use whatever helps: commands, code, errors, screenshots, links, observations, questions, diagrams, "this was weird," or things you want to remember.



### Plan (due Thu Dec 3)
- Question this experiment answers: Under simultaneous mixed requests (quantities 1–4 plus invalid ones), do all-or-nothing rejections hold without leaving negative seats or broken totals?
- What I will implement: Run a synchronized rush of mixed quantities 1–4 plus invalid quantities, 100 times with timing. Assert `sold + remaining == capacity`, `remaining >= 0`, and `seatsGranted == quantity` for every confirmed request. Track `NotEnoughSeats` separately from `SoldOut`: a run that ends at 0 remaining with `NotEnoughSeats > 0` shows a larger request was rejected while a smaller one still succeeded.
- Requirements it covers (see docs/coverage.md): 1, 2, 3, 4, 6, 7, 8, 9, 10, 11, 15, 16
- Test cases, with expected results written BEFORE running:

| Case type | Input | Expected |
|---|---|---|
| Normal | TODO | TODO |
| Boundary / near-miss | TODO | TODO |
| Invalid / conflicting | TODO | TODO |

### Results (due Tue Dec 8)
- Code location and how to run: `experiments/exp4-synchronized-mixed-rush/`
- Actual results next to expected:
- Errors, sources, surprises:

## DEBRIEF
1. What actually happened?
2. What did you learn?
3. What would you tell another developer so they do not have to rediscover this?
4. What should you try next?
