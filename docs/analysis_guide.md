# Analysis guide

보내기 **export_version 18**. 연구 계약은 [`DECISIONS.md`](DECISIONS.md). 열 이름·형은 코드 `AnalysisCatalog` / `ExportSchema.columns`가 원본이고, 이 파일은 **해석**이다.

| 산출 | 역할 |
|---|---|
| [`sample_clinical_export/file_map.csv`](sample_clinical_export/file_map.csv) | 파일마다 한 행의 단위·키·조인 |
| [`sample_clinical_export/data_dictionary.csv`](sample_clinical_export/data_dictionary.csv) | 모든 CSV 열 |
| [`sample_clinical_export/ANALYST_README.md`](sample_clinical_export/ANALYST_README.md) | 태블릿 ANALYSIS 묶음에 들어가는 짧은 README |
| [`export_spec.md`](export_spec.md) | 생성 규칙(시각 형식, 초안 제외 등) |

칸이나 파일을 바꾸면 위 세 샘플과 이 문서·`DECISIONS.md`를 같이 고친다. 단위 테스트 `AnalysisDocsSyncTest`가 헤더·사전·해석본 누락을 막는다.

## 태블릿에서 나오는 묶음

**ANALYSIS** (관리자 「분석 파일 + 제한 연결파일 한 번에 보내기」 또는 「분석 파일만 보내기」) — 태블릿 Downloads에는 **5개만** 떨어진다.

- `*_README.md`
- `*.json` (원본. 알람·DND·추적 종료 배열도 여기)
- `*_patients.csv` `*_assessments.csv` `*_outpatient_visits.csv` (표 3개)

이벤트 CSV·provenance·manifest는 **기기에 쓰지 않고 열 사전에도 없다**. `file_map.csv`의 `on_device`는 실제로 나오는 파일만 yes다. 알람·DND·추적 종료는 JSON 배열로만 본다.

**RESTRICTED_LINKAGE** (별도 버튼)

- `ePROM_RESTRICTED_LINKAGE_*.csv` — `linkage_record_type`이 `ward`(study_id+등록번호) 또는 `outpatient`(visit_id+등록번호)
- 분석 LLM·Hermes 프롬프트에 **넣지 않는다**
- 제한 환경에서 등록번호로 붙인 뒤, ANALYSIS의 `age_years`·`sex`로 close-miss를 볼 수 있다. 최종 자료에는 등록번호 대신 비식별 longitudinal ID만 남긴다. 그 ID는 앱이 만들지 않는다.

JSON `device_label`은 그 보내기 전체에 이름 하나(관리자가 기기 설정에 적은 값). CSV 행마다 없고 비어 있을 수 있다.

### export_version 17 변경 (2026-09-29)

열과 파일 구성은 16과 같다. 값을 읽을 때 달라지는 점만 있다.

- **CSV 자유기술**: `staff_note`, `patient_experience_comment`, `activation_failure_other_text`가 `=`·`+`·`-`·`@`로 시작하면 CSV에서만 앞에 `'`가 붙는다(Excel 수식 실행 방지). R/Python에서 원문이 필요하면 맨 앞 `'` 하나를 지우거나 JSON 값을 쓴다.
- **알람 예약 이벤트**: JSON 알람 배열의 `scheduled`·`intended`·`dnd_pre_shift`·`dnd_pre_drop`은 같은 목표 알람(`intended_at`)의 예약 결정이 바뀔 때만 한 번 기록된다. 16 이하 파일에는 화면 복귀·재부팅마다 같은 행이 반복될 수 있으므로, 어느 버전이든 이 행 수를 알람 수로 세지 않는다. 알람 표시·억제 수는 `alarm_shown_count`·`alarm_suppressed_dnd_count`를 쓴다. 이 두 칸은 지금 입력 창 기준이다. 활성화 후 30분 안에 T0를 고친 환자(`surgery_end_changes`)는 옛 창에서 울린 알람이 JSON 알람 기록에만 남고(`window_start_at`이 옛 창), 칸에는 세지 않으므로 칸 값과 JSON 행 수가 다를 수 있다.
- **provenance**: `room_schema_version`이 실제 DB 버전(19)으로, `configuration_version`이 `eprom-room19-feasibility-v1.1`로 나온다. 16 이하 JSON의 `room_schema_version: 17`은 실제 DB 18에서 나온 파일일 수 있다.
- **T0 변경 기록**: JSON 최상위 `surgery_end_changes`는 활성화 뒤 연구진이 수술 종료 시각을 바꾼 기록이다(`previous_surgery_end`, `new_surgery_end`, `changed_at`). `patients`의 수술 종료는 최종 값이고 모든 수술후 `planned_at`은 새 T0 기준이다. 수정은 원래 T0의 첫 설문 창이 열리기 전, 또는 활성화 후 30분 안이면서 환자 수술후 기록이 없을 때만 할 수 있어(2026-10-06), 변경 전 제출·거부·작성 중 답은 없다. 30분 유예로 고친 경우에는 옛 T0 기준 첫 창이 잠깐 열려 알람이 울렸을 수 있고, 그 알람 행의 `window_start_at`/`window_end_at`은 옛 T0 기준이다. 다만 T0를 앞당기면 새 창의 앞부분(또는 전체)이 `changed_at`보다 앞설 수 있다. 그 구간에는 알람이 없었으므로 민감도 분석에서 표시할 수 있다. 16 이하 파일에는 이 배열이 없고 변경 여부를 알 수 없다.
- **Study ID 변경 기록**: JSON 최상위 `study_id_changes`는 활성화 뒤 연구진이 Study ID(연구 이름 포함)를 바꾼 기록이다(`previous_study_id`, `new_study_id`, `previous_group_name`, `new_group_name`, `changed_at`). 이 파일의 모든 칸은 지금 ID(`study_id`) 기준이다. 예전에 보낸 파일에 옛 ID가 있으면 이 표로 지금 ID에 붙인다. 단 옛 ID는 새 환자에게 다시 쓰일 수 있으므로(2026-10-06), 그 파일의 `exported_at`이 `changed_at`보다 앞설 때만 바꾸고 이후 파일의 같은 ID는 새 환자로 본다. 연구 이름이 바뀌었으면 `group_name`도 바뀌었으니 배정 분석에서 확인한다. 17 이하 파일에는 이 배열이 없다.

## 한 행의 단위

| 파일 | 한 행 | 키 | 조인 |
|---|---|---|---|
| `patients.csv` | 병동 환자 1명 | `study_id` | — |
| `assessments.csv` | 병동 시점 1개 | `study_id` + `timepoint` | `patients.study_id` |
| `outpatient_visits.csv` | 외래 방문 1회 | `visit_id` | **없음** |
| `restricted_linkage.csv` | 병동 환자 1명 또는 제출된 외래 1회 | ward는 `study_id`, outpatient는 `visit_id` | 등록번호. 분석 프롬프트 금지 |

연구 중단 시 `follow_up` 사건은 JSON에 자동으로 남는다. 정기 방문·비정기 지원·기술 사건은 더 이상 수집·보내지 않는다.

`patients`의 DND 칸: `dnd_initial_enabled`, `dnd_initial_start_minute_of_day`, `dnd_initial_end_minute_of_day`, `dnd_change_count`. 끝 칸은 `staff_note`(연구진 시행·운영 메모) 다음에 `patient_experience_comment`(환자 구두의견, 연구진 선택 입력). 완료상태·시행맥락 칸은 없다.

## 조인 / 하지 말 것

붙는 것: `assessments.study_id` = `patients.study_id`. JSON의 알람·DND·추적 종료 배열도 병동 `study_id`.

붙이지 않는 것:

- ANALYSIS 안에서 외래 `visit_id` → 병동 `study_id` (ANALYSIS에는 등록번호가 없음)
- 등록번호로 분석표를 프롬프트에 넣어 조인 (등록번호는 `linkage_record_type`이 있는 LINKAGE에만)
- 한 JSON 환자 객체 안의 `assessments`에 외래 방문이 들어 있다고 가정 (외래는 최상위 `outpatient_visits`)

## 3대 태블릿 합본

클라우드 동기화 없음. 각 보내기는 **그 기기 Room 스냅샷**. 앱은 합치지 않는다.

합본 분석(유지):

- 병동 `patients`/`assessments`는 `study_id` 패널
- 외래는 `visit_id` 방문 단위로 **따로**
- 병동 태블릿이 둘이면 `study_id`가 기기 간에 겹치지 않게 운영하거나, 합칠 때 `device_label`/`export_id`를 붙인다
- `docs/sample_clinical_export/`는 한 DB에 병동+외래를 같이 넣은 예시이지 3대 합본이 아니다

한 환자를 두 태블릿에서 나눠 진행한 경우(2026-10-06, export_version 18):

- 수술전 설명·설문을 한 태블릿(A)에서 하고 수술 후 전달을 다른 태블릿(B)에서 하면 같은 `study_id`가 두 파일에 모두 나온다.
- A 파일: `t0_activation_status=other_device`, 수술전(`target_hour=0`) 답과 도움 수준이 있고 수술후 시점은 없다. 활성화 실패(`not_activated`)가 아니므로 screen failure로 세지 않는다.
- B 파일: 수술전 시점은 `status=missed` + `missing_reason=other_device`(답 없음), 도움 수준은 빈 칸, 수술후 12시점과 활성화 정보가 있다.
- 합칠 때: 수술전 답·도움 수준은 A에서, 활성화·수술후는 B에서 가져와 한 환자로 만든다. B의 `other_device` 수술전 행은 결측으로 세지 않는다. `device_label`로 어느 파일인지 구분한다.
- 짝이 없는 경우(A에 `other_device`만 있고 B 파일에 그 `study_id`가 없음, 또는 반대)는 운영 로그로 확인한다.

## 준수율

**Primary**는 alert-opportunity protocol-adherent completion이다.

- 기본 분모: `t0_activation_status=activated`인 대상자의 수술후 시점 중 `full_window_dnd_no_alert=1`이 아닌 시점.
- `withdrawal_reason=discharge`이고 `withdrawn_at`가 있으면 `planned_at <= withdrawn_at`인 시점만 포함한다. **퇴원 사유로 중단을 확정한 시각**을 종료 기준으로 사용한다.
- CSV는 `patients.withdrawn_at`, JSON은 환자 객체의 `discontinuation.withdrawn_at`이다. JSON의 사유는 `discontinuation.reason`이다.
- 분석상 경계는 물리적 퇴원시각이 아니라 **병동 ePROM 추가 수집을 실제로 멈춘 시각**이다. 보통 `withdrawn_at`과 같지만, 확인 버튼이 늦게 눌렸으면 다를 수 있다. 이때 `withdrawn_at`(원시 버튼 시각)을 소급해 고치지 않는다. 동시대 운영기록으로 실제 중단 시각을 판정하고, 판정 근거와 조정한 시점을 분석 파일 밖 감사 기록에 남긴다. 앱은 이 예외를 자동으로 판단하지 않는다.
- 다른 중단 사유이거나 시각이 없으면 이 기준으로 분모를 자르지 않는다. `status`, `is_withdrawn`, `missing_reason`만으로 분모를 바꾸지 않는다.
- 분모에 속한 정규 창 내 완료가 분자다. DND 전체창 제외는 자발 제출 여부와 무관하다.
- `discharge_datetime`은 **과거 실제 퇴원시각 보존용**이다. 신규로 채우지 않으며 v16 분모의 기준으로 사용하지 않는다. 과거 값도 중단 확정 시각으로 덮어쓰지 않는다.

**all-scheduled** descriptive completion은 `status=completed` / `assessments` 행이다. Primary가 아닌 key secondary다.

`withdrawal_reason=patient_request`에는 ePROM만 멈춘 경우와 전체 동의철회가 섞여 있다. 앱은 둘을 구분하지 않으며, 임상 악화로 인한 일시 중단·재개도 기록하지 않는다(2026-09-29 확정). 외래 설문 대상 여부는 앱 밖 운영 절차로 판단한다.

`withdrawal_reason=discharge`는 administrative observation end로 ePROM discontinuation rate나 feasibility failure로 세지 않는다. 확정 시각 이전/같은 target가 미완료면 primary noncompletion이며, 이후 target만 제외한다. 다른 사유의 ePROM 중단은 이 퇴원 기준으로 분모를 줄이지 않는다.

퇴원 중단 절차에서 확정일 달력에 예정된 QoR-15K가 미수집이면 선택적으로 구제 수집한다. 그날 앞서 「이번만 거부」한 시점도 미수집으로 보아 구제 대상이며, 구제 후에도 그 행의 `missing_reason=refused`는 남는다. `pre_discharge_qor_rescue=1`이며 정규 `completed`가 아니다. `qor_rescue_submitted_at`과 `withdrawn_at`은 같은 확정 버튼 시각이고, `qor_rescue_hours_since_t0`는 T0 이후 경과시간이다. 거부하면 미수집으로 남긴다. 준비와 확정 사이 날짜가 바뀌면 다시 대상을 확인한다. 초안 응답은 ANALYSIS에 넣지 않는다.

마지막 +72h 정규 제출 또는 마지막 입력창 종료는 정상 종료다. 연결만 해제하고 `is_withdrawn`, `withdrawal_reason`, `withdrawn_at`이나 follow_up 사건을 만들지 않는다. 마지막 설문이 목표시각보다 이르게 제출되어도 퇴원으로 간주하여 그 시점을 분모에서 제외하지 않는다.

## status / missing_reason

`status`: `completed` | `missed` | `pending` | `active`

- `completed`: 그 시점을 제출함
- `missed`: 어떤 이유로든 제출하지 않음. 창이 지남, 이번 설문만 거부, 연구 중단 후 남은 시점을 포함한다
- `pending` / `active`: 아직 등록이 이어지고, 창이 열리기 전 / 지금 창 안. 등록이 끝나면 쓰지 않는다

`missing_reason`: `refused` | `discharged` | `other` | `other_device`(수술전 시점만. 아래 「두 태블릿」 참고)

- 창이 지났고 이유가 없으면 빈 칸 + `status=missed`
- `quiet_hours` / `asleep`는 신규 부여 없고 내보내면 빈 칸
- `refused`는 `status=missed`

마지막 +72h 정규 설문 제출 또는 응답창 종료(T0+74h 경계 이후) 시에는 환자 연결만 자동 해제하며 QoR 구제 수집을 다시 열지 않는다. 이 자동 해제를 `is_withdrawn`·퇴원·ePROM 중단·동의철회로 해석하지 않는다. 제출 답은 보존하고 미제출은 `missed`로 남긴다. 시간이 지났다는 사실만으로 `missing_reason=refused`를 새로 부여하지 않는다.

## QoR-15K

시점: preop, 24h, 48h, 72h. 다른 시점 행의 `qor15_*`는 빈 칸.

문항 11–15는 **이미 역채점**(높을수록 좋음). 총점 `qor15_total`. **재역채점 금지.**

외래 QoR도 동일 규칙.

외래 `pain_control_satisfaction_0_10`은 0–10 NRS (0=전혀 만족하지 않음, 10=매우 만족). 예전 1–7 칸은 없다.

## DND

Primary 제외의 source는 exported `full_window_dnd_no_alert`만이다 (창 **전체**가 당시 DND이고 표시된 알람=0).

`dnd_change_count`는 최초 설정 이후, 직전 유효값과 다른 저장만 실제 변경으로 보고, 마지막 실제 변경 시각부터 30분 이내(30분 포함)면 같은 episode다. 30분을 넘기면 1을 더한다. 같은 값 재저장과 최초 설정은 0이다.

`dnd_initial_enabled`, 시작·끝 분, `dnd_change_count`, `alarm_shown_count`, `alarm_suppressed_dnd_count`는 QC와 기술적 기술에 쓴다. JSON의 `dnd_policy_history[]`와 `notification_events[]`는 그대로다. 그 이력만으로 시점별 DND 구간을 완전히 다시 만들 수는 없다.

`posted/shown` ≠ 환자 acknowledgement.

## 과거 병동 종료설문

2026-09-25부터 연구 중단 때 부담·사용성 등 최종설문은 시행하지 않고 외래에서 수집한다. 외래 만족도·부담·사용성 문항과 퇴원일 미제출 QoR-15K 구제 수집은 유지한다. 과거 자료를 보존하기 위해 병동 `exit_survey_refused`, `usability_*`와 JSON `discontinuation.exit_usability`의 구조는 남겨 둔다. 신규 중단은 해당 답과 시행 메타데이터를 만들지 않는다. 따라서 `exit_survey_refused=0`을 설문 시행 또는 완료로 해석하지 않는다. `sample_clinical_export`의 병동 종료설문 완료/거부 사례는 이전 절차로 수집된 자료의 호환 예시다.

## 작성 시간

`opened_at`, `first_response_at`, `submitted_at`, `active_fill_sec`

`opened_at`은 환자가 해당 시점 PROM 화면을 연 시각이다. 입력 창이 시작된 시각이 아니고, 알람 전체화면만 뜬 것도 아니다.

벽시계 초는 시각을 빼서 계산. `time_to_complete_sec` / `elapsed_completion_duration_sec` 칸 없음.

시각 형식: `yyyy-MM-dd'T'HH:mm:ssXXX` (기기 시간대). CSV 불리언 `0`/`1`.

## LLM에 넣는 순서

1. README
2. ANALYSIS JSON 하나 (알람·DND·추적 종료 배열 포함)
3. 표가 필요하면 patients / assessments / outpatient_visits

넣지 말 것: `restricted_linkage`, 등록번호, 없는 wide 84열. 이벤트 전용 CSV는 기기에 없음.

## 운영 로그 (앱 밖)

정기 연구자 방문은 입원 중 평일(월–금) 하루 1회다. 토·일요일 정기 방문은 없다. 주말을 포함한 문제 대응은 별도 운영로그의 `unscheduled_support`로 남긴다. 앱에 정기 방문·비정기 지원·기술 사건 화면을 다시 넣지 않는다.

## 빠진 칸(의도)

`satisfaction`, `device_use_frequency`, `free_text`(PROM), `window_closed`, `includes_qor15`, `target_hour`(assessments 표), `record_kind`, `activation_screen_failure`, `time_to_complete_sec`, `elapsed_completion_duration_sec`, `submitted_before_alarm`, `additional_instruction_count`, `onboarding_duration_sec`, `patient_experience_completion_status`, `patient_experience_admin_context`, provenance의 Git commit 칸. 정기 방문·비정기 지원·기술 사건 파일. 이벤트 전용 CSV(`notification_events`/`dnd_history`/`follow_up`/`provenance`).
