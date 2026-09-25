# Current work

갱신: 2026-09-25. 코딩 세션이 바뀌면 이 파일만 고치면 된다. 연구 계약은 [`DECISIONS.md`](DECISIONS.md).

## Goal

feasibility v1.1을 앱에 넣고, 분석 파일이 LLM(Hermes 포함)이 오해 없이 읽게 만든다.

## Completed

- P0: 활성화/미활성화, 창 만료→N+1 알람, DND 최초+이력, notification lifecycle, `full_window_dnd_no_alert`, `discharge_datetime`, ANALYSIS vs LINKAGE
- P1: 디지털 자기효능, 설문 텔레메트리, 환자경험 코멘트, 추적종료·방문·지원·기술사건, provenance(커밋 해시 없음)
- P2: 제출 불변, Room 16→17 가산 마이그레이션, schema export, 문서
- 기기 instrumentation 46/46 (등록번호 단언을 visit_id/study_id로 수정한 뒤)
- 태블릿 TB336FU(`HA2DZ46F`)에 debug **1.84** 설치 (2026-09-22 12:24, `versionCode` 184). Room 17이라 병동 DB는 덮지 않음. 분석 status는 completed 또는 missed. 72시간 창이 닫히면 환자 연결만 자동 해제.
- 태블릿 TB335FC(`HA2DXGNW`)에 debug **1.84** 설치 (2026-09-22 17:56, `versionCode` 184). 기존 1.41 DB는 지우지 않고 Room 17로 올렸고, 앱이 떠 있는 것을 확인함.
- 2026-09-22 `:app:testDebugUnitTest` 259개 통과, 실패 0. 병동 태블릿 connected 테스트는 실제 DB 보호를 위해 돌리지 않음. `ActivationPreflightTest`의 export 버전 단언을 14로 맞춤.
- 2026-09-24 데이터 화면에서 「수술 전 설문 데이터」 표를 뺌. 지금 등록의 수술전 답은 병동 시트 수술 전 칸. 예전 `PREOP-` 행은 DB·보내기에 남고 그 표에는 더 이상 안 나옴. 미제출 이유 안내에서 방해금지 자동 기록 문구를 뺌.
- 2026-09-24 등록 연구 목록에 ePROM을 추가. Study ID 예: `ePROM-001`.
- 2026-09-25 최종 제출은 `commitFinalProm` 한 트랜잭션이다. 이미 제출된 시점은 다시 쓰지 않는다. 구제 수집·필수 문항 누락·수술후 창 밖·잠긴 환자 불일치면 완료로 저장하지 않는다. CSV 공통 encoder는 쉼표·따옴표·줄바꿈을 감싼다. 분석·연결 보내기는 각각 한 읽기 트랜잭션이다. 삭제도 한 트랜잭션이다. 등록번호 중복 확인과 환자 행 삽입도 한 트랜잭션이다. 알림 표시 실패는 `delivery_failed`로 남긴다. 정확한 알람이 거절되면 부정확한 알람으로 넘기지 않는다. 시각·시간대·날짜 변경 시 T0는 그대로 두고 알람만 다시 잡는다. 제출 확인 버튼은 처리 중 다시 누르지 못한다.
- 2026-09-25 `:app:testDebugUnitTest` 270개 통과, `:app:lintDebug`와 `:app:assembleDebug`도 통과. 병동 태블릿 connected 테스트와 실기기 알람 점검은 하지 않음.
- 72시간 시점의 입력 창(±2시간)이 닫히면 태블릿의 환자 연결만 자동으로 해제한다. `is_withdrawn`으로 바꾸지 않는다. 그 시각 이후 수술후 시점은 `completed` 또는 `missed`이다.
- UI: 수술전 미제출 임의 종료 시 등록 삭제(Study ID 재사용). 수술 종료 전달은 T0만, 「드랍」=활성화하지 않음. 연결된 환자에서 퇴원·추적·방문·지원·기술 입력 제거. 퇴원 시각은 연구 중단(퇴원)에서 기록.
- **export_version 9**: 정기 방문·비정기 지원·기술 사건을 ANALYSIS 카탈로그·JSON·열 사전·`file_map`에서 뺌. 기기 묶음은 README + JSON + 표 3개. JSON에는 알람·DND·추적 종료만. Room 테이블은 그대로.
- **export_version 10**: `additional_instruction_count`·`onboarding_duration_sec`를 ANALYSIS CSV/JSON에서 뺌. 수집은 `onboarding_assistance_level`만. Room 칸은 가산 마이그레이션으로 남기고 신규 저장 시 0으로 덮지 않음.
- **export_version 11**: DND 제외 칸 이름을 `dnd_unalerted_opportunity` → `full_window_dnd_no_alert`.
- **export_version 12**: `patient_experience_completion_status`·`patient_experience_admin_context`를 ANALYSIS에서 뺌. `staff_note`를 `patient_experience_comment` 왼쪽 칸으로 추가. 기기에서 쓰지 않는 이벤트 CSV(`notification_events`/`dnd_history`/`follow_up`/`provenance`)를 열 사전·`file_map`에서 삭제. Room 칸은 그대로.
- **export_version 13**: `dnd_initial_start/end_minute_of_day`와 30분 sessionized `dnd_change_count`를 patients에 추가. RESTRICTED_LINKAGE에 제출 외래 `visit_id` 행 추가. Primary와 all-scheduled 준수율을 문서에서 분리. `patient_experience_comment` 라벨을 환자 구두의견으로 명확히 함.
- **활성화 전 확인**: 「활성화하고 이 환자에게 전달」 전에 알림 표시·정확한 알람이 없으면 활성화하지 않음. 전체 화면 알림·배터리 최적화 제외는 경고 후 계속 가능. 병원 표준시와 기기 시각을 연구진이 확인하고, 5분 미만 확인 전에는 활성화하지 않음. 설정에서 돌아오면 확인을 다시 받음. Room·export는 그대로.
- 외래 QoR: 통증 조절 만족도(0–10)와 전반적 부담(0–10)을 **한 화면**. 총 10쪽. 2026-09-25 결정에 따라 연구 중단 종료설문은 제거하고 외래 설문은 유지.
- 연결된 환자 탭: 연구진 특이사항·환자경험 부가 기록의 작은 설명글 제거 (제목·입력칸은 유지).
- 10케이스 샘플을 실제 경로(등록→수술전→온보딩→활성화→시점)로 다시 채움. `docs/sample_clinical_export/` 갱신.
- 인수인계 파일: `AGENTS.md`, `.cursor/rules/project.mdc`, 이 파일, `DECISIONS.md`
- 분석 해석본 `docs/analysis_guide.md`, 열 사전·파일 지도, `AnalysisDocsSyncTest`
- 3명 합성 예시: [`sample_three_cases/`](sample_three_cases/). Welpass-901은 72h까지 제출 후 외래 1회. Maxigesic-901은 퇴원 중단(이미 낸 시점만 completed). Welpass-902는 16h만 거부하고 72h까지 진행.

## 2026-09-25 Codex 후속 검토

검토 기준: 구현 `8ddb3e49f574d93c96de81b4f2f3a201d0685349`와 문서 `e30c5e214925ff6fbb94a5202d83955aa0eaa6b2`의 전체 diff. 별도 로컬 복제본에서 검토·수정했다.

- 최종 제출의 응답·시점 transaction, 이미 제출된 행의 no-op, commit 뒤 알람 취소, ANALYSIS/RESTRICTED_LINKAGE 각각의 snapshot과 transaction 밖 파일 쓰기를 확인했다. CSV·JSON은 같은 ANALYSIS snapshot을 사용하고 외래 초안은 LINKAGE snapshot에서 제외된다.
- 수술전 최종 제출에서 필수 디지털 자기효능(1–5)을 재검사하고, 연구 중단된 환자의 미제출 응답을 완료 처리하지 않는다. 기존 최종 응답은 다시 쓰지 않는다.
- 등록 transaction에 최초 DND 이력과 수술전 시점 생성도 포함했다. 중간 SQL 실패 시 환자만 남지 않는다.
- 삭제 transaction에서 DND 이력·구형 기술 사건과 `study_id`로 연결된 고아 알림 로그도 삭제한다. 다른 환자·관리자 PIN·기기 설정은 보존한다. 표를 없애거나 Room schema를 변경하지 않았다.
- 이벤트 CSV에서 기존 개별 escaping과 공통 encoder가 겹치던 이중 인코딩을 수정했다. CSV exporter 테스트는 따옴표·쉼표·CR/LF를 해석하는 parser로 검사한다.
- 정확한 알람 권한 거절은 예외 전파 대신 실패 결과를 반환한다. 동기화·DND 재예약·반복 예약 호출자는 `exact_alarm_unavailable`을 남기며 OS 예약 시각·표시 시각은 비운다. UI 호출은 안내를 표시한다. 부정확한 알람으로 대체하지 않는다.
- 알림/채널 차단 상태에서 `notify()`가 예외 없이 반환해도 표시 성공으로 세지 않는다. 화면 호출도 실패하면 `delivery_failed`이며 즉시 재시도를 허용한다. 중복 억제의 10초는 `elapsedRealtime`으로 계산하여 날짜를 뒤로 돌려도 다음 알람을 막지 않는다. OS가 화면 요청을 실제로 표시했는지는 실기기 미검증이다.
- 새 `PromTransactionAuditTest`는 중간 예외 rollback, 중복 제출, autosave/submit·rescue/submit 경합, 필수 문항·잠금·창·구제 차단, 중단 후 preop 차단, 등록 중복 경합/rollback, export/write 경합, invariant/rescue export, 삭제 rollback·보존 범위, 알람 실패 이벤트를 검증한다.
- `RoomMigration17To18Test`는 저장소의 전체 `17.json`으로 DB를 만들고 production Room으로 열어 전체 18 schema 검증과 기존 응답·세션·알림·DND·PIN·기기 설정 보존을 확인한다. assessments-only SQL 테스트를 대체했다.
- `NotificationSchedulerTest`와 `ReminderDeliveryTest`는 정확한 알람 SecurityException, 알림 차단/화면 실패, 실패 후 재시도·중복 구분, 벽시계 역행을 검증한다.
- 최종 검증: `:app:testDebugUnitTest` **68 suites / 289 tests / 실패·오류·skip 0**, `:app:lintDebug`, `:app:assembleDebug`, `git diff --check` 통과. unit task는 실제 실행되었고 `UP-TO-DATE` 통과가 아니다. 기존 테스트가 다시 생성한 샘플 파일은 이번 변경에서 제외했다. connected 테스트·설치·실기기 점검은 하지 않았으며 마지막 확인 설치는 여전히 debug 1.84이다.

## 2026-09-25 연구 중단 종료설문 제거

- 사용자 결정에 따라 중단 직후 부담·사용성 문항, 종료설문 거부 단계, 환자경험 의견 입력과 해당 저장·완료 메타데이터 생성을 제거했다. 최종설문은 외래에서 시행하며 외래 화면·검증·저장은 그대로다.
- 흐름은 `중단 사유/퇴원 시각 → (퇴원일 미제출 QoR-15K가 있으면 구제 수집 또는 미수집 선택) → 중단 확인`이다. 당일 QoR를 이미 제출했거나 구제 대상이 없으면 바로 확인한다. 구제 수집과 중단의 transaction 및 구제 저장 거절 시 중단하지 않는 동작을 유지했다.
- 과거 병동 종료설문 답·거부·의견을 삭제하거나 덮지 않는다. Room/export 구조를 유지하고 분석 가이드에 과거 필드 해석과 신규 미수집을 구분해 적었다.
- 검증: `:app:testDebugUnitTest` **69 suites / 294 tests / 실패·오류·skip 0**, `:app:lintDebug`, `:app:assembleDebug`, `:app:compileDebugAndroidTestKotlin`, `git diff --check` 통과. UI 4경로(일반 중단, QoR 대상 없음, 미수집, 15문항 수집 후 확인)와 종료설문 신규 기록 없음·기존 답 보존을 검사했다. instrumentation은 소스 컴파일만 했고 connected 실행·기기 설치는 하지 않았다.

## Remaining

코드에 아직 없는 것. 구현한 것처럼 적지 않는다.

- [ ] 분석 보내기 manifest, 파일별 SHA-256, 바이트 길이, 공통 `export_id`를 파일 이름에 넣기
- [ ] 보내기 파일을 모두 쓴 뒤에만 공개하고, 중간 실패 시 이번 묶음을 지우기
- [ ] 재부팅 뒤 알람 재등록의 지속적 재시도와 권한 이외 실패 처리. 정확한 알람 권한 거절 기록은 위 후속 수정에 포함
- [ ] 삭제 전 검증된 보내기(해시·건수·PC 복사 확인)가 없으면 전체 삭제를 막기
- [ ] 등록번호 unique index. 기존 데이터 충돌 가능해서 마이그레이션하지 않음
- [ ] 연구가 끝난 뒤에만: Room의 정기 방문·비정기 지원·기술 이벤트 표와 `is_preop_only` 칸을 정리. 연구가 진행되는 동안은 이미 설치된 태블릿 DB를 위해 남긴다.

실기기에서 하지 않은 것. 결과는 미검증이다. 절차는 [`device_followups.md`](device_followups.md). 테스트 환자 `99999999`만.

- [ ] TB336FU·TB335FC에 현재 앱 설치 후 수동 점검. 태블릿에 설치된 마지막 확인 버전은 debug **1.84**이다
- [ ] 알람: foreground, background, 프로세스 종료, 화면 꺼짐, 잠금, 재부팅, Doze, 배터리 최적화
- [ ] 권한 해제: 알림, 전체 화면, 정확한 알람
- [ ] 날짜를 하루 앞당김, 하루 뒤로 옮긴 뒤 원복, 시간대 변경, 자정을 넘는 방해금지
- [ ] 제출 직전·직후 알람, 여러 시점 연속, 72시간 창이 닫힌 뒤 연결 해제
- [ ] Hermes와 연구 설계·분석 논의 (`DECISIONS.md` + `analysis_guide.md` + `sample_clinical_export/`)
- [ ] 3대 보내기 합본 시 병동 `study_id`가 기기 간에 안 겹치게 운영

## Important decisions (this thread)

- LLM에는 wide CSV를 주지 않는다. JSON이 원본.
- 연 시각은 `opened_at` 하나. 벽시계 초는 시각으로 계산. `active_fill_sec`만 유지.
- `opened_at` = 환자가 PROM 화면을 연 시각. 입력 창 시작·알람 전체화면만 뜬 것은 아님.
- `qor15_total`은 남김 (2부 재역채점 방지).
- `quiet_hours`는 DB에 남아 있어도 내보낼 때 비운다. 창이 지났으면 `status=missed`.
- 환자 단위 칸은 `patients` / JSON 환자 객체에만. 시점 행에 반복하지 않음.
- 병동 태블릿 ≠ 외래 태블릿. 합본 분석은 병동(`study_id`)과 외래(`visit_id`)를 붙이지 않고 각각 본다.
- 연결된 환자 메모 = `staff_note`(연구진 특이사항). ANALYSIS `patients`에서 환자경험 메모 왼쪽. 환자경험 자유기술은 직원 선택 입력만.
- 환자경험 완료상태·시행맥락은 운영 메타데이터라 보내지 않는다. Room에는 남김.
- 통증 조절 만족도 = 0–10 NRS.
- 수술전 미제출 등록은 임의 종료 시 삭제하고 Study ID를 재사용한다.
- 퇴원 시각은 연구 중단(퇴원)에서만 기록. 연결된 환자 탭의 추적/정기방문/비정기지원/기술이벤트 입력은 없앤다.
- 직원 화면에서 지운 방문·지원·기술은 보내기에도 넣지 않는다. `follow_up`은 연구 중단 시 자동 기록이라 JSON에 남긴다.
- 온보딩은 도움 수준 0–4만 수집·보낸다. 추가 설명 횟수·온보딩 시간은 수집하지 않는다.
- DND 제외 칸 이름은 `full_window_dnd_no_alert`.

## Do not

- 병동 실제 환자 DB가 있는 기기에서 connected 테스트·데이터 삭제
- QoR 문구·역채점·12시점 변경
- 커밋 해시를 provenance에 지어 넣기
- 요청 없이 commit/push
