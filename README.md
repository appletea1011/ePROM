# Postoperative ePROM Recorder (Android MVP)

Offline-first Android tablet app for postoperative PROM collection at fixed postoperative hours.

## Assessment schedule (final)

See **[`docs/assessment_schedule_final.md`](docs/assessment_schedule_final.md)** for the authoritative schedule.

| Item | Value |
|------|--------|
| Timepoints | 4, 8, 12, 16, 20, 24, 32, 40, 48, 56, 64, 72h after surgery end |
| Input window | ±1h (4–24h), ±2h (32–72h) |
| QOR-15 | preop + 24h, 48h, 72h |
| Reminders | Every 30 min; first alarm selectable within window |
| Submission | Once per timepoint (제출 완료); no re-entry |

## Included in this MVP
- Admin setup: patient registration, surgery end time, group, timepoints.
- Locked patient session after admin handoff.
- Local notification with 30-minute reminder policy and per-timepoint alarm slot.
- Daily 방해금지 adjustment by admin with PIN and immediate schedule recalculation.
- Local Room storage and two Downloads exports: **ANALYSIS** (JSON + `patients`/`assessments`/`outpatient_visits` CSV, `study_id` only) and **RESTRICTED_LINKAGE** (`study_id` + 등록번호).
- Submitted response data protected from schedule sync deletion.

## Key policy defaults
- Nausea scale: NRS 0-10.
- Pain on movement definition: sitting up.
- Vomiting: vomiting only (retching excluded).
- Submit policy: **one final submission per timepoint**; no edit/re-entry after 제출 완료.
- Primary DND exclusion is **full-window DND + posted/shown = 0**. `quiet_hours` is not assigned or exported.
- Missed: window elapsed or refused. No late patient submit path. Stored `late_flag` is unused for entry.

## Start here (agents / Hermes / other PC)

1. [`AGENTS.md`](AGENTS.md) — how to work in this repo
2. [`docs/DECISIONS.md`](docs/DECISIONS.md) — study and export contract (authoritative)
3. [`docs/analysis_guide.md`](docs/analysis_guide.md) — how to read the CSV/JSON
4. [`docs/CURRENT_WORK.md`](docs/CURRENT_WORK.md) — in-flight work only

## Documents
- **`docs/DECISIONS.md`** — protocol, identifiers, DND, export v13
- **`docs/analysis_guide.md`** — analysis interpretation, joins, 3-tablet pooling
- **`docs/assessment_schedule_final.md`** — timepoints and windows
- `docs/export_spec.md` — ANALYSIS / LINKAGE files
- `docs/sample_clinical_export/` — slim JSON + split CSV + dictionary + file_map
- `docs/domain_schema.md`
- `docs/admin_patient_flows.md`
- `docs/device_followups.md` — leftover device checks
- `docs/PRD_v1.md`, `docs/timepoint_engine.md` — older; defer to DECISIONS if they disagree
