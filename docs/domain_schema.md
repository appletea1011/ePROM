# Domain and Room Schema

Room **20**. v16에서 올라온 기존 행의 활성화·온보딩·DND 최초값·퇴원 시각은 **null(legacy/unknown)** 이며 migration이 값을 추정하지 않습니다. 아래 표 목록은 17 기준이고, 이후 가산분은 다음과 같습니다(전체 스키마 원본은 `app/schemas/.../19.json`).

- 18: `assessments.pre_discharge_qor_rescue` INTEGER(기본 0), `assessments.qor_rescue_submitted_at_epoch_ms` INTEGER nullable
- 19: `surgery_end_history` — `history_id` TEXT PK, `study_id` TEXT, `changed_at_epoch_ms`, `previous_surgery_end_epoch_ms`, `new_surgery_end_epoch_ms` INTEGER. 활성화 뒤 T0 수정 기록(append-only). 수정자는 남기지 않음(늘 연구진). 환자 삭제 때 함께 삭제
- 20: `study_id_history` — `history_id` TEXT PK, `study_id`(지금 ID), `changed_at_epoch_ms`, `previous_study_id`, `new_study_id`, `previous_group_name`, `new_group_name`. 활성화 뒤 Study ID 수정 기록(append-only). 다시 바꾸면 앞선 행의 `study_id`도 새 ID로 옮김. 수정자는 남기지 않음. 환자 삭제 때 함께 삭제. `previous_study_id`는 새 등록·수정에 다시 쓸 수 있음(2026-10-06). 그래서 `previous_study_id`가 지금 다른 환자의 ID와 같을 수 있음

## Tables
- `patients`
  - `study_id` TEXT PK
  - `patient_registration_number` TEXT
  - `surgery_end_time_epoch_ms` INTEGER
  - `group_name` TEXT
  - `created_at_epoch_ms` INTEGER
  - `is_dnd_enabled` INTEGER (0/1, 기본 1) — 환자별 방해금지 시간 사용 여부
  - `dnd_start_minute_of_day` INTEGER 0..1439 (기본 1380 = 23:00)
  - `dnd_end_minute_of_day` INTEGER 0..1439 (기본 420 = 07:00)
  - `is_preop_only` INTEGER (0/1) — 예전 수술 전 전용 임시 레코드. 신규 등록은 사용하지 않음
  - `staff_note` TEXT — 연구진 시행상황·운영 메모. ANALYSIS에 내보냄. 환자 화면에는 보이지 않음. 성명·등록번호·병실을 적지 않음
  - `patient_experience_comment` TEXT — 환자 구두의견을 연구진이 선택 입력. 사용성 점수에 넣지 않음. ANALYSIS에 내보냄
  - `patient_experience_completion_status` / `patient_experience_admin_context` 등 — Room 잔여. 보내기 없음
  - `dnd_initial_enabled` / `dnd_initial_start_minute_of_day` / `dnd_initial_end_minute_of_day` — 최초 DND. ANALYSIS에 내보냄
  - `dnd_change_count` — 저장 칸이 아님. 보내기 때 policy history를 30분 episode로 묶어 계산
  - `is_withdrawn` INTEGER (0/1) — 중도 탈락. 수술 종료 입력 대기 목록에서 제외
  - `onboarding_assistance_level` INTEGER 0–4 — 수집·보내기 대상. 4는 활성화 차단
  - `additional_instruction_count` / `onboarding_duration_sec` INTEGER — Room 잔여. 신규 저장·보내기 없음

- `assessments`
  - `assessment_id` TEXT PK
  - `study_id` TEXT FK -> patients.study_id (CASCADE)
  - `target_hour` INTEGER
  - `planned_time_epoch_ms` INTEGER
  - `actual_time_epoch_ms` INTEGER nullable
  - `status` TEXT (pending, active, completed, missed)
  - `late_flag` INTEGER (0/1) — 창 밖 제출 허용 안 함. 제출 행은 0
  - `first_submitted_at_epoch_ms` INTEGER nullable
  - `patient_finalized` INTEGER (0/1)
  - `missing_reason` TEXT nullable — `refused` (자동), `discharged` / `other` (연구진 사후). 예전 `quiet_hours`는 읽기만 하고 내보내지 않음
  - Unique index: (`study_id`, `target_hour`)

- `prom_responses`
  - `assessment_id` TEXT PK FK -> assessments.assessment_id (CASCADE)
  - `pain_rest_nrs` INTEGER 0..10 nullable (초안)
  - `pain_movement_nrs` INTEGER 0..10 nullable
  - `nausea_score` INTEGER 0..10 nullable
  - `vomiting_count` INTEGER nullable
  - `vomiting_answered` INTEGER (0/1)
  - `bowel_gas_passed` INTEGER (0/1)
  - `bowel_gas_answered` INTEGER (0/1)
  - `dizziness_score` INTEGER 0..10 nullable
  - `sedation_score` INTEGER 0..10 nullable
  - `satisfaction_score` INTEGER 0..10 nullable
  - `qor15_*` INTEGER nullable (breathing, eating, resting, sleeping, hygiene,
    communication, support, work, emotion_control, happiness, moderate_pain,
    severe_pain, nausea_vomiting, anxiety, sadness)
    — 2부(11–15)는 UI에서 이미 역채점되어 저장 (높을수록 좋음)
  - `free_text` TEXT nullable
  - `submitted_at_epoch_ms` INTEGER
  - `updated_at_epoch_ms` INTEGER nullable
  - `is_draft` INTEGER (0/1)
  - `form_opened_at_epoch_ms` INTEGER nullable
  - `time_to_complete_sec` INTEGER nullable

- `patient_reminder_slots`
  - PK: (`study_id`, `target_hour`)
  - `slot_index` INTEGER — 환자가 선택한 첫 알림 칸. 0 = 입력 창 시작, 이후 30분 간격. **창 종료 시각 칸은 없음**(마지막 = 종료 30분 전). 기본값 = 목표 시각(창 중앙). 방해금지에 해당하는 인덱스는 UI에서 고를 수 없음
  - `reminder_enabled` INTEGER (0/1)

- `app_session`
  - `id` INTEGER PK fixed 1
  - `locked_study_id` TEXT nullable
  - `is_patient_locked` INTEGER (0/1)
  - `last_admin_auth_at_epoch_ms` INTEGER nullable
  - `admin_pin_hash` TEXT nullable — SHA-256(salt+PIN). 평문 PIN 저장 안 함

- `notification_preferences` (레거시 전역 기본값. 방해금지 시간은 `patients`의 환자별 컬럼을 사용)
  - `id` INTEGER PK fixed 1
  - `is_dnd_enabled` INTEGER (0/1)
  - `dnd_start_minute_of_day` INTEGER 0..1439
  - `dnd_end_minute_of_day` INTEGER 0..1439
  - `reminder_interval_minutes` INTEGER default 30
  - `device_label` TEXT — 내보내기용 기기 이름

- `notification_jobs` (알람 이벤트 로그, append-only)
  - `job_id` TEXT PK
  - `assessment_id` TEXT
  - `scheduled_at_epoch_ms` INTEGER — 예약(의도)된 트리거 시각. 슬롯 선택 이벤트는 선택한 알람 시각
  - `fired_at_epoch_ms` INTEGER nullable — 이벤트가 실제 발생한 시각
  - `status` TEXT:
    - `slot_selected` — 환자가 대기 화면에서 첫 알림 시각(슬롯)을 선택
    - `shown` — 알람이 실제로 울림(알림+사운드 표시)
    - `suppressed_by_dnd` — 방해금지 시간으로 억제, 종료 시각으로 재예약됨
    - `suppressed_dropped` — 방해금지 시간으로 억제됐고 종료가 입력 창 밖이라 종료
    - `dropped_expired` — 입력 창 종료 후 발화해 무시됨

- `notification_policy_history`
  - `history_id` TEXT PK
  - `changed_at_epoch_ms` INTEGER
  - `changed_by` TEXT
  - `prev_dnd_start_minute_of_day` INTEGER nullable
  - `prev_dnd_end_minute_of_day` INTEGER nullable
  - `new_dnd_start_minute_of_day` INTEGER nullable
  - `new_dnd_end_minute_of_day` INTEGER nullable
  - `reason` TEXT
  - `study_id` TEXT nullable (v17; 기존 행은 null)
  - `prev_dnd_enabled` / `new_dnd_enabled` INTEGER nullable
  - `event_kind` TEXT nullable (`initial` | `change`)

- `follow_up_events`, `routine_visits`, `unscheduled_support_events`, `technical_events` — Room에 남는 feasibility 운영 로그. `study_id`만 쓰고 등록번호를 복제하지 않습니다. 보내기는 `follow_up`만 JSON에 넣고, 정기 방문·비정기 지원·기술 사건은 보내지 않습니다. 스키마 JSON: `app/schemas/com.example.postopeprom.data.local.AppDatabase/17.json`.
