# CSV / JSON Export Spec

데이터 보내기는 같은 시각 스탬프로 **CSV**와 **JSON** 두 파일을 저장합니다.

- CSV: 엑셀·통계 프로그램용 1행=1평가(long format)
- JSON: 환자 단위 중첩. LLM·스크립트가 한 환자의 수술전·수술후 경과를 한 객체로 읽기 쉽습니다.
- 컬럼 사전: 코드의 `ExportSchema.columns`와 동일합니다. 샘플 폴더의 `data_dictionary.csv`도 여기서 생성합니다.

`export_version`: **5** (JSON 루트). v4 대비 수술전 전용 `device_use_frequency`를 둡니다.

## 공통 규칙
- Encoding: UTF-8 (CSV는 BOM 포함, 엑셀 한글 깨짐 방지).
- 시각: `yyyy-MM-dd'T'HH:mm:ssXXX` (예: `2026-08-21T09:00:00+09:00`). 기기 기본 시간대.
- 불리언: CSV는 `0`/`1`, JSON은 `true`/`false`.
- 미응답 값은 빈 칸(CSV) 또는 필드 생략/null(JSON).
- 초안(`is_draft=1`) PROM은 내보내지 않습니다. 제출 완료된 응답만 `prom`/문항 칸에 넣습니다.
- 수술전 전용 환자 중 **한 번도 제출하지 않은 행**은 내보내지 않습니다.
- 수술후 시점의 pending/missed/discontinued 행은 준수율 분석용으로 **그대로 포함**합니다.
- 정렬: 환자등록번호 → 수술전 행 → 수술후 시점(`target_hour`) → 외래 행.

## record_kind
- `inpatient` — 병동에 등록된 환자. **수술전 행도 inpatient**이며 `timepoint=preop`로 구분합니다.
- `outpatient` — 외래 방문 QoR.

## status
- `completed` — 해당 시점을 제출 확정
- `pending` — 아직 입력 창 전. 수술전 미제출도 pending(창이 지나도 missed로 바꾸지 않음)
- `active` — 지금 입력 창 안
- `missed` — 창이 지났거나, 「이번 설문만 거부」(`refused`)이거나, 방해금지 자동 부여(`quiet_hours`)
- `discontinued` — 연구 중단 후 **아직 제출하지 않은** 잔여 시점. 이미 제출한 시점은 `completed`로 남습니다.

연구 중단 여부·사유는 행 끝의 `is_withdrawn` / `withdrawal_reason` / `withdrawn_at`에도 있습니다. `quit` 대신 `discontinued`를 씁니다(임상시험의 study discontinuation).

## missing_reason
- `refused` — 환자가 「이번 설문만 거부」
- `quiet_hours` — 입력 창의 절반 이상이 방해금지와 겹침(자동). 예전 값 `asleep`도 이 코드로 읽습니다
- `discharged` — 연구진 사후 입력, 또는 퇴원 중단의 잔여 시점
- `other` — 검사·시술·상태 등, 또는 퇴원 이외 연구 중단의 잔여 시점

## 알람 칸
수술후 시점에만 채웁니다. **수술전·외래는 빈 칸**입니다(JSON은 `alarm` 객체를 넣지 않습니다).

- `selected_alarm_at` — 환자가 대기 화면에서 고른 첫 알림 시각. 고르지 않았고 알람도 안 울렸으면 빈 칸입니다. (기본 슬롯만 잡혀 있는 상태는 넣지 않습니다.)
- `submitted_before_alarm` — 제출 시각이 고른 첫 알림보다 앞이면 1. 입력 창이 알람보다 먼저 열려 그 사이에 낸 경우입니다. 알람을 고르지 않았거나 미제출이면 빈 칸입니다.
- `alarm_shown_count` — 해당 시점에 알람이 실제로 울린 횟수(30분 반복이면 2 이상)
- `alarm_suppressed_dnd_count` — 방해금지라서 알람을 억제한 횟수

`planned_at`은 수술후 목표 시각(창의 중앙)입니다. 수술전은 빈 칸입니다.

제출 시각은 `submitted_at`만 씁니다. `actual_at`은 두지 않습니다.

## 수술전 기기 사용 빈도
`device_use_frequency`는 **수술전 행만** 채웁니다. 수술후·외래는 빈 칸입니다.

- `rarely` — 거의 사용하지 않음
- `sometimes` — 가끔 사용함
- `daily` — 거의 매일 사용함

## QoR-15K
2부(11–15)는 앱 UI에서 이미 뒤집어 저장합니다(높을수록 좋음). 총점은 15문항 단순 합입니다. 분석 시 2부를 다시 뒤집지 마세요. 고정 안내 컬럼 `qor15_part2_stored_as`는 넣지 않습니다.

## updated_at
응답 행을 마지막으로 저장한 시각입니다. 작성 중 자동저장마다 갱신되고, 제출 행에서는 보통 `submitted_at`과 같거나 그 직전입니다.

## 제출 정책
환자는 입력 창 안에서만 제출할 수 있습니다. 창 밖 제출 경로가 없어 `late` 컬럼은 두지 않습니다.
`window_closed=1`은 환자가 해당 시점을 제출 확정했을 때만입니다.

## CSV columns
코드 `ExportSchema.csvHeader` / `ExportSchema.columns`가 순서·설명의 원본입니다. 생성 파일: `docs/sample_clinical_export/data_dictionary.csv`.

## JSON
```json
{
  "export_version": 5,
  "app_version": "1.75",
  "timezone": "Asia/Seoul",
  "exported_at": "2026-09-11T15:00:00+09:00",
  "device_label": "패드3",
  "patients": [
    {
      "patient_registration_number": "31589189",
      "group_name": "Welpass",
      "studies": [
        {
          "record_kind": "inpatient",
          "study_id": "Welpass-001",
          "surgery_end_at": "2026-08-20T09:00:00+09:00",
          "assessments": [
            { "timepoint": "preop", "status": "completed", "prom": { "device_use_frequency": "daily", "qor15": { "total": 140 } } },
            { "timepoint": "4h", "status": "completed", "alarm": { "submitted_before_alarm": false }, "prom": {} },
            { "timepoint": "8h", "status": "missed", "missing_reason": "refused" }
          ]
        }
      ]
    }
  ],
  "outpatient_visits": [
    { "record_kind": "outpatient", "timepoint": "outpatient", "patient_registration_number": "31589189" }
  ]
}
```

- 같은 등록번호의 병동 연구가 `studies` 아래에 모입니다.
- `prom`은 제출 확정된 평가에만 있습니다. QOR-15는 `includes_qor15`인 시점에만 `qor15` 객체로 넣습니다.
- 연구 중단 환자는 study 객체에 `discontinuation`이 붙습니다.

## Analysis notes
- 준수율 분모: 해당 시점 행. 분자: `status=completed`.
- `missing_reason`이 있으면 종이 팔의 「못 받음」과 같은 이유로 분류할 수 있습니다.
- `discontinued` 행은 연구 중단으로 더 이상 받지 않은 시점입니다. `missed`와 나누어 보세요.
- Alarm columns/objects are aggregated from the `notification_jobs` event log.
- `free_text` in CSV is quoted with `"` doubling when present.
- `form_opened_at` / `time_to_complete_sec`는 종이 작성 시간과 비교하는 2차 지표입니다.
