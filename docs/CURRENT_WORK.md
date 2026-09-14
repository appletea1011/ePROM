# Current work

갱신: 2026-09-14. 코딩 세션이 바뀌면 이 파일만 고치면 된다. 연구 계약은 [`DECISIONS.md`](DECISIONS.md).

## Goal

feasibility v1.1을 앱에 넣고, 분석 파일을 LLM(Hermes 포함)이 오해 없이 읽게 만든다.

## Completed

- P0: 활성화/미활성화, 창 만료→N+1 알람, DND 최초+이력, notification lifecycle, `dnd_unalerted_opportunity`, `discharge_datetime`, ANALYSIS vs LINKAGE
- P1: 디지털 자기효능, 설문 텔레메트리, 환자경험 코멘트, 추적종료·방문·지원·기술사건, provenance(커밋 해시 없음)
- P2: 제출 불변, Room 16→17 가산 마이그레이션, schema export, 문서
- 기기 instrumentation 46/46 (등록번호 단언을 visit_id/study_id로 수정한 뒤)
- 태블릿 TB336FU에 debug **1.76** 설치 (보내기 v7 이전 빌드일 수 있음)
- **export_version 7**: JSON 슬림, CSV를 patients/assessments/outpatient로 분할, `opened_at` 병합, 죽은·중복 칸 삭제, `quiet_hours` 신규 부여·내보내기 중단
- 인수인계 파일: `AGENTS.md`, `.cursor/rules/project.mdc`, 이 파일, `DECISIONS.md`
- 분석 해석본 `docs/analysis_guide.md`, 열 사전·파일 지도(`data_dictionary.csv`, `file_map.csv`), `AnalysisDocsSyncTest`로 헤더 누락 방지

## Remaining

- [ ] 보내기 v7이 들어간 debug를 태블릿에 다시 설치 (원하면)
- [ ] [`device_followups.md`](device_followups.md) 수동 점검 — 테스트 환자만
- [ ] 사용자가 요청하면 커밋·푸시 (Hermes가 읽을 원격)
- [ ] 커밋 후 Hermes와 연구 설계·분석 논의 (`DECISIONS.md` + `analysis_guide.md` + `sample_clinical_export/`)
- [ ] 3대 보내기 합본 시 병동 `study_id`가 기기 간에 안 겹치게 운영 (스키마 변경 없음. 외래는 visit 단위로 따로 분석)

## Important decisions (this thread)

- LLM에는 wide CSV를 주지 않는다. JSON이 원본.
- 연 시각은 `opened_at` 하나. 벽시계 초는 시각으로 계산. `active_fill_sec`만 유지.
- `qor15_total`은 남김 (2부 재역채점 방지).
- `quiet_hours`는 DB에 남아 있어도 내보낼 때 비운다. 창이 지났으면 `status=missed`.
- 환자 단위 칸은 `patients` / JSON 환자 객체에만. 시점 행에 반복하지 않음.
- 병동 태블릿 ≠ 외래 태블릿. 합본 분석은 병동(`study_id`)과 외래(`visit_id`)를 붙이지 않고 각각 본다. 스키마 유지.

## Do not

- 병동 실제 환자 DB가 있는 기기에서 connected 테스트·데이터 삭제
- QoR 문구·역채점·12시점 변경
- 커밋 해시를 provenance에 지어 넣기
- 요청 없이 commit/push
