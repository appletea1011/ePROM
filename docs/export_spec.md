# CSV / JSON Export Spec

연구 계약(무엇을 측정했고 무엇을 넣지 않는지)은 [`DECISIONS.md`](DECISIONS.md). 분석 해석·합본·조인은 [`analysis_guide.md`](analysis_guide.md). 이 문서는 생성 규칙이다.

데이터 보내기는 **두 개의 독립 동작**입니다. 둘 다 공용 Downloads에 저장합니다.

1. **ANALYSIS 폴더** — `Download/ePROM_<기기이름>_<시각>/`. 가명 `study_id`만 참가자 키. LLM용 JSON, README, `병동/<study_id>_<기기이름>.csv`(환자 1명, 수술전 + 12시점), `외래/<study_id 또는 ID없음>_<시행일>_<기기이름>.csv`(방문 1건). 같은 Study ID·시행일이 겹치는 외래는 이름 끝에 `visit_id` 앞 8자리를 붙인다.
2. **목록(RESTRICTED_LIST)** — `Download/ePROM_목록_<기기이름>_<시각>.csv` + `_manifest.json`(SHA-256). Study ID 1개 = 1줄. `record_type=ward|outpatient_only|outpatient_no_study_id`, 등록번호, 예전 `patients`의 환자 단위 칸, 시점별 상태(`status_preop`…`status_72h`), `postop_completed_count`, 외래 요약. 통증·QoR 같은 시점별 결과·나이·성별은 넣지 않는다. 예전 RESTRICTED_LINKAGE를 대신한다.|outpatient`. 병동은 `study_id`+등록번호, 제출된 외래는 `visit_id`+등록번호. PROM/outcome/event/나이/성별/시행일 없음.

- JSON: `study_id` 단위 중첩. LLM 분석의 원본.
- CSV: 병동 파일(1행/시점, 파일 1개 = 환자 1명, 칸은 예전 `assessments`) + 외래 파일(1행/방문, 칸은 예전 `outpatient_visits` + `study_id`) + 목록(제한). wide 84열은 없습니다.
- 이벤트는 JSON 배열로만 넣습니다. 태블릿은 이벤트 CSV를 쓰지 않습니다.
- 분석 폴더의 manifest·SHA-256은 아직 미구현입니다. 목록에는 manifest·SHA-256이 있습니다.
- 컬럼 사전: 코드의 `AnalysisCatalog` / `ExportSchema.columns`와 동일. 생성 파일: `docs/sample_clinical_export/data_dictionary.csv`, `file_map.csv`.

`export_version`: **19**. 분석 폴더에는 `patient_registration_number`가 없습니다. 태블릿 분석 폴더는 README + JSON + 병동·외래 환자별 파일만 씁니다. 외래 `study_id`는 방문 정보에서 고른 병동 Study ID입니다(Study ID 없음·2026-11-09 이전 방문은 빈 칸). 정기 방문·비정기 지원·기술 사건은 보내지 않습니다. `additional_instruction_count`·`onboarding_duration_sec`·`patient_experience_completion_status`·`patient_experience_admin_context`는 Room에만 남고 보내지 않습니다. `staff_note`는 `patient_experience_comment` 왼쪽 칸입니다. `dnd_initial_start_minute_of_day`, `dnd_initial_end_minute_of_day`, `dnd_change_count`는 `dnd_initial_enabled` 다음에 있습니다.

Primary DND exclusion 컬럼 `full_window_dnd_no_alert`는 **창 전체가 당시 effective DND로 덮이고 표시된 알람이 0**일 때만 참입니다. 이 값을 Primary 제외의 source로 씁니다. `dnd_change_count`는 QC용이며, 이력만으로 DND 구간을 완전히 재구성하지는 않습니다. `quiet_hours`(창의 50% 겹침)는 신규 부여하지 않고 내보내기에도 넣지 않습니다.

## LLM에 넣을 파일

1. `*_README.md`
2. `*_ANALYSIS_*.json`
3. 표가 필요하면 같은 폴더의 `병동/`·`외래/` 파일

목록(예전 `RESTRICTED_LINKAGE`)은 넣지 않습니다.

## 공통 규칙
- Encoding: UTF-8 (CSV는 BOM 포함, 엑셀 한글 깨짐 방지).
- 시각: `yyyy-MM-dd'T'HH:mm:ssXXX` (예: `2026-08-21T09:00:00+09:00`). 기기 기본 시간대.
- 불리언: CSV는 `0`/`1`, JSON은 `true`/`false`.
- 미응답 값은 빈 칸(CSV) 또는 필드 생략/null(JSON).
- 초안(`is_draft=1`) PROM은 내보내지 않습니다.
- 수술전 전용 환자 중 **한 번도 제출하지 않은 행**은 내보내지 않습니다.
- 수술후 시점의 pending/missed 행은 준수율 분석용으로 **그대로 포함**합니다. 등록이 끝난 환자의 미제출은 `missed`입니다.
- 정렬: `study_id` → 수술전 행 → 수술후 시점 → 외래 행.

## status
- `completed` — 해당 시점을 제출함
- `missed` — 어떤 이유로든 제출하지 않음. 창이 지남, 「이번 설문만 거부」, 연구 중단 후 남은 시점
- `pending` — 아직 등록 중이고 입력 창 전. 수술전 미제출도 pending
- `active` — 아직 등록 중이고 지금 입력 창 안

연구 중단 여부·사유는 JSON 환자 객체(표로는 목록)의 `is_withdrawn` / `withdrawal_reason` / `withdrawn_at`에 있습니다. 분석 status에 `discontinued`는 없습니다.

## missing_reason
- `refused` — 환자가 「이번 설문만 거부」
- `discharged` — 연구진 사후 입력, 또는 퇴원 중단의 잔여 시점
- `other` — 검사·시술·상태 등, 또는 퇴원 이외 연구 중단의 잔여 시점
- `other_device` — 수술전 시점만. 설명·설문을 다른 태블릿에서 마쳐 이 파일에 답이 없음(2026-10-06). `status=missed`

예전 `quiet_hours` / `asleep` 는 빈 칸으로 내보냅니다.

## 작성 시간
- `opened_at` — 환자가 해당 시점 PROM 화면을 연 시각. 입력 창 시작이 아님. 알람 전체화면만 뜬 것은 넣지 않음.
- `first_response_at` — 첫 응답. 이후 수정으로 덮지 않음
- `submitted_at` — 제출 확정
- `active_fill_sec` — 입력이 이어진 동안만 센 초

벽시계 초는 시각을 빼서 계산합니다. `time_to_complete_sec` / `elapsed_completion_duration_sec` 칸은 없습니다.

## 알람
수술후 시점에만 채웁니다. 수술전·외래는 빈 칸입니다.

- `selected_alarm_at` — 환자가 고른 첫 알림 시각
- `alarm_shown_count` — 지금 입력 창에서 실제로 울린 횟수(수술 종료 시각을 고치기 전 옛 창 알람은 JSON에만 남고 세지 않음)
- `alarm_suppressed_dnd_count` — 지금 입력 창에서 방해금지로 억제한 횟수(옛 창은 세지 않음)

`planned_at`은 수술후 목표 시각(창의 중앙)입니다. 수술전은 빈 칸입니다.

## QoR-15K
2부(11–15)는 앱에서 이미 뒤집어 저장합니다(높을수록 좋음). 총점은 `qor15_total`. 분석 시 2부를 다시 뒤집지 마세요. QoR 시점: preop, 24h, 48h, 72h.

## 제출 정책
환자는 입력 창 안에서만 제출할 수 있습니다. `late` 컬럼은 없습니다.

## CSV columns
코드 `ExportSchema.patientHeader` / `assessmentHeader` / `outpatientHeader` 가 원본입니다. 전체 열: `docs/sample_clinical_export/data_dictionary.csv`. 해석: [`analysis_guide.md`](analysis_guide.md).

## JSON
```json
{
  "export_version": 19,
  "app_version": "1.85",
  "timezone": "Asia/Seoul",
  "exported_at": "2026-09-14T09:00:00+09:00",
  "device_label": "패드3",
  "patients": [
    {
      "study_id": "Welpass-001",
      "group_name": "Welpass",
      "t0_activation_status": "activated",
      "dnd_initial_enabled": true,
      "dnd_initial_start_minute_of_day": 1380,
      "dnd_initial_end_minute_of_day": 420,
      "dnd_change_count": 0,
      "staff_note": null,
      "patient_experience_comment": null,
      "assessments": [
        { "timepoint": "preop", "status": "completed", "prom": { "qor15": { "total": 140 } } },
        { "timepoint": "4h", "status": "completed", "alarm": { "shown_count": 1 }, "full_window_dnd_no_alert": false }
      ]
    }
  ],
  "outpatient_visits": [
    { "visit_id": "v1", "study_id": "Welpass-001", "opened_at": "2026-09-11T14:02:00+09:00" }
  ],
  "notification_events": [],
  "dnd_policy_history": [],
  "follow_up_events": []
}
```

- 분석 JSON은 `study_id`로만 묶습니다. 등록번호는 넣지 않습니다.
- `outpatient_visits`는 환자 객체 안이 아니라 **파일 최상위**입니다. 병동 태블릿과 외래 태블릿이 다르면 한쪽 ANALYSIS에만 있습니다. 방문의 `study_id`로 병동과 붙입니다. 등록번호는 목록에만 있습니다. 3대 운영은 [`DECISIONS.md`](DECISIONS.md) 「Multi-tablet」.
- `prom`은 제출 확정된 평가에만 있습니다. QOR-15는 preop·24h·48h·72h에만 `qor15` 객체로 넣습니다.
- 연구 중단 환자는 객체에 `discontinuation`이 붙습니다.
- `posted/shown`과 환자가 실제로 인지한 acknowledgement는 다릅니다.

## Analysis notes
- Primary는 alert-opportunity protocol-adherent completion입니다. all-scheduled descriptive completion(`status=completed` / 병동 파일 행)은 key secondary이며 Primary가 아닙니다.
- `withdrawal_reason=discharge`는 administrative observation end입니다. 퇴원 전 미완료는 primary noncompletion, 퇴원 후 target는 Primary 분모에서 제외합니다.
- Alarm columns/objects are aggregated from the `notification_jobs` event log.

## v16 종료 기준 (2026-09-25 확정)

퇴원 사유 중단의 종료 기준은 실제 퇴원시각이 아닌 최종 확인 버튼 시각이다. 기존 `withdrawn_at`/JSON `discontinuation.withdrawn_at`에 기록하고, 사유가 discharge일 때만 `planned_at <= withdrawn_at`로 Primary 분모를 자른다. `discharge_datetime`은 과거 실제 퇴원시각을 보존하는 칸으로 신규 입력하지 않는다. 상세 해석은 `analysis_guide.md`를 따른다. 열/Room 구조는 유지하고 해석 계약 변경을 export_version 16으로 구분한다.

2026-09-29 확정(README 문구 추가): 분석 경계는 병동 ePROM 추가 수집을 실제로 멈춘 시각이다. 확인 버튼이 늦게 눌렸으면 `withdrawn_at`을 고치지 않고 운영기록으로 판정한다. 그날 앞서 `refused`인 QoR 시점도 퇴원 구제 대상이다. `patient_request`는 전체 동의철회를 구분하지 않으며 일시 중단·재개 기록은 없다.

마지막 정규 설문 제출 또는 마지막 창 만료는 연결만 해제하며 중단 사건이나 퇴원시각을 만들지 않는다.

## v17 (2026-09-29)

열·파일 구성은 v16과 같다. 생성 규칙만 바뀐다.

- CSV `staff_note`·`patient_experience_comment`·`activation_failure_other_text`는 `CsvCells.formulaSafe`로 `= + - @`(와 탭·CR) 시작 시 `'`를 앞에 붙인다. JSON은 원문.
- 알람 예약 이벤트(`scheduled`·`intended`·`dnd_pre_shift`·`dnd_pre_drop`)는 `PatientReminderSynchronizer`가 같은 `intended_at`의 마지막 예약 결정(종류·OS 예약 시각)과 다를 때만 기록한다. OS 알람 재등록은 매번 한다. `dnd_pre_shift`는 뒤따르는 `scheduled` 행으로 판단한다.
- provenance `room_schema_version` = `AppDatabase.SCHEMA_VERSION`(19), `configuration_version` = `eprom-room19-feasibility-v1.1`. 기술사건 `configuration_ref`도 새 값을 쓴다. 이전 행은 고치지 않는다.
- JSON 최상위 배열 `surgery_end_changes`(Room 19 `surgery_end_history`): `event_id`, `study_id`, `changed_at`, `previous_surgery_end`, `new_surgery_end`. 누가 바꿨는지는 남기지 않는다(늘 연구진). 같은 값으로 저장하면 행을 만들지 않는다. CSV에는 없다. 수정은 원래 T0의 첫 설문 창이 열리기 전, 또는 활성화 후 30분 안이면서 환자 수술후 기록이 없을 때만 받으므로 모든 수술후 `planned_at`이 새 T0 기준이다(30분 유예로 고친 경우 옛 창 기준 알람 행이 있을 수 있음).

## v18 (2026-10-01)

열·CSV 파일 구성은 v17과 같다. JSON에 배열 하나가 늘어난다.

- JSON 최상위 배열 `study_id_changes`(Room 20 `study_id_history`): `event_id`, `study_id`(지금 ID), `changed_at`, `previous_study_id`, `new_study_id`, `previous_group_name`, `new_group_name`. 활성화 뒤 연구진이 Study ID를 바꾼 기록이다. 수정은 첫 설문 창이 열리기 전에만 받는다. 모든 표와 시점 ID는 새 ID로 옮겨져 있고, 한 환자가 두 번 바뀌면 두 행 모두 `study_id`가 지금 ID다. 옛 ID는 새 환자에게 다시 쓰일 수 있으므로(2026-10-06) `previous_study_id`가 같은 파일의 다른 환자 `study_id`와 같을 수 있다.
- provenance `room_schema_version` = 20, `configuration_version` = `eprom-room20-feasibility-v1.2`.
