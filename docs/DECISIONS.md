# Study decisions

Hermes·분석 LLM·다른 PC의 에이전트는 **이 파일을 연구 계약**으로 읽는다. 구현 세부는 링크한 문서로 간다. PRD_v1·옛 대화와 충돌하면 **이쪽이 맞다**.

프로토콜 식별자: `feasibility-v1.1`. 앱 1.85, Room 18, export_version **15**.

## Design that must hold

| 주제 | 결정 |
|---|---|
| 일정 | 술후 12시점 (4–72h). 창 ±1h(4–24h), ±2h(32–72h). T0 = 수술 종료. |
| 활성화 | 술후 스케줄은 **활성화** 후에만. 활성화 안 함은 스케줄 없음. 온보딩 도움 4는 활성화 차단. v16 `t0_activation_status=null` + 기존 수술종료 경로는 스케줄 허용(legacy). |
| 제출 | 시점당 최종 제출 1회. 제출 후 환자 재수정 없음. `EDIT_WINDOW_MINUTES`는 평가기 호환용이지 재수정 창이 아님. |
| 준수율 | **Primary** = alert-opportunity protocol-adherent completion. 분모는 `t0_activation_status=activated`이고 수술후 `planned_at`가 actual `discharge_datetime`보다 이전 또는 같으며 `full_window_dnd_no_alert=1`이 아닌 시점. `discharge_datetime`이 비어 있으면 퇴원으로 자르지 않음. `status`·`is_withdrawn`·`withdrawal_reason`·`missing_reason`으로 분모 자격을 뒤집지 않음. **all-scheduled** descriptive completion(`status=completed` / assessments 행)은 key secondary이며 Primary가 아님. |
| QoR-15K | preop·24h·48h·72h. 문항 11–15는 **이미 역채점**(높을수록 좋음). 총점 `qor15_total`. 분석 시 다시 뒤집지 말 것. |
| 식별자 | ANALYSIS: `study_id` / `visit_id`만. RESTRICTED_LINKAGE: `linkage_record_type` + 병동 `study_id` 또는 외래 `visit_id` + `patient_registration_number`. 나이·성별·시행일·PROM은 LINKAGE에 없음. 두 파일 모두 Downloads에 떨어지므로 운영상 분리. 최종 분석자료에는 등록번호를 빼고 비식별 longitudinal ID만 남긴다(그 ID는 앱이 만들지 않음). |
| DND 제외 | Primary 제외의 source는 exported `full_window_dnd_no_alert`(창 **전체**가 당시 DND이고 표시된 알람=0). `dnd_initial_*`와 `dnd_change_count`(최초 설정 제외, 실제 값 변경을 30분 rolling gap으로 묶은 episode)와 shown/suppressed count는 QC. 이력만으로 시점별 DND 구간을 완전히 다시 만들 수는 없음. `quiet_hours`(50% 겹침)는 **신규 부여·내보내기 없음**. |
| 기기사용 | `device_use_frequency` UI 폐기. 현 변수 `digital_self_efficacy_1to5`. |
| 온보딩 | 수집·보내기는 `onboarding_assistance_level`(0–4)만. `additional_instruction_count`·`onboarding_duration_sec`는 Room 잔여이며 신규 저장·ANALYSIS에 없음. |
| 중단 시 설문 | 2026-09-25 결정: 병동 연구 중단 시 만족도·부담·사용성 최종설문과 환자경험 의견을 즉시 묻지 않는다. 이 설문은 외래 방문 때 시행한다. 중단 사유와 (퇴원인 경우) 퇴원 시각을 고른 뒤 확인한다. 퇴원일의 미제출 QoR-15K 구제 수집은 유지하며, 저장 또는 미수집 선택 후 바로 중단 확인으로 간다. 기존 병동 종료설문 답·거부 기록은 보존하고 신규 중단에서 덮거나 완료/거부를 기록하지 않는다. |
| 자유기술 | PROM `free_text`는 신규 저장 안 함. `staff_note`는 연구진 시행상황·운영 메모. `patient_experience_comment`는 환자가 말한 앱 사용 경험을 연구진이 선택 입력(사용성 점수에 넣지 않음). 둘 다 성명·등록번호·병실을 적지 않음. `patient_experience_completion_status`·`patient_experience_admin_context`는 Room 잔여이며 ANALYSIS에 없음. |
| 퇴원 | `withdrawal_reason=discharge`는 administrative observation end이다. ePROM discontinuation rate나 feasibility failure로 세지 않는다. 등록이 끝나면 미제출 시점은 `status=missed`이다. `discontinued` status는 분석 파일에 없다. 중단 시각에 창이 아직 안 끝난 미제출만 `missing_reason=discharged`. 창이 이미 지나 놓친 시점은 그 이유를 덮지 않는다. DND로 놓친 시점은 `quiet_hours`를 넣지 않고 `full_window_dnd_no_alert`로 표시한다. Primary 분모는 `planned_at`와 actual `discharge_datetime`으로 자른다. 기존 제출은 지우지 않음. 시각은 **연구 중단 → 퇴원에 의한 중단**에서 기록. 퇴원일 달력에 예정된 QoR-15K(24h·48h·72h)를 아직 제출하지 않았으면 그 절차에서 1회 구제 수집할 수 있다. 이미 제출한 날은 다시 묻지 않는다. 놓쳤거나 DND로 알림이 억제된 경우에도 구제 수집은 가능하다. 구제 수집은 `pre_discharge_qor_rescue=1`이며 `status=completed`가 아니다. 일차 시간창 내 완료율에 넣지 않는다. 작성 시각은 `qor_rescue_submitted_at`, T0 이후 경과시간은 `qor_rescue_hours_since_t0`. 거부하거나 응답할 수 없으면 구제 수집 없이 미수집으로 남긴다. |
| 알림 진행 | 창이 끝나면 앱을 다시 열지 않아도 N+1 알람(window-expired). |
| 작성 시간 | `opened_at`, `first_response_at`, `submitted_at`, `active_fill_sec`. 벽시계 초 칸은 없음. |
| provenance | 앱/Room/프로토콜 버전은 씀. Git commit은 비움(주입하지 않음). |

## Export for analysis (LLM)

넣을 순서: `ANALYST_README` → ANALYSIS JSON 하나. 표가 필요하면 `patients.csv` + `assessments.csv` + `outpatient_visits.csv`.

넣지 말 것: wide 84열(없음), RESTRICTED_LINKAGE, 등록번호. 이벤트 전용 CSV는 기기에 만들지 않는다. 정기 방문·비정기 지원·기술 사건은 JSON에도 넣지 않는다.

빠진 칸(의도): `satisfaction`, `device_use_frequency`, `free_text`, `window_closed`, `includes_qor15`, `target_hour`, `record_kind`, `activation_screen_failure`, `time_to_complete_sec`, `elapsed_completion_duration_sec`, `submitted_before_alarm`, `additional_instruction_count`, `onboarding_duration_sec`, `patient_experience_completion_status`, `patient_experience_admin_context`, `git_commit`. 이벤트 전용 CSV(`notification_events`/`dnd_history`/`follow_up`/`provenance`)는 기기에 없고 열 사전에도 없음.

상세·열 사전: [`analysis_guide.md`](analysis_guide.md), [`export_spec.md`](export_spec.md), [`sample_clinical_export/`](sample_clinical_export/).

## Status / missing_reason

- `completed` | `pending` | `active` | `missed`
- 등록이 끝난 환자(`is_withdrawn=1`)의 미제출 시점은 `missed`. `pending`/`active`/`discontinued`는 분석 status에 없음.
- `missing_reason`: `refused` | `discharged` | `other`. 창이 지났고 이유 없으면 빈 칸 + `missed`. DND는 `full_window_dnd_no_alert`.

## Not measured / operational

- 알림 `posted/shown` ≠ 환자 acknowledgement. 앱은 acknowledgement를 재지 않음.
- ANALYSIS와 LINKAGE가 같은 Downloads에 저장됨. 분석 프롬프트에 LINKAGE를 넣지 말 것.
- 정기 연구자 방문은 입원 중 **평일(월–금) 하루 1회**다. 토·일요일 정기 방문은 없다. 주말 포함 문제 대응은 앱 밖 운영로그의 `unscheduled_support`로 남긴다. 앱에 정기 방문·비정기 지원·기술 사건 UI를 다시 넣지 않는다.
- OEM 배터리·정확한 알람·재부팅 후 세션은 기기 수동 확인. [`device_followups.md`](device_followups.md).

## Multi-tablet (3대)

클라우드 동기화 없음. 각 태블릿 Room은 그 기기만. 보내기는 **그 기기 스냅샷**이다. 앱은 3대 파일을 합치지 않는다.

| | 병동 태블릿 (등록·술후 12시점) | 외래 태블릿 |
|---|---|---|
| 수집 | `study_id` + 등록번호 + 시점 PROM | 등록번호 + 나이/성별/시행일. **그 기기에 병동 등록이 없어도 됨** |
| ANALYSIS | `patients` / `assessments` (`study_id`) | `outpatient_visits` (`visit_id`만). `study_id`·등록번호 없음 |
| LINKAGE | `ward` 행: `study_id` + 등록번호 | `outpatient` 행: 제출된 방문마다 `visit_id` + 등록번호. 병동 환자가 없어도 행을 만듦 |

같은 환자라도 병동 JSON의 `assessments` 안에 외래가 들어가지 않는다. `outpatient_visits`는 파일 최상위 배열이다.

**제한 연결파일로만** 등록번호를 맞춰 병동 `study_id`와 외래 `visit_id`를 붙일 수 있다. 붙인 뒤 ANALYSIS의 `age_years`, `sex`는 close-miss 보조 확인용이다. 최종 분석자료에는 등록번호를 제거하고, 앱 밖 비식별 longitudinal ID만 남긴다.

**합본 분석:** 3대 보내기를 한곳에 모은다. 분석 프롬프트에는 LINKAGE를 넣지 않는다. 병동 태블릿이 둘이면 `study_id`가 기기 간에 겹치지 않게 운영한다(앱은 자동으로 막지 않음). 또는 합칠 때 `device_label`/`export_id`를 붙인다.

그 밖의 운영 함정:

- `study_id` 일련번호는 **기기 안**에서만 유일. 병동 태블릿이 둘이면 둘 다 `Welpass-001`을 만들 수 있다.
- JSON `device_label`은 보내기 1건에 문자열 하나(관리자가 적은 이름). 행마다 없고, 비어 있을 수 있다.
- `docs/sample_clinical_export/`는 **한 DB에 병동 설문과 외래 설문을 같이 넣은 예시**이다. 3대 운영의 합본이 아니다.

## Spec map

| 문서 | 역할 |
|---|---|
| [`analysis_guide.md`](analysis_guide.md) | 분석 해석·합본·조인 |
| [`assessment_schedule_final.md`](assessment_schedule_final.md) | 시점·창·알람 간격 |
| [`export_spec.md`](export_spec.md) | 보내기 v13 |
| [`domain_schema.md`](domain_schema.md) | Room 필드 |
| [`admin_patient_flows.md`](admin_patient_flows.md) | 직원/환자 흐름 |
| `PRD_v1.md`, `timepoint_engine.md` | 초기 문서. 충돌 시 이 파일·schedule_final이 우선 |

## Open (연구 쪽)

- IRB/식별자 운영: 연결파일 보관 주체·폐기는 앱이 강제하지 않음.
- 분석 스크립트·통계 모형은 이 저장소 밖(Hermes 논의)에서 정함.
