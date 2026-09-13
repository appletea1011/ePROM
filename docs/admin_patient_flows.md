# Admin/Patient Flow Spec

> **Assessment schedule:** [`assessment_schedule_final.md`](assessment_schedule_final.md)

## Entry screen
- Buttons:
  - `환자 설문 시작`
  - `관리자 모드`

## Admin mode (PIN protected)
1. Enter or select `study_id`.
2. Set `surgery_end_time` (date + 10-minute-step time).
3. Set patient registration number.
4. Auto-generate assessments for **4, 8, 12, 16, 20, 24, 32, 40, 48, 56, 64, 72h**.
5. Set daily 방해금지 window after discussing with patient.
6. Save and lock patient session.
7. Hand tablet to patient.

## Patient mode (locked session)
- Patient cannot change study ID or logout.
- UI shows **one** current or next assessment using timepoint logic.
- While waiting for the next timepoint: patient selects **first alarm time** (30-minute steps from window start; **window-end time is not offered**; default = **planned/target time**). Slots that fall in 방해금지 are disabled and shown muted. Labels are clock times only (no “창 시작” / “창 끝”).
- Alarms fire at the chosen time, then every **30 minutes until that timepoint is submitted** (or the window ends). A separate last reminder fires **10 minutes before** window end.
- Questionnaire submission requires all mandatory fields; **제출 완료** finalizes the timepoint (no re-entry).
- Previously submitted timepoints are never shown again for data entry.

## Daily admin visit flow
1. Admin authenticates with PIN.
2. Reviews adherence (admin data tab).
3. Adjusts 방해금지 window if needed → saves → reminders reschedule immediately.
4. CSV export when ready for PC transfer.
