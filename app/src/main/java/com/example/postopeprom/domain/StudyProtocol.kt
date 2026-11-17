package com.example.postopeprom.domain

/** Feasibility protocol identifiers written to export provenance. */
object StudyProtocol {
    const val PROTOCOL_VERSION = "feasibility-v1.1"
    const val INSTRUMENT_VERSION = "prom-qor15k-px-v1"
    const val REMINDER_CONFIGURATION_REF = "release-12tp-v1"
    const val PATIENT_EXPERIENCE_INSTRUMENT_VERSION = "usability-nrs10-likert9-v1"
    /** export_version 17부터 실제 Room 버전(19, T0 변경 이력 표 추가)을 씁니다. 이전 기록의 room17 값은 그대로 둡니다. */
    const val CONFIGURATION_VERSION = "eprom-room22-feasibility-v1.4"
}
