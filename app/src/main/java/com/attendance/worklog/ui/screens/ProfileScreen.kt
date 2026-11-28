package com.attendance.worklog.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendance.worklog.data.AttendanceCalculator
import com.attendance.worklog.data.MONTH_NAMES_FULL
import com.attendance.worklog.data.STATUS_MAP
import com.attendance.worklog.data.SyncStatus
import com.attendance.worklog.ui.theme.LocalAttendanceColors
import com.attendance.worklog.ui.theme.hslColor
import com.attendance.worklog.viewmodel.AttendanceUiState
import com.attendance.worklog.viewmodel.ProfileSheet
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ProfileScreen(
    uiState: AttendanceUiState,
    onOpenSheet: (ProfileSheet) -> Unit,
    onManualSync: () -> Unit,
    onSignOut: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = LocalAttendanceColors.current

    val biometricSub = when {
        uiState.shouldRequireBiometric -> "${uiState.biometricInfo.label} active for check-in"
        uiState.biometricInfo.available -> "Turned off · Tap to enable"
        else -> uiState.biometricInfo.statusDetail
    }

    val syncSub = when {
        !uiState.isSupabaseConfigured -> "Local storage only · Set Supabase env keys"
        uiState.authSession == null -> "Sign in to enable cloud sync"
        uiState.syncStatus == SyncStatus.SYNCING || uiState.syncStatus == SyncStatus.LOADING -> "Syncing with Supabase..."
        uiState.syncStatus == SyncStatus.OFFLINE -> "Offline · Will sync when reconnected"
        uiState.syncStatus == SyncStatus.ERROR -> "Sync paused · Tap to retry"
        !uiState.lastSyncedAt.isNullOrBlank() -> "Synced · ${formatSyncTime(uiState.lastSyncedAt)}"
        else -> "Connected to Supabase"
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_screen_list"),
    ) {
        item(key = "profile_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(colors.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = uiState.initials,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.accentInk,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = uiState.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (uiState.authSession != null) {
                                uiState.authSession.email.ifBlank { "Signed in with Supabase" }
                            } else {
                                "Local session"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item(key = "workspace_kicker") {
            Text(
                text = "WORKSPACE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
        }

        item(key = "item_logger") {
            ProfileMenuItem(
                icon = Icons.Rounded.EventNote,
                title = "Logger",
                subtitle = "All attendance, leaves & reasons",
                onClick = { onOpenSheet(ProfileSheet.LOGGER) },
                testTag = "profile_item_logger",
            )
        }

        item(key = "item_balances") {
            ProfileMenuItem(
                icon = Icons.Rounded.Tune,
                title = "Opening balances",
                subtitle = "Sick, Comp & Paid till-date",
                onClick = { onOpenSheet(ProfileSheet.BALANCES) },
                testTag = "profile_item_balances",
            )
        }

        item(key = "item_rules") {
            ProfileMenuItem(
                icon = Icons.Rounded.Gavel,
                title = "Leave rules",
                subtitle = "Quotas, accrual & comp-off",
                onClick = { onOpenSheet(ProfileSheet.RULES) },
                testTag = "profile_item_rules",
            )
        }

        item(key = "item_holidays") {
            ProfileMenuItem(
                icon = Icons.Rounded.CalendarMonth,
                title = "Public holidays",
                subtitle = "Add or remove holidays",
                onClick = { onOpenSheet(ProfileSheet.HOLIDAYS) },
                testTag = "profile_item_holidays",
            )
        }

        item(key = "item_backup") {
            ProfileMenuItem(
                icon = Icons.Rounded.Download,
                title = "Data backup & export",
                subtitle = "CSV export, JSON backup & restore",
                onClick = { onOpenSheet(ProfileSheet.BACKUP) },
                testTag = "profile_item_backup",
            )
        }

        item(key = "item_biometric") {
            ProfileMenuItem(
                icon = Icons.Rounded.Fingerprint,
                title = "Biometric Check-in Lock",
                subtitle = biometricSub,
                onClick = { onOpenSheet(ProfileSheet.BIOMETRIC) },
                testTag = "profile_item_biometric",
            )
        }

        item(key = "item_sync") {
            ProfileMenuItem(
                icon = when (uiState.syncStatus) {
                    SyncStatus.SYNCING, SyncStatus.LOADING -> Icons.Rounded.Sync
                    SyncStatus.OFFLINE, SyncStatus.ERROR -> Icons.Rounded.CloudOff
                    else -> Icons.Rounded.CloudDone
                },
                title = "Supabase Cloud Sync",
                subtitle = syncSub,
                onClick = onManualSync,
                testTag = "profile_item_sync",
            )
        }

        item(key = "item_theme") {
            ProfileMenuItem(
                icon = Icons.Rounded.Palette,
                title = "Theme color",
                subtitle = if (uiState.accentHue == null) "Original Green" else "Custom hue ${uiState.accentHue.toInt()}°",
                onClick = { onOpenSheet(ProfileSheet.THEME) },
                testTag = "profile_item_theme",
            )
        }

        if (uiState.isSupabaseConfigured) {
            item(key = "item_admin") {
                ProfileMenuItem(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "Admin Panel",
                    subtitle = "All-users monthly summary & CSV export",
                    onClick = { onOpenSheet(ProfileSheet.ADMIN) },
                    testTag = "profile_item_admin",
                )
            }
        }

        if (uiState.isSupabaseConfigured && uiState.authSession != null) {
            item(key = "item_logout") {
                ProfileMenuItem(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    title = "Log out",
                    subtitle = "Sign out of this device",
                    isDanger = true,
                    onClick = onSignOut,
                    testTag = "profile_item_logout",
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = LocalAttendanceColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isDanger) colors.dangerRed.copy(alpha = 0.14f) else colors.surfaceRaised
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isDanger) colors.dangerRed else if (colors.isDark) colors.accent else Color(0xFF173023),
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isDanger) colors.dangerRed else colors.text,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileWorkspaceSheet(
    sheet: ProfileSheet,
    uiState: AttendanceUiState,
    onDismiss: () -> Unit,
    onUpdateOpeningBalances: (Double, Double, Double) -> Unit,
    onAddHoliday: (String, String) -> Unit,
    onRemoveHoliday: (String) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onRequestRestoreJson: () -> Unit,
    onToggleBiometric: () -> Unit,
    onTestBiometric: () -> Unit,
    onSelectAccentHue: (Float?) -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = when (sheet) {
                            ProfileSheet.LOGGER -> "Logger"
                            ProfileSheet.BALANCES -> "Opening Balances"
                            ProfileSheet.RULES -> "Leave Rules"
                            ProfileSheet.HOLIDAYS -> "Public Holidays"
                            ProfileSheet.BACKUP -> "Data Backup & Export"
                            ProfileSheet.BIOMETRIC -> "Biometric Security"
                            ProfileSheet.THEME -> "Theme Color"
                            ProfileSheet.ADMIN -> "Admin Panel"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                    )
                    if (sheet == ProfileSheet.THEME) {
                        Text("Pick your accent hue", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    } else if (sheet == ProfileSheet.BIOMETRIC) {
                        Text("Fingerprint & Face protection", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_profile_sheet_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.muted)
                }
            }

            when (sheet) {
                ProfileSheet.LOGGER -> LoggerSheetBody(uiState)
                ProfileSheet.BALANCES -> OpeningBalancesSheetBody(
                    sick = uiState.attendanceState.openingBalances.sick,
                    comp = uiState.attendanceState.openingBalances.comp,
                    paid = uiState.attendanceState.openingBalances.paid,
                    onUpdate = onUpdateOpeningBalances,
                )
                ProfileSheet.RULES -> LeaveRulesSheetBody()
                ProfileSheet.HOLIDAYS -> PublicHolidaysSheetBody(
                    uiState = uiState,
                    onAddHoliday = onAddHoliday,
                    onRemoveHoliday = onRemoveHoliday,
                )
                ProfileSheet.BACKUP -> BackupSheetBody(
                    monthName = MONTH_NAMES_FULL[uiState.currentMonthIndex],
                    onExportCsv = onExportCsv,
                    onExportJson = onExportJson,
                    onRestoreJson = onRequestRestoreJson,
                )
                ProfileSheet.BIOMETRIC -> BiometricSheetBody(
                    uiState = uiState,
                    onToggle = onToggleBiometric,
                    onTest = onTestBiometric,
                )
                ProfileSheet.THEME -> ThemeColorSheetBody(
                    currentHue = uiState.accentHue,
                    onSelectHue = onSelectAccentHue,
                )
                ProfileSheet.ADMIN -> Unit
            }
        }
    }
}

@Composable
private fun LoggerSheetBody(uiState: AttendanceUiState) {
    val colors = LocalAttendanceColors.current
    val allLogs = remember(uiState.attendanceState.entries) {
        uiState.attendanceState.entries.entries
            .filter { it.value.status.isNotBlank() }
            .sortedByDescending { it.key }
    }
    if (allLogs.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("No logs yet", style = MaterialTheme.typography.titleSmall, color = colors.text)
            Text(
                "Your attendance and leave entries will appear here.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(allLogs, key = { it.key }) { (dateKey, entry) ->
                val statusInfo = STATUS_MAP[entry.status]
                val reason = (entry.leaveReason ?: entry.notes).trim()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceRaised.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = AttendanceCalculator.formatLoggerDate(dateKey),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.text,
                            )
                            Text(
                                text = buildString {
                                    append(statusInfo?.label ?: entry.status)
                                    if (entry.duration == "half-day") append(" · Half day")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = statusInfo?.textColor ?: colors.text,
                            )
                        }
                        if (!entry.checkInTime.isNullOrBlank() || !entry.checkOutTime.isNullOrBlank()) {
                            Text(
                                text = "In: ${entry.checkInTime ?: "--:--"} · Out: ${entry.checkOutTime ?: "--:--"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                        if (entry.checkInLocation != null) {
                            Text(
                                text = "GPS: ${entry.checkInLocation.lat}, ${entry.checkInLocation.lng}",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                color = colors.muted,
                            )
                        }
                        if (reason.isNotBlank()) {
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.text,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpeningBalancesSheetBody(
    sick: Double,
    comp: Double,
    paid: Double,
    onUpdate: (Double, Double, Double) -> Unit,
) {
    val colors = LocalAttendanceColors.current
    var sickText by remember(sick) { mutableStateOf(AttendanceCalculator.formatNum(sick)) }
    var compText by remember(comp) { mutableStateOf(AttendanceCalculator.formatNum(comp)) }
    var paidText by remember(paid) { mutableStateOf(AttendanceCalculator.formatNum(paid)) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Opening balances carry forward into your till-date leave totals.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = sickText,
                onValueChange = {
                    sickText = it
                    onUpdate(it.toDoubleOrNull() ?: 0.0, compText.toDoubleOrNull() ?: 0.0, paidText.toDoubleOrNull() ?: 0.0)
                },
                label = { Text("Sick") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("opening_sick_input"),
            )
            OutlinedTextField(
                value = compText,
                onValueChange = {
                    compText = it
                    onUpdate(sickText.toDoubleOrNull() ?: 0.0, it.toDoubleOrNull() ?: 0.0, paidText.toDoubleOrNull() ?: 0.0)
                },
                label = { Text("Comp") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("opening_comp_input"),
            )
            OutlinedTextField(
                value = paidText,
                onValueChange = {
                    paidText = it
                    onUpdate(sickText.toDoubleOrNull() ?: 0.0, compText.toDoubleOrNull() ?: 0.0, it.toDoubleOrNull() ?: 0.0)
                },
                label = { Text("Paid") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("opening_paid_input"),
            )
        }
    }
}

@Composable
private fun LeaveRulesSheetBody() {
    val colors = LocalAttendanceColors.current
    val rules = listOf(
        "Paid Leave (PL)" to "12/year, accrued quarterly (+3/quarter in Jan, Apr, Jul, Oct), -1 per day (-0.5 half day)",
        "Sick Leave (SL)" to "12/year, accrued quarterly (+3/quarter), max 3 consecutive days, -1 per day",
        "Comp Off (CO)" to "+1.0 automatically when marked WOH (Worked on Holiday / Week-Off), -1 when marked CO",
        "Unpaid Leave (A)" to "Unlimited, tracked without balance deduction",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rules.forEach { (title, desc) ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceRaised.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = colors.text)
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
        }
    }
}

@Composable
private fun PublicHolidaysSheetBody(
    uiState: AttendanceUiState,
    onAddHoliday: (String, String) -> Unit,
    onRemoveHoliday: (String) -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val context = LocalContext.current
    var holidayDate by remember { mutableStateOf(uiState.todayKey) }
    var holidayName by remember { mutableStateOf("") }

    val holidays = remember(uiState.attendanceState.entries) {
        uiState.attendanceState.entries.entries
            .filter { it.value.status == "PH" }
            .sortedBy { it.key }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (holidays.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(holidays, key = { it.key }) { (dateKey, entry) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceRaised.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$dateKey — ${entry.notes.ifBlank { "Public Holiday" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.text,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveHoliday(dateKey) },
                                modifier = Modifier.testTag("remove_holiday_$dateKey"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove holiday",
                                    tint = colors.dangerRed,
                                )
                            }
                        }
                    }
                }
            }
        }

        Text("Add Public Holiday", style = MaterialTheme.typography.labelMedium, color = colors.muted)

        OutlinedButton(
            onClick = {
                val cal = AttendanceCalculator.parseDateKey(holidayDate) ?: Calendar.getInstance()
                DatePickerDialog(
                    context,
                    { _, y, m, d ->
                        holidayDate = AttendanceCalculator.toDateKey(y, m, d)
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH),
                ).show()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pick_holiday_date_button"),
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(8.dp))
            Text("Date: $holidayDate")
        }

        OutlinedTextField(
            value = holidayName,
            onValueChange = { holidayName = it },
            placeholder = { Text("Holiday name (e.g. Diwali)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("holiday_name_input"),
        )

        Button(
            onClick = {
                if (holidayDate.isNotBlank()) {
                    onAddHoliday(holidayDate, holidayName)
                    holidayName = ""
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (colors.isDark) colors.accent else Color(0xFF173023),
                contentColor = if (colors.isDark) colors.accentInk else Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_holiday_button"),
        ) {
            Text("Add Public Holiday", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun BackupSheetBody(
    monthName: String,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onRestoreJson: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BackupActionButton(
            icon = Icons.Rounded.Download,
            label = "Export $monthName CSV",
            onClick = onExportCsv,
            testTag = "export_csv_button",
        )
        BackupActionButton(
            icon = Icons.Rounded.Download,
            label = "Share Full JSON Backup",
            onClick = onExportJson,
            testTag = "export_json_button",
        )
        BackupActionButton(
            icon = Icons.Rounded.Upload,
            label = "Restore from JSON Backup",
            onClick = onRestoreJson,
            testTag = "restore_json_button",
        )
        Text(
            text = "Uses Android's built-in Share Sheet and Document Picker with no broad storage permissions.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
        )
    }
}

@Composable
private fun BackupActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = LocalAttendanceColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceRaised.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (colors.isDark) colors.accent else Color(0xFF173023),
                modifier = Modifier.size(20.dp),
            )
            Text(text = label, style = MaterialTheme.typography.titleSmall, color = colors.text)
        }
    }
}

@Composable
private fun BiometricSheetBody(
    uiState: AttendanceUiState,
    onToggle: () -> Unit,
    onTest: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (colors.isDark) colors.accent else Color(0xFF173023),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Protect Check-In & Check-Out",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                    )
                }
                Text(
                    text = if (uiState.biometricInfo.available) {
                        "Requires ${uiState.biometricInfo.label} before opening check-in or ending your shift."
                    } else {
                        "Enroll Fingerprint, Face Unlock, or a Screen Lock in Android Settings to enable."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
            Switch(
                checked = uiState.shouldRequireBiometric,
                onCheckedChange = { onToggle() },
                enabled = !uiState.isVerifyingBiometric,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = if (colors.isDark) colors.accent else Color(0xFF173023),
                    checkedThumbColor = if (colors.isDark) colors.accentInk else Color.White,
                ),
                modifier = Modifier.testTag("biometric_lock_switch"),
            )
        }

        HorizontalDivider(color = colors.border)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Detected sensor", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
            Text(
                text = uiState.biometricInfo.statusDetail,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text,
            )
        }

        Button(
            onClick = onTest,
            enabled = uiState.biometricInfo.available && !uiState.isVerifyingBiometric,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (colors.isDark) colors.accent else Color(0xFF173023),
                contentColor = if (colors.isDark) colors.accentInk else Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("test_biometric_button"),
        ) {
            Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = when {
                    uiState.isVerifyingBiometric -> "Verifying..."
                    uiState.biometricInfo.available -> "Test ${uiState.biometricInfo.label}"
                    else -> "Biometrics unavailable"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ThemeColorSheetBody(
    currentHue: Float?,
    onSelectHue: (Float?) -> Unit,
) {
    val colors = LocalAttendanceColors.current
    var sliderHue by remember(currentHue) { mutableFloatStateOf(currentHue ?: 85f) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { onSelectHue(null) },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    1.dp,
                    if (currentHue == null) colors.accent else colors.border,
                ),
                modifier = Modifier.testTag("theme_default_button"),
            ) {
                Text("Default", color = colors.text)
            }
            Text(
                text = if (currentHue == null) "Original Green" else "Hue ${currentHue.toInt()}°",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.muted,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFEF4444),
                            Color(0xFFF59E0B),
                            Color(0xFF84CC16),
                            Color(0xFF10B981),
                            Color(0xFF06B6D4),
                            Color(0xFF3B82F6),
                            Color(0xFF8B5CF6),
                            Color(0xFFEC4899),
                            Color(0xFFEF4444),
                        )
                    )
                ),
        )

        Slider(
            value = sliderHue,
            onValueChange = {
                sliderHue = it
                onSelectHue(it)
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(
                thumbColor = hslColor(sliderHue, 0.75f, 0.48f),
                activeTrackColor = hslColor(sliderHue, 0.75f, 0.48f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_hue_slider"),
        )
    }
}

private fun formatSyncTime(iso: String): String {
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val parsed = parser.parse(iso.take(19))
        if (parsed != null) SimpleDateFormat("hh:mm a", Locale.US).format(parsed) else iso
    }.getOrDefault(iso)
}
