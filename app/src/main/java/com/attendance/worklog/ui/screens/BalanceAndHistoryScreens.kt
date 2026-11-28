package com.attendance.worklog.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendance.worklog.data.AttendanceCalculator
import com.attendance.worklog.data.LeaveStatItem
import com.attendance.worklog.data.STATUS_MAP
import com.attendance.worklog.ui.theme.LocalAttendanceColors
import com.attendance.worklog.viewmodel.AttendanceUiState
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun BalanceScreen(
    uiState: AttendanceUiState,
    onSelectLeave: (String?) -> Unit,
    onOpenLeaveEntry: () -> Unit,
    contentPadding: PaddingValues,
) {
    val leaveStats = remember(
        uiState.attendanceState.entries,
        uiState.attendanceState.openingBalances,
        uiState.currentYear,
        uiState.currentMonthIndex,
    ) {
        AttendanceCalculator.calculateLeaveStats(
            entries = uiState.attendanceState.entries,
            openingBalances = uiState.attendanceState.openingBalances,
            year = uiState.currentYear,
            monthIndex = uiState.currentMonthIndex,
        )
    }

    val selectedDetail = uiState.selectedLeaveKey?.let { key ->
        leaveStats.firstOrNull { it.key == key }
    }

    if (selectedDetail == null) {
        BalanceOverviewList(
            leaveStats = leaveStats,
            onSelectLeave = onSelectLeave,
            contentPadding = contentPadding,
        )
    } else {
        LeaveDetailView(
            detail = selectedDetail,
            onBack = { onSelectLeave(null) },
            onOpenLeaveEntry = onOpenLeaveEntry,
            contentPadding = contentPadding,
        )
    }
}

@Composable
private fun BalanceOverviewList(
    leaveStats: List<LeaveStatItem>,
    onSelectLeave: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = LocalAttendanceColors.current
    val negativeItems = leaveStats.filter { (it.available ?: 0.0) < 0.0 }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("balance_overview_list"),
    ) {
        items(negativeItems, key = { "warn_${it.key}" }) { item ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.dangerRed.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, colors.dangerRed.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Negative balance warning",
                        tint = colors.dangerRed,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "${item.title} are at ${AttendanceCalculator.formatNum(item.available ?: 0.0)}. Booked without an earned balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.dangerRed,
                    )
                }
            }
        }

        items(leaveStats, key = { it.key }) { item ->
            val avail = item.available
            val displayVal = avail?.let { AttendanceCalculator.formatNum(it) } ?: "∞"
            val subText = when {
                avail == null -> "No limit"
                avail <= 0.0 -> "No days available"
                else -> "$displayVal days remaining"
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectLeave(item.key) }
                    .testTag("balance_row_${item.key}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(colors.surfaceRaised),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.code,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (colors.isDark) colors.accent else Color(0xFF173023),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                        )
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = displayVal,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if ((avail ?: 0.0) < 0.0) colors.dangerRed else colors.text,
                            )
                            if (avail != null) {
                                Text(
                                    text = "days",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                    color = colors.muted,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open ${item.title}",
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveDetailView(
    detail: LeaveStatItem,
    onBack: () -> Unit,
    onOpenLeaveEntry: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = LocalAttendanceColors.current
    val avail = detail.available
    val isNegative = (avail ?: 0.0) < 0.0
    val availNum = avail?.let { max(0.0, it) } ?: 12.0
    val totalRef = if ((detail.quota ?: 0) > 0) {
        detail.quota!!.toDouble()
    } else {
        max(availNum + detail.consumed, 1.0)
    }
    val sweepFraction = min(1f, (availNum / totalRef).toFloat())
    val ringColor = when {
        isNegative -> colors.dangerRed
        avail != null -> colors.positiveGreen
        else -> Color(0xFFA78BFA)
    }
    val displayAvail = avail?.let { AttendanceCalculator.formatNum(it) } ?: "∞"

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leave_detail_view"),
    ) {
        item(key = "topbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { onBack() }
                        .testTag("leave_detail_back_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back to leave balance",
                            tint = colors.text,
                        )
                    }
                }

                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Button(
                    onClick = onOpenLeaveEntry,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) colors.accent else Color(0xFF173023),
                        contentColor = if (colors.isDark) colors.accentInk else Color.White,
                    ),
                    modifier = Modifier.testTag("entry_leave_button"),
                ) {
                    Text(
                        text = "+ Entry Leave",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                    )
                }
            }
        }

        item(key = "donut_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Box(
                        modifier = Modifier.size(164.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val trackColor = colors.border
                        Canvas(modifier = Modifier.size(152.dp)) {
                            val stroke = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke,
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * sweepFraction,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = displayAvail,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = ringColor,
                            )
                            Text(
                                text = "days available",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LeaveStatMiniBox(
                            value = AttendanceCalculator.formatNum(detail.consumed),
                            label = "Used",
                            valueColor = colors.text,
                            modifier = Modifier.weight(1f),
                        )
                        LeaveStatMiniBox(
                            value = displayAvail,
                            label = "Remaining",
                            valueColor = ringColor,
                            modifier = Modifier.weight(1f),
                        )
                        LeaveStatMiniBox(
                            value = detail.quota?.toString() ?: "∞",
                            label = "Yearly quota",
                            valueColor = colors.text,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item(key = "activity_title") {
            Text(
                text = "Activity",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
            )
        }

        if (detail.transactions.isEmpty()) {
            item(key = "empty_activity") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "No ${detail.title.lowercase(Locale.US)} taken",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text,
                        )
                        Text(
                            text = "Days you take will show up here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                }
            }
        } else {
            items(detail.transactions, key = { "${it.dateKey}_${it.status}_${it.delta}" }) { tx ->
                HistoryTransactionCard(
                    dateKey = tx.dateKey,
                    title = tx.notes.ifBlank { detail.title },
                    delta = tx.delta,
                )
            }
        }
    }
}

@Composable
private fun LeaveStatMiniBox(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAttendanceColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceRaised.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                color = valueColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                color = colors.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun HistoryScreen(
    uiState: AttendanceUiState,
    onSelectFilter: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = LocalAttendanceColors.current
    val filters = remember {
        listOf(
            "ALL" to "All",
            "CO" to "Comp Off",
            "PL" to "Paid",
            "SL" to "Sick",
            "A" to "UnPaid",
        )
    }

    val filteredHistory = remember(uiState.attendanceState.entries, uiState.historyFilter) {
        uiState.attendanceState.entries.entries
            .filter { (_, e) ->
                val isHistoryCode = e.status in setOf("CO", "SL", "PL", "A", "WOH")
                if (!isHistoryCode) return@filter false
                when (uiState.historyFilter) {
                    "ALL" -> e.status in setOf("CO", "SL", "PL", "A")
                    "CO" -> e.status == "CO" || e.status == "WOH"
                    else -> e.status == uiState.historyFilter
                }
            }
            .sortedByDescending { it.key }
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_screen_list"),
    ) {
        item(key = "history_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters, key = { it.first }) { (id, label) ->
                    val active = uiState.historyFilter == id
                    val bg = if (active) {
                        if (colors.isDark) colors.accent else Color(0xFF173023)
                    } else {
                        colors.surface
                    }
                    val textColor = if (active) {
                        if (colors.isDark) colors.accentInk else Color.White
                    } else {
                        colors.muted
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = bg,
                        border = BorderStroke(1.dp, if (active) bg else colors.border),
                        modifier = Modifier
                            .height(38.dp)
                            .clickable { onSelectFilter(id) }
                            .testTag("history_filter_$id"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                                color = textColor,
                            )
                        }
                    }
                }
            }
        }

        if (filteredHistory.isEmpty()) {
            item(key = "empty_history") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "No leave or comp-off history yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                    }
                }
            }
        } else {
            items(filteredHistory, key = { it.key }) { (dateKey, entry) ->
                val isEarned = entry.status == "WOH"
                val delta = when {
                    isEarned -> entry.comp ?: 1.0
                    entry.status == "SL" -> entry.sick ?: -1.0
                    entry.status == "PL" -> entry.paid ?: -1.0
                    entry.status == "CO" -> entry.comp ?: -1.0
                    else -> -1.0
                }
                HistoryTransactionCard(
                    dateKey = dateKey,
                    title = STATUS_MAP[entry.status]?.label ?: entry.status,
                    delta = delta,
                    subtitleExtra = entry.leaveReason?.takeIf { it.isNotBlank() } ?: entry.notes.takeIf { it.isNotBlank() },
                )
            }
        }
    }
}

@Composable
private fun HistoryTransactionCard(
    dateKey: String,
    title: String,
    delta: Double,
    subtitleExtra: String? = null,
) {
    val colors = LocalAttendanceColors.current
    val cal = AttendanceCalculator.parseDateKey(dateKey)
    val dayNum = cal?.get(java.util.Calendar.DAY_OF_MONTH)?.toString() ?: "--"
    val weekday = cal?.let { SimpleDateFormat("EEE", Locale.US).format(it.time).uppercase(Locale.US) } ?: ""
    val monthYear = cal?.let { SimpleDateFormat("MMM yyyy", Locale.UK).format(it.time) } ?: dateKey
    val isPositive = delta >= 0.0
    val deltaText = "${if (isPositive) "+" else ""}${AttendanceCalculator.formatNum(delta)}"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = dayNum,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = colors.text,
                    )
                    Text(
                        text = weekday,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = colors.muted,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (!subtitleExtra.isNullOrBlank()) "$monthYear · $subtitleExtra" else monthYear,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (isPositive) colors.positiveGreen.copy(alpha = 0.14f)
                        else colors.dangerRed.copy(alpha = 0.14f)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (isPositive) colors.positiveGreen else colors.dangerRed,
                )
            }
        }
    }
}
