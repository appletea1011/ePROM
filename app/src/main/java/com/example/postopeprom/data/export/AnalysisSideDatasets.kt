package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.StudyIdHistoryEntity
import com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity

/**
 * 보내기 파일의 환자 단위 수정 이력 칸(export_version 20)을 만들 때 쓰는 기록.
 * 예전 JSON 의 surgery_end_changes·study_id_changes 배열 대신 요약 칸으로 넣습니다.
 */
data class AnalysisSideDatasets(
    val surgeryEndChanges: List<SurgeryEndHistoryEntity> = emptyList(),
    val studyIdChanges: List<StudyIdHistoryEntity> = emptyList()
)
