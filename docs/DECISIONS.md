# Study decisions

Hermes·분석 LLM·다른 PC의 에이전트는 **이 파일을 연구 계약**으로 읽는다. 구현 세부는 링크한 문서로 간다. PRD_v1·옛 대화와 충돌하면 **이쪽이 맞다**.

프로토콜 식별자: `feasibility-v1.1`. 앱 1.85, Room 22, export_version **20**.

## Design that must hold

| 주제 | 결정 |
|---|---|
| 일정 | 술후 12시점 (4–72h). 창 ±1h(4–24h), ±2h(32–72h). T0 = 수술 종료. 예외: 72h를 받지 못한 환자만 80h(±2h) 조건부 보충 시점이 생긴다(2026-11-17, 아래 QoR-15K). |
| 활성화 | 술후 스케줄은 **활성화** 후에만. 활성화 안 함은 스케줄 없음. 온보딩 도움 4를 저장하면 확인 뒤 바로 `not_activated` + `unable_independent_use_after_onboarding`로 기록하고 전달 목록에서 빠진다. 확정 뒤에는 도움 수준을 바꾸지 않는다. 「드랍」 사유는 ICU·수술 직후 임상적 불가·수술 취소·기타 4개(2026-09-30 확정). v16 `t0_activation_status=null` + 기존 수술종료 경로는 스케줄 허용(legacy). |
| 다른 태블릿 | 수술전 설명·설문을 한 태블릿(A)에서 하고 수술 후 전달을 다른 태블릿(B)에서 할 수 있다. B는 같은 Study ID로 등록한 뒤 설명 단계의 「다른 태블릿에서 설명·설문 완료」로 수술전 설문 없이 전달 목록에 올린다. 수술전 시점은 제출로 꾸미지 않고 `missing_reason=other_device`, 도움 수준은 받지 않는다(A에 있음). A는 「드랍」의 「다른 태블릿에서 진행」으로 `t0_activation_status=other_device`(활성화 실패 아님)를 남기고 자료는 그대로 둔다. 되돌리기는 없다. 모든 드랍은 사유를 보여 주는 확인창을 한 번 더 거친다. 분석은 같은 `study_id`로 두 파일을 합친다(2026-10-06). 두 태블릿이 각자 새 등록을 할 때의 번호 겹침은 운영 결정 대기. |
| 제출 | 시점당 최종 제출 1회. 제출 후 환자 재수정 없음. `EDIT_WINDOW_MINUTES`는 평가기 호환용이지 재수정 창이 아님. |
| 준수율 | **Primary** = alert-opportunity protocol-adherent completion. 분모는 활성화 대상자의 수술후 시점 중 `full_window_dnd_no_alert=1`이 아닌 시점이다. `withdrawal_reason=discharge`이며 `withdrawn_at`가 있으면 `planned_at <= withdrawn_at`만 포함한다. 종료 기준은 **퇴원 사유로 중단을 확정한 시각**이다. 단, 분석상 관찰 종료 경계는 물리적 퇴원시각이 아니라 **병동 ePROM 추가 수집을 실제로 멈춘 시각**이며 `withdrawn_at`과 항상 같지는 않다. 확인 버튼이 늦게 눌렸으면 `withdrawn_at`을 고치지 않고, 동시대 운영기록으로 실제 중단 시각을 판정해 근거를 분석 파일 밖에 남긴다(앱은 이 예외를 자동으로 처리하지 않음). 다른 중단 사유 또는 시각 누락이면 이 기준으로 자르지 않는다. `discharge_datetime`은 과거 실제 퇴원시각 보존용이며 v16 분모에는 사용하지 않는다. `status`·`is_withdrawn`·`missing_reason`만으로 분모를 뒤집지 않는다. **all-scheduled** descriptive completion은 key secondary다. |
| QoR-15K | preop·24h·48h·72h. 24h를 제출하지 못했으면(창이 지남·이번만 거부) 32h 설문에, 48h를 제출하지 못했으면 56h 설문에 QoR-15K를 함께 받는다. 보충 시점 행에 저장하고 `qor_makeup_for=24h`·`48h`로 표시하며 원래 시점 준수율로 세지 않는다. 일정·창·문항 문구는 그대로다. 72h를 제출하지 못했으면 정규 시점 밖 80h(±2h)에 72h와 같은 설문(QoR 포함)을 한 번 더 받는다. 80h 행은 72h를 놓치고 구제 수집도 중단도 없는 환자에게만 72h 창이 닫힌 뒤 생기고, 그 환자의 연결은 80h 창 끝(T0+82h)까지 유지된다. 80h 행은 준수율 분모에 넣지 않는다. 퇴원 구제 수집과는 배타적이다: 80h를 제출했으면 퇴원 때 72h를 묻지 않고, 72h를 구제 수집했으면 80h를 만들지 않으며 이미 만든 80h 행도 손대지 않았으면 지운다. 80h 날짜에 80h를 제출하기 전 퇴원하면 72h를 구제 수집한다(24h→32h 2026-11-16, 48h→56h·72h→80h 2026-11-17 연구자 결정). 문항 11–15는 **이미 역채점**(높을수록 좋음). 총점 `qor15_total`. 분석 시 다시 뒤집지 말 것. |
| 식별자 | 태블릿 한 대 = `ePROM_<기기이름>_<시각>.csv` **한 개**(2026-11-16, export_version 20 연구자 결정: 파일 수를 최대한 줄임. 목록·JSON·README·폴더 없음). 수술전·병동 12시점·수술후 외래(`timepoint=outpatient`)를 한 파일에 행으로 쌓는다. 예전 JSON 이벤트는 요약 칸(`first_alarm_shown_at`, `surgery_end_original_at`, `surgery_end_change_count`, `previous_study_ids`, `study_id_changed_at`)으로 옮기고 알람·방해금지 사건 하나하나는 보내지 않는다. 연구 중단 추적 사건은 `withdrawn_at` 등과 같은 내용이라 뺀다. 모든 행에 `study_id`와 `patient_registration_number`가 함께 있고, 병동 파일 뒤쪽에 환자 단위 칸이 붙는다. 외래는 방문 정보에서 고른 병동 `study_id`도 가진다(2026-11-09). 그래서 보내기 폴더 전체가 제한 자료다. 병원 밖·LLM에 내기 전에는 등록번호 칸을 지우고, 최종 분석자료에는 비식별 longitudinal ID만 남긴다(그 ID는 앱이 만들지 않음). |
| DND 제외 | Primary 제외의 source는 exported `full_window_dnd_no_alert`(창 **전체**가 당시 DND이고 표시된 알람=0). `dnd_initial_*`와 `dnd_change_count`(최초 설정 제외, 실제 값 변경을 30분 rolling gap으로 묶은 episode)와 shown/suppressed count는 QC. 이력만으로 시점별 DND 구간을 완전히 다시 만들 수는 없음. `quiet_hours`(50% 겹침)는 **신규 부여·내보내기 없음**. |
| 기기사용 | `device_use_frequency` UI 폐기. 현 변수 `digital_self_efficacy_1to5`. |
| 온보딩 | 수집·보내기는 `onboarding_assistance_level`(0–4)만. `additional_instruction_count`·`onboarding_duration_sec`는 Room 잔여이며 신규 저장·ANALYSIS에 없음. |
| 중단 시 설문 | 병동 연구 중단 때 만족도·부담·사용성 최종설문과 환자경험 의견은 묻지 않고 외래에서 시행한다. `사유 → (퇴원 사유이면 당일 미수집 QoR 선택 수집 또는 미수집) → 중단 확인`으로 진행한다. 실제 퇴원 날짜·시각을 입력하지 않으며 최종 확인 버튼 시각을 자동 기록한다. 과거 종료설문 답·거부 기록은 보존한다. |
| 자유기술 | PROM `free_text`는 신규 저장 안 함. `staff_note`는 연구진 시행상황·운영 메모. `patient_experience_comment`는 환자가 말한 앱 사용 경험을 연구진이 선택 입력(사용성 점수에 넣지 않음). 둘 다 성명·등록번호·병실을 적지 않음. `patient_experience_completion_status`·`patient_experience_admin_context`는 Room 잔여이며 ANALYSIS에 없음. |
| 퇴원 | `withdrawal_reason=discharge`는 administrative observation end로 ePROM 중단 실패율에 넣지 않는다. **퇴원 사유로 중단을 확정한 시각**을 `withdrawn_at`에 남기고 이후 target만 Primary 분모에서 제외한다. 실제 퇴원시각은 신규 수집하지 않고 기존 `discharge_datetime`은 보존한다. 이미 제출한 답과 창이 끝난 미제출 이유는 덮지 않는다. 중단 확정일 달력에 예정된 24·48·72h QoR가 미수집이면 절차 안에서 1회 구제 수집할 수 있다. 그날 앞서 「이번만 거부」(`missing_reason=refused`)한 QoR 시점도 미수집이므로 구제 대상이다(2026-09-29 확정). 구제 절차에서 거부하면 미수집이다. 구제는 `pre_discharge_qor_rescue=1`이고 정규 completed가 아니며 `qor_rescue_submitted_at`도 확정 버튼 시각이다. 준비와 확정 사이 날짜가 바뀌면 대상을 재검사하고 불일치한 응답을 저장하지 않는다. 정상 종료 후에는 구제를 다시 열지 않는다. |
| 중단 사유 범위 | 앱의 병동 중단 사유는 환자 요청·연구자 판단·앱/태블릿 문제·퇴원 4개다. 전체 동의철회를 `patient_request`와 **구분하지 않는다**. 임상 악화로 인한 일시 중단과 재개는 **두지 않는다**(2026-09-29 확정). 외래 설문 적격성(동의·내원·응답 능력·병동 종료 사유)은 앱이 판정하지 않고 연구진이 운영 절차로 확인한다. |
| T0 입력 범위 | 전달(활성화) 때 수술 종료 시각은 **지금부터 4시간 뒤까지** 입력할 수 있다(종료 예정 시각을 미리 넣는 운영 허용). 그보다 뒤이거나, 마지막 입력창까지 이미 닫힌 과거 시각이면 활성화하지 않는다. 24시간보다 오래된 시각은 경고 후 진행할 수 있다(2026-09-29 확정). |
| T0 수정 | 활성화 뒤 「연결된 환자」에서 T0는 **저장된 T0의 첫 설문(4h) 입력 창이 열리기 전까지** 고칠 수 있다. 방해금지로 알람이 없어도 창 시작이 기준이다. 입력 실수에 대비해 **첫 창이 열렸더라도 활성화(최초 입력) 후 30분 안이고 환자가 수술후 설문에 아무 기록(작성 중·제출·거부·결측 사유)도 남기지 않았으면** 고칠 수 있다(2026-10-06). 설문 화면을 열기만 하고 답하지 않은 빈 초안은 기록으로 보지 않고, 수정할 때 지운다. 30분 기준은 처음 활성화한 시각이며 수정해도 늘어나지 않는다. 어느 경우든 환자 응답이 없으므로 모든 수술후 시점을 새 T0 기준으로 다시 계산하고, 이미 울린 알람의 시각 선택 잠금도 푼다. 새 값에도 위 범위 규칙을 쓰고, 저장 전 이전·새 값을 확인한다. 새 값으로는 첫 창이 이미 열려 있으면 저장 뒤 다시 고칠 수 없다고 알린다. 연구 중단 환자는 고칠 수 없다. 이전·새 값·변경 시각은 Room `surgery_end_history`에 남고 ANALYSIS JSON `surgery_end_changes`로 나간다. 누가 바꿨는지는 남기지 않는다(늘 연구진)(2026-09-29 확정, Room 19). |
| Study ID 수정 | 활성화 뒤 「연결된 환자」에서 Study ID를 연구 이름까지 고칠 수 있다(연구가 바뀌면 `group_name`도 바뀜). T0 수정과 같이 저장된 T0의 첫 설문 창이 열리기 전까지만, 연구 중단 환자는 불가. 이 환자의 모든 표와 시점 ID(`<study_id>-<시점>`)를 한 번에 새 ID로 옮기고, 이전·새 ID·그룹·시각을 Room `study_id_history`에 남겨 ANALYSIS JSON `study_id_changes`로 내보낸다. (2026-10-01 확정, Room 20, export_version 18.) 옛 ID는 새 환자 등록·다른 환자 ID 수정에 다시 쓸 수 있다. 그래서 예전 파일의 옛 ID는 그 파일의 `exported_at`이 `changed_at`보다 앞설 때만 이 기록으로 지금 ID에 붙인다(2026-10-06). |
| 화면 방향 | 태블릿은 **세로로만** 쓴다(2026-09-29 확정). 앱이 세로로 고정한다. 설문 한 쪽은 세로 높이에 맞춰 안쪽 스크롤 없이 배치돼 있어 가로에서는 문항이 잘린다. 앱을 켤 때마다 기기 자동 회전도 끄고 세로로 고정한다(「시스템 설정 수정」 권한, 기기 설정 탭에서 한 번 허용. 2026-09-30 확정). |
| 직원 화면 접근 | 환자 화면에서 직원 화면으로는 연결 여부와 관계없이 PIN을 거친다(2026-09-29 확정, 72시간 자동 해제 직후 포함). |
| 종료 인사 | 마지막 설문 제출·마지막 창 종료로 연결이 풀린 직후 환자 화면은 「설문이 모두 끝났습니다 / 참여해 주셔서 감사합니다.」다. 직원 PIN 인증이나 새 연결 때 원래 안내로 돌아간다(2026-09-29 확정). |
| 도움 수준 기록 | 수술전 설문 제출 뒤 도움 수준을 저장하기 전에는 등록 화면에서 다음 환자·직원 홈·뒤로가기로 나갈 수 없고 「도움 수준을 기록해 주세요」 창이 뜬다. 앱 재시작 등으로 빠졌으면 「수술 종료 · 전달」에서 그 환자를 고를 때 기록한다(2026-09-29 확정). |
| 연결 안 된 환자 중단 | 「활성 대상 해제」로 연결만 푼 활성 환자는 다시 연결하지 않고 「연구 중단」에서 골라 중단한다. 중단 기록·잔여 시점 처리는 연결된 환자와 같다(2026-09-29 확정). |
| 보내기·삭제 | 「데이터 보내기」의 「보내기 (CSV 파일 1개)」 하나(2026-11-16). 삭제 확인창은 이 기기의 마지막 보내기 시각을 보이고 기록이 없으면 경고하지만 삭제를 막지는 않는다(2026-09-29 확정). |
| 저장 안 한 입력 | 직원 화면에서 「… 저장」 버튼이 따로 있는 입력(연결된 환자의 수술 종료 시각·연구진 특이사항·환자 구두의견·방해금지 시간, 전달 화면 도움 수준, 기기 이름)을 바꾸고 나가려 하면 「…을 저장하시겠습니까?」로 묻는다(저장 / 저장하지 않음 / 취소). 수술 종료 시각은 이전·새 값 확인창을 연다. PIN 변경 칸은 대신 제출하지 않는다(2026-09-29 확정). |
| 알림 진행 | 창이 끝나면 앱을 다시 열지 않아도 N+1 알람(window-expired). |
| 정상 종료 | **마지막 +72h 정규 설문을 최종 제출했거나 마지막 창(±2h)이 닫히면** 연결만 자동 해제한다. 단 72h를 받지 못해 80h 보충이 생긴 환자는 80h 제출 또는 80h 창 끝(T0+82h)까지 연결을 유지한다(2026-11-17). 앞 시점에 미제출이 있어도 마지막 시점 제출은 정상 종료다. 최종 응답·시점 완료·연결 해제는 한 transaction이며 알람 취소는 commit 이후다. 마지막 미제출이면 T0+74h 경계 직후 무음 콜백으로 해제하며 재부팅/시각 변경/앱 복귀에서도 검사한다. 정상 종료는 withdrawal/follow_up을 만들거나 실제 퇴원으로 표시하지 않는다. 기존 답은 보존하고 시간 경과를 명시적 거부로 변환하지 않는다. |
| 작성 시간 | `opened_at`, `first_response_at`, `submitted_at`, `active_fill_sec`. 벽시계 초 칸은 없음. |
| provenance | 앱/Room/프로토콜 버전은 씀. Git commit은 비움(주입하지 않음). v17부터 `room_schema_version`은 실제 DB 버전, `configuration_version`은 `eprom-room19-feasibility-v1.1`. |
| 알람 예약 기록 | v17부터 `scheduled`·`intended`·`dnd_pre_shift`·`dnd_pre_drop`은 같은 목표 알람의 예약 결정이 바뀔 때만 기록한다. OS 재등록은 매번 한다. v16 이하 파일은 화면 복귀마다 같은 행이 반복될 수 있다. |
| CSV 자유기술 | v17부터 CSV의 `staff_note`·`patient_experience_comment`·`activation_failure_other_text`가 `= + - @`로 시작하면 앞에 `'`를 붙인다. |

## Export for analysis (LLM)

넣을 순서: 필요한 해석 안내(`analysis_guide.md`) → 보내기 파일 또는 합본 CSV. 등록번호 칸을 지운 뒤.

넣지 말 것: wide 84열(없음), 등록번호(`patient_registration_number` 칸을 지운 뒤 넣는다), 예전 목록·RESTRICTED_LINKAGE. JSON은 없다. 정기 방문·비정기 지원·기술 사건은 보내지 않는다.

빠진 칸(의도): `satisfaction`, `device_use_frequency`, `free_text`, `window_closed`, `includes_qor15`, `target_hour`, `record_kind`, `activation_screen_failure`, `time_to_complete_sec`, `elapsed_completion_duration_sec`, `submitted_before_alarm`, `additional_instruction_count`, `onboarding_duration_sec`, `patient_experience_completion_status`, `patient_experience_admin_context`, `git_commit`. 이벤트 전용 CSV(`notification_events`/`dnd_history`/`follow_up`/`provenance`)는 기기에 없고 열 사전에도 없음.

상세·열 사전: [`analysis_guide.md`](analysis_guide.md), [`export_spec.md`](export_spec.md), [`sample_clinical_export/`](sample_clinical_export/).

## Status / missing_reason

- `completed` | `pending` | `active` | `missed`
- 등록이 끝난 환자(`is_withdrawn=1`)의 미제출 시점은 `missed`. `pending`/`active`/`discontinued`는 분석 status에 없음.
- `missing_reason`: `refused` | `discharged` | `other`. 창이 지났고 이유 없으면 빈 칸 + `missed`. DND는 `full_window_dnd_no_alert`.

## Not measured / operational

- 알림 `posted/shown` ≠ 환자 acknowledgement. 앱은 acknowledgement를 재지 않음.
- 보내기 파일의 모든 행에 등록번호가 있다. 분석 프롬프트에는 등록번호 칸을 지운 표만 넣는다.
- 정기 연구자 방문은 입원 중 **평일(월–금) 하루 1회**다. 토·일요일 정기 방문은 없다. 주말 포함 문제 대응은 앱 밖 운영로그의 `unscheduled_support`로 남긴다. 앱에 정기 방문·비정기 지원·기술 사건 UI를 다시 넣지 않는다.
- OEM 배터리·정확한 알람·재부팅 후 세션은 기기 수동 확인. [`device_followups.md`](device_followups.md).

## Multi-tablet (3대)

클라우드 동기화 없음. 각 태블릿 Room은 그 기기만. 보내기는 **그 기기 스냅샷**이다. 앱은 3대 파일을 합치지 않는다.

| | 병동 태블릿 (등록·술후 12시점) | 외래 태블릿 |
|---|---|---|
| 수집 | `study_id` + 등록번호 + 시점 PROM | 등록번호 + 병동 Study ID(없음 가능) + 나이/성별/시행일. **그 기기에 병동 등록이 없어도 됨** |
| 보내기 파일 | 수술전 + 12시점 행(`study_id` + 등록번호 + 시점 칸 + 환자 단위 칸) | 방문마다 `timepoint=outpatient` 행(`visit_id` + `study_id` + 등록번호). 같은 파일 |

병동·외래 태블릿이 달라도 칸은 같다. 합치면 같은 `study_id`의 수술전·병동·외래가 한 표에 모인다.

외래 `study_id`로 병동과 붙인다(2026-11-09부터 외래 방문 정보에서 받음. 앱은 같은 기기 병동 기록과 Study ID·등록번호가 다르면 확인창을 띄움). Study ID가 없거나 그 전 방문은 외래 행의 등록번호로 제한 환경에서만 붙인다. 붙인 뒤 외래 행의 `age_years`, `sex`는 close-miss 보조 확인용이다. 최종 분석자료에는 등록번호를 제거하고, 앱 밖 비식별 longitudinal ID만 남긴다.

**합본 분석:** PC의 `tools/ePROM_합치기.html`(인터넷 없이 브라우저에서 열림)에 받은 파일이 모인 폴더를 고르면 모두 합친다(2026-11-16). 같은 행(병동 = 기기 이름 + Study ID + 시점, 외래 = `visit_id`)은 `exported_at`이 가장 늦은 값을 쓰고, 태블릿에서 지운 환자도 예전 파일에 있으면 남는다. 합본은 같은 칸의 CSV 하나다. 상황판은 연구별로 Study ID마다 수술전·병동 12시점·수술후 외래를 보여 주고, **등록번호로 Study ID를 더블체크**한 경고(같은 Study ID에 다른 등록번호, 같은 등록번호에 다른 Study ID, Study ID 없는 외래)를 띄운다. 연구팀이 확인한 Study ID 수정·중복 삭제는 태블릿을 고치지 않고 같은 폴더의 `ePROM_수정표.csv`에 적어 합칠 때마다 다시 적용한다(2026-11-16). Study ID는 태블릿 번호대 없이 운영한다(2026-11-09 결정: 새 ID 체계를 더하지 않음). 분석 프롬프트에는 등록번호 칸을 지운 표만 넣는다. 기기 이름은 기기 설정에서 패드1~패드6 중 하나를 고르며 고른 뒤 잠긴다. 바꿀 때만 관리자 PIN을 다시 받는다(2026-11-09: 직접 입력하던 이름이 제각각이어서). 고른 이름이 폴더·파일 이름과 파일 안 `device_label` 칸에 들어간다.

그 밖의 운영 함정:

- `study_id` 일련번호는 **기기 안**에서만 유일. 병동 태블릿이 둘이면 둘 다 `Welpass-001`을 만들 수 있다.
- 다음 번호 제안(등록 화면)은 **이 태블릿에서 쓴 가장 큰 번호 + 1**이다(2026-11-16 연구자 결정). 환자 한 명이나 전체 자료를 지워도 Room 22 `issued_study_ids` 기록이 남아 이어진다. 제안만 바꾸며, 지금 DB에 있는 ID만 등록을 막고 예전에 쓴 번호는 직접 고르면 등록된다. 제출 없이 그만둔 등록의 번호는 기록에서 뺀다. 999를 넘으면 지금 비어 있는 가장 작은 번호를 제안한다.
- `device_label`은 기기 설정에서 고른 이름(패드1~패드6, 잠김). 모든 행과 파일 이름에 들어간다. 고르기 전에 보낸 파일은 빈 칸이거나 예전에 직접 입력한 이름이고, 빈 칸이면 파일 이름은 `기기이름없음`.
- `docs/sample_clinical_export/`는 **한 DB에 병동 설문과 외래 설문을 같이 넣은 예시**이다. 3대 운영의 합본이 아니다.

## Spec map

| 문서 | 역할 |
|---|---|
| [`analysis_guide.md`](analysis_guide.md) | 분석 해석·합본·조인 |
| [`assessment_schedule_final.md`](assessment_schedule_final.md) | 시점·창·알람 간격 |
| [`export_spec.md`](export_spec.md) | 보내기 v19 |
| [`domain_schema.md`](domain_schema.md) | Room 필드 |
| [`admin_patient_flows.md`](admin_patient_flows.md) | 직원/환자 흐름 |
| `PRD_v1.md`, `timepoint_engine.md` | 초기 문서. 충돌 시 이 파일·schedule_final이 우선 |

## Open (연구 쪽)


- IRB/식별자 운영: 연결파일 보관 주체·폐기는 앱이 강제하지 않음.
- 분석 스크립트·통계 모형은 이 저장소 밖(Hermes 논의)에서 정함.
