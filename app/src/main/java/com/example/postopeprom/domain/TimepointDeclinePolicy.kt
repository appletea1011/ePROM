package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants

/** 「이번 설문만 거부」는 수술후 시점에만 동작한다. 수술전은 버튼만 보이고 저장하지 않는다. */
object TimepointDeclinePolicy {
    fun isEnabled(targetHour: Int?): Boolean =
        targetHour != null && targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR
}
