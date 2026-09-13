package com.example.postopeprom.domain

/**
 * DND 정책 변경 이벤트(유효해진 시각 기준). append-only history의 한 행에 대응합니다.
 */
data class DndPolicyChange(
    val changedAtEpochMs: Long,
    val enabled: Boolean,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int
)

/**
 * P0-3: initial DND 설정과 ordered change history만으로 임의 시점의 effective DND를
 * 재구성합니다. 계산된 UI 값이 아니라 raw initial + event history가 source of truth입니다.
 */
object DndPolicyHistory {

    /**
     * [atEpochMs] 시점에 유효한 DND 정책을 반환합니다.
     * - [atEpochMs] 이하에서 가장 마지막에 유효해진 변경이 있으면 그 값.
     * - 없으면 initial baseline.
     * - initial이 unknown(legacy, null)이고 적용 가능한 변경도 없으면 null.
     *
     * 자정을 넘는 window는 [DndPolicy.isInDnd]가 처리하므로 여기서는 정책 값만 고릅니다.
     */
    fun effectiveAt(
        initial: DndWindow?,
        changes: List<DndPolicyChange>,
        atEpochMs: Long
    ): DndWindow? {
        val applicable = changes
            .filter { it.changedAtEpochMs <= atEpochMs }
            .maxByOrNull { it.changedAtEpochMs }
        return if (applicable != null) {
            DndWindow(applicable.startMinuteOfDay, applicable.endMinuteOfDay, applicable.enabled)
        } else {
            initial
        }
    }
}
