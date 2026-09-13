# Postoperative ePROM Recorder (Android MVP)

Offline-first Android tablet app for postoperative PROM collection at fixed postoperative hours.

## Assessment schedule (final)

See **[`docs/assessment_schedule_final.md`](docs/assessment_schedule_final.md)** for the authoritative schedule.

| Item | Value |
|------|--------|
| Timepoints | 4, 8, 12, 16, 20, 24, 32, 40, 48, 56, 64, 72h after surgery end |
| Input window | ±1h (4–24h), ±2h (32–72h) |
| QOR-15 | 24h, 48h, 72h |
| Reminders | Every 30 min; first alarm selectable within window |
| Submission | Once per timepoint (제출 완료); no re-entry |

## Included in this MVP
- Admin setup: patient registration, surgery end time, group, timepoints.
- Locked patient session after admin handoff.
- Local notification with 30-minute reminder policy and per-timepoint alarm slot.
- Daily 방해금지 adjustment by admin with PIN and immediate schedule recalculation.
- Local Room storage and CSV export (long format).
- Submitted response data protected from schedule sync deletion.

## Key policy defaults
- Nausea scale: NRS 0-10.
- Pain on movement definition: sitting up.
- Vomiting: vomiting only (retching excluded).
- Submit policy: **one final submission per timepoint**; no edit/re-entry after 제출 완료.
- Missed handling: late submission allowed with `late_flag` (within active window only for entry).

## Documents
- **`docs/assessment_schedule_final.md`** — final timepoint & window spec
- `docs/PRD_v1.md`
- `docs/timepoint_engine.md`
- `docs/domain_schema.md`
- `docs/admin_patient_flows.md`
- `docs/export_spec.md`
