package com.attendance.worklog.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendance.worklog.data.AttendanceCalculator
import com.attendance.worklog.data.AttendanceEntry
import com.attendance.worklog.data.MONTH_NAMES_FULL
import com.attendance.worklog.data.STATUS_MAP
import com.attendance.worklog.ui.theme.LocalAttendanceColors
import com.attendance.worklog.viewmodel.AttendanceUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val STATUS_DOT_COLOR = mapOf(
    "P" to Color(0xFF4ADE80),
    "OD" to Color(0xFF4ADE80),
    "WOH" to Color(0xFF4ADE80),
    "SL" to Color(0xFFFB923C),
    "PL" to Color(0xFFFB923C),
    "CO" to Color(0xFFFB923C),
    "A" to Color(0xFFF87171),
    "W-OFF" to Color(0xFF94A3B8),
    "PH" to Color(0xFF60A5FA),
)

@Composable
fun TodayScreen(
    uiState: AttendanceUiState,
    onRequestCheckIn: () -> Unit,
    onRequestCheckOut: () -> Unit,
    onSelectDateFromStrip: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onNavigateToBalance: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = LocalAttendanceColors.current
    val todayKey = uiState.todayKey
    val todayEntry = uiState.attendanceState.entries[todayKey]
    val entries = uiState.attendanceState.entries

    val weeklyWork = remember(entries, todayKey, uiState.nowMs / 60_000L) {
        AttendanceCalculator.calculateWeeklyWork(entries, todayKey, uiState.nowMs)
    }

    val tillDateTotals = remember(entries, uiState.attendanceState.openingBalances, uiState.currentYear, uiState.currentMonthIndex) {
        AttendanceCalculator.calculateTillDateTotals(
            entries = entries,
            openingBalances = uiState.attendanceState.openingBalances,
            upToYear = uiState.currentYear,
            upToMonthIndex = uiState.currentMonthIndex,
        )
    }

    val monthDays = remember(uiState.currentYear, uiState.currentMonthIndex) {
        AttendanceCalculator.getMonthDays(uiState.currentYear, uiState.currentMonthIndex)
    }

    val noteDays = remember(monthDays, entries) {
        monthDays.filter { d ->
            val e = entries[d.dateKey]
            !e?.notes.isNullOrBlank() || !e?.leaveReason.isNullOrBlank()
        }
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_screen_list"),
    ) {
        item(key = "workday_hero") {
            WorkdayHeroCard(
                todayKey = todayKey,
                nowMs = uiState.nowMs,
                todayEntry = todayEntry,
                shouldRequireBiometric = uiState.shouldRequireBiometric,
                biometricLabel = uiState.biometricInfo.label,
                isVerifyingBiometric = uiState.isVerifyingBiometric,
                isLocating = uiState.isLocating,
                onRequestCheckIn = onRequestCheckIn,
                onRequestCheckOut = onRequestCheckOut,
            )
        }

        item(key = "horizontal_date_strip") {
            HorizontalDateStripSection(
                selectedDateKey = uiState.selectedDateKey,
                todayKey = todayKey,
                entries = entries,
                onSelectDate = onSelectDateFromStrip,
                onOpenCalendar = onOpenCalendar,
            )
        }

        item(key = "snapshot_section") {
            SnapshotSection(
                weeklyHours = weeklyWork.hours,
                weeklyRemaining = weeklyWork.remaining,
                weeklyProgress = weeklyWork.progress,
                weeklyTrend = weeklyWork.trend,
                totalDaysAvailable = tillDateTotals.paid + tillDateTotals.sick + tillDateTotals.comp,
                onViewBalance = onNavigateToBalance,
            )
        }

        if (noteDays.isNotEmpty()) {
            item(key = "project_work_logs") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "PROJECT / WORK LOGS (${MONTH_NAMES_FULL[uiState.currentMonthIndex].take(3).uppercase(Locale.US)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                        )
                        noteDays.forEach { day ->
                            val entry = entries[day.dateKey] ?: return@forEach
                            val statusObj = STATUS_MAP[entry.status]
                            val noteText = entry.notes.ifBlank { entry.leaveReason.orEmpty() }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surfaceRaised.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectDateFromStrip(day.dateKey) }
                                    .testTag("work_log_${day.dateKey}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = day.formattedDate,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.text,
                                        )
                                        Text(
                                            text = noteText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (statusObj != null) {
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(statusObj.bgColor)
                                                .padding(horizontal = 9.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = statusObj.code,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusObj.textColor,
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

@Composable
private fun WorkdayHeroCard(
    todayKey: String,
    nowMs: Long,
    todayEntry: AttendanceEntry?,
    shouldRequireBiometric: Boolean,
    biometricLabel: String,
    isVerifyingBiometric: Boolean,
    isLocating: Boolean,
    onRequestCheckIn: () -> Unit,
    onRequestCheckOut: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val haptic = LocalHapticFeedback.current
    val isCheckedIn = !todayEntry?.checkInTime.isNullOrBlank()
    val isCheckedOut = !todayEntry?.checkOutTime.isNullOrBlank()

    val startMs = if (isCheckedIn) AttendanceCalculator.parseTimeToMillis(todayEntry?.checkInTime, todayKey) else null
    val endMs = if (isCheckedOut) AttendanceCalculator.parseTimeToMillis(todayEntry?.checkOutTime, todayKey) else nowMs
    val elapsedMs = if (startMs != null && endMs != null) (endMs - startMs).coerceAtLeast(0L) else 0L
    val shiftProgress = if (isCheckedIn) (elapsedMs.toFloat() / (8f * 3_600_000f)).coerceIn(0f, 1f) else 0f

    val statusLabel = when {
        isCheckedOut -> "Checked out · ${todayEntry?.status?.ifBlank { "P" } ?: "P"}"
        isCheckedIn -> "Checked in · ${todayEntry?.status?.ifBlank { "P" } ?: "P"}"
        else -> "Not started"
    }

    val subText = when {
        isCheckedOut -> "Shift completed · ${todayEntry?.checkInTime} – ${todayEntry?.checkOutTime}"
        isCheckedIn -> buildString {
            append("Active shift")
            if (!todayEntry?.biometricMethod.isNullOrBlank()) append(" · ${todayEntry?.biometricMethod} verified")
            if (todayEntry?.checkInLocation != null) append(" · GPS")
        }
        else -> buildString {
            append("Ready when you are")
            if (shouldRequireBiometric) append(" · $biometricLabel protected")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd))
            )
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkOutline,
                            contentDescription = "Workday",
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = "Workday",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White.copy(alpha = 0.94f),
                    )
                }

                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isCheckedIn && !isCheckedOut) colors.accent else Color(0xFFD7E4DC).copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isCheckedIn) {
                        AttendanceCalculator.formatElapsed(elapsedMs)
                    } else {
                        AttendanceCalculator.formatClockTime(nowMs)
                    },
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White,
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD7E8DE).copy(alpha = 0.76f),
                )

                if (isCheckedIn) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(shiftProgress.coerceAtLeast(0.02f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.accent),
                        )
                    }
                }
            }

            if (isCheckedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.dp, Color.Transparent)
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Check in",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD7E8DE).copy(alpha = 0.64f),
                        )
                        Text(
                            text = todayEntry?.checkInTime ?: "--:--",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(Color.White.copy(alpha = 0.14f)),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Check out",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD7E8DE).copy(alpha = 0.64f),
                        )
                        Text(
                            text = todayEntry?.checkOutTime ?: "--:--",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                        )
                    }
                }
            }

            when {
                !isCheckedIn -> {
                    val busy = isLocating || isVerifyingBiometric
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.accent.copy(alpha = if (busy) 0.72f else 1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !busy) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRequestCheckIn()
                            }
                            .testTag("check_in_cta_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(0xFF102016).copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (shouldRequireBiometric) Icons.Rounded.Fingerprint else Icons.AutoMirrored.Rounded.Login,
                                    contentDescription = "Check in",
                                    tint = colors.accentInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isVerifyingBiometric -> "Verifying $biometricLabel..."
                                        isLocating -> "Recording check-in..."
                                        else -> "Check in"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.accentInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (shouldRequireBiometric) {
                                        "$biometricLabel verification required"
                                    } else {
                                        "Start your shift"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.accentInk.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.accentInk.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
                !isCheckedOut -> {
                    val busy = isLocating || isVerifyingBiometric
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.checkoutBg.copy(alpha = if (busy) 0.72f else 1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !busy) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRequestCheckOut()
                            }
                            .testTag("check_out_cta_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(0xFF1C1917).copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (shouldRequireBiometric) Icons.Rounded.Fingerprint else Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Check out",
                                    tint = colors.checkoutInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isVerifyingBiometric -> "Verifying $biometricLabel..."
                                        isLocating -> "Recording check-out..."
                                        else -> "Check out"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.checkoutInk,
                                )
                                Text(
                                    text = if (shouldRequireBiometric) {
                                        "Verify with $biometricLabel to end shift"
                                    } else {
                                        "End your shift"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.checkoutInk.copy(alpha = 0.76f),
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.checkoutInk.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
                else -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Logged",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Today's attendance is logged",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accent,
                        )
                    }
                }
            }
        }
    }
}

private data class StripDay(
    val dateKey: String,
    val dayNum: Int,
    val weekdayShort: String,
    val isWeekOff: Boolean,
    val monthNameLong: String,
    val monthNameShort: String,
    val monthIndex: Int,
)

@Composable
private fun HorizontalDateStripSection(
    selectedDateKey: String,
    todayKey: String,
    entries: Map<String, AttendanceEntry>,
    onSelectDate: (String) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val haptic = LocalHapticFeedback.current

    val days = remember(selectedDateKey) {
        val weekStart = AttendanceCalculator.mondayOfWeek(selectedDateKey)
        val wdFmt = SimpleDateFormat("EEE", Locale.US)
        val monLongFmt = SimpleDateFormat("MMMM", Locale.US)
        val monShortFmt = SimpleDateFormat("MMM", Locale.US)
        (-28..34).map { offset ->
            val cal = (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            val d = cal.get(Calendar.DAY_OF_MONTH)
            StripDay(
                dateKey = AttendanceCalculator.toDateKey(y, m, d),
                dayNum = d,
                weekdayShort = wdFmt.format(cal.time).uppercase(Locale.US),
                isWeekOff = AttendanceCalculator.isFixedWeekOff(y, m, d),
                monthNameLong = monLongFmt.format(cal.time),
                monthNameShort = monShortFmt.format(cal.time),
                monthIndex = m,
            )
        }
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = 28)

    LaunchedEffect(selectedDateKey) {
        listState.scrollToItem(28)
    }

    val rangeLabel by remember(days) {
        derivedStateOf {
            val firstIdx = listState.firstVisibleItemIndex.coerceIn(0, (days.size - 7).coerceAtLeast(0))
            val lastIdx = (firstIdx + 6).coerceAtMost(days.lastIndex)
            val start = days[firstIdx]
            val end = days[lastIdx]
            if (start.monthIndex == end.monthIndex) {
                "${start.monthNameLong} ${start.dayNum}–${end.dayNum}"
            } else {
                "${start.monthNameShort} ${start.dayNum}–${end.monthNameShort} ${end.dayNum}"
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "THIS WEEK",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
                Text(
                    text = rangeLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = colors.text,
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .size(44.dp)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenCalendar()
                    }
                    .testTag("open_calendar_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Open monthly calendar",
                        tint = colors.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("horizontal_date_strip"),
        ) {
            itemsIndexed(days, key = { _, item -> item.dateKey }) { _, item ->
                val entry = entries[item.dateKey]
                val isSelected = item.dateKey == selectedDateKey
                val isToday = item.dateKey == todayKey
                val statusColor = entry?.status?.let { STATUS_DOT_COLOR[it] }

                val bg = when {
                    isSelected && colors.isDark -> colors.accent
                    isSelected -> Color(0xFF173023)
                    item.isWeekOff -> colors.surfaceRaised.copy(alpha = 0.55f)
                    else -> colors.surface
                }
                val borderColor = when {
                    isSelected -> bg
                    isToday -> colors.accent
                    else -> colors.border
                }
                val primaryTextColor = when {
                    isSelected && colors.isDark -> colors.accentInk
                    isSelected -> Color.White
                    else -> colors.text
                }
                val wdColor = when {
                    isSelected && colors.isDark -> colors.accentInk.copy(alpha = 0.72f)
                    isSelected -> Color.White.copy(alpha = 0.72f)
                    else -> colors.muted
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(if (isToday && !isSelected) 1.5.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .width(50.dp)
                        .height(70.dp)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectDate(item.dateKey)
                        }
                        .testTag("date_pill_${item.dateKey}"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                    ) {
                        Text(
                            text = item.weekdayShort,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = wdColor,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.dayNum.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = primaryTextColor,
                        )
                        if (!entry?.status.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry?.status.orEmpty(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = if (isSelected) primaryTextColor else (statusColor ?: colors.muted),
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotSection(
    weeklyHours: Double,
    weeklyRemaining: Double,
    weeklyProgress: Float,
    weeklyTrend: Double,
    totalDaysAvailable: Double,
    onViewBalance: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val trendPositive = weeklyTrend >= 0.0
    val trendText = "${if (trendPositive) "+" else ""}${AttendanceCalculator.formatNum(weeklyTrend)}%"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "YOUR SNAPSHOT",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
                Text(
                    text = "Looking good",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = colors.text,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (trendPositive) colors.surfaceRaised else colors.dangerRed.copy(alpha = 0.14f)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = trendText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (trendPositive) {
                        if (colors.isDark) colors.accent else colors.positiveGreen
                    } else {
                        colors.dangerRed
                    },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Card 1: Hours this week
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .weight(1f)
                    .height(162.dp),
            ) {
                Column(
                    modifier = Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceRaised),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "Weekly hours",
                            tint = if (colors.isDark) colors.accent else Color(0xFF173023),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Hours this week",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = AttendanceCalculator.formatNum(weeklyHours),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colors.text,
                            )
                            Text(
                                text = "h",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.muted,
                                modifier = Modifier.padding(start = 2.dp, bottom = 3.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.muted.copy(alpha = 0.25f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(weeklyProgress.coerceIn(0f, 1f))
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF64BD29), colors.accent)
                                        )
                                    ),
                            )
                        }
                        Text(
                            text = "${AttendanceCalculator.formatNum(weeklyRemaining)}h left to goal",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Card 2: Days available
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .weight(1f)
                    .height(162.dp)
                    .clickable { onViewBalance() }
                    .testTag("snapshot_view_balance_card"),
            ) {
                Column(
                    modifier = Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceRaised),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Days available",
                            tint = if (colors.isDark) colors.accent else Color(0xFF173023),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Days available",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = AttendanceCalculator.formatNum(totalDaysAvailable),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colors.text,
                            )
                            Text(
                                text = " days",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.muted,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "View balance",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = if (colors.isDark) colors.accent else Color(0xFF173023),
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (colors.isDark) colors.accent else Color(0xFF173023),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
