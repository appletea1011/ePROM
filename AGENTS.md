# Agent guide

PC·세션이 바뀌면 채팅을 이어받지 말고 아래를 읽는다.

1. 이 파일 (`AGENTS.md`) — 변하지 않는 작업 규칙
2. [`docs/DECISIONS.md`](docs/DECISIONS.md) — 연구·프로토콜·내보내기 계약
3. [`docs/analysis_guide.md`](docs/analysis_guide.md) — 분석 파일 해석
4. [`docs/CURRENT_WORK.md`](docs/CURRENT_WORK.md) — 지금 하는 일만

세션을 끝낼 때: `docs/CURRENT_WORK.md`를 현재 기준으로 고친다. 커밋은 사용자가 요청할 때만.

## Product

분당서울대병원 수술후 ePROM 태블릿 앱. Kotlin / Compose / Room. 오프라인 우선.

| | |
|---|---|
| applicationId | `com.postopeprom.recorder` |
| version | 1.86 (`versionCode` 186) |
| Room | 22, `exportSchema=true` |
| 일정 디버그 단축 | `USE_DEBUG_SHORT_TIMEPOINTS = false` (debug/release 동일) |
| 관리자 PIN | `1234` |
| 백업 | `allowBackup=false`. DB 암호화·Keystore 없음 |

## Commands

`JAVA_HOME` = Android Studio JBR. `ANDROID_HOME` = Android SDK.

```
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

기기 테스트는 in-memory Room만 쓴다. 병동 실제 DB가 있는 태블릿에서 connected 테스트를 돌리면 debug APK가 올라간다. 수동 점검은 테스트 환자만 (`99999999`).

## Do not change

- 검증된 QoR-15K / PROM 문항 문구, 2부 역채점(이미 저장, 분석 시 재역채점 금지)
- 12시점·창(±1h / ±2h)(단, 72h를 놓친 환자만 받는 80h 조건부 QoR 보충 시점은 2026-11-17 연구자 결정. `AppConstants.CONDITIONAL_MAKEUP_HOURS`), PIN, `allowBackup`, `USE_DEBUG_SHORT_TIMEPOINTS`
- 태블릿 세로 고정(`screenOrientation="portrait"`). 가로에서는 설문 문항이 버튼 뒤로 잘린다. `targetSdk`를 36 이상으로 올리면 Android 16 대화면에서 방향 고정이 무시될 수 있으므로 설문 레이아웃 대책과 함께 올린다
- 병동 실제 환자 DB 삭제·덮어쓰기
- provenance에 Git commit을 지어 넣기
- 사용자가 요청하기 전 `git commit` / `push`

## Room / export

- 마이그레이션은 가산만. destructive migration 금지.
- 스키마 JSON: `app/schemas/com.example.postopeprom.data.local.AppDatabase/`
- 태블릿 한 대 = `ePROM_<기기이름>_<시각>.csv` 한 개(수술전·병동·외래 행). 목록·JSON·README 없음. 모든 행에 `study_id`와 등록번호(`patient_registration_number`)가 있어 제한 자료. 여러 번 받은 파일은 `tools/ePROM_합치기.html`로 합친다(상황판 포함). export_version **20**.
- 해석: `docs/analysis_guide.md`. 열 사전: `docs/sample_clinical_export/data_dictionary.csv`. 파일 지도: `file_map.csv`.
- 보내기 칸/파일을 바꾸면 `AnalysisCatalog` + 해석본 + 샘플 사전을 같이 고친다. `AnalysisDocsSyncTest`가 누락을 막는다.
- 상세 생성 규칙: `docs/export_spec.md`.

## Conventions

- 환자 화면 문구는 한국어. 이 저장소에서 사용자와 대화할 때도 한국어.
- 식별자·코드값(`study_id`, `status`, `missing_reason`)은 영어 그대로.
- 단위 테스트가 있으면 먼저 고치고 구현한다.

## Handoff

```
PC A 끝:  CURRENT_WORK.md 갱신해 줘. (커밋은 따로 요청)
PC B 시작: AGENTS.md, DECISIONS.md, analysis_guide.md, CURRENT_WORK.md 읽고 이어서.
```
