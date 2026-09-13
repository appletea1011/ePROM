# TimepointEvaluator Rules

> **Schedule (windows, timepoints):** see [`assessment_schedule_final.md`](assessment_schedule_final.md)

## Inputs
- `planned_time`
- `now`
- `completed_at` (nullable)
- `first_submitted_at` (nullable)

## Window half-width (release schedule)
- **4, 8, 12, 16, 20, 24h:** ±1 hour
- **32, 40, 48, 56, 64, 72h:** ±2 hours

Implemented in `AppConstants.windowHalfWidthMillis(targetHour)`.

## Decision logic
1. If not completed:
   - `now < window_start` → `pending`
   - `window_start <= now <= window_end` → `active`
   - `now > window_end` → `missed`
2. If completed:
   - status is `completed`
   - Stored `late_flag` is always false: patients may submit only while the window is `active`.
   - Evaluator `isLate` for a completed assessment still compares `completed_at > window_end` (unused in export).

## Patient UI policy (2026-08-25)
- Only **active**, non-finalized assessments are enterable.
- After **제출 완료** (`patient_finalized`), the timepoint is never shown again for entry.
- Draft answers may be saved before all required items are complete; drafts do not count as submission and are not exported.
- After the window ends, `missing_reason` is set automatically for refusal and quiet hours; staff enter discharge or other.
- Submitted (finalized) response data must not be deleted by schedule sync. Draft-only rows may be rescheduled when surgery end time is corrected.

## Boundary test cases
- Start edge: exactly `window_start` is active.
- End edge: exactly `window_end` is active.
- Just after edge: `window_end + 1ms` is missed.
- Late patient submit is not offered; missed rows stay missed.
