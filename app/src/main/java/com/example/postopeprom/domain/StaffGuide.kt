package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants

enum class StaffGuideId {
    Ward,
    Outpatient,
    DeviceData
}

enum class StaffTourDestination {
    Hub,
    EnrollRegister,
    EnrollTeach,
    Handoff,
    LinkedPatient,
    Inspect,
    InspectPreviewSurvey,
    InspectPreviewAlarm,
    Data,
    Device,
    OutpatientRegister
}

enum class StaffTourTarget {
    HubEnroll,
    HubHandoff,
    HubLinked,
    HubDiscontinue,
    HubPatient,
    HubOutpatient,
    HubData,
    HubInspect,
    HubDevice,
    EnrollRegisterForm,
    EnrollTeachCard,
    EnrollTeachStart,
    HandoffBody,
    LinkedBody,
    InspectStart,
    InspectSurvey,
    InspectAlarm,
    DataExport,
    DataTable,
    DevicePermissions,
    DeviceSecurity,
    OutpatientForm
}

data class StaffGuideStep(
    val title: String,
    val body: String,
    val destination: StaffTourDestination,
    val target: StaffTourTarget
)

data class StaffGuide(
    val id: StaffGuideId,
    val title: String,
    val summary: String,
    val steps: List<StaffGuideStep>
)

object StaffGuides {
    val all: List<StaffGuide>
        get() = listOf(ward, outpatient, deviceData)

    fun byId(id: StaffGuideId): StaffGuide =
        all.first { it.id == id }

    private val timepointLine: String
        get() = AppConstants.TARGET_HOURS.joinToString(", ") { AppConstants.timepointShortLabel(it) }

    private val qorLine: String
        get() = AppConstants.QOR15_TARGET_HOURS.sorted().joinToString(", ") {
            AppConstants.timepointShortLabel(it)
        }

    /** 24h·48h QoR를 못 받으면 32h·56h에 함께 받습니다. 72h를 못 받으면 80h 설문이 한 번 더 생깁니다(2026-11-16, 11-17). */
    private val makeupLine: String
        get() = AppConstants.QOR15_MAKEUP_HOURS.entries.sortedBy { it.key }.joinToString("") { (makeup, source) ->
            val from = AppConstants.timepointShortLabel(source)
            val to = AppConstants.timepointShortLabel(makeup)
            if (makeup in AppConstants.CONDITIONAL_MAKEUP_HOURS) {
                " " + from + "를 제출하지 못했으면 " + to + "에 설문(QoR 포함)이 한 번 더 나오고, 그때까지 연결이 유지됩니다. " +
                    "그 전에 퇴원하면 퇴원 처리에서 " + from + " QoR를 받습니다."
            } else {
                " " + from + "를 제출하지 못했으면 " + to + "에 QoR가 함께 나옵니다."
            }
        }

    private val windowLine: String
        get() = if (AppConstants.USE_DEBUG_SHORT_TIMEPOINTS) {
            "각 시점은 목표 시각 전후 2분 동안 입력할 수 있습니다."
        } else {
            "4~24시간은 목표 시각 전후 1시간, 32~72시간은 전후 2시간 동안 입력할 수 있습니다."
        }

    private fun numbered(
        id: StaffGuideId,
        title: String,
        summary: String,
        steps: List<StaffGuideStep>
    ): StaffGuide = StaffGuide(
        id = id,
        title = title,
        summary = "${steps.size}단계. $summary",
        steps = steps.mapIndexed { index, step ->
            step.copy(title = "${index + 1}. ${step.title}")
        }
    )

    private val ward: StaffGuide
        get() = numbered(
            id = StaffGuideId.Ward,
            title = "병동 과정",
            summary = "등록과 수술전 설문 후, 같은 태블릿에 종료 시각을 넣고 병실에 둡니다.",
            steps = listOf(
                StaffGuideStep(
                    title = "여기서 환자를 등록합니다",
                    body = "한 명의 환자를 처음부터 진행할 때 「환자 등록 · 설명 · 수술전 설문」을 누릅니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubEnroll
                ),
                StaffGuideStep(
                    title = "Study와 등록번호를 넣습니다",
                    body = "Study를 고릅니다. 해당없음이면 번호는 고르지 않습니다. 환자등록번호와 방해금지 시간(기본 23:00~07:00)을 확인하고 「등록하고 설명으로」를 누릅니다. 이미 등록된 환자는 「이미 등록된 번호로 설명 시작」으로 이어갑니다.",
                    destination = StaffTourDestination.EnrollRegister,
                    target = StaffTourTarget.EnrollRegisterForm
                ),
                StaffGuideStep(
                    title = "설문 방법을 설명합니다",
                    body = "0은 전혀 없음, 10은 가장 심함입니다. QoR 2부(11~15번)는 화면 숫자가 반대이니, 「증상이 없었으면 왼쪽 전혀 그렇지 않았다」고 안내합니다.",
                    destination = StaffTourDestination.EnrollTeach,
                    target = StaffTourTarget.EnrollTeachCard
                ),
                StaffGuideStep(
                    title = "수술전 설문을 환자에게 맡깁니다",
                    body = "「수술전 설문 시작」을 누른 뒤 환자가 직접 작성하게 하고, 문의사항에 답변해 주세요. 설문이 끝나면 태블릿을 회수합니다.",
                    destination = StaffTourDestination.EnrollTeach,
                    target = StaffTourTarget.EnrollTeachStart
                ),
                StaffGuideStep(
                    title = "수술이 끝나면 종료 시간을 입력합니다",
                    body = "수술전 설문을 시행한 태블릿에서 「수술 종료 · 전달」을 엽니다. 태블릿끼리 데이터가 공유되지 않습니다. 다른 태블릿에서 전달해야 하면 그 태블릿에 같은 Study ID로 등록한 뒤 설명 단계에서 「다른 태블릿에서 설명·설문 완료」를 누르고, 원래 태블릿에서는 「드랍」의 「다른 태블릿에서 진행」을 고릅니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubHandoff
                ),
                StaffGuideStep(
                    title = "환자를 선택하고 종료 시간을 입력합니다",
                    body = "환자를 고르고 수술 종료 날짜·시각을 넣은 뒤 「활성화하고 이 환자에게 전달」을 누릅니다. 알림 권한과 병원 표준시를 확인한 다음 환자 화면으로 갑니다. 활성화하지 않으려면 오른쪽 「드랍」에서 사유를 고르고 확인창에서 한 번 더 확정합니다. 설명 뒤 도움 수준 4로 기록한 환자는 이미 활성화하지 않음으로 처리되어 목록에 나오지 않습니다.",
                    destination = StaffTourDestination.Handoff,
                    target = StaffTourTarget.HandoffBody
                ),
                StaffGuideStep(
                    title = "대기 화면에서 알람 시각을 고르게 합니다",
                    body = "설문이 열리기 전, 환자가 첫 알람 시각을 고릅니다. 그때부터 설문을 마칠 때까지 ${AppConstants.alarmRepeatIntervalDescription()}마다 울립니다. 방해금지 시각은 고를 수 없습니다. 입력 가능 시간이 끝나기 10분 전에도 한 번 더 울립니다.",
                    destination = StaffTourDestination.InspectPreviewAlarm,
                    target = StaffTourTarget.InspectAlarm
                ),
                StaffGuideStep(
                    title = "병실에서 환자가 설문을 작성합니다",
                    body = "창이 열리면 통증·메스꺼움·졸림·어지러움·구토를 고릅니다. $qorLine 시점에는 QoR가 추가됩니다.$makeupLine 장내 가스는 아직 배출되지 않은 시점에만 나옵니다. 화면 점검은 저장되지 않습니다.",
                    destination = StaffTourDestination.InspectPreviewSurvey,
                    target = StaffTourTarget.InspectSurvey
                ),
                StaffGuideStep(
                    title = "진행은 연결된 환자에서 봅니다",
                    body = "이 태블릿에 연결된 환자의 제출 여부를 봅니다. 시점: $timepointLine. $windowLine",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubLinked
                ),
                StaffGuideStep(
                    title = "제출 확인과 방해금지 설정을 변경할 수 있습니다",
                    body = "제출된 칸을 누르면 답을 볼 수 있습니다. 방해금지 시간도 여기서 바꿉니다. 수술 종료 시각 변경(첫 설문 창이 열리기 전까지, 환자가 응답하기 전이면 활성화 후 30분까지)과 Study ID 변경(첫 설문 창이 열리기 전까지만), 연구진 특이사항, 「활성 대상 해제」로 잠깐 연결만 풀 수 있습니다. 퇴원·추적 종료는 직원 홈의 「연구 중단」을 씁니다.",
                    destination = StaffTourDestination.LinkedPatient,
                    target = StaffTourTarget.LinkedBody
                ),
                StaffGuideStep(
                    title = "연구를 중단할 때는 이 메뉴를 씁니다",
                    body = "「연결된 환자」와 「환자 화면」 사이의 「연구 중단」에서 사유를 고릅니다. 퇴원이면 오늘 예정된 QoR-15K를 아직 받지 않았을 때 한 번 받을 수 있고, 환자가 거부하면 미수집으로 둡니다. 부담·사용성 종료 설문은 병동에서 하지 않고 외래에서 합니다. 확인 버튼을 누른 시각이 중단 시각으로 기록되니, 병동 설문을 더 받지 않기로 한 때 바로 누르세요. 확인하면 알람이 취소되고 연결이 해제되며, 같은 환자에게 다시 연결할 수 없습니다. 「활성 대상 해제」로 연결만 푼 환자도 다시 연결하지 않고 여기서 골라 중단합니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubDiscontinue
                ),
                StaffGuideStep(
                    title = "직원 작업 뒤에는 환자 화면을 엽니다",
                    body = "종료 시각을 저장하면 환자 화면으로 바로 갑니다. 연구자가 다른 메뉴를 본 뒤에 다시 병실에 둘 때만 「환자 화면」을 누릅니다. 직원 화면이 필요하면 맨 위 「SNUBH ePROM」을 길게 눌러 비밀번호를 입력합니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubPatient
                )
            )
        )

    private val outpatient: StaffGuide
        get() = numbered(
            id = StaffGuideId.Outpatient,
            title = "외래 과정",
            summary = "병동 등록·알람 없이, 방문에서 QoR, 통증 조절 만족도, 사용성 문항을 받습니다.",
            steps = listOf(
                StaffGuideStep(
                    title = "외래 설문을 여기서 엽니다",
                    body = "병동 환자와 별도입니다. Study ID, 수술 종료 시각, 알람을 쓰지 않습니다. 방문 한 건씩 진행합니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubOutpatient
                ),
                StaffGuideStep(
                    title = "방문 정보를 직원이 넣습니다",
                    body = "환자등록번호, 나이, 성별, 시행일을 넣고 「설문 시작」을 누릅니다. 이 칸은 환자가 아니라 직원이 작성합니다.",
                    destination = StaffTourDestination.OutpatientRegister,
                    target = StaffTourTarget.OutpatientForm
                ),
                StaffGuideStep(
                    title = "환자에게 QoR·만족도·사용성을 맡깁니다",
                    body = "시작 후 태블릿을 환자에게 넘깁니다. 지난 24시간 기준 QoR-15K를 작성한 다음, 이번 수술 이후 통증 조절 만족도(${PainControlSatisfaction.MIN}~${PainControlSatisfaction.MAX})를 고릅니다. 이어서 반복 설문의 부담(0~10)과 사용성 문항(1~5)에 답합니다. 끝나면 태블릿을 회수합니다.",
                    destination = StaffTourDestination.OutpatientRegister,
                    target = StaffTourTarget.OutpatientForm
                )
            )
        )

    private val deviceData: StaffGuide
        get() = numbered(
            id = StaffGuideId.DeviceData,
            title = "데이터 · 기기",
            summary = "새 태블릿 권한과 PIN, 화면 점검, 데이터 보내기와 삭제를 다룹니다.",
            steps = listOf(
                StaffGuideStep(
                    title = "새 태블릿이면 기기 설정부터 엽니다",
                    body = "병실 알람이 빠지지 않으려면 배포 전에 「기기 설정」에서 권한과 PIN을 확인합니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubDevice
                ),
                StaffGuideStep(
                    title = "네 가지 권한을 모두 허용합니다",
                    body = "알림 표시, 정확한 알람 예약, 전체 화면 알림, 배터리 최적화 제외, 화면 세로 고정입니다. 세로 고정을 허용하면 앱을 켤 때마다 기기 자동 회전이 꺼집니다. 「설정하기」 후 「상태 다시 확인」을 누릅니다. 미디어 음량은 알람을 끄지 못합니다. 알람이 안 들리면 알람 음량과 방해금지를 확인하세요.",
                    destination = StaffTourDestination.Device,
                    target = StaffTourTarget.DevicePermissions
                ),
                StaffGuideStep(
                    title = "기기 이름과 PIN을 정합니다",
                    body = "기기 이름은 보내기 파일에 남으니 병동·기기를 구분할 이름으로 저장합니다. PIN은 4자리 이상이며, 직원 화면을 열 때 씁니다. 바꿀 때는 현재 PIN을 확인한 뒤 새 PIN을 두 번 넣습니다.",
                    destination = StaffTourDestination.Device,
                    target = StaffTourTarget.DeviceSecurity
                ),
                StaffGuideStep(
                    title = "화면 점검으로 환자 화면을 미리 봅니다",
                    body = "「화면 점검」은 교육·확인용입니다. 여기서 고른 값은 연구 데이터에 들어가지 않습니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubInspect
                ),
                StaffGuideStep(
                    title = "설문과 알람 화면을 열어 봅니다",
                    body = "「환자 화면 순차 점검」에서 환자 등록·수술전·병동·외래 설문과 알람 화면(소리)을 실제 화면과 같이 순서대로 봅니다. 저장되지 않습니다.",
                    destination = StaffTourDestination.Inspect,
                    target = StaffTourTarget.InspectStart
                ),
                StaffGuideStep(
                    title = "데이터를 보냅니다",
                    body = "「데이터 보내기」에서 「보내기」를 누르고 PIN을 넣으면 다운로드 폴더에 「ePROM_기기이름_시각.csv」 CSV 파일 하나가 생깁니다. 이 태블릿의 수술전·병동·외래 설문이 모두 들어 있습니다. 모든 행에 Study ID와 등록번호가 함께 있으니 병원 밖으로 내보내지 마세요. USB로 PC에 복사하세요. 삭제 확인창에는 마지막 보내기 시각이 나옵니다. 태블릿끼리 데이터가 없으므로 보낼 기기에서 각각 보내기 합니다.",
                    destination = StaffTourDestination.Hub,
                    target = StaffTourTarget.HubData
                ),
                StaffGuideStep(
                    title = "빠진 시점과 삭제를 다룹니다",
                    body = "병동·외래 시트가 나뉘어 있습니다. 수술전 답은 병동 시트의 수술 전 칸에 있습니다. 병동 칸을 누르면 미작성 이유(퇴원·기타)를 남길 수 있습니다. 거절은 환자 화면에서 기록됩니다. 시트에서 한 건을 지우거나 전체를 지울 때도 PIN이 필요하고, 되돌릴 수 없습니다. PC에 저장한 뒤에만 지우세요.",
                    destination = StaffTourDestination.Data,
                    target = StaffTourTarget.DataTable
                )
            )
        )
}
