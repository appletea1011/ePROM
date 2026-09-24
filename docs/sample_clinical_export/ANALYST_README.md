SNUBH ePROM ANALYSIS (export_version 15)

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
- staff_note 는 연구진 시행상황·운영 메모. patient_experience_comment 는 환자가 말한 앱 사용 경험을 연구진이 선택 입력. 둘 다 성명·등록번호·병실을 넣지 않습니다. 사용성 점수에 넣지 않습니다. 완료상태·시행맥락 칸은 없습니다.

이 파일은 보낸 태블릿 한 대의 스냅샷입니다. 병동 기기와 외래 기기가 다르면 visit_id 로 study_id 를 알 수 없습니다.
저장소 해석본: docs/analysis_guide.md . 열 사전: data_dictionary.csv . 파일 지도: file_map.csv .

준수율
- Primary는 alert-opportunity protocol-adherent completion 입니다.
  t0_activation_status=activated 이고, 수술후 planned_at 가 actual discharge_datetime 보다 이전 또는 같으며,
  full_window_dnd_no_alert=1 이 아닌 시점만 분모입니다. discharge_datetime 이 비어 있으면 퇴원으로 자르지 않습니다.
  status, is_withdrawn, withdrawal_reason, missing_reason 으로 분모 자격을 뒤집지 않습니다.
- all-scheduled descriptive completion 은 status=completed / assessments 행입니다. Primary가 아닙니다. key secondary 입니다.
- status 는 제출(completed)과 미제출(missed)이 결과입니다. 연구 중단은 patients 의 is_withdrawn / withdrawal_reason 입니다.
- 등록이 끝난 환자의 미제출 시점은 pending/active 로 두지 않고 missed 입니다.
- withdrawal_reason=discharge 는 administrative observation end 입니다. ePROM discontinuation rate 로 세지 않습니다.
- pre_discharge_qor_rescue=1 은 퇴원 전 QoR-15K 구제 수집입니다. status=completed 가 아니며 시간창 내 완료율에 넣지 않습니다. 작성 시각은 qor_rescue_submitted_at, T0 이후 시간은 qor_rescue_hours_since_t0 입니다.
- 퇴원 전 target 가 미완료이면 status 와 무관하게 primary noncompletion 입니다.
- 퇴원 후 target 은 patients 의 discharge_datetime 으로 primary 분모에서 뺍니다. is_withdrawn 만으로 분모를 정하지 않습니다.

DND
- Primary 제외는 exported full_window_dnd_no_alert 입니다. 앱이 계산한 값을 그대로 씁니다.
- dnd_initial_enabled, dnd_initial_start_minute_of_day, dnd_initial_end_minute_of_day, dnd_change_count,
  alarm shown/suppressed count 는 QC·기술 기술용입니다.
- dnd_change_count 는 최초 설정 이후 실제 값 변경을 마지막 실제 변경부터 30분 rolling gap 으로 묶은 episode 수입니다.
- 이력만으로 시점별 DND 구간을 완전히 다시 만들 수는 없습니다.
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