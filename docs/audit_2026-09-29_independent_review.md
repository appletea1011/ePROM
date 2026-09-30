# 독립 감사 2026-09-29 — 오류 수정·시각 디테일·워크플로우

기존 구현을 맡지 않은 리뷰어가 코드·테스트·실행 결과만으로 확인했다. 개발 문서의 "통과" 주장은 근거로 쓰지 않았다. 근거 수준은 **정적 추론 / 테스트 재현 / 실기기 재현**으로 구분한다. 실기기 재현은 이번에 하지 않았다(설치 금지).

## 1. 기준 상태

| 항목 | 값 |
|---|---|
| 원격 `origin/main` | `1e6afb40aef9e935c2a23515c3a6f34807b413bb` (PR #4 병합) |
| 로컬 시작점 | 처음 `e30c5e2`(원격보다 뒤). fast-forward 후 `1e6afb4`. 작업 전 dirty 파일 4개는 CRLF/LF만 달라 내용 변경 0 |
| 작업 브랜치 | `audit/independent-review-2026-09-29` (commit 안 함) |
| 앱 | 1.85 (`versionCode` 185) — `app/build.gradle.kts` |
| Room | 18, `exportSchema=true`, 스키마 `17.json`·`18.json` |
| export_version | 16 — `ExportSchema.VERSION` |
| 기준 단위시험 (수정 전, `--rerun-tasks`) | 70 suites / 306 tests / 실패·오류·skip 0 |

### 문서 불일치

| 위치 | 적힌 값 | 실제 | 처리 |
|---|---|---|---|
| `docs/DECISIONS.md` Spec map | `export_spec.md` = "보내기 v13" | v16 | 이번에 수정 |
| `docs/assessment_schedule_final.md:6` | versionName 1.76, Room 17 | 1.85, Room 18 | 이번에 수정 |
| `StudyProtocol.CONFIGURATION_VERSION` | `eprom-room17-feasibility-v1.1` | Room 18 | **보류**: 기술사건 `configuration_ref`에 들어가는 값이라 바꾸면 기록 의미가 달라짐. 연구자 판단 필요 |
| `docs/CURRENT_WORK.md` Remaining | "manifest·SHA-256 없음" | RESTRICTED_LINKAGE에는 manifest+SHA-256 있음. ANALYSIS 묶음에는 없음 | 이번에 문구 정정 |
| `AGENTS.md` | export_version 16 | 16 | 일치(이전 검토 때의 불일치는 해소됨) |
| `analysis_guide.md`·`DECISIONS.md` 퇴원 종료 경계 | `withdrawn_at` = 경계 | 확정 설계: 경계는 **실제로 병동 수집을 멈춘 시각**. 확인 버튼이 늦으면 운영기록으로 판정 | **보류**: 분석 계약 문구 변경 → 승인 요청 B-1 |

## 2. 상태 전이 지도와 실패·복구 경계

```
[등록] enrollPatient ── tx: 환자+최초 DND 이력+수술전 시점
   │  (수술전 미제출 임의 종료 → abandonIncompleteEnrollment: 삭제, Study ID 재사용)
[수술전 설문] 자동저장(tx 확인) → commitFinalProm(tx)
[온보딩 0–4] recordOnboarding (4면 활성화 차단)
[전달] confirmHandoff
   ├ 활성화하지 않음 → doNotActivatePostoperative (일정 없음)
   └ activatePostoperative ── ★수정: tx(활성화 상태 + 12시점 일정 + 알람 슬롯)
        → lockPatientSession(일정 재확인 후 잠금) → 알람 동기화(commit 뒤)
[병동 12시점] 창 ±1h/±2h
   자동저장 savePromResponseIfStillOpen(tx) / 텔레메트리 ★수정: tx
   최종 제출 commitFinalProm(tx: 응답+시점+마지막이면 연결 해제) → 알람 취소(commit 뒤)
   이번만 거부 → setMissingReason ★수정: tx
   창 만료 → N+1 알람 (window-expired)
[연구 중단] confirmStudyDiscontinuation(tx: 퇴원 구제 QoR + 중단 + 미제출 이유 + 연결 해제)
[정상 종료] 72h 제출(같은 tx에서 해제) 또는 T0+74h 무음 콜백 / 재부팅·시각 변경·앱 복귀 시 재검사
[외래] startOutpatientVisit → 자동저장 ★수정: tx → 최종 제출 ★수정: tx
[보내기] ANALYSIS 읽기 tx 스냅샷(불변식 INV-1/2/4/7 위반 시 중단) → 파일 쓰기(tx 밖, 파일별 순차)
         RESTRICTED_LINKAGE 읽기 tx 스냅샷 → CSV + manifest(SHA-256)
[회수·재사용] deleteStudyPayloadAndClearSessionLockIfNeeded / deleteAll (tx, 알람은 호출 측이 먼저 취소)
```

| 경계 | 중간 실패 시 | 복구 |
|---|---|---|
| 등록 | 전체 rollback (기존 테스트) | 재시도 |
| 활성화 | **수정 전**: `activated`+일부 시점만 남고 대기 목록에서 사라짐. **수정 후**: 전부 rollback, 대기 목록 유지 | 같은 화면에서 재시도 |
| 활성화 후 잠금 실패 | 활성화·일정은 저장됨, 잠금 없음 | 「다시 연결」 경로(일정 재확인 포함) |
| 최종 제출 | rollback (기존 테스트) | 재시도 |
| 중단+구제 | 구제 저장 거절 시 중단 안 함 (기존 테스트) | 이전 단계로 |
| 보내기 파일 쓰기 | 앞 파일은 공개, 뒤 파일 없음 가능 | 다시 보내기. 원자적 묶음은 미구현(Remaining) |
| 정상 종료 콜백 | 정확한 알람 거절 시 `exact_alarm_unavailable` 기록, 해제는 다음 앱 복귀/재부팅/시각 변경 때 | 실기기 미검증 |

### 프로토콜 필수 동작 대조

| 필수 동작 | 코드 | 테스트 | export | 운영 |
|---|---|---|---|---|
| 12시점·창 | `AppConstants.TARGET_HOURS`, `TimepointEvaluator` | 기존 | `planned_at`, 창 | — |
| QoR-15K 24/48/72 | `QOR15_TARGET_HOURS` | 기존 | `qor15_*`, `qor15_total` | — |
| 퇴원 QoR 1회 구제, 정규 완료 아님 | `DischargeDayQorRescue`, `saveDischargeQorRescue` | 기존 | `pre_discharge_qor_rescue=1` | — |
| 병동 종료 당일 설문 없음 | 중단 흐름에서 제거됨 | 기존 UI 테스트 | 과거 값 보존 | — |
| 외래 설문 적격성(동의·내원·능력·종료 사유) | **앱이 판정하지 않음**(외래 태블릿에 병동 자료 없음) | — | — | 운영 확인. 앱 문구도 판정을 주장하지 않음 |
| 연구자 판단 중단·전체 동의철회자 외래 제외 | 사유 코드에 **동의철회 없음**(`patient_request`와 구분 불가) | — | `withdrawal_reason` | 승인 요청 B-2 |
| 임상 악화 일시 중단/재개 | 앱 기능 없음(중단만 있음) | — | — | 운영로그. 승인 요청 B-2 |
| 퇴원 경계 = 실제 수집 중단 시각 | `withdrawn_at` = 확인 버튼 시각만 기록 | — | `withdrawn_at` | 지연 확인 판정 절차 문서 없음. 승인 요청 B-1 |
| 72h 자동 해제 | 마지막 제출 tx / T0+74h 콜백 / 복귀 시 재검사 | 기존 8+ | — | 실기기 미검증 |

## 3. 결함 목록

### 즉시 고친 것 (범위 좁은 원자성 수정, 프로토콜·스키마·화면 불변)

| # | 우선 | 위치 | 상태 전이 / 재현 조건 | 영향 | 근거 | 수정 | 회귀시험 |
|---|---|---|---|---|---|---|---|
| F-1 | **P0** | `PostOpRepository.saveOutpatientVisitDraft`/`finalizeOutpatientVisit` | 외래 마지막 답 선택 후 0.45초(debounce) 안에 제출 → 자동저장이 초안을 읽고, 제출이 끝난 뒤 `isDraft=true`로 덮어씀 | 제출 방문이 초안으로 돌아가 ANALYSIS·LINKAGE에서 **조용히 빠짐** | 테스트 재현 (수정 전 실패: "submitted visit went back to draft") | 두 함수를 `withTransaction`으로 | `IndependentAuditRaceTest.stale_outpatient_autosave_cannot_reopen_a_submitted_visit` |
| F-2 | **P0** | `activatePostoperative` | 활성화 상태 저장 뒤 일정 삽입 중 SQL 실패 | `activated`+일부 시점만 남고 대기 목록에서 빠짐 | 테스트 재현 (수정 전: status=`activated`) | 상태 저장+일정 생성을 한 tx | `activation_rolls_back_when_schedule_insert_fails` |
| F-3 | **P0** | `saveQuestionnaireTelemetry` (호출: `persistQuestionnaireTelemetry`, fire-and-forget) | 텔레메트리가 시점 행을 읽은 뒤 최종 제출이 commit, 텔레메트리가 옛 행 전체를 다시 씀 | `patient_finalized`가 false로 되돌아감 → 응답은 final인데 시점은 미완료 → **INV-2로 ANALYSIS 보내기 전체 중단** | 테스트 재현 (수정 전: "final submission was overwritten"). **이번 감사에서 새로 찾음** | 읽기·쓰기를 tx로 | `stale_telemetry_write_cannot_undo_a_final_submission` |
| F-4 | P1 | `updatePatientDnd` | 환자 행 DND 변경 후 이력 삽입 실패 | 현재 DND와 이력이 어긋나 `full_window_dnd_no_alert` 오판 가능 | 정적 추론 + 실패 주입 테스트(수정 후 통과) | 두 쓰기를 한 tx | `dnd_change_rolls_back_patient_row_when_history_insert_fails` |
| F-5 | P2 | `setMissingReason` | 이유 저장이 제출과 겹칠 때 F-3과 같은 덮어쓰기 가능 | 제출 표시 되돌림 | 정적 추론 | tx | `missing_reason_never_touches_a_final_submission` |
| F-6 | P2 | `syncAssessmentScheduleForStudy` (백그라운드 동기화·재연결·활성화에서 호출) | 시점 삭제·삽입·슬롯 갱신 중 실패 | 일정이 반쯤 고쳐진 채 남음 | 정적 추론 | 본문을 tx로 감쌈(중첩 tx 허용) | 활성화 테스트가 간접 확인 |
| F-7 | P1 | `confirmStudyDiscontinuation` / 중단 확인 버튼(처리 중 잠금 없음) | 「연구 중단하고 연결 해제」를 연달아 누르면 두 호출이 모두 잠금 확인을 통과 | follow_up 행 2개, `withdrawn_at`이 두 번째 시각으로 덮임. 구제 수집이 있으면 성공 뒤 "저장하지 못했습니다" 오류가 뜸 | 테스트 재현 (수정 전: follow_up 2행) | 이미 중단된 환자면 쓰지 않고 완료로 반환 | `double_tapped_discontinuation_is_recorded_once` |
| F-9 | P1 | `AndroidManifest.xml` `ClockChangeReceiver` | 매니페스트에 `android.intent.action.TIME_CHANGED`로 등록. 실제 시스템 방송은 `TIME_SET`(`Intent.ACTION_TIME_CHANGED`의 값) | 기기 시각을 손으로 바꿔도 알람 재동기화·종료 검사가 돌지 않음(다음 화면 복귀까지). 기존 테스트는 수신기를 직접 호출해 못 잡음 | 테스트 재현 (수정 전: TIME_SET 수신기 없음) | action 문자열을 `TIME_SET`으로 | `ManifestReceiverRegistrationTest` |
| F-8 | P2 | `AnalysisProvenance.roomSchemaVersion` 기본값 | 보내기 JSON provenance | Room 18인데 `room_schema_version: 17`로 기록 | 정적 추론 + 테스트 | `AppDatabase.SCHEMA_VERSION` 상수 사용 | `exported_room_schema_version_matches_the_open_database` |

같은 종류를 추가로 본 곳: 병동 최종 제출·자동저장(기존 tx, 경합 테스트 있음), 퇴원 구제+중단(tx), 삭제(tx), 등록(tx), export 스냅샷(tx). 문제 없음.

### 승인 전 보류한 것

| # | 우선 | 내용 | 이유 |
|---|---|---|---|
| H-1 | P1 | ANALYSIS 묶음 manifest·SHA-256·`export_id`를 파일 이름/CSV에 넣기, 모두 쓴 뒤 공개·실패 시 삭제 | export 계약 변경 |
| H-2 | P1 | 삭제 전 검증된 보내기 요구 | 운영 절차 변경 |
| H-3 | — | 퇴원 구제 대상에 그날 앞서 「이번만 거부」한 QoR 시점도 포함됨 | **2026-09-29 연구자 확정: 포함이 맞음.** 코드 변경 없음, 회귀시험·문서 추가 |
| H-4 | P3 | `AssessmentReminderReceiver` 66·90행은 주입된 `db`·`nowMs` 대신 기본 생성자 사용 | 운영 영향 없음(같은 싱글턴 DB). 테스트 일관성 문제만 |
| W-1 | P2 | 화면 복귀(ON_RESUME)마다 알람 전체 재동기화가 `scheduled`·`dnd_pre_shift`·`dnd_pre_drop` 이벤트를 다시 기록 → 같은 예약이 JSON 이벤트 배열에 반복 | 정적 추론. Primary 계산에 쓰는 shown/suppressed 수에는 영향 없음. 기록 규칙을 바꾸면 이벤트 로그 의미가 바뀌므로 승인 필요. 우선 분석 가이드에 "scheduled 행 수를 알람 수로 세지 말 것"을 넣는 안 |
| E-1 | P3 | CSV 자유기술(`staff_note`, `patient_experience_comment`, 활성화 실패 기타)이 `=`·`+`·`-`·`@`로 시작하면 Excel에서 수식으로 실행될 수 있음 | export 값 변경이라 보류. 운영상 연구진이 첫 글자로 기호를 쓰지 않거나, Excel 대신 R/Python으로 읽기 |
| E-2 | 정보 | RESTRICTED_LINKAGE는 활성화하지 않음·중단·예전 PREOP 전용 환자까지 모든 병동 환자 행을 씀. ANALYSIS에 없는 `study_id`가 연결파일에만 있을 수 있음 | 결함 아님. 조인 시 참고 |
| W-2 | P3 | ANALYSIS 스냅샷이 시점마다 환자·DND 이력을 다시 조회(N+1) | 환자 수십 명 규모에서 체감 영향 없음. 구현 안 함 |

### 추측에 그친 것 (재현 못 함, 단정하지 않음)

- 알림 표시 여부(OS가 전체화면 요청을 실제 띄웠는지), Doze·OEM 배터리 정책, 재부팅 후 알람: 실기기 필요.
- DND 중 실제 무음 여부: 코드상 발화 시점 게이트(`ReminderFireGate`)로 억제하고 로그를 남김. 실기기 미검증.
- 외래 제출 확인 버튼 이중 탭: 대화상자를 먼저 닫고 `isDraft` 확인이 tx 안이라 두 번째는 no-op로 보임. 테스트는 안 만듦.

## 4. UI 디테일 (레이아웃 유지)

대비는 WCAG 2.x 상대휘도로 계산했다. 텍스트 4.5:1, UI 경계 3:1 기준.

| 변경 | 전 | 후 | 대비 전→후 |
|---|---|---|---|
| 기기 설정 「허용됨」「모든 권한이 허용되어 있습니다」 글자 | `secondary` Sky `#6CACE4` | `primary` Blue `#001871` | 2.43 → 15.34 |
| 수술전 설문 탭 「수술전 설문이 열려 있습니다」 | Sky | Blue | 2.43 → 15.34 |
| 수술전 화면 「환자 정보」 제목 | Sky | Blue | 2.43 → 15.34 |
| 병동·외래 설문 문항 구분선 | 두 파일에 `Blue.copy(alpha=0.38f)` 하드코딩 | `HospitalBrand.QuestionDivider` 토큰 | 값 동일(구분선은 장식) |

크기·간격·배치·문구·의미색은 바꾸지 않았다. 스크린샷 전/후는 **미실시**다(설치 금지로 에뮬레이터·기기에서 실행하지 않음). `lintDebug` 결과는 아래 5절.

| 테두리 `outline` (**U-1, 2026-09-29 연구자 승인 후 적용**) | `#9EC4E4` | `HospitalBrand.OutlineControl` `#5E8BB8` | 흰 카드 1.83 → 3.58, 바탕 1.66 → 3.18 |

U-1이 바뀌는 곳: 선택하지 않은 답 버튼(`LargeChoiceButton`), 0–10 척도 칸(`IntegerScaleAndSlider`), 원형 선택 표시·보조 버튼 테두리(`HospitalComponents`), 입력칸 기본 테두리(Material). 선택 상태(Sky 채움+2dp, primary 테두리)와의 구분은 유지된다. 진행 막대의 미제출·거부 칸 채움색은 예전 값(`OutlineSoft` 85%)을 그대로 쓰도록 분리해 의미 표시를 바꾸지 않았다.

### 승인 요청 묶음 (구현 안 함)

- **U-2**: 진행 막대의 현재 시점 테두리(Sky, 2.43:1)와 로딩 표시(Sky). 현재 시점 신호라 색을 바꾸면 의미 표현이 바뀐다.

## 5. 변경 파일과 실행 결과

변경:
- `data/PostOpRepository.kt` — F-1~F-7, 경합 재현 훅 2개(`internal`, 운영 코드에서 null)
- `data/local/AppDatabase.kt`, `data/export/AnalysisEventsExporter.kt` — F-8
- `data/export/ExportSchema.kt` — 보내기 README에 B-1~B-3 문구(열·export_version 불변)
- `AndroidManifest.xml` — F-9
- `domain/StudyProtocol.kt`, `notification/PatientReminderSynchronizer.kt`, `data/export/CsvCells.kt`, `data/export/CsvExporter.kt` — B-5~B-7 (export_version 17)
- `app/src/test/java/.../data/IndependentAuditRaceTest.kt` — 신규 9개, `notification/ManifestReceiverRegistrationTest.kt` — 2개, `notification/ReminderDecisionLogTest.kt` — 1개, `data/export/CsvFormulaSafetyTest.kt` — 2개. 기존 테스트 4곳의 export_version 단언 16→17
- 뒤로가기·상태: `MainActivity`는 그대로, `EnrollPreopFlowScreen`·`OutpatientQorFlowScreen`·`StudyDiscontinueFlowScreen`에 `BackHandler`, `PatientPromQuestionnaire`(닫힐 때 저장, 로딩 색), `MainViewModel.persistAfterScreenCloses`, `StaffScreenScaffold`·`PatientKioskScreen`·`PreopSurveyScreen`(오류 배너), `HospitalComponents`(비활성 테두리). 테스트 `ui/SystemBackNavigationTest.kt` 2개
- PIN 단계·세로 고정·README MIME: `MainActivity.kt`, `AndroidManifest.xml`, `ExportFileWriter.kt`. 테스트 `ManifestReceiverRegistrationTest`(세로 고정) 1개, `ExportFileWriterMimeTest` 1개
- 작업 순서 검토: `StaffGuide.kt`, `ActivationPreflightDialog.kt`, `docs/admin_patient_flows.md`. 테스트 `StaffGuideTest` 보강, `ActivationPreflightDialogTest` 1개
- 최종: `:app:testDebugUnitTest --rerun-tasks` 76 suites / 324 tests / 실패 0, `lintDebug`·`assembleDebug`·`compileDebugAndroidTestKotlin` BUILD SUCCESSFUL, `git diff --check` 통과
- `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `ui/patient/PatientPromQuestionnaire.kt`, `ui/patient/TimepointProgressStrip.kt`, `ui/staff/OutpatientQorFlowScreen.kt`, `ui/admin/AdminDeviceSetupTab.kt`, `ui/admin/AdminPreopSurveyTab.kt`, `ui/patient/PreopSurveyScreen.kt` — 4절
- 문서: `DECISIONS.md`, `analysis_guide.md`, `export_spec.md`, `assessment_schedule_final.md`, `CURRENT_WORK.md`, `sample_clinical_export/ANALYST_README.md`(테스트가 재생성), 이 파일

실행한 명령과 실제 결과는 `CURRENT_WORK.md`의 2026-09-29 항목에 적는다. 단위시험 = Robolectric+in-memory Room. connected·실기기·migration 실기기 검증은 하지 않았다.

## 6. 연구자 결정

| # | 결정할 것 | 2026-09-29 결과 | 반영 |
|---|---|---|---|
| B-1 | 퇴원 종료 경계의 지연 확인 판정 | 기록한다 | `DECISIONS.md` 준수율, `analysis_guide.md` 준수율, `export_spec.md` v16, 보내기 README(`ExportSchema.analystReadme`)와 샘플 README |
| B-2 | 전체 동의철회 구분, 임상 악화 일시 중단·재개 | 구분하지 않음, 재개 고려하지 않음 | `DECISIONS.md` 「중단 사유 범위」, `analysis_guide.md`, 보내기 README |
| B-3 | 그날 거부한 QoR의 퇴원 구제 포함 | 포함이 맞음 | `DECISIONS.md` 퇴원, `analysis_guide.md`, 보내기 README, 회귀시험 |
| B-4 | U-1 테두리 대비 | 적용 | 4절 |
| B-5 | `CONFIGURATION_VERSION` 문자열의 room17 | room18로 변경 | `StudyProtocol`, export_version 17 |
| B-6 | W-1 반복 `scheduled` 이벤트 기록 규칙 | 기록 방식을 바꿈: 같은 목표 알람의 예약 결정이 바뀔 때만 기록 | `PatientReminderSynchronizer`, `ReminderDecisionLogTest`, 분석 가이드에 16 이하 파일 해석 추가 |
| B-7 | E-1 CSV 수식 주입 방지 | 적용: CSV 자유기술 3칸만, JSON은 원문 | `CsvCells.formulaSafe`, `CsvFormulaSafetyTest` |

B-5~B-7은 보내기 값이 달라지므로 **export_version 16 → 17**로 올렸다(열·파일 구성은 동일). `AGENTS.md`, `DECISIONS.md`, `analysis_guide.md`, `export_spec.md`, 보내기 README, 샘플 JSON의 버전 값을 함께 고쳤다.

## 6-1. 뒤로가기·상태 표현 점검 (2026-09-29, 에뮬레이터)

환경: 연구자 요청으로 PC 에뮬레이터(`eprom_audit_tablet`, Android 15 x86_64, 2560×1600)를 만들고 debug APK를 **에뮬레이터에만** `adb -s emulator-5554 install`로 설치했다. 병동 태블릿은 연결돼 있지 않았다. 테스트 환자 `99999999`만 썼고 점검 뒤 등록을 취소했다. 스크린샷은 로컬 임시 폴더에 있다(저장소에 넣지 않음).

구조: 앱 전체에 시스템 뒤로가기 처리기가 하나(`MainActivity`)이고, 직원 화면은 모두 「직원 홈」으로 보낸다. 화면 버튼은 단계별로 다르게 동작하므로 둘이 어긋났다.

| # | 우선 | 경로 | 수정 전 (에뮬레이터 재현) | 수정 | 수정 후 (에뮬레이터 확인) |
|---|---|---|---|---|---|
| BK-1 | **P0** | 수술전 설문(환자가 태블릿을 듦) | 뒤로가기 1회 → PIN 없이 직원 홈. 데이터 화면에서 모든 환자의 등록번호 표가 보임 | 설문 단계에서는 뒤로가기를 소비(화면에도 뒤로 버튼 없음). 「의료진 종료」는 그대로 | 2회 눌러도 설문 유지. 「의료진 종료」 확인창 정상 |
| BK-2 | P1 | 외래 설문(환자가 작성) | 뒤로가기 → 확인 없이 직원 홈 | 「의료진 종료」와 같은 확인창 | 확인창 표시, 「이어서 작성」 후 답 유지(1/26) |
| BK-3 | P2 | 등록·설명 단계 | 뒤로가기 → 미완료 등록 삭제 확인 없이 홈(등록이 남아 Study ID 재사용 불가) | 「직원 홈」 버튼과 같은 `finishToHub` | 「등록을 취소할까요?」 확인창 표시 |
| BK-4 | P2 | 연구 중단 구제 QoR·확인 단계 | 뒤로가기 → 홈, 입력한 구제 QoR 답 버려짐 | 「이전」과 같이 한 단계 뒤로 | `SystemBackNavigationTest` + 테스트 환자 에뮬레이터(아래 표) |
| BK-5 | P3 | 병동 설문 화면이 닫힐 때 | 마지막 답 뒤 0.45초 안에 닫히면 debounce가 취소돼 그 답이 저장 안 됨 | 닫힐 때 ViewModel scope에서 한 번 더 저장(제출된 시점은 저장 tx가 거절) | 테스트 환자 에뮬레이터 전·후 비교(아래 표) |

- **BK-6 (P1, 개인정보, 2026-09-29 연구자 승인 후 구현)**: 연결된 환자가 없는 환자 화면(72시간 자동 해제 직후 포함)에서 뒤로가기나 화면의 「직원 홈」 버튼으로 **PIN 없이 직원 홈**에 들어갔다(에뮬레이터 재현). 이제 환자 화면에서 직원 화면으로는 연결 여부와 관계없이 PIN 화면을 거친다(`MainActivity.requestStaffPinFromPatient`). PIN 화면에서 「환자 화면으로」와 뒤로가기는 환자 화면으로 돌아간다. 자동 해제 때 화면 고정이 풀리는 동작은 바꾸지 않았다.

**에뮬레이터 점검 중 새로 발견**

- **L-1 (P1, 레이아웃, 2026-09-29 연구자 결정으로 해결)**: 가로 화면(1280×800dp)에서 설문 한 쪽의 문항이 다음/이전 버튼 뒤로 잘리고 스크롤도 안 됐다. 수술전 설문 2쪽은 3문항 중 2문항만 보였다. 세로(800×1280dp)에서는 정상. 연구자 결정: 태블릿은 세로로만 쓴다 → `MainActivity`·`ReminderAlarmActivity`에 `screenOrientation="portrait"`. 에뮬레이터에서 기기를 가로로 돌려도 앱은 세로(레터박스)로 남고 설문 상태가 유지됨을 확인했다. lint는 `LockedOrientationActivity`·`DiscouragedApi` 경고를 낸다(오류 아님). `targetSdk` 36 이상에서는 Android 16 대화면이 방향 고정을 무시할 수 있어 AGENTS에 주의를 적었다.
- **L-2 (P2, L-1로 해결)**: 화면을 돌리면 Activity가 다시 만들어지며 현재 페이지(`remember`)가 초기화돼 등록·수술전 설문 흐름 중이면 PIN 화면으로 돌아갔다(답은 DB 자동저장으로 남음). 세로 고정 뒤에는 회전이 일어나지 않는다. 글꼴·언어 변경 같은 다른 구성 변경에서는 같은 초기화가 남는다(병동 운용상 드묾).
- **L-3 (정보, 연구자 판단으로 무시)**: 에뮬레이터의 화면 고정(screen pinning)은 환자 화면으로 돌아올 때마다 「App pinned」 안내를 띄우고 첫 터치를 시스템이 가져간다.
- **E-3 (P3, 수정)**: Android 10 이상에서 ANALYSIS README가 `…_README.md.json`으로 저장됐다(`.md`에도 `application/json` MIME을 줘서 MediaStore가 `.json`을 덧붙임). `text/markdown`으로 바꿔 `…_README.md`로 저장됨을 에뮬레이터에서 확인. `ExportFileWriterMimeTest`.

**테스트 환자 에뮬레이터 확인 (수정 전 origin/main APK ↔ 수정 후 APK, 같은 DB)**

수정 전 APK는 `1e6afb4`를 별도 worktree에서 빌드했다. 테스트 환자 `99999999`를 등록 → 수술전 설문 22문항 제출 → 온보딩 0 → T0 활성화 뒤 에뮬레이터 시계만 24시간 앞으로 옮겨 24h 창과 퇴원 당일 구제를 만들었다.

| 항목 | 수정 전 | 수정 후 |
|---|---|---|
| BK-5 답 변경 직후(0.15–0.21초) 뒤로가기 | 다시 열면 이전 값(8) 그대로 → 변경분 손실. 같은 조건에서 뒤로가기 없이 누르면 반영됨(대조) | 다시 열면 바꾼 값(5→8) 저장 |
| BK-4 구제 QoR 단계 뒤로가기 | 직원 홈으로 나감 | 중단 사유 단계로 한 단계. 확인 단계 뒤로가기는 구제 마지막 쪽으로, 답 유지 |
| BK-6 연결 환자 없는 환자 화면 | 뒤로가기·「직원 홈」 → PIN 없이 직원 홈 | 둘 다 PIN 화면. 「환자 화면으로」로 복귀 |
| F-7 중단 확인 연속 탭 | — | 보내기 JSON `follow_up_events` 1건. adb 탭 간격이 530ms라 동시 처리 재현은 단위시험에 의존 |
| 보내기 v17 | — | `export_version` 17, `room_schema_version` 18, `configuration_version` `eprom-room18-feasibility-v1.1`, 24h `pre_discharge_qor_rescue=1`·구제 시각=확정 시각 |

주의: 처음 수정 전 BK-5 시도는 화면 고정 첫 터치(L-3) 때문에 탭이 들어가지 않아 무효 처리하고, 빈 곳을 먼저 누른 뒤 다시 했다.

**상태 표현 (레이아웃 유지 범위, 구현)**

| # | 문제 | 수정 |
|---|---|---|
| ST-1 | 직원·환자 화면의 오류 배너 색을 문구 키워드로 추측. `message` 채널은 전부 실패·확인 요청인데 "Study를 선택해 주세요", "설문을 저장하지 못했습니다", "응답하지 않은 문항이 있습니다", "이미 등록된 Study ID" 등 9개 이상이 안내색(파랑)으로 표시 | `staffMessageLooksLikeError` = 비어 있지 않으면 오류. 환자 화면 2곳도 같은 함수 사용 |
| ST-2 | 고를 수 없는(방해금지) 알람 선택 행이 테두리·원은 그대로라 눌러질 것처럼 보임 | 비활성 행의 테두리·원을 M3 비활성 값(onSurface 12%)으로 |
| ST-3 | 보조 버튼 비활성 시 글자만 흐려지고 테두리는 그대로 | 테두리도 비활성 값 |
| ST-4 | 환자 설문 로딩 표시만 Sky(2.43:1), 나머지는 primary | primary로 통일 |
| ST-5 | 외래 제출 확인 뒤 처리 중 표시 없음 | 결과는 idempotent라 데이터 문제 없음. 표시 추가는 화면 변화라 제안만 |

점검했고 문제 없던 것: 병동 제출 버튼(처리 중 잠금·「제출 중」), 입력칸 포커스(M3 기본 primary), 필수 문항 누락 강조(errorContainer), 활성화 전 확인 대화상자의 오류색, 삭제 버튼의 error 색.

## 6-2. 연구진 작업 순서 검토 (2026-09-29)

근거: 직원 홈·등록·전달·연결된 환자·중단·외래·보내기 코드, 앱 안 「설명서」(`StaffGuide.kt`), 이번 세션의 테스트 환자 에뮬레이터 진행. 현행 순서는 [`admin_patient_flows.md`](admin_patient_flows.md)에 새로 정리했다.

**바로 고친 것 (화면 배치·순서 불변)**

| # | 내용 |
|---|---|
| WF-1 | 설명서 오류 2건. ① 연구 중단 단계가 2026-09-25에 없앤 병동 종료설문(부담·사용성 9문항)을 하라고 안내 → 현행(사유 → 퇴원이면 오늘 QoR 구제 또는 미수집 → 확인, 종료설문은 외래)으로 고치고 "확인 시각이 중단 시각이니 병동 수집을 멈춘 때 바로 누르라"는 안내 추가(B-1 결정). ② 외래 통증 조절 만족도를 1~7로 안내 → 실제 0~10. 이제 상수에서 범위를 읽는다. `StaffGuideTest` 보강 |
| WF-2 | 활성화 전 확인창: 작은 체크박스만 눌러야 체크됐다(에뮬레이터에서 문구 탭 무시 확인). 문구 줄 전체를 누를 수 있게. `ActivationPreflightDialogTest` |
| WF-3 | `admin_patient_flows.md`가 초기 설계(시작 화면 버튼, 관리자 모드 한 화면)로 남아 있어 현행 순서로 다시 씀 |

**제안 (승인 후 구현)**

| # | 우선 | 현상 | 제안 | 근거 |
|---|---|---|---|---|
| WP-1 (**구현**, 2026-09-29 연구자 결정: 미래는 4시간까지 허용) | P1 | 전달 때 T0(수술 종료) 범위 검사가 없다. 날짜 오타로 T0가 74시간보다 이전이면 활성화는 성공(`activated`, 전 시점 missed로 분석 분모에 들어감)하지만 DB 연결은 걸리지 않고, 화면은 「활성화했습니다」와 환자 화면을 보여 준다. 미래 T0도 막지 않는다 | 활성화 전 확인창에 "수술 종료 9/29 10:30 · 지금부터 2시간 10분 전"을 크게 표시. 미래(예: 10분 초과)는 막고, 오래된 T0(예: 24시간 초과)는 경고 | 코드 경로 정적 확인(`activatePostoperative` 범위 검사 없음, `lockPatientSession` 관찰 종료면 조용히 반환, `applyLockedPatientKioskState`는 UI만 연결 표시) |
| WP-2 (**구현**, 2026-09-29 연구자 결정: 같은 범위 규칙 + 이력 기록, Room 19) | P1 | 「연결된 환자」에서 T0를 버튼 한 번으로 바꾸며 확인창·변경 이력이 없다. 이미 채워진 날짜·시각을 건드린 채 저장하면 모든 이후 창이 조용히 옮겨진다. 보내기에는 최종 T0만 남는다 | 저장 전 "이전 → 새 T0, 이후 창이 이동"을 보여 주는 확인창. 변경 이력 기록은 Room 가산 칸이 필요하므로 별도 결정 | 코드 |
| WP-3 | P2 | 72시간 종료·중단으로 연결이 풀린 뒤 환자 화면이 "아직 준비 중이에요 — 의료진이 이 기기에서 먼저 환자 정보를 등록하면…" 또는 "의료진 보관 중 — 수술전 설문을 마친 환자가 N명… 직원 홈 → 수술 종료 · 전달에서…"(직원용 안내)를 보여 준다. 방금 끝낸 환자에게 맞지 않는다 | 연결 해제 직후에는 "설문이 모두 끝났습니다. 태블릿을 의료진에게 돌려주세요."(환자 문구 변경이라 승인 필요) | 에뮬레이터 화면·코드 |
| WP-4 | P2 | 앱이 재시작되는 등으로 도움 수준이 빠지면 전달이 "활성화 전에 온보딩을 입력해 주세요."로만 막히고 입력 위치를 알려 주지 않는다(실제 위치: 등록 → 「이미 등록된 번호로 설명 시작」 → 「수술전 설문 시작」) | 전달 대기 목록에 "도움 수준 미기록" 표시와 경로 안내, 또는 전달 화면에서 바로 기록 | 코드 |
| WP-5 | P3 | 방해금지 시각을 4자리 숫자(2300)로 입력(등록·연결된 환자 두 곳). 형식 오류가 흔하고 오류 문구로만 알 수 있다 | 수술 종료처럼 시·분 선택기 | 에뮬레이터 입력 |
| WP-6 | P3 | 「활성 대상 해제」한 환자를 중단하려면 다시 연결 → 환자 화면으로 전환 → PIN 재입력 → 「연구 중단」 순서가 필요 | 「연구 중단」에서 연결되지 않은 활성 환자도 고를 수 있게 | 코드 |
| WP-7 | P3 | 설명 단계의 「수술전 설문 시작」이 긴 안내와 알람 예시 아래에 있어 매번 스크롤해야 한다 | 버튼을 화면 아래 고정 | 에뮬레이터 |
| WP-8 | 정보 | ANALYSIS·연결파일 보내기가 각각 PIN. 삭제 전 보내기 확인 없음(기존 Remaining) | 한 번에 두 묶음 보내기와 삭제 전 확인은 Remaining과 함께 | 코드 |

## 7. 검토 범위 — 한 것과 못 한 것

md 요청을 항목별로 대조했다. 아래 "못 함/부분"은 결과를 추정하지 않았다.

| 요청 | 상태 |
|---|---|
| fetch, SHA, dirty, 버전·Room·export_version, 문서 불일치 | 함 |
| AGENTS·DECISIONS·CURRENT_WORK 정독 | 함 |
| analysis_guide·export_spec·샘플 계약·테스트 | **부분**: 준수율·status·구제·v16 부분과 보내기 코드만 대조. 열 사전 전체 대조는 기존 `AnalysisDocsSyncTest`에 의존 |
| 연구계획서 최신본 대조 | **못 함**: 이 환경에서 접근 불가. md에 적힌 확정 설계만 기준으로 씀 |
| 우선 재검증 (a) 외래 경합, (b) T0 활성화 | 함: 둘 다 재현 후 수정 |
| 같은 종류 race/TOCTOU: 병동 제출, 퇴원 구제·종료, 삭제·재등록, export 스냅샷 | 함: 정적 확인 + 기존 테스트 + F-3·F-7 신규 |
| 반복 탭 | 함: 병동 제출(잠금 있음), 외래 제출·활성화(대화상자 먼저 닫힘), 중단 확인(F-7), 등록(두 번째는 오류 문구만) |
| 창 경계시각 | 함: 시작·끝 모두 포함, 인접 창 겹침 없음 |
| 시간·시간대 변경 | 함: T0 epoch 고정. 수동 시각 변경 방송이 등록되지 않던 결함(F-9)을 고침. 실기기 미검증 |
| 뒤로가기 | 함(6-1절): 에뮬레이터 재현·수정·재확인. 활성 환자 키오스크 경로는 코드·UI 테스트만 |
| 앱·기기 재시작, 프로세스 종료 | **부분**: 자동저장(0.45초 debounce + ON_PAUSE), 재부팅 수신기만 코드 확인 |
| 네트워크 부재 | 해당 없음: 앱에 네트워크 기능 없음(오프라인 전용) |
| Room migration·중복/부분 기록 복구 | **부분**: 기존 `RoomMigration17To18Test` 재실행 통과, 불변식 INV-1/2/4/7 확인. 독립 migration 시험은 안 함 |
| 알림 권한·정확 알람 실패·DND 표시·72h 해제 trigger | 코드 확인. 실기기 미검증 |
| 타인 개인정보·등록번호 노출 | **부분**: 환자 화면에는 본인 등록번호 입력만 있고 다른 환자 번호는 PIN 뒤 직원 화면에만 표시. 기본 PIN 1234와 Downloads의 연결파일은 기존 결정 사항 |
| ANALYSIS/LINKAGE 분리·일치, CSV escaping, 파일 무결성 | 함: E-1, E-2, F-8. 원자적 파일 묶음은 Remaining |
| 응답창·분모 의미 일치(앱 export vs 분석 가이드) | 함: `planned_at`·`withdrawn_at`·rescue 규칙 일치. B-1로 가이드 보완 |
| 2단계 시각 디테일 | 함: 색 대비 토큰, disabled/error/loading/focus 공통 부품과 사용처 전수(6-1절). 에뮬레이터 수정 후 스크린샷 있음. 수정 전 스크린샷은 뒤로가기 재현분만 있음 |
| 3단계 워크플로우 효율화 | **부분**: 반복 알람 재동기화(W-1), N+1 조회(W-2), 온보딩 반복 입력 없음 확인. 재구성(recomposition) 측정, 연구진 작업 순서 사용성 평가는 못 함 |
| 실기기·connected·설치 | 실기기·connected는 하지 않음. 에뮬레이터 설치는 연구자 요청으로 함 |
| 연구진 작업 순서 검토 | 함(6-2절). 화면 배치·순서를 바꾸는 안은 제안만 |
