package com.example.postopeprom.ui.staff

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.example.postopeprom.domain.StaffGuideId
import com.example.postopeprom.domain.StaffGuideStep
import com.example.postopeprom.domain.StaffGuides
import com.example.postopeprom.domain.StaffTourTarget

data class StaffTourSession(
    val guideId: StaffGuideId,
    val stepIndex: Int
)

@Stable
class StaffTourController {
    var session by mutableStateOf<StaffTourSession?>(null)
        private set

    val targetBounds = mutableStateMapOf<StaffTourTarget, Rect>()

    val currentStep: StaffGuideStep?
        get() {
            val current = session ?: return null
            return StaffGuides.byId(current.guideId).steps.getOrNull(current.stepIndex)
        }

    val isFirst: Boolean
        get() = (session?.stepIndex ?: 0) <= 0

    val isLast: Boolean
        get() {
            val current = session ?: return true
            return current.stepIndex >= StaffGuides.byId(current.guideId).steps.lastIndex
        }

    fun start(guideId: StaffGuideId) {
        targetBounds.clear()
        session = StaffTourSession(guideId, 0)
    }

    fun stop() {
        session = null
        targetBounds.clear()
    }

    fun next() {
        val current = session ?: return
        val last = StaffGuides.byId(current.guideId).steps.lastIndex
        if (current.stepIndex >= last) return
        session = current.copy(stepIndex = current.stepIndex + 1)
    }

    fun prev() {
        val current = session ?: return
        if (current.stepIndex <= 0) return
        session = current.copy(stepIndex = current.stepIndex - 1)
    }

    fun report(target: StaffTourTarget, boundsInWindow: Rect) {
        if (boundsInWindow.width < 1f || boundsInWindow.height < 1f) return
        targetBounds[target] = boundsInWindow
    }

    fun clear(target: StaffTourTarget) {
        targetBounds.remove(target)
    }
}

enum class EnrollTourPhase {
    Register,
    Teach
}

val LocalStaffTour = staticCompositionLocalOf<StaffTourController?> { null }

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.staffTourTarget(target: StaffTourTarget): Modifier = composed {
    val tour = LocalStaffTour.current ?: return@composed this
    val requester = remember { BringIntoViewRequester() }
    val currentTarget = tour.currentStep?.target
    LaunchedEffect(currentTarget, target) {
        if (currentTarget == target) {
            requester.bringIntoView()
        }
    }
    DisposableEffect(target) {
        onDispose { tour.clear(target) }
    }
    this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { coords ->
            tour.report(target, coords.boundsInWindow())
        }
}
