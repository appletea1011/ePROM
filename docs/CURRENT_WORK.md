# Current work

갱신: 2026-11-17. 코딩 세션이 바뀌면 이 파일만 고치면 된다. 연구 계약은 [`DECISIONS.md`](DECISIONS.md).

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
- UI: 수술전 미제출 임의 종료 시 등록 삭제(Study ID 재사용). 수술 종료 전달은 T0만, 「드랍」=활성화하지 않음. 연결된 환자에서 퇴원·추적·방문·지원·기술 입력 제거. 퇴원 사유 중단의 최종 확인 버튼 시각을 기록하며 실제 퇴원시각은 수집하지 않음.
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

## 2026-11-16~17 보내기 = CSV 한 개, 합치기·상황판, QoR 보충 (export_version 20, Room 22, 브랜치 feature/no-list-file, 커밋됨·PR 전)

- 연구자 결정 4(최종): README·기록 파일도 만들지 않고 파일 수를 최대한 줄임. 태블릿 한 대 = `ePROM_<기기이름>_<시각>.csv` 한 개(다운로드 바로 아래). 수술전·병동 12시점·수술후 외래(`timepoint=outpatient`)를 한 파일에 행으로. 앞 칸 `study_id`, 등록번호, `device_label`, `exported_at`, `app_version`. 예전 JSON 이벤트는 요약 칸(`first_alarm_shown_at`, `surgery_end_original_at`, `surgery_end_change_count`, `previous_study_ids`, `study_id_changed_at`), 중단 사용성은 `exit_usability_*`. 아래 「결정 2」의 기록 파일·README는 이 결정으로 없어짐.
- PC 도구 `tools/ePROM_합치기.html`(인터넷 없이 Chrome·Edge에서 열기): 받은 CSV가 모인 폴더를 고르면 모두 합침(같은 행은 `exported_at`이 늦은 값, 태블릿에서 지운 환자도 예전 파일에 있으면 남음, Study ID 수정 전 옛 ID 행은 뺌) → 「합본 CSV 저장」. 상황판: 연구별 탭, Study ID마다 수술전·4h~72h·수술후 외래, 등록·수술전·활성화·병동 제출률·중단·외래 수, 경고(같은 Study ID에 다른 등록번호, 같은 등록번호에 다른 Study ID, Study ID 없는 외래). 테스트 환자 99999999 빼기·등록번호 가리기 기본. 샘플 두 개 + 늦게 보낸 복사본으로 브라우저에서 확인.
- 2026-10-26 수집본을 새 형식으로 바꿈: `Downloads/2026패드문진_새형식`(앱 밖, 실제 환자 자료) = `ePROM_패드1~3_20261026_*.csv`(값 그대로, 기록된 ID 그대로) + `ePROM_수정표.csv` + `ePROM_합본_20261117.csv`(206행 = 태블릿 205 + 수기입력 1, 수정표 16줄) + 사람용 인계 문서 `ePROM_수정내역_인계_20261117.md`. 앞으로 받는 파일도 이 폴더에 넣고 도구로 다시 합치면 수정표가 다시 적용됨. 예전 `2026패드문진_연구합본`(ps1)은 더 쓰지 않음. 6~8월 예전 앱 자료는 status 뜻이 달라 바꾸지 않음.
- 수기 대조(2026-11-16, Maxigesic 10명 엑셀): 124블록 4,672칸 모두 원본과 같음. 바뀐 판정 둘 — Maxigesic-003 수술전은 패드3 `Maxigesic-003`(10/01 08:37, 등록번호 같음; 패드1 13:56 기록은 수술 종료 11:20 뒤라 뺌), 패드1 `Maxigesic-003`은 002 환자의 중복 수술전이라 뺌. 패드1 10/21 외래 = Maxigesic-007(외래 등록번호 1자리 오타, 연구팀 확인 → 수정표 `새_등록번호`로 합본에서 바로잡음). 합치기 도구는 합본 파일만 넣어도 상황판을 보여 줌(태블릿 파일과 같이 있으면 합본은 읽지 않음). 패드2를 1.86으로 업데이트한 뒤 11/17 12:07에 받은 새 형식 파일 `ePROM_패드2_20261117_120743.csv`를 넣음: 새 기록 Maxigesic-012 병동 13행, Maxigesic-008·009 외래(009는 병동 기록 없음 → 도구 경고). 같은 날 11:50 1.85 보내기(환자별 파일+목록+JSON)를 새 형식으로 변환한 것과 56행 모든 값이 같았음(변환본은 쓰지 않음). 합본 95칸(`qor_makeup_for` 추가). 합본에 직접 넣었던 Maxigesic-001 수술전 수기입력 칸은 `ePROM_수기입력.csv`로 옮겨 다시 합쳐도 남게 함(도구 수정 없이 소스 파일로 읽힘, analysis_guide 규칙 7). 패드3도 1.86 업데이트 뒤 11/17 12:15 보내기 `ePROM_패드3_20261117_121524.csv` 추가: 10/26 66행 모두 남음, 새 기록 Maxigesic-009 병동(→ 009 외래 경고 해소)·Maxigesic-011 병동(10/29 퇴원 중단)·외래 `ddf56583`(11/05, 등록번호가 병동 011과 같아 수정표로 Maxigesic-011). 10/26에 빈칸이던 옛 알람 첫 시각 4칸을 1.86이 채움. 패드3 Maxigesic-003 수술전 행은 11/17 12:14 `other_device`로 표시됨. 도구 경고 0. Welpass-006은 11/17 보내기에 없음 패드1 태블릿 자료는 연구자가 지움(2026-11-17, 10/26 이후 새 기록 없음 확인 뒤) → 패드1 기록의 유일한 사본은 `ePROM_패드1_20261026_164246.csv`와 10/26 원본 묶음이니 지우지 말 것.(합본엔 10/26 수술전 남음). 패드1 11/17 환자별 파일은 10/26과 완전히 같아 추가할 것 없음. Study ID 없는 외래 2건(패드1 10/14, 패드2 9/23 9자리)은 연구자 결정(2026-11-17)으로 폐기: 수정표 `삭제` 줄(수정표 15줄), 합본에서 뺌, 태블릿 원본에는 남음. Welpass-001·002(연구팀 2026-11-17 확인, 패드2)는 예전 앱 패드2 기록에만 있음 — 001은 8/20 수술전+병동 11/12, 002는 8/24 수술전만. 위 폐기한 외래 2건과는 등록번호가 다름. 연구자 결정(2026-11-17): 합본에 넣지 않음, 수정표에도 적지 않음(맞는 행이 없어 경고만 생김).
- 연구자 결정 5(2026-11-16): 24h QoR-15K를 제출하지 못했으면(창이 지남·이번만 거부) 32h 설문에 QoR-15K를 함께 받는다. `AppConstants.QOR15_MAKEUP_HOURS`(32→24, 디버그 단축 일정에서는 없음), `QorMakeup.includesQor15`로 32h 초안·제출 확인·환자 화면이 같은 판단. 32h 행에 저장하고 보내기 새 칸 `qor_makeup_for=24h`(export_version 20 그대로, 94칸). 24h 준수율로 세지 않음. 24h를 32h에 보충했으면 퇴원 구제 수집은 24h를 다시 묻지 않음. 48h·72h는 보충 없음.
- 연구자 결정 6(2026-11-17): 48h도 같은 방식으로 56h에 보충(`QOR15_MAKEUP_HOURS`에 56→48 추가). 56h 행 `qor_makeup_for=48h`. 72h는 보충 없이 퇴원 구제 수집만. 테스트 `QorMakeupTest`에 56h 경우 추가.
- 연구자 결정 7(2026-11-17): 72h를 놓치면 정규 12시점 밖 80h(±2h)에 72h와 같은 설문(QoR 포함)을 받는다. `AppConstants.CONDITIONAL_MAKEUP_HOURS`={80}. 80h 행은 72h 창이 닫힌 뒤(74h) 80h 창 끝(82h) 전에, 72h 미제출·구제 없음·중단 없음일 때만 `syncAssessmentScheduleForStudy`가 만든다(옛 환자에게는 안 생김). 연결 해제는 `FinalAssessmentWindow.releaseAtEpochMs(…, assessments, now, withdrawn)`: 74h에 한 번 깨어나 80h를 만들고 82h로 늦춤. 퇴원 구제와 배타: 80h 제출 → 구제가 72h를 안 물음, 72h 구제 → 손대지 않은 80h 행 삭제·재생성 안 함, 80h 날짜 퇴원 → 72h 구제. 상황판 80h 칸(제출률 제외). 문서: DECISIONS·analysis_guide(준수율에서 80h 제외)·export_spec·assessment_schedule_final·AGENTS. 기기 실측 없음: 72h를 일부러 놓친 테스트 환자로 80h 알람·82h 해제를 확인해야 함. 일정·창·문구 그대로. 테스트 `QorMakeupTest`.
- 상황판(연구자 요청 2026-11-16): 「지금 입력 창」과 「아직 전」을 「아직」 하나로. 수술후 미제출을 `alarm_shown_count`로 ✕(알람 울린 뒤 미제출)·○(알람 없이 미제출, 방해금지 등)로 나눔. 중단(`withdrawn_at`) 뒤 시점은 「중단」. 병동 제출률 = 제출 / (제출 + 알람 울린 미제출). 32h·56h 보충은 ✓Q. 10/26 자료: Maxigesic 69%(50/72), Welpass 69%(18/26). 보낸 파일·문서의 Primary 정의(analysis_guide 준수율)는 바꾸지 않았다(상황판 운영 지표).
- 합치기 도구가 안 열린다는 보고: 폴더를 끌어다 놓으면 아무것도 안 읽던 것, 읽을 파일이 없을 때 말없이 끝나던 것을 고침(폴더 끌어 놓기·화면 어디에 놓아도 됨·「읽을 파일 없음」 안내, 스크립트가 안 도는 미리보기 창 안내).
- 합치기 도구에 수정표 추가: `ePROM_수정표*.csv`(대상·device_label·study_id·timepoint·visit_id·조치·새_study_id·근거). 삭제 먼저, 기록된 ID로 찾음, 바꾼 행은 `correction_note`. 맞는 행 없는 줄은 경고. node에서 도구 스크립트를 그대로 돌려 확인(3파일 → 165행, 바꾼 행 44, 뺀 행 2).

- 연구자 결정 2: JSON도 만들지 않는다. JSON에만 있던 이벤트 배열 다섯 개(알람·방해금지 변경·T0 수정·Study ID 수정·추적 종료)는 `기록_<기기이름>.csv` 한 파일(`event_category`로 구분, 등록번호·기기 이름 포함), provenance는 README 맨 위 「이 보내기」로. `JsonExporter`와 예전 이벤트 CSV 함수 4개 삭제. README 이름 `ePROM_README_<시각>.md`.
- 연구자 결정 3: 데이터를 지워도 다음 Study ID 번호 제안이 이어지게(제안만). Room 22 `issued_study_ids`(가산 마이그레이션, 지금 환자 ID를 넣음). 등록·ID 수정 때 넣고 삭제에서는 지우지 않음. 제출 없이 그만둔 등록은 그 등록이 넣은 행만 지움. 제안 = 쓴 가장 큰 번호 + 1(빈 번호를 채우지 않음). 999를 넘으면 지금 비어 있는 가장 작은 번호. `configuration_version` room22-v1.4. 전체 삭제 확인창에 「지워도 다음 Study ID 번호 제안은 이어집니다」.

- 연구자 결정: 목록 파일이 따로 있으면 더 헷갈린다. 목록을 없애고 모든 병동·외래 파일에 Study ID와 병원 등록번호를 함께 둔다. 보내기 폴더 전체가 제한 자료.
- 보내기 버튼 하나(「보내기 (병동·외래 환자별 파일 + 기록)」) + 「모든 파일에 Study ID와 환자등록번호가 함께 들어갑니다」 안내. `PatientListExporter`·`ExportManifest`·목록 스냅샷·`exportBothBundles`·`exportRestrictedLinkage`·ExportLog 연결 시각 삭제. 삭제 확인창 안내는 보내기 시각 하나.
- 병동 파일: `study_id`, `patient_registration_number`, `device_label` + 예전 assessments 칸 + 뒤쪽 환자 단위 칸(group_name~patient_experience_comment, 모든 행 같은 값). 외래 파일: `visit_id`, `study_id`, `patient_registration_number`, `device_label` + 나머지. JSON 환자 객체·외래 방문에 `patient_registration_number`.
- 문서: AGENTS, DECISIONS, analysis_guide, export_spec, 보내기 README, 샘플 두 묶음 다시 생성(목록 파일 삭제).
- 검증: 단위 378개 통과, lint 오류 0, 에뮬레이터(테스트 환자 99999999)에서 보내기 → 폴더 안에 README·기록_패드2.csv·병동·외래만(목록·JSON 없음), README 맨 위 Room 22 확인. 기기 테스트(connected)는 자동 승인 거부로 못 돌림(컴파일만 됨).
- 2026-11-17 연구 합본: `Downloads/2026패드문진_연구합본`(앱 밖, 실제 환자 자료)의 `ePROM_수정표.csv` 15줄(Study ID 없고 같은 등록번호 병동 기록도 없는 외래 2건 폐기 포함), `ePROM_합본_20261117.csv` 163행. 합치기 도구 사본도 `Downloads/ePROM_합치기.html`에 있음. 저장소 맨 위에 실수로 생긴 실제 자료 파일 `nul`은 지움.
- 합치기 사용법(연구자 안내 2026-11-17): 받은 원본 CSV를 한 폴더에 계속 모아 열면 같은 행은 최신 `exported_at`으로 걸러짐. 원본이 하나라도 있으면 합본 파일은 읽지 않으므로 원본을 지우지 말 것. 기기 이름을 바꾸면 같은 행으로 묶이지 않음. 다른 태블릿에 같은 환자가 등록된 경우는 경고만 뜨고 수정표로 정리.
- 검증(2026-11-17): 단위 387개 통과, lint 오류 0(경고 57), androidTest 컴파일. `PatientSessionExpiryTest` 5개는 72h 미제출 시 해제가 82h로 늦춰진 것에 맞춤. connected·실기기 테스트 안 함.
- 버전 1.86(`versionCode` 186)으로 올림(2026-11-17). 새 태블릿 TB336FU(`HA2E20NL`, 앱 없던 기기)에 debug **1.86** 새로 설치. 설치 때 기기 시계가 2025-04-24(자동 시간 켜짐, 네트워크 미연결)였음 → 병동 사용·환자 등록 전에 시계 맞추기와 기기 이름(패드1~6, 다른 기기와 겹치지 않게) 선택 필요.
- 1.86 설치 완료(2026-11-17): 새 태블릿 TB336FU `HA2E7Z81`·`HA2E2V50` 새로 설치(시계 맞음). 기존 태블릿 `HA2DZ46F`(11:46)·`HA2DXGNW`(12:07)·`HA2HNNGS`(12:14, 10/08 빌드에서 바로)를 데이터 유지(`adb install -r`)로 1.86으로 올림. 셋 다 앱이 뜨고 비정상 종료·DB 변환 오류 기록 없음. 업데이트 전 1.85 보내기 백업은 받지 않음. PR #14·#15 머지(main `a921dff`).
- 남은 것: 기존 태블릿 3대에서 1.86으로 보내기 한 번(백업), HA2HNNGS 환자 목록·수술전 제출 시각 화면 확인, HA2E20NL 시계 맞추기, 새 태블릿 3대 기기 이름(패드1~6, 겹치지 않게) 고르기, 테스트 환자로 80h 보충 기기 확인.

## 2026-11-09 환자별 보내기 (export_version 19, Room 21, PR #13 머지)

- 계기: 3대에서 2026-10-26에 모은 파일(`2026패드문진.zip`)을 합치기 어려움. 매번 누적 보내기라 최신만 골라야 하고, 파일 이름에 태블릿 표시가 없어 직접 「_패드N」을 붙였고, 엑셀 재저장으로 탭 구분이 섞였고, 외래 10건 중 4건만 병동과 같은 태블릿이었다. 등록번호로 세어 보니 패드1·패드3 사이에 Study ID 2개가 서로 다른 환자에게 엇갈려 쓰였다(앱이 고칠 수 없음. 분석 때 등록번호 기준으로 바로잡을 것).
- 연구자 결정: 한 줄 목록은 태블릿마다 1개(Study ID 1개 = 1줄), 등록번호를 넣고 제한 파일로(RESTRICTED_LINKAGE 대신). 외래 방문 정보에서 Study ID 입력. 태블릿 번호대는 두지 않고 Study ID + 등록번호 더블체크로 관리. JSON·README는 두고 표 3개는 새 구조로.
- 구현:
  - 분석 폴더 `Download/ePROM_<기기이름>_<시각>/`: README·JSON + `병동/<study_id>_<기기이름>.csv`(환자 1명, 예전 assessments 칸) + `외래/<study_id 또는 ID없음>_<시행일>_<기기이름>.csv`(방문 1건, 예전 outpatient_visits + `study_id`).
  - 목록 `Download/ePROM_목록_<기기이름>_<시각>.csv` + manifest: `record_type`(ward·outpatient_only·outpatient_no_study_id), 등록번호, 예전 patients 칸, `status_preop`…`status_72h`, `postop_completed_count`, 외래 요약. 시점별 결과·나이·성별은 넣지 않음.
  - 외래 방문 정보에 Study ID 휠(+「Study ID 없음」). 등록번호를 넣으면 이 태블릿 병동 기록에서 Study ID를 채우고, 다른 Study ID·등록번호면 「Study ID를 확인하세요」 확인창(그대로 진행 가능).
  - Room 20→21 가산: `outpatient_qor_visits.study_id`. 기기 이름은 직접 입력 대신 패드1~패드6 중에서 고르고 잠김(바꿀 때만 관리자 PIN), 이 이름을 폴더·파일 이름에 씀. 고르지 않았으면 데이터 보내기 화면에 안내(보내기는 막지 않음). 데이터 화면 외래 표에 Study ID 칸.
  - 문서: DECISIONS(식별자·Multi-tablet·합본), analysis_guide, export_spec, AGENTS, 샘플 두 폴더를 새 모양으로.
- 검증: 단위 377개, 기기 92개(에뮬레이터만), lint 오류 0. 에뮬레이터(테스트 환자 99999999)로 기기 이름 PAD1 → 등록 → 외래 Study ID 자동 채움·불일치 확인창 → 제출 → 보내기 폴더·목록 모양과 분석 폴더에 등록번호 없음을 확인. adb 입력이 한글을 못 써서 기기 이름은 영문으로 시험함.
- 수집본 변환(2026-11-09, 앱 밖 PowerShell 스크립트, 결과는 연구자 PC `Downloads/2026패드문진_새구조`, 저장소에 넣지 않음): 10/26 묶음과 6~8월 예전 앱 파일을 새 모양으로 나눔. 발견: (1) 패드1·패드3 assessments 3개가 보낸 뒤 탭 구분·BOM 없음으로 다시 저장돼 엑셀에서 한 열로 보임(값은 그대로). (2) 예전 앱 파일에만 있는 환자 24명(패드2 14, 패드3 10)이 10/26 보내기에 없음. (3) 예전 앱 Study ID가 `PREOP-<등록번호>-<코드>`라 변환본은 가명 ID(`예전-패드N-001`)와 제한 대응표를 씀. (4) Maxigesic-002·003 패드1·3 엇갈림, 형식 밖 ID `Maxigesic-R01`·`w-03`. (5) 예전 앱에 시험 입력 의심(디버그 단축 시점, 8자리 아닌 등록번호, 재등록).
- 남은 것: 커밋·PR, 태블릿 3대 설치, 설치 후 각 태블릿 기기 설정에서 패드1·패드2·패드3 고르기(지금 패드1 빈 칸, 패드2 `UGIS2`, 패드3 `UGI3`), 첫 보내기 뒤 세 목록 등록번호 대조.

## 2026-10-07~08 디자인 개편 머지·태블릿 3대 설치

- PR #9(수술 종료 30분 수정 유예), #10(두 태블릿 진행·드랍 확인창·Study ID 재사용·알람 횟수 보완), #11(디자인 개편) 머지. main `37fe612`. 개편 내용은 아래 Important decisions의 2026-10-07 줄.
- 출시 전 점검(에뮬레이터 `eprom_audit_tablet`, 한국 시간, 테스트 환자 `99999999`): 등록 → 수술전 설문 → 도움 수준 → 활성화 → 22:10 알람 정시 울림·확인 → 4시간 설문(강제 종료 뒤 답 유지) → 제출 → 연결된 환자·특이사항 → 외래 설문 → 데이터 보내기(분석 파일에 등록번호 없음, export_version 18) → 연구 중단(예약 알람 0) → 다른 태블릿 경로·드랍 확인창 → 32시간 대기(선택지 8개 스크롤). 점검 중 고친 3건은 아래 2026-10-07 줄에 있다.
- 검증: `:app:testDebugUnitTest` 366개, `:app:connectedDebugAndroidTest` 92개(에뮬레이터, in-memory Room) 통과, `:app:lintDebug` 오류 0.
- 2026-10-08 main debug APK(`versionCode` 185)를 3대에 제자리 업데이트. 모두 같은 debug 서명(SHA-256 `fc68dbe5…`)이라 `install -r`만 썼고 앱·자료를 지우지 않았다. 이번에는 DB 백업을 따로 만들지 않았다. 설치 뒤 앱을 실행해 강제 종료·DB 오류가 없고 DB 파일이 다시 열린 것만 확인했다. 환자 자료 내용은 열어 보지 않았고 화면은 잠겨 있어 보지 못했다.
  - TB336FU `HA2DZ46F`: 1.84(DB 17) → 1.85, 09:08
  - TB335FC `HA2DXGNW`: 1.84(DB 17) → 1.85, 09:11
  - TB335FC `HA2HNNGS`: 1.85(2026-09-30 빌드, 개편 전) → 1.85, 09:21. Claude Code 자동 권한 판단이 설치를 막아 연구자가 직접 `adb install -r`을 실행했다.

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
- 흐름은 `중단 사유 → (퇴원일 미제출 QoR-15K가 있으면 구제 수집 또는 미수집 선택) → 중단 확인`이다. 당일 QoR를 이미 제출했거나 구제 대상이 없으면 바로 확인한다. 구제 수집과 중단의 transaction 및 구제 저장 거절 시 중단하지 않는 동작을 유지했다.
- 과거 병동 종료설문 답·거부·의견을 삭제하거나 덮지 않는다. Room/export 구조를 유지하고 분석 가이드에 과거 필드 해석과 신규 미수집을 구분해 적었다.
- 검증: `:app:testDebugUnitTest` **69 suites / 294 tests / 실패·오류·skip 0**, `:app:lintDebug`, `:app:assembleDebug`, `:app:compileDebugAndroidTestKotlin`, `git diff --check` 통과. UI 4경로(일반 중단, QoR 대상 없음, 미수집, 15문항 수집 후 확인)와 종료설문 신규 기록 없음·기존 답 보존을 검사했다. instrumentation은 소스 컴파일만 했고 connected 실행·기기 설치는 하지 않았다.

## 2026-09-25 첨부 연구계획서 v1.0 흐름 검증

- 기준은 PR #4의 `e8f73e1a19b3d3f8abbe23e750208858d53b1327`과 첨부 연구계획서 v1.0이다. 최신 사용자 결정인 최종설문 외래 시행을 우선하며, 계획서에 남은 퇴원 전 최종설문·퇴원 전 참여 종료 문구는 정합성 보완 대상으로 구분했다.
- 승인 리뷰를 요청했으나 연결 GitHub 계정이 PR 작성자와 같아 HTTP 422(자체 승인 불가)로 거절됐다. 승인 리뷰가 등록된 것으로 표시하지 않는다. 병합 의미인지는 사용자에게 확인 요청했다.
- 수정 필요: 외래 최종 제출과 자동저장이 겹치면 제출 성공 후 초안으로 되돌아가 export에서 빠진다. 실제 Room과 제어된 coroutine dispatcher로 재현했다.
- 최초 감사의 사후 실제 퇴원시각·+74h 이후 구제 수집 제안은 사용자 정정으로 철회했다. 퇴원 중단 절차 안에서만 당일 QoR를 선택 수집한다.
- 수정 필요: 활성화 중 +8h 시점 SQL 삽입 실패 시 activated 상태와 +4h만 남고 대기 목록에서 빠진다. 활성화 상태·전체 일정 저장을 transaction으로 묶어야 한다.
- 추가 확인: 실제 퇴원시각 입력은 이번 확정으로 제거했다. 문항 일부 응답은 DB 초안에 남아도 ANALYSIS에는 빠지므로 계획서의 문항별 미응답 분석을 그대로 지원하지 않는다. 일시 중단/재개/전면 동의철회와 동의 후 미활성화 집계는 별도 운영로그와의 계약을 명확히 해야 한다.
- 검증: 기존 294개 + 관찰된 문제를 재현하는 임시 진단 6개 = **70 suites / 300 tests / 실패·오류·skip 0**. 진단 통과는 문제가 없다는 뜻이 아니다. unit은 실제 실행했으며 lintDebug, assembleDebug, compileDebugAndroidTestKotlin도 exit 0. 진단 소스와 상세 보고서는 작업의 outputs에 보존하고 제품 테스트 디렉터리에서 제거했다. 재생성된 샘플은 원복했다.
- 이번에는 검토만 수행하여 앱 구현·Room/export 구조·원본 연구계획서를 변경하지 않았고 새 commit/push는 하지 않았다. 실기기 설치·connected 테스트는 미실시다.

## 2026-09-25 마지막 입력창 종료 시 자동 연결 해제 보완

- 사용자 정정에 따라 위 감사의 ‘중단 후 실제 퇴원시각 사후 입력 경로 필요’와 ‘+74h 이후 POD3 QoR 구제 필요’ 제안은 철회한다. 퇴원 사유로 중단하는 절차 안에서 해당일 QoR를 선택 수집하고, 환자가 거부하면 미수집으로 두면 된다. 마지막 창이 닫힌 뒤에는 구제를 다시 열지 않는다.
- 기존 자동 해제는 앱 시작/화면 갱신에 의존했다. 이제 T0+74h 입력창 종료 경계 직후 무음 OS 콜백을 별도 예약한다. 마지막 시점 미제출 상태에서 알림을 꺼도 유지하며, 한 시점의 알림 취소와 분리한다. 재부팅/시각 변경 동기화도 종료 여부를 검사한다.
- 콜백은 활성 연결만 해제하고 응답·중단 사유·withdrawal/follow_up 기록을 변경하지 않는다. Session Flow로 열린 화면에도 해제를 반영한다. 종료 후 오래된 중단 확인 버튼을 눌러도 불필요한 중단/구제 기록을 만들지 않는다. 과거 환자의 콜백이 다른 환자를 해제하지 않도록 대상 ID와 종료 여부를 transaction 안에서 확인한다.
- 단순 시간 경과를 명시적 거부(refused)로 바꾸지 않는다. 기존 미완료·거부·DND 구분을 유지한다.
- 추가 `PatientSessionExpiryTest` 8개: 마지막 미제출/알림 끄기에서도 종료 예약 유지, 무음 예약, 종료 경계, 응답·환자·추적 사건 보존, 다른 환자 보호, 재부팅/시각 변경 동기화 경로, 오래된 중단 확인 차단, 정확 알람 권한 거절, 백그라운드 해제의 UI 반영을 검사한다. 최종 검증은 **70 suites / 302 tests / 실패·오류·skip 0**이며 unit task는 실제 실행했다. lintDebug, assembleDebug, compileDebugAndroidTestKotlin, git diff --check 통과. 테스트가 다시 만든 샘플 파일은 원복했다.
- 아래 후속 사용자 확정으로 종료 기준과 마지막 제출 시 해제까지 보완했다. 기기 설치·connected 실행·commit/push는 하지 않았다.

## 2026-09-25 마지막 제출 즉시 해제 및 퇴원 종료 기준 확정

- 사용자 확정: 마지막 +72h 정규 설문을 최종 제출하면 즉시 환자 연결을 해제한다. 제출하지 않으면 마지막 입력창(+74h) 종료 직후 해제한다. 앞 시점 미제출이 있어도 마지막 제출로 종료한다. 두 경우 모두 정상 종료이며 중단/퇴원/follow_up 기록을 만들지 않는다.
- 최종 응답·시점 완료·연결 해제를 같은 Room transaction에 묶었다. 해제 저장 실패 시 제출도 rollback하며 이전 시점 제출·불완전한 마지막 답은 연결을 해제하지 않는다. 열린 화면에서도 Session Flow로 해제를 반영하고 종료 환자를 재연결 후보에서 제외한다.
- 퇴원 사유 중단의 종료 기준은 **최종 중단 확인 버튼을 누른 시각**이다. 실제 퇴원 날짜/시각 입력을 제거했다. 해당일 미수집 QoR 수집/거부 선택은 유지하며 확정 시 재검사한다. 마지막 창 이후 구제 수집은 하지 않는다.
- `withdrawn_at`을 확정 시각으로 쓰고 `withdrawal_reason=discharge`이면 이 시각 이후 target을 Primary 분모에서 제외한다. 기존 `discharge_datetime`은 과거 값 보존용이며 덮어쓰거나 신규 수집하지 않는다. Room 18/열 구조는 그대로이며 해석 계약은 export_version **16**으로 구분했다. DECISIONS·analysis_guide·export_spec·자동 생성 README/열 사전/샘플도 동기화했다.
- 추가 검사: 최종 제출 즉시 해제/앞 시점 미제출 허용, 이전 시점·불완전 답 해제 차단, 해제 쓰기 실패 rollback, 제출 직후 화면 반영, 중복 제출 불변, 과거 퇴원시각 보존, 준비/확정 사이 날짜 변경 시 구제 저장 거절.
- 최종 검증: **70 suites / 306 tests / 실패·오류·skip 0**. unit task 실제 재실행, lintDebug·assembleDebug·compileDebugAndroidTestKotlin·git diff --check 통과. 샘플의 무작위 UUID만 바뀐 부분은 기존 ID를 유지했다. 실기기 설치·connected 테스트·commit/push는 하지 않았다. 첨부 연구계획서 원문은 변경하지 않았다.

## 2026-09-29 독립 감사

상세: [`audit_2026-09-29_independent_review.md`](audit_2026-09-29_independent_review.md). 기준 `origin/main` `1e6afb4`, 작업 브랜치 `audit/independent-review-2026-09-29`. commit/push·설치는 하지 않았다.

- 읽고→통째로 덮어쓰는 경합 3건을 실제 Room 테스트로 재현한 뒤 트랜잭션으로 고쳤다. 외래 자동저장이 제출된 방문을 초안으로 되돌림(보내기 누락), 활성화 후 일정 생성 실패 시 `activated`만 남음, 설문 텔레메트리가 최종 제출 표시를 되돌림(INV-2로 ANALYSIS 보내기 중단).
- DND 변경(환자 행+이력), 미제출 이유 저장, 일정 동기화도 한 트랜잭션으로 묶었다. 프로토콜·Room 스키마·export 구조·화면 배치는 그대로다.
- 중단 확인 버튼 연속 탭이 follow_up 2행과 `withdrawn_at` 덮어쓰기를 만들던 것을 막았다(이미 중단된 환자는 쓰지 않음).
- 매니페스트의 시각 변경 action이 `TIME_CHANGED`(존재하지 않는 방송)로 적혀 있어 수동 시각 변경 때 알람 재동기화가 돌지 않았다. `TIME_SET`으로 고쳤다. 위 2026-09-25 항목의 "시각 변경 시 알람만 다시 잡는다"는 이번 수정 전에는 수동 시각 변경에서 동작하지 않았다.
- 보내기 JSON provenance의 `room_schema_version`이 17로 고정돼 있던 것을 `AppDatabase.SCHEMA_VERSION`(18)으로 고쳤다.
- 대비 2.43:1인 Sky 글자 4곳(직원 상태 문구, 수술전 「환자 정보」)을 primary로 바꿨다. 설문 구분선 색을 `HospitalBrand.QuestionDivider` 토큰으로 모았다(값 동일). 연구자 승인으로 `outline`을 `#9EC4E4`→`#5E8BB8`(흰 배경 1.83→3.58:1)로 바꿨다. 진행 막대 미제출 칸 채움색은 예전 값을 유지했다.
- 연구자 확정(2026-09-29): 퇴원 경계는 실제 수집 중단 시각이며 버튼이 늦으면 `withdrawn_at`을 고치지 않고 운영기록으로 판정한다. 전체 동의철회를 구분하지 않고 일시 중단·재개는 두지 않는다. 그날 거부한 QoR도 퇴원 구제 대상이다. `DECISIONS.md`, `analysis_guide.md`, `export_spec.md`, 보내기 README에 반영했다(열·export_version 불변).
- 문서 정정: `DECISIONS.md` spec map v13→v16, `assessment_schedule_final.md` 1.76/Room 17→1.85/Room 18.
- **export_version 17** (연구자 승인, 열·파일 구성은 16과 같음): `CONFIGURATION_VERSION`을 `eprom-room18-feasibility-v1.1`로. 알람 예약 이벤트(`scheduled`·`intended`·`dnd_pre_shift`·`dnd_pre_drop`)는 같은 목표 알람의 예약 결정이 바뀔 때만 기록(OS 재등록은 매번). CSV 자유기술 3칸이 `= + - @`로 시작하면 `'`를 붙임(JSON은 원문). AGENTS·DECISIONS·analysis_guide·export_spec·README·샘플 버전을 함께 고쳤다.
- 에뮬레이터(연구자 요청, `eprom_audit_tablet`, 병동 태블릿 미연결)로 시스템 뒤로가기를 점검했다. 환자가 작성하는 수술전 설문에서 뒤로가기 한 번이면 PIN 없이 직원 홈(모든 환자 등록번호 표)으로 나가던 것, 외래 설문이 확인 없이 닫히던 것, 등록 단계가 삭제 확인을 건너뛰던 것, 중단 흐름이 구제 QoR 답을 버리고 홈으로 가던 것을 화면 버튼과 같게 고쳤다. 설문 화면이 닫힐 때 debounce 중인 마지막 답도 저장한다.
- 상태 표현: 오류 배너를 키워드 추측 대신 `message` 채널 전체를 오류색으로, 방해금지로 고를 수 없는 행과 비활성 보조 버튼의 테두리를 흐리게, 환자 설문 로딩 색을 primary로 맞췄다.
- 연구자 승인으로 환자 화면에서 직원 화면으로 갈 때는 연결 여부와 관계없이 PIN을 거치게 했다(72시간 자동 해제 직후 포함).
- 연구자 결정으로 태블릿 **세로 고정**(가로에서 설문 문항이 버튼 뒤로 잘리고 회전 시 흐름이 PIN 화면으로 초기화되던 문제). `targetSdk` 36 이상은 Android 16 대화면에서 방향 고정이 무시될 수 있어 주의.
- ANALYSIS README가 Android 10 이상에서 `…_README.md.json`으로 저장되던 것을 `.md`로 고쳤다.
- 테스트 환자(`99999999`)로 수정 전(origin/main) APK와 수정 후 APK를 같은 DB에서 비교했다: 답 변경 직후 뒤로가기(전: 손실, 후: 저장), 구제 QoR 단계 뒤로가기(전: 홈, 후: 한 단계), 연결 없는 환자 화면(후: PIN), 중단 연속 탭 뒤 follow_up 1건, 보내기 v17·Room 18·구제 기록.
- 연구진 작업 순서 검토(감사 보고서 6-2절): 설명서 오류 2건(없어진 병동 종료설문 안내, 외래 만족도 1~7 → 0~10)과 활성화 전 확인 체크 문구 탭을 고치고 `admin_patient_flows.md`를 현행 순서로 다시 썼다. 승인 대기 제안: T0 범위 검사·확인 표시, 연결된 환자 T0 수정 확인창·이력, 연결 해제 뒤 환자 화면 문구, 도움 수준 미기록 안내, 방해금지 시각 선택기, 해제된 환자 중단 경로, 「수술전 설문 시작」 버튼 위치.
- 검증(직접 재실행): 수정 전 기준 **70 suites / 306 tests** 통과. 새 재현 테스트 5개(외래·활성화·텔레메트리·중단 연속 탭·매니페스트)는 수정 전 실패를 확인했다. 최종 `:app:testDebugUnitTest --rerun-tasks` **76 suites / 327 tests / 실패·오류·skip 0**, `:app:lintDebug`·`:app:assembleDebug`·`:app:compileDebugAndroidTestKotlin` BUILD SUCCESSFUL, `git diff --check` 통과. 테스트가 다시 만든 샘플 파일은 README만 남기고 원복했다. connected·실기기는 하지 않았다. 에뮬레이터 설치·점검은 연구자 요청으로 했다.

## Remaining

코드에 아직 없는 것. 구현한 것처럼 적지 않는다.

### 연구진 작업 순서 제안 (2026-09-29 검토, 하나씩 승인·구현)

근거와 현상: [`audit_2026-09-29_independent_review.md`](audit_2026-09-29_independent_review.md) 6-2절.

- [x] **WP-1 T0 입력 검사** — 활성화 전 확인창에 입력한 수술 종료 시각과 "지금부터 N시간 전/뒤" 표시. 지금부터 4시간 뒤까지 허용(수술 종료 예정 시각 미리 입력 가능), 그보다 뒤는 막음. 마지막 입력창까지 모두 닫힌 과거(약 74시간 전)는 막음. 24시간보다 오래된 T0는 경고만. 저장소(`activatePostoperative`)에서도 같은 규칙으로 거절. 2026-09-29 구현, 에뮬레이터 확인은 아직
- [x] **WP-2 연결된 환자 T0 수정 확인** — 저장 전 "이전 → 새 T0 · 지금부터 N 전/뒤" 확인창, WP-1과 같은 범위 규칙(화면·저장소 둘 다). 변경 이력은 Room 19 새 표 `surgery_end_history`(가산 마이그레이션 18→19)에 남고 ANALYSIS JSON `surgery_end_changes`로 나간다(export_version 17은 미배포라 그대로). `CONFIGURATION_VERSION`은 room19. 2026-09-29 구현. 추가 결정: 수정은 저장된 T0의 첫 설문 창이 열리기 전까지만(방해금지 무관) 받고 모든 수술후 시점을 옮김, 중단 환자는 불가, 수정자 칸 없음. 에뮬레이터 확인은 아직. 기기 테스트 `StudyDiscontinuationWorkflowTest`의 옛 `discharge_datetime` 기대값은 v16 결정(새로 기록하지 않음)에 맞게 고침
- [x] **WP-3 연결 해제 뒤 환자 화면 문구** — 마지막 설문 제출·마지막 창 종료로 연결이 풀린 직후 환자 화면은 「설문이 모두 끝났습니다 / 참여해 주셔서 감사합니다.」(`PatientIdleCopy`). 직원 PIN 인증이나 새 연결 때 원래 안내로 돌아간다. 직원이 하는 연구 중단 뒤에는 띄우지 않는다. 2026-09-29 구현
- [x] **WP-4 도움 수준 미기록 안내** — 전달 대기 목록에 「· 도움 수준 미기록」 표시. 그 환자를 고르면 T0 입력 대신 도움 수준 0–4 선택·저장 칸이 나오고(PIN 필요), 저장하면 바로 전달할 수 있다. 추가: 등록 화면에서 설문 제출 뒤 도움 수준을 저장하기 전에는 다음 환자·직원 홈·뒤로가기가 「도움 수준을 기록해 주세요」 창으로 막힌다. 기록 시각은 기존 `onboarding_recorded_datetime` 규칙대로 처음 저장한 시각. 2026-09-29 구현
- [x] **WP-5 방해금지 시각 선택기** — 등록·연결된 환자 두 곳의 4자리 숫자 입력을 수술 종료와 같은 10분 단위 시·분 선택기(`TenMinuteTimePicker`, 이름 변경)로 바꿈. 예전의 10분 단위가 아닌 값은 가장 가까운 10분 칸으로 보이며 저장을 눌러야 바뀐다. 추가: 저장 버튼이 따로 있는 직원 입력을 저장하지 않고 나가면 저장 여부를 묻는다(`UnsavedChanges`, DECISIONS 「저장 안 한 입력」). 2026-09-29 구현, 에뮬레이터에서 테스트 환자(99999999)로 등록·도움 수준 차단·전달·연결된 환자 확인창(수술 종료 시각 확인창 포함)까지 확인하고 환자를 지움. 확인 중 「저장」이 특이사항·방해금지를 동시에 저장하면 특이사항 저장이 방해금지를 덮어쓰는 경합을 발견해 `updateStaffNote`·`recordPatientExperience`·`recordOnboarding`을 트랜잭션으로 묶음(재현 시험 추가). 같은 패턴의 `recordSelfEfficacy`·`recordDischargeDatetime`·`withdrawPatient`는 동시 호출 경로가 없어 그대로 둠
- [x] **WP-6 해제된 환자 중단 경로** — 연결된 환자가 없으면 「연구 중단」이 연결되지 않은 활성 환자(다시 연결 후보와 같은 목록)를 보여 주고 골라 중단한다. 확인 버튼은 「연구 중단 확정」, 연결 상태는 바꾸지 않는다(`discontinueStudyFromStaff`). 2026-09-29 구현, 에뮬레이터 확인
- [x] **WP-7 「수술전 설문 시작」 버튼 위치** — 설명 단계의 안내·알람 예시만 스크롤하고 「수술전 설문 시작」·「등록 정보 다시 보기」는 화면 아래 고정. 단계가 바뀌면 스크롤을 맨 위로. 2026-09-29 구현, 에뮬레이터 확인
- [x] **WP-8 보내기·삭제** — 「분석 파일 + 제한 연결파일 한 번에 보내기」(PIN 한 번, 개별 버튼도 유지). 모든 삭제 확인창에 이 기기의 마지막 보내기 시각(`ExportLog`, 기기 설정 저장)을 보이고, 기록이 없으면 빨간 경고. 삭제를 막지는 않는다(아래 Remaining의 검증된 보내기 차단은 그대로 남음). 2026-09-29 구현, 에뮬레이터 확인

- [ ] 분석(ANALYSIS) 보내기 manifest, 파일별 SHA-256, 바이트 길이, 공통 `export_id`를 파일 이름에 넣기. 제한 연결파일에는 manifest+SHA-256이 이미 있다
- [ ] 보내기 파일을 모두 쓴 뒤에만 공개하고, 중간 실패 시 이번 묶음을 지우기
- [ ] 재부팅 뒤 알람 재등록의 지속적 재시도와 권한 이외 실패 처리. 정확한 알람 권한 거절 기록은 위 후속 수정에 포함
- [ ] 삭제 전 검증된 보내기(해시·건수·PC 복사 확인)가 없으면 전체 삭제를 막기
- [ ] 등록번호 unique index. 기존 데이터 충돌 가능해서 마이그레이션하지 않음
- [ ] 연구가 끝난 뒤에만: Room의 정기 방문·비정기 지원·기술 이벤트 표와 `is_preop_only` 칸을 정리. 연구가 진행되는 동안은 이미 설치된 태블릿 DB를 위해 남긴다.

실기기에서 하지 않은 것. 결과는 미검증이다. 절차는 [`device_followups.md`](device_followups.md). 테스트 환자 `99999999`만.

- [ ] 3대(`HA2DZ46F`·`HA2DXGNW`·`HA2HNNGS`) 설치 뒤 화면 수동 점검. 설치는 2026-10-08 끝남(위 절). 잠금을 푼 뒤 볼 것: 「수술 종료 · 전달」 대기 인원과 수술전 설문 제출 시각이 그대로인지, 도움 수준이 남아 있는지, 화면 고정·알림 권한 안내. 이력: 2026-09-30 `HA2HNNGS`는 debug 1.29(DB 10)에서 1.85(DB 19)로 올렸고 그때 백업은 태블릿 앱 폴더 `files/db_backup_v129_20260930/`, `files/db_backup_v185_20260930/`
- [ ] 실기기에서만 확인할 것(에뮬레이터 불가): Study ID 번호를 눌렀을 때 숫자 키패드가 뜨는지, 알람 소리·음량, 화면 고정(키오스크)
- [ ] 다음 배포 때 버전 올리기. 개편 전후 빌드가 모두 1.85(`versionCode` 185)라 앱 정보로 구분할 수 없다
- [ ] 알람: foreground, background, 프로세스 종료, 화면 꺼짐, 잠금, 재부팅, Doze, 배터리 최적화
- [ ] 권한 해제: 알림, 전체 화면, 정확한 알람
- [ ] 날짜를 하루 앞당김, 하루 뒤로 옮긴 뒤 원복, 시간대 변경, 자정을 넘는 방해금지
- [ ] 제출 직전·직후 알람, 여러 시점 연속, 마지막 제출 직후/마지막 창이 닫힌 뒤 연결 해제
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
- 퇴원 사유 중단 확정 시각을 기록하며 실제 퇴원시각은 수집하지 않는다. 연결된 환자 탭의 추적/정기방문/비정기지원/기술이벤트 입력은 없앤다.
- 직원 화면에서 지운 방문·지원·기술은 보내기에도 넣지 않는다. `follow_up`은 연구 중단 시 자동 기록이라 JSON에 남긴다.
- 온보딩은 도움 수준 0–4만 수집·보낸다. 추가 설명 횟수·온보딩 시간은 수집하지 않는다.
- 활성화된 환자의 Study ID(연구 이름 포함)는 첫 설문 창 전까지 「연결된 환자」에서 고친다. 모든 표·시점 ID를 새 ID로 옮기고 Room 20 `study_id_history` → JSON `study_id_changes`(export_version 18). 옛 ID는 새 환자 등록·다른 환자 ID 수정에 다시 쓸 수 있다(2026-10-06 변경. 2026-10-01 에뮬레이터 확인, 2026-10-08 태블릿 3대 설치).
- 수술 종료 시각은 첫 설문 창이 열린 뒤라도 활성화 후 30분 안이고 환자 수술후 기록(작성 중·제출·거부·결측 사유)이 없으면 고칠 수 있다. 기준은 처음 활성화한 시각. 고칠 때 알람 시각 선택 잠금도 푼다. DB 변경 없음(2026-10-06, 2026-10-08 태블릿 3대 설치).
- 두 태블릿 진행: 전달 태블릿은 설명 단계 「다른 태블릿에서 설명·설문 완료」(수술전 `missing_reason=other_device`, 도움 수준 없이 전달), 설명 태블릿은 「드랍 · 다른 태블릿에서 진행」(`t0_activation_status=other_device`, 자료 유지). 모든 드랍에 확인창. Study ID 수정 뒤 옛 ID 재사용 허용. 30분 유예 뒤 알람 횟수는 지금 창 기준(#9 머지 뒤 올라가 이 브랜치에 포함). 2026-10-06, 2026-10-08 태블릿 3대 설치. 번호 겹침(두 태블릿 각자 등록)은 외래용 태블릿 운영 결정 뒤.
- 2026-10-07 디자인 개편(PR #11, main `37fe612`): 시안 13장 기준으로 색·모서리(테마), 공통 부품(버튼 눌림·비활성, 선택지, 상태 알약, 메시지 띠, 확인창, 빈 화면, 검은 안내 띠), 직원 머리말, 직원 홈·등록·전달·연결된 환자, 환자 대기·설문·QoR·미응답 표시·알람·점검 막대를 바꿈. 문항·척도 방향·문구는 그대로. Lucide 아이콘(ISC)을 앱 안에 넣음. 설문은 스크롤 없이 한 화면에 맞춤: 숫자칸·막대·글자를 줄이고, 미응답 안내는 제목 줄 오른쪽, QoR 번호 칩은 문항 글과 같은 줄(세 문항 모두 빨간 칸이어도 들어가는지 에뮬레이터로 병동·수술전·외래 전 쪽 확인). 알람 받을 시각은 다시 한 줄에 하나. Study ID 번호 휠 가운데에 흰 상자, 위·아래 번호는 더 흐리게, 가운데 번호를 누르면 숫자 키패드로 직접 입력(치는 즉시 반영). 출시 전 점검(2026-10-07)에서 고침: 아래 검은 알림이 사라지지 않고 뒤 버튼 터치를 막던 문제, 32시간 이후 알람 선택지 8개가 대기 화면에서 잘리던 문제(대기 화면만 스크롤), 확인창·날짜 선택의 보라 바탕(흰색으로). 등록번호 입력 전 「등록하고 설명으로」, 사유 고르기 전 「활성화하지 않음으로 확정」은 흐리게 막음. 실제 알람 화면도 Compose로 같은 디자인. 2026-10-08 태블릿 3대 설치.
- 도움 수준 4를 저장하면 확인 뒤 바로 `not_activated` + `unable_independent_use_after_onboarding`. 드랍 메뉴에서는 이 사유를 뺐다. 「직후 임상적으로」 → 「수술 직후 임상적으로」(2026-09-30, 에뮬레이터 확인, 미커밋).
- DND 제외 칸 이름은 `full_window_dnd_no_alert`.

## Do not

- 병동 실제 환자 DB가 있는 기기에서 connected 테스트·데이터 삭제
- QoR 문구·역채점·12시점 변경
- 커밋 해시를 provenance에 지어 넣기
- 요청 없이 commit/push
