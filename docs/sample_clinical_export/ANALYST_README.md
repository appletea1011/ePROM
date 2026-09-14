SNUBH ePROM ANALYSIS (export_version 12)

LLM에 넣을 때
1) 이 README
2) JSON 한 개 (환자 객체 1회 + assessments[] + 이벤트 배열)
3) 표가 필요하면 patients.csv / assessments.csv / outpatient_visits.csv
알람·DND·추적 종료는 JSON 안에 있습니다. 별도 이벤트 CSV는 만들지 않습니다.
정기 방문·비정기 지원·기술 사건은 보내지 않습니다.
RESTRICTED_LINKAGE 와 등록번호는 넣지 마세요.

키
- 병동 환자: study_id
- 병동 시점: study_id + timepoint
- 외래: visit_id (환자 객체에 넣지 않음. study_id 없음)
- 환자 불변 값(활성화·온보딩·퇴원·중단·연구진 특이사항·환자경험 메모)은 patients / JSON 환자 객체에만 있습니다.
- staff_note 는 연결된 환자 탭의 연구진 특이사항. patient_experience_comment 는 환자경험 자유기술. 완료상태·시행맥락 칸은 없습니다.

이 파일은 보낸 태블릿 한 대의 스냅샷입니다. 병동 기기와 외래 기기가 다르면 visit_id 로 study_id 를 알 수 없습니다.
저장소 해석본: docs/analysis_guide.md . 열 사전: data_dictionary.csv . 파일 지도: file_map.csv .

준수율
- 분모: assessments 행. 분자: status=completed
- discontinued 는 연구 중단 후 받지 않은 시점. missed 와 나누세요.
- is_withdrawn 은 환자 플래그입니다. 이미 제출한 시점은 completed 로 남습니다.

DND
- 제외 플래그는 full_window_dnd_no_alert (창 전체 DND + 표시된 알람 0) 만 씁니다.
- missing_reason 에 quiet_hours 는 없습니다.

작성 시간
- opened_at, first_response_at, submitted_at, active_fill_sec
- 벽시계 초는 시각을 빼서 계산하세요. 미리 계산한 초 칸은 없습니다.

QoR-15K
- 문항 11–15는 이미 역채점(높을수록 좋음). 다시 뒤집지 마세요.
- 총점은 qor15_total. QoR 시점: preop, 24h, 48h, 72h.

missing_reason
- refused | discharged | other
- 창이 지났는데 이유가 없으면 빈 칸 + status=missed