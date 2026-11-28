package com.attendance.worklog.data

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Handles legacy/web JSON payloads where numeric fields (sick, comp, paid)
 * may be encoded as numbers (-1.0), numeric strings ("-1"), empty strings (""), or null.
 */
object LenientNullableDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LenientNullableDouble", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) {
            encoder.encodeString("")
        } else {
            encoder.encodeDouble(value)
        }
    }

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder
        if (jsonDecoder != null) {
            val element = jsonDecoder.decodeJsonElement()
            if (element is JsonNull) return null
            if (element is JsonPrimitive) {
                element.doubleOrNull?.let { return it }
                val raw = element.content.trim()
                if (raw.isEmpty()) return null
                return raw.toDoubleOrNull()
            }
            return null
        }
        val text = decoder.decodeString().trim()
        return if (text.isEmpty()) null else text.toDoubleOrNull()
    }
}

@Serializable
data class LocationPin(
    val lat: Double,
    val lng: Double,
)

@Serializable
data class AttendanceEntry(
    val status: String = "",
    @Serializable(with = LenientNullableDoubleSerializer::class)
    val sick: Double? = null,
    @Serializable(with = LenientNullableDoubleSerializer::class)
    val comp: Double? = null,
    @Serializable(with = LenientNullableDoubleSerializer::class)
    val paid: Double? = null,
    val notes: String = "",
    val duration: String? = null, // "full-day" | "half-day"
    val half: String? = null, // "first" | "second"
    val leaveReason: String? = null,
    val attachmentName: String? = null,
    val checkInTime: String? = null,
    val checkOutTime: String? = null,
    val checkInLocation: LocationPin? = null,
    val checkOutLocation: LocationPin? = null,
    val biometricVerified: Boolean? = null,
    val biometricMethod: String? = null,
) {
    fun isEffectivelyEmpty(): Boolean {
        return status.isBlank() &&
            sick == null &&
            comp == null &&
            paid == null &&
            notes.isBlank() &&
            leaveReason.isNullOrBlank() &&
            checkInTime.isNullOrBlank() &&
            checkOutTime.isNullOrBlank()
    }
}

@Serializable
data class OpeningBalances(
    val sick: Double = 0.0,
    val comp: Double = 0.0,
    val paid: Double = 0.0,
)

@Serializable
data class AttendanceState(
    val entries: Map<String, AttendanceEntry> = emptyMap(),
    val openingBalances: OpeningBalances = OpeningBalances(),
)

@Serializable
data class AuthSession(
    val userId: String,
    val email: String,
    val fullName: String,
    val accessToken: String,
    val refreshToken: String = "",
    val isAdmin: Boolean = false,
)

data class AdminUserRow(
    val userId: String,
    val fullName: String,
    val entries: Map<String, AttendanceEntry>,
    val openingBalances: OpeningBalances,
    val updatedAt: String?,
)

enum class AppTab(val id: String) {
    TODAY("logs"),
    BALANCE("balances"),
    HISTORY("history"),
    PROFILE("more"),
}

enum class SyncStatus {
    LOCAL,
    LOADING,
    SYNCING,
    SYNCED,
    OFFLINE,
    ERROR,
}

data class StatusOption(
    val code: String,
    val label: String,
    val short: String,
    val bgColor: Color,
    val textColor: Color,
    val borderColor: Color,
    val defaultSick: Double? = null,
    val defaultComp: Double? = null,
    val defaultPaid: Double? = null,
    val tone: String = "green",
)

val STATUS_OPTIONS: List<StatusOption> = listOf(
    StatusOption("P", "Present", "P", Color(0xFF052E16), Color(0xFF4ADE80), Color(0xFF16A34A), tone = "green"),
    StatusOption("OD", "On Duty", "OD", Color(0xFF052E16), Color(0xFF4ADE80), Color(0xFF16A34A), tone = "green"),
    StatusOption("WOH", "Worked on Holiday", "WOH", Color(0xFF022C22), Color(0xFF10B981), Color(0xFF047857), defaultComp = 1.0, tone = "green"),
    StatusOption("CO", "Compensation Off", "CO", Color(0xFF431407), Color(0xFFFB923C), Color(0xFFC2410C), defaultComp = -1.0, tone = "orange"),
    StatusOption("W-OFF", "Week Off", "W-OFF", Color(0xFF1E293B), Color(0xFF94A3B8), Color(0xFF475569), tone = "slate"),
    StatusOption("PH", "Public Holiday", "PH", Color(0xFF172554), Color(0xFF60A5FA), Color(0xFF2563EB), tone = "blue"),
    StatusOption("SL", "Sick Leave", "SL", Color(0xFF431407), Color(0xFFFB923C), Color(0xFFC2410C), defaultSick = -1.0, tone = "orange"),
    StatusOption("PL", "Paid Leave", "PL", Color(0xFF431407), Color(0xFFFB923C), Color(0xFFC2410C), defaultPaid = -1.0, tone = "orange"),
    StatusOption("A", "Absent / Unpaid", "A", Color(0xFF450A0A), Color(0xFFF87171), Color(0xFFDC2626), tone = "red"),
)

val STATUS_MAP: Map<String, StatusOption> = STATUS_OPTIONS.associateBy { it.code }

val MONTH_NAMES_SHORT = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
val MONTH_NAMES_FULL = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)
private val DAY_NAMES = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

data class MonthDay(
    val dateKey: String,
    val day: Int,
    val dayName: String,
    val dayShort: String,
    val isWeekOff: Boolean,
    val formattedDate: String,
)

data class MonthTotals(
    val sick: Double,
    val comp: Double,
    val paid: Double,
    val presentDays: Int,
    val wohDays: Int,
    val coDays: Int,
    val phDays: Int,
)

data class TillDateTotals(
    val sick: Double,
    val comp: Double,
    val paid: Double,
)

data class WeeklyWorkStats(
    val hours: Double,
    val remaining: Double,
    val progress: Float,
    val trend: Double,
)

data class LeaveTransaction(
    val dateKey: String,
    val delta: Double,
    val notes: String,
    val status: String,
)

data class LeaveStatItem(
    val key: String,
    val code: String,
    val title: String,
    val available: Double?, // null means unlimited (∞)
    val consumed: Double,
    val accrued: Double,
    val quota: Int?, // null means unlimited (∞)
    val transactions: List<LeaveTransaction>,
)

data class AutoCompPatch(
    val comp: Double,
    val notes: String,
)

object AttendanceCalculator {

    fun toDateKey(year: Int, monthIndex: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, monthIndex + 1, day)
    }

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return toDateKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
    }

    fun parseDateKey(dateKey: String): Calendar? {
        val parts = dateKey.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
    }

    fun addDays(dateKey: String, deltaDays: Int): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return toDateKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
    }

    fun expandRange(startKey: String, endKey: String): List<String> {
        val (a, b) = if (startKey <= endKey) startKey to endKey else endKey to startKey
        val cur = parseDateKey(a) ?: return emptyList()
        val end = parseDateKey(b) ?: return emptyList()
        val result = mutableListOf<String>()
        var guard = 0
        while (!cur.after(end) && guard < 366) {
            result.add(toDateKey(cur.get(Calendar.YEAR), cur.get(Calendar.MONTH), cur.get(Calendar.DAY_OF_MONTH)))
            cur.add(Calendar.DAY_OF_MONTH, 1)
            guard++
        }
        return result
    }

    fun formatDisplayDate(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH)
        val y = cal.get(Calendar.YEAR) % 100
        val dowIndex = cal.get(Calendar.DAY_OF_WEEK) - 1
        val dayShort = DAY_NAMES.getOrElse(dowIndex) { "Day" }.take(3)
        return String.format(Locale.US, "%02d-%s-%02d [%s]", d, MONTH_NAMES_SHORT[m], y, dayShort)
    }

    fun formatLongHeadingDate(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("EEEE, MMMM d", Locale.US).format(cal.time)
    }

    fun formatShortDate(dateKey: String?): String {
        if (dateKey.isNullOrBlank()) return "--"
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(cal.time)
    }

    fun formatLoggerDate(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(cal.time)
    }

    fun formatHeaderKickerDate(nowMs: Long): String {
        return SimpleDateFormat("EEEE, dd MMM", Locale.UK).format(Date(nowMs)).uppercase(Locale.US)
    }

    fun formatClockTime(nowMs: Long): String {
        return SimpleDateFormat("hh:mm a", Locale.US).format(Date(nowMs))
    }

    fun isFixedWeekOff(year: Int, monthIndex: Int, day: Int): Boolean {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthIndex, day)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (dow == Calendar.SUNDAY) return true
        if (dow == Calendar.SATURDAY) {
            val weekOfMonth = ceil(day / 7.0).toInt()
            return weekOfMonth == 1 || weekOfMonth == 3
        }
        return false
    }

    fun isFixedWeekOffDate(dateKey: String): Boolean {
        val cal = parseDateKey(dateKey) ?: return false
        return isFixedWeekOff(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun getAutoCompOffPatch(dateKey: String, statusCode: String, currentEntry: AttendanceEntry?): AutoCompPatch? {
        if (statusCode != "WOH") return null
        val isWeekOff = isFixedWeekOffDate(dateKey)
        val isPublicHoliday = currentEntry?.status == "PH"
        if (!isWeekOff && !isPublicHoliday) return null

        val displayDate = formatDisplayDate(dateKey)
        val reason = if (isPublicHoliday) {
            val existingNotes = currentEntry?.notes.orEmpty().trim()
            val holidayName = if (existingNotes.isNotEmpty() && existingNotes != "Public Holiday") ": $existingNotes" else ""
            "Worked on $displayDate (Public Holiday$holidayName)"
        } else {
            "Worked on $displayDate (Week-Off)"
        }
        return AutoCompPatch(comp = 1.0, notes = reason)
    }

    fun getMonthDays(year: Int, monthIndex: Int): List<MonthDay> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthIndex, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val result = ArrayList<MonthDay>(daysInMonth)
        for (day in 1..daysInMonth) {
            cal.set(year, monthIndex, day)
            val dowIdx = cal.get(Calendar.DAY_OF_WEEK) - 1
            val isWeekOff = isFixedWeekOff(year, monthIndex, day)
            val dayName = DAY_NAMES[dowIdx]
            result.add(
                MonthDay(
                    dateKey = toDateKey(year, monthIndex, day),
                    day = day,
                    dayName = dayName,
                    dayShort = dayName.take(3),
                    isWeekOff = isWeekOff,
                    formattedDate = String.format(Locale.US, "%02d-%s-%04d", day, MONTH_NAMES_SHORT[monthIndex], year),
                )
            )
        }
        return result
    }

    fun leadingEmptyCellsMondayStart(year: Int, monthIndex: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthIndex, 1)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2, ..., Sat=7
        return if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
    }

    fun mondayOfWeek(dateKey: String): Calendar {
        val cal = parseDateKey(dateKey) ?: Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
        val diffFromMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        cal.add(Calendar.DAY_OF_MONTH, -diffFromMonday)
        return cal
    }

    fun parseTimeToMillis(timeStr: String?, dateKey: String): Long? {
        if (timeStr.isNullOrBlank()) return null
        val cal = parseDateKey(dateKey) ?: return null
        val regex = Regex("^(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*(AM|PM)?$", RegexOption.IGNORE_CASE)
        val match = regex.matchEntire(timeStr.trim()) ?: return null
        var hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].toIntOrNull() ?: return null
        val seconds = match.groupValues[3].toIntOrNull() ?: 0
        val meridiem = match.groupValues[4].uppercase(Locale.US)
        if (meridiem == "PM" && hours < 12) hours += 12
        if (meridiem == "AM" && hours == 12) hours = 0
        cal.set(Calendar.HOUR_OF_DAY, hours)
        cal.set(Calendar.MINUTE, minutes)
        cal.set(Calendar.SECOND, seconds)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun formatElapsed(ms: Long): String {
        val totalSec = max(0L, ms / 1000L)
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    }

    fun formatNum(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }

    fun calculateMonthTotals(entries: Map<String, AttendanceEntry>, year: Int, monthIndex: Int): MonthTotals {
        val prefix = String.format(Locale.US, "%04d-%02d-", year, monthIndex + 1)
        var sick = 0.0
        var comp = 0.0
        var paid = 0.0
        var presentDays = 0
        var wohDays = 0
        var coDays = 0
        var phDays = 0

        entries.forEach { (key, entry) ->
            if (!key.startsWith(prefix)) return@forEach
            sick += entry.sick ?: 0.0
            comp += entry.comp ?: 0.0
            paid += entry.paid ?: 0.0
            when (entry.status) {
                "P", "OD" -> presentDays++
                "WOH" -> wohDays++
                "CO" -> coDays++
                "PH" -> phDays++
            }
        }
        return MonthTotals(sick, comp, paid, presentDays, wohDays, coDays, phDays)
    }

    fun calculateTillDateTotals(
        entries: Map<String, AttendanceEntry>,
        openingBalances: OpeningBalances,
        upToYear: Int,
        upToMonthIndex: Int,
    ): TillDateTotals {
        val endPrefix = String.format(Locale.US, "%04d-%02d-31", upToYear, upToMonthIndex + 1)
        val monthlyCredits = (upToMonthIndex + 1).toDouble()
        var sick = openingBalances.sick + monthlyCredits
        var comp = openingBalances.comp
        var paid = openingBalances.paid + monthlyCredits

        entries.forEach { (key, entry) ->
            if (key > endPrefix) return@forEach
            sick += entry.sick ?: 0.0
            comp += entry.comp ?: 0.0
            paid += entry.paid ?: 0.0
        }
        return TillDateTotals(sick = sick, comp = comp, paid = paid)
    }

    fun calculateWeeklyWork(
        entries: Map<String, AttendanceEntry>,
        todayKey: String,
        nowMs: Long,
    ): WeeklyWorkStats {
        val weekStart = mondayOfWeek(todayKey)

        fun totalForWeek(start: Calendar): Double {
            var minutes = 0.0
            val cursor = start.clone() as Calendar
            for (offset in 0 until 7) {
                val dk = toDateKey(
                    cursor.get(Calendar.YEAR),
                    cursor.get(Calendar.MONTH),
                    cursor.get(Calendar.DAY_OF_MONTH),
                )
                val entry = entries[dk]
                if (entry != null) {
                    if (!entry.checkInTime.isNullOrBlank() && !entry.checkOutTime.isNullOrBlank()) {
                        val inMs = parseTimeToMillis(entry.checkInTime, dk)
                        val outMs = parseTimeToMillis(entry.checkOutTime, dk)
                        if (inMs != null && outMs != null && outMs > inMs) {
                            minutes += (outMs - inMs) / 60_000.0
                        }
                    } else if (!entry.checkInTime.isNullOrBlank() && entry.checkOutTime.isNullOrBlank() && dk == todayKey) {
                        val inMs = parseTimeToMillis(entry.checkInTime, dk)
                        if (inMs != null && nowMs > inMs) {
                            minutes += (nowMs - inMs) / 60_000.0
                        }
                    } else if (entry.status == "WOH" || entry.status == "OD") {
                        minutes += 9 * 60.0
                    }
                }
                cursor.add(Calendar.DAY_OF_MONTH, 1)
            }
            return minutes / 60.0
        }

        val hours = totalForWeek(weekStart)
        val prevWeekStart = (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -7) }
        val prevHours = totalForWeek(prevWeekStart)
        val trend = if (prevHours > 0.0) ((hours - prevHours) / prevHours) * 100.0 else 0.0

        return WeeklyWorkStats(
            hours = hours,
            remaining = max(0.0, 40.0 - hours),
            progress = min(1f, (hours / 40.0).toFloat()),
            trend = trend,
        )
    }

    fun calculateLeaveStats(
        entries: Map<String, AttendanceEntry>,
        openingBalances: OpeningBalances,
        year: Int,
        monthIndex: Int,
    ): List<LeaveStatItem> {
        val sorted = entries.entries.sortedByDescending { it.key }
        val tillDate = calculateTillDateTotals(entries, openingBalances, year, monthIndex)

        fun collect(
            fieldSelector: (AttendanceEntry) -> Double?,
            statusFilter: String? = null,
        ): Triple<Double, Double, List<LeaveTransaction>> {
            var consumed = 0.0
            var accrued = 0.0
            val txs = mutableListOf<LeaveTransaction>()
            for ((dateKey, e) in sorted) {
                val v = fieldSelector(e) ?: 0.0
                if (v < 0.0) consumed += abs(v)
                if (v > 0.0) accrued += v
                if (v != 0.0 || (statusFilter != null && e.status == statusFilter)) {
                    val delta = when {
                        v != 0.0 -> v
                        statusFilter == "A" -> -1.0
                        else -> 0.0
                    }
                    val noteText = e.leaveReason?.takeIf { it.isNotBlank() }
                        ?: e.notes.takeIf { it.isNotBlank() }
                        ?: STATUS_MAP[e.status]?.label
                        ?: e.status
                    txs.add(LeaveTransaction(dateKey, delta, noteText, e.status))
                }
            }
            return Triple(consumed, accrued, txs)
        }

        val (compConsumed, compAccrued, compTxs) = collect({ it.comp })
        val (paidConsumed, _, paidTxs) = collect({ it.paid })
        val (sickConsumed, _, sickTxs) = collect({ it.sick })
        val (unpaidConsumed, _, unpaidTxs) = collect({ null }, statusFilter = "A")

        val quarterlyAccrued = ((monthIndex / 3) + 1) * 3.0

        return listOf(
            LeaveStatItem(
                key = "comp",
                code = "CO",
                title = "Comp Offs",
                available = tillDate.comp,
                consumed = compConsumed,
                accrued = compAccrued,
                quota = 0,
                transactions = compTxs,
            ),
            LeaveStatItem(
                key = "paid",
                code = "PL",
                title = "Paid Leave",
                available = max(0.0, quarterlyAccrued + openingBalances.paid - paidConsumed),
                consumed = paidConsumed,
                accrued = quarterlyAccrued,
                quota = 12,
                transactions = paidTxs,
            ),
            LeaveStatItem(
                key = "sick",
                code = "SL",
                title = "Sick Leave",
                available = max(0.0, quarterlyAccrued + openingBalances.sick - sickConsumed),
                consumed = sickConsumed,
                accrued = quarterlyAccrued,
                quota = 12,
                transactions = sickTxs,
            ),
            LeaveStatItem(
                key = "unpaid",
                code = "A",
                title = "Unpaid Leave",
                available = null,
                consumed = unpaidConsumed,
                accrued = 0.0,
                quota = null,
                transactions = unpaidTxs,
            ),
        )
    }

    fun exportMonthCsv(entries: Map<String, AttendanceEntry>, year: Int, monthIndex: Int): String {
        val days = getMonthDays(year, monthIndex)
        val sb = StringBuilder()
        sb.appendLine("Date,Day,Status,Sick,Comp,Paid,Notes")
        for (d in days) {
            val e = entries[d.dateKey]
            val status = e?.status?.ifBlank { null } ?: if (d.isWeekOff) "W-OFF" else ""
            val notes = (e?.notes ?: e?.leaveReason ?: "").replace("\"", "\"\"")
            sb.appendLine(
                listOf(
                    d.formattedDate,
                    d.dayName,
                    status,
                    e?.sick?.let { formatNum(it) } ?: "",
                    e?.comp?.let { formatNum(it) } ?: "",
                    e?.paid?.let { formatNum(it) } ?: "",
                    "\"$notes\"",
                ).joinToString(",")
            )
        }
        val totals = calculateMonthTotals(entries, year, monthIndex)
        sb.appendLine(
            listOf(
                "${MONTH_NAMES_SHORT[monthIndex].uppercase(Locale.US)} TOTAL",
                "",
                "",
                formatNum(totals.sick),
                formatNum(totals.comp),
                formatNum(totals.paid),
                "",
            ).joinToString(",")
        )
        return sb.toString()
    }
}
