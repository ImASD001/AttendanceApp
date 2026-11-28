package com.attendance.worklog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendance.worklog.data.AttendanceCalculator
import com.attendance.worklog.data.AttendanceEntry
import com.attendance.worklog.data.MONTH_NAMES_FULL
import com.attendance.worklog.data.STATUS_MAP
import com.attendance.worklog.ui.theme.LocalAttendanceColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val WEEKDAYS_MON = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInSheet(
    nowMs: Long,
    onSelectStatus: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val subtitleDate = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, d MMM", Locale.UK).format(Date(nowMs))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.text,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Check in as", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Text(subtitleDate, style = MaterialTheme.typography.bodySmall, color = colors.muted)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onSelectStatus("P")
                    }
                    .testTag("checkin_option_present"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "Present",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.accentInk,
                    )
                    Text(
                        "Working from the office",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentInk.copy(alpha = 0.78f),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceRaised,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onSelectStatus("OD")
                    }
                    .testTag("checkin_option_onduty"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("On Duty", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Text("Working away from the office", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkin_cancel_button"),
            ) {
                Text("Cancel", color = colors.muted, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarViewSheet(
    selectedDateKey: String,
    todayKey: String,
    entries: Map<String, AttendanceEntry>,
    onSelectDate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialCal = remember(selectedDateKey) {
        AttendanceCalculator.parseDateKey(selectedDateKey) ?: Calendar.getInstance()
    }
    var year by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    val days = remember(year, month) { AttendanceCalculator.getMonthDays(year, month) }
    val leadingEmpty = remember(year, month) { AttendanceCalculator.leadingEmptyCellsMondayStart(year, month) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.text,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            if (month == 0) {
                                year--; month = 11
                            } else month--
                        },
                        modifier = Modifier.testTag("calendar_prev_month"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = "${MONTH_NAMES_FULL[month]} $year",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                    IconButton(
                        onClick = {
                            if (month == 11) {
                                year++; month = 0
                            } else month++
                        },
                        modifier = Modifier.testTag("calendar_next_month"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surfaceRaised,
                        modifier = Modifier
                            .clickable {
                                val t = Calendar.getInstance()
                                year = t.get(Calendar.YEAR)
                                month = t.get(Calendar.MONTH)
                                onSelectDate(todayKey)
                            }
                            .testTag("calendar_today_pill"),
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (colors.isDark) colors.accent else Color(0xFF173023),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("calendar_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close calendar", tint = colors.muted)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAYS_MON.forEach { wd ->
                    Text(
                        text = wd,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val totalCells = leadingEmpty + days.size
            val rows = (totalCells + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        for (col in 0 until 7) {
                            val idx = row * 7 + col - leadingEmpty
                            if (idx !in days.indices) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val d = days[idx]
                                val entry = entries[d.dateKey]
                                val statusObj = entry?.status?.let { STATUS_MAP[it] }
                                val isToday = d.dateKey == todayKey
                                val isSelected = d.dateKey == selectedDateKey
                                val cellBg = when {
                                    isSelected && colors.isDark -> colors.accent
                                    isSelected -> Color(0xFF173023)
                                    d.isWeekOff -> colors.surfaceRaised.copy(alpha = 0.55f)
                                    else -> colors.background
                                }
                                val dayTextColor = when {
                                    isSelected && colors.isDark -> colors.accentInk
                                    isSelected -> Color.White
                                    else -> colors.text
                                }

                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = cellBg,
                                    border = BorderStroke(
                                        width = if (isToday && !isSelected) 1.5.dp else 1.dp,
                                        color = if (isToday && !isSelected) colors.accent else colors.border.copy(alpha = 0.7f),
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.95f)
                                        .clickable { onSelectDate(d.dateKey) }
                                        .testTag("cal_cell_${d.dateKey}"),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(2.dp),
                                    ) {
                                        Text(
                                            text = d.day.toString(),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 13.sp,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = dayTextColor,
                                        )
                                        val statusLabel = statusObj?.code ?: if (d.isWeekOff) "W-OFF" else null
                                        if (statusLabel != null) {
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                                color = if (isSelected) dayTextColor else (statusObj?.textColor ?: Color(0xFFC2410C)),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class EditorStatusGroup(
    val title: String,
    val items: List<Pair<String, String>>,
)

private val EDITOR_STATUS_GROUPS = listOf(
    EditorStatusGroup(
        "Working",
        listOf("P" to "Present", "OD" to "On Duty", "WOH" to "Worked on Holiday"),
    ),
    EditorStatusGroup(
        "Leave",
        listOf("SL" to "Sick Leave", "PL" to "Paid Leave", "CO" to "Compensation Off"),
    ),
    EditorStatusGroup(
        "Not working",
        listOf("A" to "Absent / Unpaid"),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayEditorSheet(
    dateKey: String,
    savedEntry: AttendanceEntry?,
    publicHolidayKeys: Set<String>,
    recentNotes: List<String>,
    onSave: (status: String, notes: String, duration: String, half: String, leaveReason: String) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var status by remember(dateKey, savedEntry) { mutableStateOf(savedEntry?.status.orEmpty()) }
    var notes by remember(dateKey, savedEntry) { mutableStateOf(savedEntry?.notes.orEmpty()) }
    var duration by remember(dateKey, savedEntry) { mutableStateOf(savedEntry?.duration ?: "full-day") }
    var half by remember(dateKey, savedEntry) { mutableStateOf(savedEntry?.half ?: "first") }
    var leaveReason by remember(dateKey, savedEntry) { mutableStateOf(savedEntry?.leaveReason.orEmpty()) }
    var confirmDialog by remember { mutableStateOf<String?>(null) }

    val isLeave = status in setOf("SL", "PL", "CO")
    val isHolidayOrWeekOff = remember(dateKey, publicHolidayKeys, savedEntry) {
        AttendanceCalculator.isFixedWeekOffDate(dateKey) ||
            dateKey in publicHolidayKeys ||
            savedEntry?.status == "W-OFF"
    }

    val isDirty = status != (savedEntry?.status.orEmpty()) ||
        notes != (savedEntry?.notes.orEmpty()) ||
        (isLeave && (duration != (savedEntry?.duration ?: "full-day") ||
            half != (savedEntry?.half ?: "first") ||
            leaveReason != (savedEntry?.leaveReason.orEmpty())))

    fun requestClose() {
        if (isDirty) confirmDialog = "discard" else onClose()
    }

    ModalBottomSheet(
        onDismissRequest = { requestClose() },
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.text,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = AttendanceCalculator.formatLongHeadingDate(dateKey),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                    )
                    Text(
                        text = if (isHolidayOrWeekOff) "Week-off / Holiday · Only WOH eligible" else "Edit attendance",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
                IconButton(onClick = { requestClose() }, modifier = Modifier.testTag("day_editor_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor", tint = colors.muted)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                EDITOR_STATUS_GROUPS.forEach { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = group.title.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                        val chunked = group.items.chunked(2)
                        chunked.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { (code, label) ->
                                    val isDisabled = if (isHolidayOrWeekOff) code != "WOH" else code == "WOH"
                                    val active = status == code
                                    val opt = STATUS_MAP[code]

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (active) {
                                            if (colors.isDark) colors.accent else Color(0xFF173023)
                                        } else {
                                            colors.background
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) colors.accent else colors.border,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .alpha(if (isDisabled) 0.42f else 1f)
                                            .clickable(enabled = !isDisabled) {
                                                status = if (status == code) "" else code
                                            }
                                            .testTag("editor_status_$code"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(
                                                        if (active) Color.White.copy(alpha = 0.2f)
                                                        else (opt?.bgColor ?: colors.surfaceRaised)
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = code,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (active) {
                                                        if (colors.isDark) colors.accentInk else Color.White
                                                    } else {
                                                        opt?.textColor ?: colors.text
                                                    },
                                                )
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (active) {
                                                    if (colors.isDark) colors.accentInk else Color.White
                                                } else {
                                                    colors.text
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                if (isLeave) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("LEAVE DETAILS", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SegmentedChoiceButton(
                                label = "Full day",
                                selected = duration == "full-day",
                                onClick = { duration = "full-day" },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("leave_full_day"),
                            )
                            SegmentedChoiceButton(
                                label = "Half day",
                                selected = duration == "half-day",
                                onClick = { duration = "half-day" },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("leave_half_day"),
                            )
                        }
                        if (duration == "half-day") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SegmentedChoiceButton(
                                    label = "First half",
                                    selected = half == "first",
                                    onClick = { half = "first" },
                                    modifier = Modifier.weight(1f),
                                )
                                SegmentedChoiceButton(
                                    label = "Second half",
                                    selected = half == "second",
                                    onClick = { half = "second" },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = leaveReason,
                            onValueChange = { leaveReason = it },
                            placeholder = { Text("Leave reason (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("leave_reason_input"),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("WORK NOTE", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            placeholder = { Text("Add work notes for this day...") },
                            minLines = 3,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("work_note_input"),
                        )
                        if (recentNotes.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(recentNotes, key = { it }) { chip ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.surfaceRaised,
                                        modifier = Modifier.clickable { notes = chip },
                                    ) {
                                        Text(
                                            text = chip,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { confirmDialog = "clear" },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.dangerRed.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerRed),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("day_editor_clear_button"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear day", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = { onSave(status, notes, duration, half, leaveReason) },
                    enabled = isDirty,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) colors.accent else Color(0xFF173023),
                        contentColor = if (colors.isDark) colors.accentInk else Color.White,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("day_editor_update_button"),
                ) {
                    Text("Update", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (confirmDialog != null) {
        val isClear = confirmDialog == "clear"
        AlertDialog(
            onDismissRequest = { confirmDialog = null },
            title = { Text(if (isClear) "Clear day?" else "Discard changes?") },
            text = {
                Text(
                    if (isClear) "Clear all attendance data for this day?"
                    else "You have unsaved changes. Discard them?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDialog = null
                        if (isClear) onClear() else onClose()
                    },
                    modifier = Modifier.testTag("confirm_dialog_ok"),
                ) {
                    Text(if (isClear) "Clear" else "Discard", color = colors.dangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDialog = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SegmentedChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAttendanceColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            if (colors.isDark) colors.accent else Color(0xFF173023)
        } else {
            colors.background
        },
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
        modifier = modifier
            .height(44.dp)
            .clickable { onClick() },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = if (selected) {
                    if (colors.isDark) colors.accentInk else Color.White
                } else {
                    colors.text
                },
            )
        }
    }
}

private data class LeaveMonthBlock(
    val monthKey: String,
    val label: String,
    val leadingEmpty: Int,
    val days: List<Pair<Int, String>>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveEntrySheet(
    leaveTitle: String,
    todayKey: String,
    onApply: (dates: List<String>, reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var mode by remember { mutableStateOf("single") } // single | range | multi
    var anchorDates by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedDates by remember { mutableStateOf<List<String>>(emptyList()) }
    var reason by remember { mutableStateOf("") }

    val selectedSet = remember(selectedDates) { selectedDates.toSet() }
    val months = remember(todayKey) {
        val base = AttendanceCalculator.parseDateKey(todayKey) ?: Calendar.getInstance()
        val labelFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
        (-3..6).map { offset ->
            val cal = Calendar.getInstance().apply {
                clear()
                set(base.get(Calendar.YEAR), base.get(Calendar.MONTH) + offset, 1)
            }
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            LeaveMonthBlock(
                monthKey = String.format(Locale.US, "%04d-%02d", y, m + 1),
                label = labelFmt.format(cal.time),
                leadingEmpty = AttendanceCalculator.leadingEmptyCellsMondayStart(y, m),
                days = (1..daysInMonth).map { day -> day to AttendanceCalculator.toDateKey(y, m, day) },
            )
        }
    }

    fun handleDateClick(dateKey: String) {
        when (mode) {
            "single" -> {
                if (selectedDates.size == 1 && selectedDates[0] == dateKey) return
                if (selectedDates.isEmpty()) {
                    anchorDates = listOf(dateKey)
                    selectedDates = listOf(dateKey)
                } else {
                    val first = selectedDates[0]
                    mode = "range"
                    anchorDates = listOf(first, dateKey)
                    selectedDates = AttendanceCalculator.expandRange(first, dateKey)
                }
            }
            "range" -> {
                if (dateKey in selectedSet) {
                    mode = "single"
                    anchorDates = listOf(dateKey)
                    selectedDates = listOf(dateKey)
                } else {
                    val next = (anchorDates + dateKey).distinct().sorted()
                    mode = "multi"
                    anchorDates = next
                    selectedDates = next
                }
            }
            else -> {
                val next = if (dateKey in selectedSet) {
                    selectedDates.filterNot { it == dateKey }
                } else {
                    (selectedDates + dateKey).sorted()
                }
                if (next.size <= 1) mode = "single"
                anchorDates = next
                selectedDates = next
            }
        }
    }

    val sorted = remember(selectedDates) { selectedDates.sorted() }
    val dayCount = sorted.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.text,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Entry Leave — $leaveTitle",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.muted)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceRaised.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (mode == "multi") {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("CUSTOM DATES", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        Text(
                            "Applying for $dayCount ${if (dayCount == 1) "Day" else "Days"}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Start Date", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                            Text(
                                AttendanceCalculator.formatShortDate(sorted.firstOrNull()),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.text,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.accent)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                "$dayCount ${if (dayCount == 1) "Day" else "Days"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentInk,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("End Date", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                            Text(
                                AttendanceCalculator.formatShortDate(sorted.lastOrNull()),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.text,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(months, key = { it.monthKey }) { block ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(block.label, style = MaterialTheme.typography.titleSmall, color = colors.text)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            WEEKDAYS_MON.forEach { wd ->
                                Text(
                                    text = wd,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = colors.muted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        val total = block.leadingEmpty + block.days.size
                        val rowCount = (total + 6) / 7
                        for (r in 0 until rowCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (c in 0 until 7) {
                                    val idx = r * 7 + c - block.leadingEmpty
                                    if (idx !in block.days.indices) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        val (dayNum, dk) = block.days[idx]
                                        val isSelected = dk in selectedSet
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) {
                                                if (colors.isDark) colors.accent else Color(0xFF173023)
                                            } else {
                                                colors.background
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .clickable { handleDateClick(dk) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isSelected) {
                                                        if (colors.isDark) colors.accentInk else Color.White
                                                    } else {
                                                        colors.text
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                placeholder = { Text("Reason (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leave_entry_reason_input"),
            )

            Button(
                onClick = {
                    onApply(sorted, reason)
                    onDismiss()
                },
                enabled = dayCount > 0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (colors.isDark) colors.accent else Color(0xFF173023),
                    contentColor = if (colors.isDark) colors.accentInk else Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("enter_leave_submit_button"),
            ) {
                Text("Enter Leave", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
