SNUBH ePROM ANALYSIS (export_version 19)

폴더 구성
- 이 README 와 JSON 한 개(환자 객체 1회 + assessments[] + outpatient_visits[] + 이벤트 배열)
- 병동/<study_id>_<기기이름>.csv : 병동 환자 1명의 수술전 + 12시점(최대 13줄, 활성화 전에는 수술전만)
- 외래/<study_id 또는 ID없음>_<시행일>_<기기이름>.csv : 외래 방문 1건(1줄)
- 목록(ePROM_목록_<기기이름>_<시각>.csv)은 등록번호가 있는 제한 파일이라 이 폴더 밖에 따로 저장됩니다.

LLM에 넣을 때
1) 이 README
2) JSON 한 개
3) 표가 필요하면 병동·외래 파일
알람·DND·추적 종료는 JSON 안에 있습니다. 별도 이벤트 CSV는 만들지 않습니다.
정기 방문·비정기 지원·기술 사건은 보내지 않습니다.
목록과 등록번호는 넣지 마세요.

키
- 병동 환자: study_id
- 병동 시점: study_id + timepoint
- 외래: visit_id. 외래 방문 정보에서 고른 study_id 로 병동과 잇습니다(Study ID 없음·2026-11-09 이전 방문은 빈 칸).
- 환자 불변 값(활성화·온보딩·퇴원·중단·연구진 특이사항·환자경험 메모)은 JSON 환자 객체에만 있습니다. 표로는 목록(제한 파일)에 있습니다.
- staff_note 는 연구진 시행상황·운영 메모. patient_experience_comment 는 환자가 말한 앱 사용 경험을 연구진이 선택 입력. 둘 다 성명·등록번호·병실을 넣지 않습니다. 사용성 점수에 넣지 않습니다. 완료상태·시행맥락 칸은 없습니다.

이 폴더는 보낸 태블릿 한 대의 스냅샷입니다. 매번 그때까지의 전체가 들어 있으니 태블릿마다 가장 최근 폴더만 쓰세요.
외래를 다른 태블릿에서 했으면 그 태블릿 폴더의 외래 파일을 study_id 로 붙입니다.
저장소 해석본: docs/analysis_guide.md . 열 사전: data_dictionary.csv . 파일 지도: file_map.csv .

준수율
- Primary는 alert-opportunity protocol-adherent completion 입니다.
  t0_activation_status=activated 이고 full_window_dnd_no_alert=1 이 아닌 수술후 시점이 분모입니다.
  withdrawal_reason=discharge 이고 withdrawn_at 이 있으면 planned_at <= withdrawn_at 인 시점만 포함합니다.
  종료 기준은 퇴원 사유로 중단을 확정한 시각입니다. 표로는 목록의 withdrawn_at, JSON은 discontinuation.withdrawn_at 입니다.
  분석 경계는 병동 ePROM 추가 수집을 실제로 멈춘 시각입니다. 확인 버튼이 늦게 눌렸으면 withdrawn_at 을 고치지 말고
  운영기록으로 실제 중단 시각을 판정해 근거를 이 파일 밖에 남기세요. 앱은 이 예외를 자동으로 처리하지 않습니다.
  다른 중단 사유이거나 시각이 없으면 이 기준으로 자르지 않습니다. status, is_withdrawn, missing_reason 만으로 분모를 바꾸지 않습니다.
  discharge_datetime 은 과거 실제 퇴원 시각 보존용이며 v16의 분모 기준이 아닙니다.
- all-scheduled descriptive completion 은 status=completed / assessments 행입니다. Primary가 아닙니다. key secondary 입니다.
- status 는 제출(completed)과 미제출(missed)이 결과입니다. 연구 중단은 JSON 환자 객체(표로는 목록)의 is_withdrawn / withdrawal_reason 입니다.
- 등록이 끝난 환자의 미제출 시점은 pending/active 로 두지 않고 missed 입니다.
- withdrawal_reason=discharge 는 administrative observation end 입니다. ePROM discontinuation rate 로 세지 않습니다.
- pre_discharge_qor_rescue=1 은 퇴원 전 QoR-15K 구제 수집입니다. status=completed 가 아니며 시간창 내 완료율에 넣지 않습니다. 작성 시각은 qor_rescue_submitted_at, T0 이후 시간은 qor_rescue_hours_since_t0 입니다.
  그날 앞서 거부(missing_reason=refused)한 QoR 시점도 구제 대상이며, 구제 후에도 refused 는 남습니다.
- withdrawal_reason=patient_request 는 ePROM 중단과 전체 동의철회를 구분하지 않습니다. 일시 중단·재개 기록은 없습니다.
- 퇴원 사유 중단 확정 시각 이전/같은 target 가 미완료이면 primary noncompletion 입니다.
- 퇴원 사유 중단 확정 시각 이후 target 만 Primary 분모에서 뺍니다.
- 마지막 정규 설문 제출 또는 마지막 창 종료는 정상 종료로 연결만 해제하며, withdrawal/follow_up 기록을 만들지 않습니다.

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
- refused | discharged | other | other_device(수술전만. 다른 태블릿에서 설명·설문을 마침)
- 창이 지났는데 이유가 없으면 빈 칸 + status=missed

export_version 17 변경
- CSV의 staff_note, patient_experience_comment, activation_failure_other_text 가 = + - @ 로 시작하면 앞에 ' 를 붙입니다(Excel 수식 실행 방지). JSON은 원문입니다.
- JSON 알람 이벤트의 scheduled / intended / dnd_pre_shift / dnd_pre_drop 은 예약 결정이 바뀔 때만 기록합니다. 16 이하 파일에는 화면 복귀마다 같은 행이 반복될 수 있으니 행 수를 알람 수로 세지 마세요.
- provenance 의 room_schema_version 은 실제 DB 버전(19), configuration_version 은 eprom-room19-feasibility-v1.1 입니다.
- JSON surgery_end_changes 는 활성화 뒤 연구진이 수술 종료 시각(T0)을 바꾼 기록입니다(이전·새 값, 바꾼 시각).
  수정은 원래 T0의 첫 설문 창이 열리기 전에만 할 수 있어 모든 수술후 planned_at 이 새 T0 기준입니다.
  T0를 앞당겼으면 새 창의 앞부분이 changed_at 보다 앞설 수 있습니다(그 구간에는 알람이 없었음).

export_version 18 변경
- JSON study_id_changes 는 활성화 뒤 연구진이 Study ID(연구 이름 포함)를 바꾼 기록입니다(이전·새 ID와 그룹, 바꾼 시각).
  모든 표와 시점 ID(<study_id>-<시점>)는 새 ID로 옮겨져 있고 study_id 칸은 지금 ID입니다.
  예전에 보낸 파일의 previous_study_id 를 이 표로 지금 ID에 맞춰 붙이되, 옛 ID는 새 환자에게 다시 쓰일 수 있으니
  그 파일의 exported_at 이 changed_at 보다 앞설 때만 바꾸세요(2026-10-06).
  수정은 첫 설문 창이 열리기 전에만 할 수 있습니다. 연구 이름을 바꾸면 group_name 도 바뀝니다.
- surgery_end_changes 의 T0 수정은 첫 설문 창이 열린 뒤라도 활성화 후 30분 안이고 환자 수술후 기록(작성 중·제출·거부)이
  없으면 받습니다. 그래서 옛 T0 기준 창이 잠깐 열려 알람이 울렸을 수 있지만 응답은 없고, 모든 수술후 planned_at 은 새 T0 기준입니다.
  그 알람 행의 window_start_at / window_end_at 은 옛 T0 기준 값 그대로이고, assessments 의 alarm_shown_count /
  alarm_suppressed_dnd_count 는 지금 창 기준이라 그 행을 세지 않습니다.
- 한 환자를 두 태블릿에서 나눠 진행할 수 있습니다. 수술전 설명·설문을 한 태블릿에서 하면 그 파일은
  t0_activation_status=other_device(활성화 실패 아님)이고, 전달한 태블릿 파일은 수술전 행이 missing_reason=other_device 입니다.
  같은 study_id 로 수술전 답·도움 수준은 앞 파일에서, 수술후는 뒤 파일에서 가져와 합치세요.
- provenance 의 room_schema_version 은 20, configuration_version 은 eprom-room20-feasibility-v1.2 입니다.

export_version 19 변경
- 표 3개(patients / assessments / outpatient_visits)를 없애고 환자별 파일로 나눴습니다.
  병동/<study_id>_<기기이름>.csv 는 예전 assessments 와 같은 칸이고 환자 1명만 담습니다.
  외래/…csv 는 예전 outpatient_visits 와 같은 칸에 study_id 를 더했고 방문 1건만 담습니다.
- 외래 방문 정보에서 병동 Study ID를 받습니다. 외래 study_id 로 병동 파일과 이을 수 있습니다(예전에는 등록번호로만 이었음).
  앱은 같은 태블릿의 병동 기록과만 대조합니다. 태블릿끼리의 대조는 목록을 모은 뒤 등록번호로 하세요.
- 예전 patients 칸과 RESTRICTED_LINKAGE 는 목록 하나로 합쳤습니다. 목록은 등록번호가 있어 분석·LLM에 넣지 않습니다.
- provenance 의 room_schema_version 은 21, configuration_version 은 eprom-room21-feasibility-v1.3 입니다.