package com.attendance.worklog.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.attendance.worklog.data.AdminUserRow
import com.attendance.worklog.data.AppTab
import com.attendance.worklog.data.AttendanceCalculator
import com.attendance.worklog.data.AttendanceEntry
import com.attendance.worklog.data.AttendanceRepository
import com.attendance.worklog.data.AttendanceState
import com.attendance.worklog.data.AuthSession
import com.attendance.worklog.data.LocationPin
import com.attendance.worklog.data.MONTH_NAMES_FULL
import com.attendance.worklog.data.OpeningBalances
import com.attendance.worklog.data.STATUS_MAP
import com.attendance.worklog.data.SyncStatus
import com.attendance.worklog.util.BiometricDeviceInfo
import com.attendance.worklog.util.NativeDeviceHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

enum class ProfileSheet {
    LOGGER,
    BALANCES,
    RULES,
    HOLIDAYS,
    BACKUP,
    BIOMETRIC,
    THEME,
    ADMIN,
}

data class AttendanceUiState(
    val nowMs: Long = System.currentTimeMillis(),
    val attendanceState: AttendanceState = AttendanceState(),
    val activeTab: AppTab = AppTab.TODAY,
    val selectedDateKey: String = AttendanceCalculator.todayDateKey(),
    val isDarkTheme: Boolean = false,
    val accentHue: Float? = null,
    val biometricLockEnabled: Boolean = true,
    val biometricInfo: BiometricDeviceInfo = BiometricDeviceInfo(false, "Fingerprint", "Checking..."),
    val isVerifyingBiometric: Boolean = false,
    val isLocating: Boolean = false,
    val isOnline: Boolean = true,
    val isSupabaseConfigured: Boolean = false,
    val authSession: AuthSession? = null,
    val authLoading: Boolean = false,
    val authSubmitting: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL,
    val lastSyncedAt: String? = null,
    val selectedLeaveKey: String? = null,
    val historyFilter: String = "ALL",
    val isCheckInSheetOpen: Boolean = false,
    val isCalendarSheetOpen: Boolean = false,
    val isDayEditorOpen: Boolean = false,
    val returnToCalendarAfterEdit: Boolean = false,
    val isLeaveEntryOpen: Boolean = false,
    val activeProfileSheet: ProfileSheet? = null,
    val toastMessage: String? = null,
    // Admin panel state
    val adminSession: AuthSession? = null,
    val adminUsers: List<AdminUserRow> = emptyList(),
    val adminLoading: Boolean = false,
    val adminError: String? = null,
) {
    val todayKey: String
        get() = AttendanceCalculator.todayDateKey(nowMs)

    val currentYear: Int
        get() = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.YEAR)

    val currentMonthIndex: Int
        get() = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.MONTH)

    val shouldRequireBiometric: Boolean
        get() = biometricLockEnabled && biometricInfo.available

    val displayName: String
        get() = authSession?.fullName?.takeIf { it.isNotBlank() }
            ?: authSession?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "there"

    val firstName: String
        get() = displayName.split(" ").firstOrNull().orEmpty().ifBlank { "there" }

    val initials: String
        get() = displayName.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifBlank { "U" }

    val publicHolidayKeys: Set<String>
        get() = attendanceState.entries
            .filterValues { it.status == "PH" }
            .keys
}

class AttendanceViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = AttendanceRepository(application)
    private val _uiState = MutableStateFlow(
        AttendanceUiState(
            isSupabaseConfigured = repo.isSupabaseConfigured,
            biometricInfo = NativeDeviceHelper.getBiometricInfo(application),
            authLoading = repo.isSupabaseConfigured,
            syncStatus = if (repo.isSupabaseConfigured) SyncStatus.LOADING else SyncStatus.LOCAL,
        )
    )
    val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null
    private var toastJob: Job? = null
    private var lastBiometricVerifiedAt: Long = 0L
    private var lastBiometricMethod: String? = null
    private var hydratedUserId: String? = null

    init {
        startClockTicker()
        observeNetwork()
        hydrateLocalPreferences()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                _uiState.update { it.copy(nowMs = System.currentTimeMillis()) }
            }
        }
    }

    private fun observeNetwork() {
        viewModelScope.launch {
            NativeDeviceHelper.observeOnlineStatus(getApplication()).collect { online ->
                _uiState.update { current ->
                    val nextSync = if (!online && current.authSession != null && current.isSupabaseConfigured) {
                        SyncStatus.OFFLINE
                    } else {
                        current.syncStatus
                    }
                    current.copy(isOnline = online, syncStatus = nextSync)
                }
                if (online && _uiState.value.syncStatus == SyncStatus.OFFLINE && _uiState.value.authSession != null) {
                    syncNow(silent = true)
                }
            }
        }
    }

    private fun hydrateLocalPreferences() {
        viewModelScope.launch {
            val snap = repo.prefsFlow.first()
            _uiState.update {
                it.copy(
                    attendanceState = snap.attendanceState,
                    isDarkTheme = snap.isDarkTheme,
                    accentHue = snap.accentHue,
                    biometricLockEnabled = snap.biometricLockEnabled,
                    activeTab = snap.activeTab,
                    authSession = snap.authSession,
                    lastSyncedAt = snap.lastSyncedAt,
                    authLoading = false,
                    syncStatus = if (repo.isSupabaseConfigured && snap.authSession != null) {
                        SyncStatus.LOADING
                    } else {
                        SyncStatus.LOCAL
                    },
                )
            }
            if (repo.isSupabaseConfigured && snap.authSession != null) {
                hydrateRemoteAttendance(snap.authSession)
            }
        }
    }

    fun refreshDeviceState() {
        val bio = NativeDeviceHelper.getBiometricInfo(getApplication())
        _uiState.update { it.copy(nowMs = System.currentTimeMillis(), biometricInfo = bio) }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2_600L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    // --- Navigation & Modal State ---

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab, selectedLeaveKey = null) }
        viewModelScope.launch { repo.saveActiveTab(tab) }
    }

    fun toggleTheme() {
        val next = !_uiState.value.isDarkTheme
        _uiState.update { it.copy(isDarkTheme = next) }
        viewModelScope.launch { repo.saveDarkTheme(next) }
    }

    fun setAccentHue(hue: Float?) {
        _uiState.update { it.copy(accentHue = hue) }
        viewModelScope.launch { repo.saveAccentHue(hue) }
    }

    fun setHistoryFilter(filter: String) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun openLeaveDetail(leaveKey: String?) {
        _uiState.update { it.copy(selectedLeaveKey = leaveKey) }
    }

    fun setCheckInSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isCheckInSheetOpen = open) }
    }

    fun setCalendarSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isCalendarSheetOpen = open) }
    }

    fun openDayEditorFromStrip(dateKey: String) {
        _uiState.update {
            it.copy(
                selectedDateKey = dateKey,
                returnToCalendarAfterEdit = false,
                isDayEditorOpen = true,
            )
        }
    }

    fun openDayEditorFromCalendar(dateKey: String) {
        _uiState.update {
            it.copy(
                selectedDateKey = dateKey,
                returnToCalendarAfterEdit = true,
                isCalendarSheetOpen = false,
                isDayEditorOpen = true,
            )
        }
    }

    fun closeDayEditor() {
        _uiState.update {
            val reopenCal = it.returnToCalendarAfterEdit
            it.copy(
                isDayEditorOpen = false,
                returnToCalendarAfterEdit = false,
                isCalendarSheetOpen = reopenCal,
            )
        }
    }

    fun setLeaveEntryOpen(open: Boolean) {
        _uiState.update { it.copy(isLeaveEntryOpen = open) }
    }

    fun openProfileSheet(sheet: ProfileSheet?) {
        _uiState.update { it.copy(activeProfileSheet = sheet) }
        if (sheet == ProfileSheet.ADMIN) {
            val session = _uiState.value.adminSession ?: _uiState.value.authSession?.takeIf { it.isAdmin }
            if (session != null) {
                _uiState.update { it.copy(adminSession = session) }
                loadAdminUsers(session)
            }
        }
    }

    fun handleSystemBack(): Boolean {
        val s = _uiState.value
        return when {
            s.isCheckInSheetOpen -> {
                setCheckInSheetOpen(false); true
            }
            s.activeProfileSheet != null -> {
                openProfileSheet(null); true
            }
            s.isLeaveEntryOpen -> {
                setLeaveEntryOpen(false); true
            }
            s.isDayEditorOpen -> {
                closeDayEditor(); true
            }
            s.isCalendarSheetOpen -> {
                setCalendarSheetOpen(false); true
            }
            s.selectedLeaveKey != null -> {
                openLeaveDetail(null); true
            }
            s.activeTab != AppTab.TODAY -> {
                selectTab(AppTab.TODAY); true
            }
            else -> false
        }
    }

    // --- Biometric & Check-In / Check-Out ---

    fun setVerifyingBiometric(verifying: Boolean) {
        _uiState.update { it.copy(isVerifyingBiometric = verifying) }
    }

    fun recordBiometricVerified(method: String?) {
        lastBiometricVerifiedAt = System.currentTimeMillis()
        lastBiometricMethod = method
    }

    fun hasFreshBiometricStamp(): Boolean {
        return (System.currentTimeMillis() - lastBiometricVerifiedAt) <= 45_000L && !lastBiometricMethod.isNullOrBlank()
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        _uiState.update { it.copy(biometricLockEnabled = enabled) }
        viewModelScope.launch { repo.saveBiometricLock(enabled) }
    }

    fun performCheckIn(statusCode: String) {
        val todayKey = _uiState.value.todayKey
        val existing = _uiState.value.attendanceState.entries[todayKey]
        if (!existing?.checkInTime.isNullOrBlank()) return

        val verifiedMethod = if (_uiState.value.shouldRequireBiometric && hasFreshBiometricStamp()) {
            val m = lastBiometricMethod
            lastBiometricVerifiedAt = 0L
            lastBiometricMethod = null
            m
        } else null

        viewModelScope.launch {
            _uiState.update { it.copy(isLocating = true) }
            val nowTime = AttendanceCalculator.formatClockTime(System.currentTimeMillis())
            val pin: LocationPin? = NativeDeviceHelper.getCurrentLocation(getApplication())
            val autoComp = AttendanceCalculator.getAutoCompOffPatch(todayKey, statusCode, existing)

            mutateEntry(todayKey) { cur ->
                cur.copy(
                    status = statusCode,
                    sick = null,
                    comp = autoComp?.comp,
                    paid = null,
                    notes = autoComp?.notes ?: cur.notes,
                    checkInTime = nowTime,
                    checkInLocation = pin,
                    biometricVerified = verifiedMethod != null,
                    biometricMethod = verifiedMethod,
                )
            }
            _uiState.update { it.copy(isLocating = false) }
            val msg = when {
                autoComp != null -> "Checked in ($statusCode) — +1.0 Comp-Off added"
                verifiedMethod != null && pin != null -> "Checked in ($statusCode) · $verifiedMethod & GPS"
                pin != null -> "Checked in ($statusCode) with GPS pin"
                else -> "Checked in ($statusCode)"
            }
            showToast(msg)
        }
    }

    fun performCheckOut() {
        val todayKey = _uiState.value.todayKey
        val existing = _uiState.value.attendanceState.entries[todayKey]
        if (!existing?.checkOutTime.isNullOrBlank() || _uiState.value.isLocating) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLocating = true) }
            val nowTime = AttendanceCalculator.formatClockTime(System.currentTimeMillis())
            val pin = NativeDeviceHelper.getCurrentLocation(getApplication())
            mutateEntry(todayKey) { cur ->
                cur.copy(
                    checkOutTime = nowTime,
                    checkOutLocation = pin,
                )
            }
            _uiState.update { it.copy(isLocating = false) }
            showToast(if (pin != null) "Checked out with GPS pin" else "Checked out")
        }
    }

    // --- Day Editor & Leave Entry ---

    fun saveDayEditorChanges(
        dateKey: String,
        status: String,
        notes: String,
        duration: String,
        half: String,
        leaveReason: String,
    ): Boolean {
        val todayKey = _uiState.value.todayKey
        val entries = _uiState.value.attendanceState.entries
        val existing = entries[dateKey]

        if (status == "P") {
            if (dateKey > todayKey) {
                showToast("Cannot mark Present for future dates")
                return false
            }
            if (dateKey == todayKey && existing?.checkInTime.isNullOrBlank()) {
                showToast("Use Check in button for today")
                return false
            }
        }

        if (status == "SL") {
            var streak = 1
            var step = -1
            while (entries[AttendanceCalculator.addDays(dateKey, step)]?.status == "SL") {
                streak++
                step--
            }
            step = 1
            while (entries[AttendanceCalculator.addDays(dateKey, step)]?.status == "SL") {
                streak++
                step++
            }
            if (streak > 3) {
                showToast("Sick Leave can be added for max 3 consecutive days")
                return false
            }
        }

        val isLeave = status in setOf("SL", "PL", "CO")
        val opt = STATUS_MAP[status]
        val multiplier = if (isLeave && duration == "half-day") 0.5 else 1.0
        val autoComp = if (status.isNotBlank()) AttendanceCalculator.getAutoCompOffPatch(dateKey, status, existing) else null

        mutateEntry(dateKey) { cur ->
            cur.copy(
                status = status,
                sick = opt?.defaultSick?.times(multiplier),
                comp = autoComp?.comp ?: opt?.defaultComp?.times(multiplier),
                paid = opt?.defaultPaid?.times(multiplier),
                notes = if (isLeave) cur.notes else (notes.trim().ifBlank { autoComp?.notes.orEmpty() }),
                duration = if (isLeave) duration else null,
                half = if (isLeave && duration == "half-day") half else null,
                leaveReason = if (isLeave) leaveReason.trim().ifBlank { null } else null,
            )
        }
        if (autoComp != null) {
            showToast("+1.0 Comp-Off added automatically")
        }
        closeDayEditor()
        return true
    }

    fun clearDay(dateKey: String) {
        mutateState { prev ->
            prev.copy(entries = prev.entries - dateKey)
        }
        closeDayEditor()
    }

    fun applyLeaveEntry(leaveKey: String, dates: List<String>, reason: String) {
        val codeMap = mapOf(
            "sick" to "SL",
            "paid" to "PL",
            "comp" to "CO",
            "unpaid" to "A",
            "lop" to "A",
        )
        val statusCode = codeMap[leaveKey] ?: "SL"
        val opt = STATUS_MAP[statusCode] ?: return
        val trimmedReason = reason.trim().ifBlank { null }

        if (statusCode == "SL" && dates.size > 3) {
            showToast("Sick Leave can be added for max 3 consecutive days")
            return
        }

        mutateState { prev ->
            val updated = prev.entries.toMutableMap()
            dates.forEach { dk ->
                val cur = updated[dk] ?: AttendanceEntry()
                updated[dk] = cur.copy(
                    status = statusCode,
                    sick = opt.defaultSick,
                    comp = opt.defaultComp,
                    paid = opt.defaultPaid,
                    duration = "full-day",
                    half = null,
                    leaveReason = trimmedReason,
                )
            }
            prev.copy(entries = updated)
        }
        showToast("Logged ${dates.size} ${if (dates.size == 1) "day" else "days"} of ${opt.label}")
    }

    // --- Opening Balances & Holidays ---

    fun updateOpeningBalances(sick: Double, comp: Double, paid: Double) {
        mutateState { prev ->
            prev.copy(openingBalances = OpeningBalances(sick = sick, comp = comp, paid = paid))
        }
    }

    fun addPublicHoliday(dateKey: String, name: String) {
        if (dateKey.isBlank()) return
        mutateEntry(dateKey) {
            AttendanceEntry(
                status = "PH",
                notes = name.trim().ifBlank { "Public Holiday" },
            )
        }
        showToast("Public holiday added")
    }

    fun removePublicHoliday(dateKey: String) {
        mutateState { prev ->
            prev.copy(entries = prev.entries - dateKey)
        }
        showToast("Public holiday removed")
    }

    // --- Export / Backup / Restore ---

    fun exportCurrentMonthCsv(): Pair<String, String> {
        val s = _uiState.value
        val year = s.currentYear
        val month = s.currentMonthIndex
        val csv = AttendanceCalculator.exportMonthCsv(s.attendanceState.entries, year, month)
        val filename = String.format(Locale.US, "attendance-%04d-%02d.csv", year, month + 1)
        return filename to csv
    }

    fun exportFullBackupJson(): Pair<String, String> {
        val s = _uiState.value
        val jsonContent = repo.encodeStateJson(s.attendanceState)
        val filename = "attendance-backup-${s.todayKey}.json"
        return filename to jsonContent
    }

    fun restoreFromJson(rawJson: String) {
        repo.decodeStateJson(rawJson).onSuccess { restored ->
            mutateState { restored }
            showToast("Backup restored!")
            openProfileSheet(null)
        }.onFailure {
            showToast("Invalid backup file")
        }
    }

    fun exportMonthLabel(): String {
        val s = _uiState.value
        return "${MONTH_NAMES_FULL[s.currentMonthIndex]} ${s.currentYear}"
    }

    // --- Auth & Supabase Cloud Sync ---

    fun signInWithMpin(username: String, mpin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authSubmitting = true) }
            repo.signInWithUsername(username, mpin)
                .onSuccess { session ->
                    _uiState.update { it.copy(authSession = session, authSubmitting = false) }
                    hydrateRemoteAttendance(session)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authSubmitting = false) }
                    showToast(err.message ?: "Authentication failed")
                }
        }
    }

    fun signUpWithMpin(username: String, email: String, mpin: String, onNeedsEmailConfirm: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(authSubmitting = true) }
            repo.signUpWithEmail(email, mpin, username)
                .onSuccess { session ->
                    if (session != null) {
                        _uiState.update { it.copy(authSession = session, authSubmitting = false) }
                        showToast("Account created")
                        hydrateRemoteAttendance(session)
                    } else {
                        _uiState.update { it.copy(authSubmitting = false) }
                        showToast("Check your email to confirm, then sign in")
                        onNeedsEmailConfirm()
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authSubmitting = false) }
                    showToast(err.message ?: "Sign up failed")
                }
        }
    }

    fun signOut() {
        val session = _uiState.value.authSession
        viewModelScope.launch {
            repo.signOut(session)
            hydratedUserId = null
            _uiState.update {
                it.copy(
                    authSession = null,
                    adminSession = null,
                    lastSyncedAt = null,
                    syncStatus = SyncStatus.LOCAL,
                    attendanceState = if (repo.isSupabaseConfigured) AttendanceState() else it.attendanceState,
                )
            }
            if (repo.isSupabaseConfigured) {
                repo.saveAttendanceState(AttendanceState())
            }
            showToast("Signed out")
        }
    }

    private fun hydrateRemoteAttendance(session: AuthSession) {
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.LOADING) }
            repo.loadUserAttendance(session)
                .onSuccess { pair ->
                    hydratedUserId = session.userId
                    if (pair != null) {
                        val (remoteState, updatedAt) = pair
                        _uiState.update {
                            it.copy(
                                attendanceState = remoteState,
                                lastSyncedAt = updatedAt,
                                syncStatus = SyncStatus.SYNCED,
                            )
                        }
                        repo.saveAttendanceState(remoteState)
                        repo.saveLastSyncedAt(updatedAt)
                    } else {
                        val local = _uiState.value.attendanceState
                        if (local.entries.isNotEmpty()) {
                            syncNow(silent = true)
                        } else {
                            _uiState.update { it.copy(syncStatus = SyncStatus.SYNCED) }
                        }
                    }
                }
                .onFailure {
                    hydratedUserId = session.userId
                    val status = if (!_uiState.value.isOnline) SyncStatus.OFFLINE else SyncStatus.ERROR
                    _uiState.update { it.copy(syncStatus = status) }
                    showToast("Using offline data")
                }
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (!repo.isSupabaseConfigured) {
            if (!silent) showToast("Configure VITE_SUPABASE_URL & VITE_SUPABASE_ANON_KEY in Secrets to sync")
            return
        }
        val session = _uiState.value.authSession
        if (session == null) {
            if (!silent) showToast("Sign in to sync with Supabase")
            return
        }
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(syncStatus = SyncStatus.OFFLINE) }
            if (!silent) showToast("Offline · Will sync when reconnected")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.SYNCING) }
            repo.saveUserAttendance(
                targetUserId = session.userId,
                accessToken = session.accessToken,
                state = _uiState.value.attendanceState,
                fullName = session.fullName.ifBlank { session.email },
            ).onSuccess { updatedAt ->
                repo.saveLastSyncedAt(updatedAt)
                _uiState.update { it.copy(syncStatus = SyncStatus.SYNCED, lastSyncedAt = updatedAt) }
                if (!silent) showToast("Synced with Supabase")
            }.onFailure {
                val st = if (!_uiState.value.isOnline) SyncStatus.OFFLINE else SyncStatus.ERROR
                _uiState.update { it.copy(syncStatus = st) }
                if (!silent) showToast("Sync failed — check connection")
            }
        }
    }

    // --- Admin Panel ---

    fun adminSignIn(username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(adminLoading = true, adminError = null) }
            repo.signInAdminWithPassword(username, password)
                .onSuccess { session ->
                    _uiState.update { it.copy(adminSession = session, adminLoading = false) }
                    loadAdminUsers(session)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(adminLoading = false, adminError = err.message ?: "Invalid credentials") }
                }
        }
    }

    fun loadAdminUsers(session: AuthSession) {
        viewModelScope.launch {
            _uiState.update { it.copy(adminLoading = true, adminError = null) }
            repo.loadAllUsersAttendance(session.accessToken)
                .onSuccess { rows ->
                    _uiState.update { it.copy(adminUsers = rows, adminLoading = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(adminLoading = false, adminError = err.message) }
                    showToast(err.message ?: "Failed to load users")
                }
        }
    }

    fun updateAdminUserEntry(userId: String, dateKey: String, patch: (AttendanceEntry) -> AttendanceEntry) {
        _uiState.update { s ->
            val updatedList = s.adminUsers.map { u ->
                if (u.userId != userId) u
                else {
                    val cur = u.entries[dateKey] ?: AttendanceEntry()
                    u.copy(entries = u.entries + (dateKey to patch(cur)))
                }
            }
            s.copy(adminUsers = updatedList)
        }
    }

    fun saveAdminUser(userId: String) {
        val session = _uiState.value.adminSession ?: return
        val user = _uiState.value.adminUsers.firstOrNull { it.userId == userId } ?: return
        viewModelScope.launch {
            repo.saveUserAttendance(
                targetUserId = user.userId,
                accessToken = session.accessToken,
                state = AttendanceState(user.entries, user.openingBalances),
                fullName = user.fullName,
            ).onSuccess {
                showToast("Saved changes to Supabase")
            }.onFailure { err ->
                showToast(err.message ?: "Save failed")
            }
        }
    }

    fun adminSignOut() {
        _uiState.update { it.copy(adminSession = null, adminUsers = emptyList(), adminError = null) }
    }

    // --- Internal State Mutation ---

    private fun mutateEntry(dateKey: String, transform: (AttendanceEntry) -> AttendanceEntry) {
        mutateState { prev ->
            val current = prev.entries[dateKey] ?: AttendanceEntry()
            val next = transform(current)
            val nextEntries = prev.entries.toMutableMap()
            if (next.isEffectivelyEmpty()) {
                nextEntries.remove(dateKey)
            } else {
                nextEntries[dateKey] = next
            }
            prev.copy(entries = nextEntries)
        }
    }

    private fun mutateState(transform: (AttendanceState) -> AttendanceState) {
        val updated = transform(_uiState.value.attendanceState)
        _uiState.update { it.copy(attendanceState = updated) }
        viewModelScope.launch {
            repo.saveAttendanceState(updated)
        }
        val session = _uiState.value.authSession
        if (repo.isSupabaseConfigured && session != null && hydratedUserId == session.userId) {
            syncJob?.cancel()
            syncJob = viewModelScope.launch {
                delay(400L)
                syncNow(silent = true)
            }
        }
    }
}
