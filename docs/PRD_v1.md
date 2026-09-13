# PRD v1.0

> **Current assessment schedule:** [`assessment_schedule_final.md`](assessment_schedule_final.md) (authoritative as of 2026-08-27)

## Product
Postoperative ePROM Recorder (Android tablet only, Kotlin native).

## Objective
Collect minimal postoperative PROM repeatedly using surgery end time as time zero.

## Fixed decisions
- **Timepoints:** 4, 8, 12, 16, 20, 24, 32, 40, 48, 56, 64, 72 hours after surgery end (12 assessments).
- **Window:** ±1h for 4–24h; ±2h for 32–72h.
- **QOR-15:** included at 24h, 48h, 72h only.
- **Status:** pending, active, completed, missed.
- **Late handling:** patients submit only while the window is `active`. Stored `late_flag` is always false. Missed windows get `missing_reason` (refusal/quiet hours automatic; discharge/other entered by staff) instead of a late submit.
- **Submission policy:** one final response per timepoint; **no re-entry after 제출 완료**.
- **Patient handoff:** after admin setup, patient session is locked.
- **Session switch:** only admin PIN can switch patient.
- **Notification:** first alarm at a patient-chosen time (30-minute steps; default = planned time; window-end slot omitted). Repeats every 30 minutes until that timepoint is submitted or the window ends. Extra reminder 10 minutes before window end.
- **방해금지:** daily repeating quiet hours configurable by admin; rescheduled on save. Alarm-time options that fall inside 방해금지 cannot be selected.
- **Daily operations:** admin can adjust 방해금지 based on adherence.

## PROM items
- Pain at rest (0-10)
- Pain on movement: sitting up (0-10)
- Nausea (0-10)
- Vomiting count (0-3 when applicable)
- Dizziness (0-10)
- Sedation/drowsiness (0-10)
- Bowel gas passed (conditional)
- QOR-15 (24h, 48h, 72h only)
- Free text (optional, if enabled in UI)
