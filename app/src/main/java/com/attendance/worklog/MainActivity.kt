package com.attendance.worklog

import android.Manifest
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.attendance.worklog.data.AppTab
import com.attendance.worklog.data.AttendanceCalculator
import com.attendance.worklog.data.SyncStatus
import com.attendance.worklog.ui.components.AdminPanelSheet
import com.attendance.worklog.ui.components.CalendarViewSheet
import com.attendance.worklog.ui.components.CheckInSheet
import com.attendance.worklog.ui.components.DayEditorSheet
import com.attendance.worklog.ui.components.LeaveEntrySheet
import com.attendance.worklog.ui.screens.AuthScreen
import com.attendance.worklog.ui.screens.BalanceScreen
import com.attendance.worklog.ui.screens.HistoryScreen
import com.attendance.worklog.ui.screens.ProfileScreen
import com.attendance.worklog.ui.screens.ProfileWorkspaceSheet
import com.attendance.worklog.ui.screens.TodayScreen
import com.attendance.worklog.ui.theme.AttendanceTheme
import com.attendance.worklog.ui.theme.LocalAttendanceColors
import com.attendance.worklog.util.NativeDeviceHelper
import com.attendance.worklog.viewmodel.AttendanceUiState
import com.attendance.worklog.viewmodel.AttendanceViewModel
import com.attendance.worklog.viewmodel.ProfileSheet

class MainActivity : FragmentActivity() {

    private val viewModel: AttendanceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            AttendanceTheme(
                darkTheme = uiState.isDarkTheme,
                accentHue = uiState.accentHue,
            ) {
                AttendanceAppRoot(
                    activity = this,
                    uiState = uiState,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun AttendanceAppRoot(
    activity: FragmentActivity,
    uiState: AttendanceUiState,
    viewModel: AttendanceViewModel,
) {
    val context = LocalContext.current
    val colors = LocalAttendanceColors.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pending action while requesting runtime location permission
    var pendingLocationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Proceed whether granted or denied (GPS pin is optional if denied)
        pendingLocationAction?.invoke()
        pendingLocationAction = null
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) viewModel.restoreFromJson(text)
            }.onFailure {
                viewModel.showToast("Failed to read backup file")
            }
        }
    }

    fun runWithOptionalLocation(action: () -> Unit) {
        if (NativeDeviceHelper.hasLocationPermission(context)) {
            action()
        } else {
            pendingLocationAction = action
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    fun verifyBiometricIfNeeded(
        title: String,
        description: String,
        forcePrompt: Boolean = false,
        onVerified: () -> Unit,
    ) {
        if (!forcePrompt && !uiState.shouldRequireBiometric) {
            onVerified()
            return
        }
        viewModel.setVerifyingBiometric(true)
        NativeDeviceHelper.authenticateBiometric(
            activity = activity,
            title = title,
            subtitle = "Attendance & Work Log",
            description = description,
        ) { result ->
            viewModel.setVerifyingBiometric(false)
            if (result.verified) {
                viewModel.recordBiometricVerified(result.method)
                onVerified()
            } else {
                viewModel.showToast(result.error ?: "Biometric verification required")
            }
        }
    }

    val shouldShowAuthGate = uiState.isSupabaseConfigured && uiState.authSession == null

    if (shouldShowAuthGate) {
        Box(modifier = Modifier.fillMaxSize()) {
            AuthScreen(
                authLoading = uiState.authLoading,
                authSubmitting = uiState.authSubmitting,
                onSignIn = viewModel::signInWithMpin,
                onSignUp = viewModel::signUpWithMpin,
                onShowError = viewModel::showToast,
            )
            ToastOverlay(uiState.toastMessage)
        }
        return
    }

    BackHandler(
        enabled = uiState.isCheckInSheetOpen ||
            uiState.activeProfileSheet != null ||
            uiState.isLeaveEntryOpen ||
            uiState.isDayEditorOpen ||
            uiState.isCalendarSheetOpen ||
            uiState.selectedLeaveKey != null ||
            uiState.activeTab != AppTab.TODAY
    ) {
        viewModel.handleSystemBack()
    }

    val recentNotes = remember(uiState.attendanceState.entries) {
        uiState.attendanceState.entries.entries
            .sortedByDescending { it.key }
            .mapNotNull { it.value.notes.trim().ifBlank { null } }
            .distinct()
            .take(6)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val isExpanded = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpanded) {
                NavigationRail(
                    containerColor = colors.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    NAV_ITEMS.forEach { item ->
                        NavigationRailItem(
                            selected = uiState.activeTab == item.tab,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize(),
                ) {
                    AppTopHeader(
                        uiState = uiState,
                        onToggleTheme = viewModel::toggleTheme,
                        onAvatarClick = { viewModel.selectTab(AppTab.PROFILE) },
                    )

                    if (!uiState.isOnline) {
                        Surface(
                            color = colors.warningOrange.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.WifiOff,
                                    contentDescription = "Offline",
                                    tint = colors.warningOrange,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Offline · Changes are saved locally",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.warningOrange,
                                )
                            }
                        }
                    }

                    val contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 6.dp,
                        bottom = if (isExpanded) 28.dp else 112.dp,
                    )

                    when (uiState.activeTab) {
                        AppTab.TODAY -> TodayScreen(
                            uiState = uiState,
                            onRequestCheckIn = {
                                verifyBiometricIfNeeded(
                                    title = "Verify to Check In",
                                    description = "Authenticate with ${uiState.biometricInfo.label} to access attendance check-in.",
                                ) {
                                    viewModel.setCheckInSheetOpen(true)
                                }
                            },
                            onRequestCheckOut = {
                                verifyBiometricIfNeeded(
                                    title = "Confirm Check-Out",
                                    description = "Authenticate with ${uiState.biometricInfo.label} to end your workday.",
                                ) {
                                    runWithOptionalLocation {
                                        viewModel.performCheckOut()
                                    }
                                }
                            },
                            onSelectDateFromStrip = viewModel::openDayEditorFromStrip,
                            onOpenCalendar = { viewModel.setCalendarSheetOpen(true) },
                            onNavigateToBalance = { viewModel.selectTab(AppTab.BALANCE) },
                            contentPadding = contentPadding,
                        )
                        AppTab.BALANCE -> BalanceScreen(
                            uiState = uiState,
                            onSelectLeave = viewModel::openLeaveDetail,
                            onOpenLeaveEntry = { viewModel.setLeaveEntryOpen(true) },
                            contentPadding = contentPadding,
                        )
                        AppTab.HISTORY -> HistoryScreen(
                            uiState = uiState,
                            onSelectFilter = viewModel::setHistoryFilter,
                            contentPadding = contentPadding,
                        )
                        AppTab.PROFILE -> ProfileScreen(
                            uiState = uiState,
                            onOpenSheet = viewModel::openProfileSheet,
                            onManualSync = { viewModel.syncNow(silent = false) },
                            onSignOut = viewModel::signOut,
                            contentPadding = contentPadding,
                        )
                    }
                }

                if (!isExpanded) {
                    FloatingBottomNavBar(
                        activeTab = uiState.activeTab,
                        onSelectTab = viewModel::selectTab,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }

                ToastOverlay(
                    message = uiState.toastMessage,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (isExpanded) 24.dp else 84.dp),
                )
            }
        }
    }

    // --- Modal Bottom Sheets ---

    if (uiState.isCheckInSheetOpen) {
        CheckInSheet(
            nowMs = uiState.nowMs,
            onSelectStatus = { statusCode ->
                runWithOptionalLocation {
                    viewModel.performCheckIn(statusCode)
                }
            },
            onDismiss = { viewModel.setCheckInSheetOpen(false) },
        )
    }

    if (uiState.isCalendarSheetOpen) {
        CalendarViewSheet(
            selectedDateKey = uiState.selectedDateKey,
            todayKey = uiState.todayKey,
            entries = uiState.attendanceState.entries,
            onSelectDate = viewModel::openDayEditorFromCalendar,
            onDismiss = { viewModel.setCalendarSheetOpen(false) },
        )
    }

    if (uiState.isDayEditorOpen) {
        DayEditorSheet(
            dateKey = uiState.selectedDateKey,
            savedEntry = uiState.attendanceState.entries[uiState.selectedDateKey],
            publicHolidayKeys = uiState.publicHolidayKeys,
            recentNotes = recentNotes,
            onSave = { status, notes, duration, half, leaveReason ->
                viewModel.saveDayEditorChanges(
                    dateKey = uiState.selectedDateKey,
                    status = status,
                    notes = notes,
                    duration = duration,
                    half = half,
                    leaveReason = leaveReason,
                )
            },
            onClear = { viewModel.clearDay(uiState.selectedDateKey) },
            onClose = viewModel::closeDayEditor,
        )
    }

    if (uiState.isLeaveEntryOpen && uiState.selectedLeaveKey != null) {
        val leaveTitle = when (uiState.selectedLeaveKey) {
            "comp" -> "Comp Offs"
            "paid" -> "Paid Leave"
            "sick" -> "Sick Leave"
            else -> "Unpaid Leave"
        }
        LeaveEntrySheet(
            leaveTitle = leaveTitle,
            todayKey = uiState.todayKey,
            onApply = { dates, reason ->
                viewModel.applyLeaveEntry(uiState.selectedLeaveKey, dates, reason)
            },
            onDismiss = { viewModel.setLeaveEntryOpen(false) },
        )
    }

    val activeProfileSheet = uiState.activeProfileSheet
    if (activeProfileSheet != null && activeProfileSheet != ProfileSheet.ADMIN) {
        ProfileWorkspaceSheet(
            sheet = activeProfileSheet,
            uiState = uiState,
            onDismiss = { viewModel.openProfileSheet(null) },
            onUpdateOpeningBalances = viewModel::updateOpeningBalances,
            onAddHoliday = viewModel::addPublicHoliday,
            onRemoveHoliday = viewModel::removePublicHoliday,
            onExportCsv = {
                val (filename, content) = viewModel.exportCurrentMonthCsv()
                val shared = NativeDeviceHelper.shareTextFile(
                    context = context,
                    filename = filename,
                    content = content,
                    mimeType = "text/csv",
                    chooserTitle = "Attendance ${viewModel.exportMonthLabel()}",
                )
                viewModel.showToast(if (shared) "CSV ready to share" else "Export failed")
            },
            onExportJson = {
                val (filename, content) = viewModel.exportFullBackupJson()
                val shared = NativeDeviceHelper.shareTextFile(
                    context = context,
                    filename = filename,
                    content = content,
                    mimeType = "application/json",
                    chooserTitle = "Attendance JSON Backup",
                )
                viewModel.showToast(if (shared) "Backup ready to share" else "Backup failed")
            },
            onRequestRestoreJson = {
                restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onToggleBiometric = {
                if (!uiState.biometricInfo.available) {
                    viewModel.showToast("Enroll Fingerprint or Screen Lock in Android Settings first")
                } else if (uiState.biometricLockEnabled) {
                    verifyBiometricIfNeeded(
                        title = "Disable Biometric Lock",
                        description = "Verify with ${uiState.biometricInfo.label} to turn off check-in protection.",
                        forcePrompt = true,
                    ) {
                        viewModel.setBiometricLockEnabled(false)
                        viewModel.showToast("Biometric check-in lock turned off")
                    }
                } else {
                    verifyBiometricIfNeeded(
                        title = "Enable Biometric Lock",
                        description = "Confirm with ${uiState.biometricInfo.label} to protect attendance check-in.",
                        forcePrompt = true,
                    ) {
                        viewModel.setBiometricLockEnabled(true)
                        viewModel.showToast("${uiState.biometricInfo.label} check-in lock enabled")
                    }
                }
            },
            onTestBiometric = {
                verifyBiometricIfNeeded(
                    title = "Test Biometric Verification",
                    description = "Verify your identity with ${uiState.biometricInfo.label}.",
                    forcePrompt = true,
                ) {
                    viewModel.showToast("${uiState.biometricInfo.label} verified")
                }
            },
            onSelectAccentHue = viewModel::setAccentHue,
        )
    } else if (activeProfileSheet == ProfileSheet.ADMIN) {
        AdminPanelSheet(
            uiState = uiState,
            onAdminSignIn = viewModel::adminSignIn,
            onAdminSignOut = viewModel::adminSignOut,
            onUpdateUserEntry = viewModel::updateAdminUserEntry,
            onSaveUser = viewModel::saveAdminUser,
            onExportCsv = { filename, csv ->
                val ok = NativeDeviceHelper.shareTextFile(
                    context = context,
                    filename = filename,
                    content = csv,
                    mimeType = "text/csv",
                    chooserTitle = filename,
                )
                viewModel.showToast(if (ok) "CSV ready to share" else "Export failed")
            },
            onDismiss = { viewModel.openProfileSheet(null) },
        )
    }
}

@Composable
private fun AppTopHeader(
    uiState: AttendanceUiState,
    onToggleTheme: () -> Unit,
    onAvatarClick: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val kicker = when (uiState.activeTab) {
        AppTab.BALANCE -> "AVAILABLE DAYS"
        AppTab.HISTORY -> "YOUR REQUESTS"
        AppTab.PROFILE -> "ACCOUNT"
        AppTab.TODAY -> AttendanceCalculator.formatHeaderKickerDate(uiState.nowMs)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = kicker,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
            )
            when (uiState.activeTab) {
                AppTab.TODAY -> Text(
                    text = buildAnnotatedString {
                        append("Hello, ")
                        withStyle(
                            SpanStyle(
                                color = if (colors.isDark) colors.accent else Color(0xFF173023),
                                fontWeight = FontWeight.ExtraBold,
                            )
                        ) {
                            append(uiState.firstName)
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppTab.BALANCE -> Text(
                    text = "Leave balance",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text,
                )
                AppTab.HISTORY -> Text(
                    text = "Leave history",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text,
                )
                AppTab.PROFILE -> Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .size(44.dp)
                    .clickable { onToggleTheme() }
                    .testTag("theme_toggle_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (uiState.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (uiState.isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                        tint = colors.text,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            if (uiState.activeTab == AppTab.TODAY) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.accent,
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { onAvatarClick() }
                        .testTag("header_avatar_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (uiState.syncStatus == SyncStatus.SYNCING) {
                            Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = "Syncing",
                                tint = colors.accentInk,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = uiState.initials,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = colors.accentInk,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class NavBarItemSpec(
    val tab: AppTab,
    val label: String,
    val icon: ImageVector,
)

private val NAV_ITEMS = listOf(
    NavBarItemSpec(AppTab.TODAY, "Today", Icons.Rounded.CalendarToday),
    NavBarItemSpec(AppTab.BALANCE, "Balance", Icons.Rounded.Schedule),
    NavBarItemSpec(AppTab.HISTORY, "History", Icons.AutoMirrored.Rounded.FormatAlignLeft),
    NavBarItemSpec(AppTab.PROFILE, "Profile", Icons.Rounded.MoreHoriz),
)

@Composable
private fun FloatingBottomNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAttendanceColors.current
    val haptic = LocalHapticFeedback.current

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.navBg,
        border = BorderStroke(1.dp, colors.navBorder),
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .testTag("floating_bottom_nav"),
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NAV_ITEMS.forEach { item ->
                val selected = activeTab == item.tab
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) colors.navActiveBg else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(item.tab)
                        }
                        .testTag("nav_tab_${item.tab.id}"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) colors.navActiveText else colors.navText,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                letterSpacing = 0.sp,
                            ),
                            color = if (selected) colors.navActiveText else colors.navText,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToastOverlay(
    message: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAttendanceColors.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (colors.isDark) colors.accent else Color(0xFF173023),
            shadowElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .testTag("app_toast"),
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = if (colors.isDark) colors.accentInk else Color.White,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}
