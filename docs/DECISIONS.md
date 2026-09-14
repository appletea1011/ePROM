# Study decisions

Hermes·분석 LLM·다른 PC의 에이전트는 **이 파일을 연구 계약**으로 읽는다. 구현 세부는 링크한 문서로 간다. PRD_v1·옛 대화와 충돌하면 **이쪽이 맞다**.

프로토콜 식별자: `feasibility-v1.1`. 앱 1.82, Room 17, export_version **12**.

## Design that must hold

| 주제 | 결정 |
|---|---|
| 일정 | 술후 12시점 (4–72h). 창 ±1h(4–24h), ±2h(32–72h). T0 = 수술 종료. |
| 활성화 | 술후 스케줄은 **활성화** 후에만. 활성화 안 함은 스케줄 없음. 온보딩 도움 4는 활성화 차단. v16 `t0_activation_status=null` + 기존 수술종료 경로는 스케줄 허용(legacy). |
| 제출 | 시점당 최종 제출 1회. 제출 후 환자 재수정 없음. `EDIT_WINDOW_MINUTES`는 평가기 호환용이지 재수정 창이 아님. |
| 준수율 | 분모 = 시점 행. 분자 = `status=completed`. `discontinued`는 중단 후 미제출 시점. `is_withdrawn`은 환자 플래그(이미 낸 행은 completed). |
| QoR-15K | preop·24h·48h·72h. 문항 11–15는 **이미 역채점**(높을수록 좋음). 총점 `qor15_total`. 분석 시 다시 뒤집지 말 것. |
| 식별자 | ANALYSIS: `study_id` / `visit_id`만. RESTRICTED_LINKAGE: `study_id` + `patient_registration_number`만. 두 파일 모두 Downloads에 떨어지므로 운영상 분리. |
| DND 제외 | `full_window_dnd_no_alert` = 창 **전체**가 당시 DND이고 표시된 알람=0. `quiet_hours`(50% 겹침)는 **신규 부여·내보내기 없음**. |
| 기기사용 | `device_use_frequency` UI 폐기. 현 변수 `digital_self_efficacy_1to5`. |
| 온보딩 | 수집·보내기는 `onboarding_assistance_level`(0–4)만. `additional_instruction_count`·`onboarding_duration_sec`는 Room 잔여이며 신규 저장·ANALYSIS에 없음. |
| 자유기술 | PROM `free_text`는 신규 저장 안 함. 환자경험 메모는 `patient_experience_comment`. 연결된 환자 탭의 특이사항은 `staff_note`(ANALYSIS `patients` / JSON에 있음). `patient_experience_completion_status`·`patient_experience_admin_context`는 Room 잔여이며 ANALYSIS에 없음. |
| 퇴원 | `discharge_datetime`은 중단 실패가 아님. 기존 설문을 지우지 않음. 시각은 **연구 중단 → 퇴원에 의한 중단**에서 기록. |
| 알림 진행 | 창이 끝나면 앱을 다시 열지 않아도 N+1 알람(window-expired). |
| 작성 시간 | `opened_at`, `first_response_at`, `submitted_at`, `active_fill_sec`. 벽시계 초 칸은 없음. |
| provenance | 앱/Room/프로토콜 버전은 씀. Git commit은 비움(주입하지 않음). |

## Export for analysis (LLM)

넣을 순서: `ANALYST_README` → ANALYSIS JSON 하나. 표가 필요하면 `patients.csv` + `assessments.csv` + `outpatient_visits.csv`.

넣지 말 것: wide 84열(없음), RESTRICTED_LINKAGE, 등록번호. 이벤트 전용 CSV는 기기에 만들지 않는다. 정기 방문·비정기 지원·기술 사건은 JSON에도 넣지 않는다.

빠진 칸(의도): `satisfaction`, `device_use_frequency`, `free_text`, `window_closed`, `includes_qor15`, `target_hour`, `record_kind`, `activation_screen_failure`, `time_to_complete_sec`, `elapsed_completion_duration_sec`, `submitted_before_alarm`, `additional_instruction_count`, `onboarding_duration_sec`, `patient_experience_completion_status`, `patient_experience_admin_context`, `git_commit`. 이벤트 전용 CSV(`notification_events`/`dnd_history`/`follow_up`/`provenance`)는 기기에 없고 열 사전에도 없음.

상세·열 사전: [`analysis_guide.md`](analysis_guide.md), [`export_spec.md`](export_spec.md), [`sample_clinical_export/`](sample_clinical_export/).

## Status / missing_reason

- `completed` | `pending` | `active` | `missed` | `discontinued`
- `missing_reason`: `refused` | `discharged` | `other`. 창이 지났고 이유 없으면 빈 칸 + `missed`.

## Not measured / operational

- 알림 `posted/shown` ≠ 환자 acknowledgement. 앱은 acknowledgement를 재지 않음.
- ANALYSIS와 LINKAGE가 같은 Downloads에 저장됨. 분석 프롬프트에 LINKAGE를 넣지 말 것.
- OEM 배터리·정확한 알람·재부팅 후 세션은 기기 수동 확인. [`device_followups.md`](device_followups.md).

## Multi-tablet (3대)

클라우드 동기화 없음. 각 태블릿 Room은 그 기기만. 보내기는 **그 기기 스냅샷**이다. 앱은 3대 파일을 합치지 않는다.

| | 병동 태블릿 (등록·술후 12시점) | 외래 태블릿 |
|---|---|---|
| 수집 | `study_id` + 등록번호 + 시점 PROM | 등록번호 + 나이/성별/시행일. **그 기기에 병동 등록이 없어도 됨** |
| ANALYSIS | `patients` / `assessments` (`study_id`) | `outpatient_visits` (`visit_id`만). `study_id`·등록번호 없음 |
| LINKAGE | `study_id` + 등록번호 (`patients` 행만) | 병동 등록이 없으면 **빈 파일**. `visit_id` 행 없음 |

같은 환자라도 병동 JSON의 `assessments` 안에 외래가 들어가지 않는다. `outpatient_visits`는 파일 최상위 배열이다.

**지금 산출물만으로는 병동 PROM과 외래 QoR를 같은 환자로 붙일 수 없다.** `visit_id` ↔ 등록번호는 DB에만 있다.

**합본 분석 (유지):** 3대 보내기를 한곳에 모은다. 병동은 `study_id` 패널, 외래는 `visit_id` 방문 단위로 **따로** 본다. 스키마는 바꾸지 않는다. 병동 태블릿이 둘이면 `study_id`가 기기 간에 겹치지 않게 운영한다(또는 합칠 때 `device_label`/`export_id`를 붙인다).

그 밖의 운영 함정:

- `study_id` 일련번호는 **기기 안**에서만 유일. 병동 태블릿이 둘이면 둘 다 `Welpass-001`을 만들 수 있다.
- JSON `device_label`은 보내기 1건에 문자열 하나(관리자가 적은 이름). 행마다 없고, 비어 있을 수 있다.
- `docs/sample_clinical_export/`는 **한 DB에 병동 설문과 외래 설문을 같이 넣은 예시**이다. 3대 운영의 합본이 아니다.

## Spec map

| 문서 | 역할 |
|---|---|
| [`analysis_guide.md`](analysis_guide.md) | 분석 해석·합본·조인 |
| [`assessment_schedule_final.md`](assessment_schedule_final.md) | 시점·창·알람 간격 |
| [`export_spec.md`](export_spec.md) | 보내기 v12 |
| [`domain_schema.md`](domain_schema.md) | Room 필드 |
| [`admin_patient_flows.md`](admin_patient_flows.md) | 직원/환자 흐름 |
| `PRD_v1.md`, `timepoint_engine.md` | 초기 문서. 충돌 시 이 파일·schedule_final이 우선 |

## Open (연구 쪽)

- IRB/식별자 운영: 연결파일 보관 주체·폐기는 앱이 강제하지 않음.
- 분석 스크립트·통계 모형은 이 저장소 밖(Hermes 논의)에서 정함.
