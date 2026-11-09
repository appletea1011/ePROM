package com.example.postopeprom.ui.staff

import android.text.InputType
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.NumberPicker
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import com.example.postopeprom.domain.StudyIds
import com.example.postopeprom.ui.theme.HospitalBrand

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyIdPicker(
    studyName: String,
    serial: Int,
    onStudyNameChange: (String) -> Unit,
    onSerialChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    // 외래 방문 정보는 「Study ID 없음」까지 고릅니다(2026-11-09).
    choices: List<String> = StudyIds.STUDY_CHOICES,
    // 등록에서는 해당없음 번호가 자동으로 붙어 휠을 숨기고, 외래에서는 병동 해당없음-번호와 이으려고 휠을 보입니다.
    showSerial: Boolean = studyName.isNotBlank() && !StudyIds.isNoneStudy(studyName),
    note: String? = if (StudyIds.isNoneStudy(studyName)) {
        "해당없음은 번호를 고르지 않습니다. 구분을 위해 번호가 자동으로 붙습니다."
    } else {
        null
    }
) {
    var studyMenuOpen by remember { mutableStateOf(false) }
    val composed = StudyIds.format(studyName, serial)
    // 아직 연구를 고르지 않았거나 Study ID 없음이면 조합한 ID를 보이지 않습니다.
    val showComposed = studyName.isNotBlank() && studyName != StudyIds.NO_STUDY_ID

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Study ID", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = HospitalBrand.TextLabel)
        // 연구가 여러 개라 시안에 없는 연구 고르기 칸을 남겨 둡니다(2026-10-07).
        ExposedDropdownMenuBox(
            expanded = studyMenuOpen,
            onExpandedChange = { studyMenuOpen = it }
        ) {
            OutlinedTextField(
                value = studyName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Study") },
                placeholder = { Text("연구를 고르세요") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studyMenuOpen) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .width(320.dp)
            )
            ExposedDropdownMenu(
                expanded = studyMenuOpen,
                onDismissRequest = { studyMenuOpen = false }
            ) {
                choices.forEach { name ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            onStudyNameChange(name)
                            studyMenuOpen = false
                        }
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            if (showSerial) {
                // 시안처럼 회색 칸 가운데(고른 번호 줄)에 흰 상자를 깔아 넘어가는 번호와 구분합니다.
                Box(
                    modifier = Modifier
                        .width(184.dp)
                        .height(132.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFF1F3F8)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .height(50.dp)
                            .shadow(2.dp, RoundedCornerShape(12.dp))
                            .background(Color.White, RoundedCornerShape(12.dp))
                            .border(1.dp, HospitalBrand.OutlineSoft, RoundedCornerShape(12.dp))
                    )
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            NumberPicker(context).apply {
                                minValue = StudyIds.SERIAL_MIN
                                maxValue = StudyIds.SERIAL_MAX
                                // 표시 목록(displayedValues) 대신 서식을 써야 「15」를 입력했을 때 150이 아닌 15로 읽힙니다.
                                setFormatter { StudyIds.displaySerial(it) }
                                wrapSelectorWheel = false
                                // 가운데 번호를 누르면 숫자 키패드로 바로 입력(2026-10-07). 완료를 누르면 키패드를 닫습니다.
                                descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                                (0 until childCount).map { getChildAt(it) }.filterIsInstance<EditText>().firstOrNull()?.let { input ->
                                    input.inputType = InputType.TYPE_CLASS_NUMBER
                                    input.imeOptions = EditorInfo.IME_ACTION_DONE
                                    input.setOnEditorActionListener { view, actionId, _ ->
                                        if (actionId == EditorInfo.IME_ACTION_DONE) {
                                            view.context.getSystemService(InputMethodManager::class.java)
                                                ?.hideSoftInputFromWindow(view.windowToken, 0)
                                        }
                                        false
                                    }
                                    // 완료를 누르지 않고 바로 「등록하고 설명으로」를 눌러도 입력한 번호가 쓰이도록 칠 때마다 반영합니다.
                                    input.doAfterTextChanged { text ->
                                        text?.toString()?.toIntOrNull()
                                            ?.takeIf { it in StudyIds.SERIAL_MIN..StudyIds.SERIAL_MAX }
                                            ?.let(onSerialChange)
                                    }
                                }
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setOnValueChangedListener { _, _, newVal -> onSerialChange(newVal) }
                                // 2026-10-06 디자인: 큰 남색 숫자, 구분선 없음(안드로이드 10 이상에서만 바꿀 수 있음).
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                    textSize = 30f * context.resources.displayMetrics.scaledDensity
                                    setTextColor(android.graphics.Color.rgb(0x13, 0x23, 0x5A))
                                    selectionDividerHeight = 0
                                }
                            }
                        },
                        update = { picker ->
                            val clamped = serial.coerceIn(StudyIds.SERIAL_MIN, StudyIds.SERIAL_MAX)
                            // 번호를 치는 중에는 휠 값을 덮어쓰지 않습니다(덮어쓰면 입력 중인 글자가 바뀜).
                            if (picker.findFocus() == null && picker.value != clamped) {
                                picker.value = clamped
                            }
                        }
                    )
                    // 고르지 않은 위·아래 번호를 회색 막으로 더 흐리게(누르기·밀기는 휠로 그대로 감).
                    val veil = Color(0xFFF1F3F8).copy(alpha = 0.6f)
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(41.dp)
                            .background(veil)
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(41.dp)
                            .background(veil)
                    )
                }
            }
            if (showComposed) {
                Text(
                    text = composed,
                    fontSize = 40.sp,
                    lineHeight = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = HospitalBrand.Blue
                )
            }
        }
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
