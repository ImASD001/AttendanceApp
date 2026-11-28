package com.attendance.worklog.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.attendance.worklog.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private val Context.attendanceDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_prefs")

data class LocalPrefsSnapshot(
    val attendanceState: AttendanceState = AttendanceState(),
    val isDarkTheme: Boolean = false,
    val accentHue: Float? = null,
    val biometricLockEnabled: Boolean = true,
    val activeTab: AppTab = AppTab.TODAY,
    val authSession: AuthSession? = null,
    val lastSyncedAt: String? = null,
)

class AttendanceRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private object Keys {
        val STATE_JSON = stringPreferencesKey("attendance_tracker_v1")
        val DARK_THEME = booleanPreferencesKey("attendance_dark_theme")
        val ACCENT_HUE = floatPreferencesKey("attendance_accent_hue")
        val HAS_CUSTOM_ACCENT = booleanPreferencesKey("attendance_has_custom_accent")
        val BIOMETRIC_LOCK = booleanPreferencesKey("attendance_biometric_lock")
        val ACTIVE_TAB = stringPreferencesKey("attendance_active_tab")
        val AUTH_SESSION = stringPreferencesKey("attendance_auth_session")
        val USERNAME_EMAIL_MAP = stringPreferencesKey("attendance_username_email_map")
        val LAST_SYNCED_AT = stringPreferencesKey("attendance_last_synced_at")
    }

    val supabaseUrl: String
        get() = BuildConfig.VITE_SUPABASE_URL.trim().trimEnd('/').let {
            if (it == "SUPABASE_URL_DEFAULT_VALUE" || !it.startsWith("http")) "" else it
        }

    val supabaseAnonKey: String
        get() = BuildConfig.VITE_SUPABASE_ANON_KEY.trim().let {
            if (it == "SUPABASE_ANON_KEY_DEFAULT_VALUE") "" else it
        }

    val isSupabaseConfigured: Boolean
        get() = supabaseUrl.isNotEmpty() && supabaseAnonKey.isNotEmpty()

    private val adminEmails: Set<String>
        get() {
            val raw = BuildConfig.VITE_ADMIN_EMAILS.trim()
            val effective = if (raw.isBlank() || raw == "ADMIN_EMAILS_DEFAULT_VALUE") {
                "admin@admin.local"
            } else {
                raw
            }
            return effective
                .split(",")
                .map { it.trim().lowercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .toSet()
        }

    val prefsFlow: Flow<LocalPrefsSnapshot> = context.attendanceDataStore.data.map { prefs ->
        val state = prefs[Keys.STATE_JSON]?.let { raw ->
            runCatching { json.decodeFromString<AttendanceState>(raw) }.getOrNull()
        } ?: AttendanceState()

        val auth = prefs[Keys.AUTH_SESSION]?.let { raw ->
            runCatching { json.decodeFromString<AuthSession>(raw) }.getOrNull()
        }

        val tabId = prefs[Keys.ACTIVE_TAB]
        val tab = AppTab.entries.firstOrNull { it.id == tabId } ?: AppTab.TODAY
        val hasCustomAccent = prefs[Keys.HAS_CUSTOM_ACCENT] ?: false
        val accentHue = if (hasCustomAccent) prefs[Keys.ACCENT_HUE] else null

        LocalPrefsSnapshot(
            attendanceState = state,
            isDarkTheme = prefs[Keys.DARK_THEME] ?: false,
            accentHue = accentHue,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: true,
            activeTab = tab,
            authSession = auth,
            lastSyncedAt = prefs[Keys.LAST_SYNCED_AT],
        )
    }

    suspend fun saveAttendanceState(state: AttendanceState) {
        val raw = json.encodeToString(state)
        context.attendanceDataStore.edit { it[Keys.STATE_JSON] = raw }
    }

    suspend fun saveDarkTheme(isDark: Boolean) {
        context.attendanceDataStore.edit { it[Keys.DARK_THEME] = isDark }
    }

    suspend fun saveAccentHue(hue: Float?) {
        context.attendanceDataStore.edit { prefs ->
            if (hue == null) {
                prefs[Keys.HAS_CUSTOM_ACCENT] = false
                prefs.remove(Keys.ACCENT_HUE)
            } else {
                prefs[Keys.HAS_CUSTOM_ACCENT] = true
                prefs[Keys.ACCENT_HUE] = hue
            }
        }
    }

    suspend fun saveBiometricLock(enabled: Boolean) {
        context.attendanceDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun saveActiveTab(tab: AppTab) {
        context.attendanceDataStore.edit { it[Keys.ACTIVE_TAB] = tab.id }
    }

    suspend fun saveAuthSession(session: AuthSession?) {
        context.attendanceDataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.AUTH_SESSION)
            } else {
                prefs[Keys.AUTH_SESSION] = json.encodeToString(session)
            }
        }
    }

    suspend fun saveLastSyncedAt(iso: String?) {
        context.attendanceDataStore.edit { prefs ->
            if (iso == null) prefs.remove(Keys.LAST_SYNCED_AT) else prefs[Keys.LAST_SYNCED_AT] = iso
        }
    }

    fun encodeStateJson(state: AttendanceState): String {
        val pretty = Json {
            prettyPrint = true
            encodeDefaults = true
        }
        return pretty.encodeToString(state)
    }

    fun decodeStateJson(raw: String): Result<AttendanceState> = runCatching {
        json.decodeFromString<AttendanceState>(raw)
    }

    private suspend fun getUsernameEmailMap(): Map<String, String> {
        val raw = context.attendanceDataStore.data.first()[Keys.USERNAME_EMAIL_MAP] ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
    }

    private suspend fun saveUsernameEmail(username: String, email: String) {
        val key = username.trim().lowercase(Locale.US)
        val value = email.trim().lowercase(Locale.US)
        if (key.isEmpty() || value.isEmpty()) return
        val updated = getUsernameEmailMap().toMutableMap().apply { put(key, value) }
        context.attendanceDataStore.edit { it[Keys.USERNAME_EMAIL_MAP] = json.encodeToString(updated) }
    }

    private fun formatMpinPassword(mpin: String): String {
        val cleaned = mpin.trim()
        require(Regex("^\\d{4}$").matches(cleaned)) { "MPIN must be exactly 4 digits." }
        return "${cleaned}__"
    }

    private fun isAdminEmail(email: String, metadataRole: String? = null): Boolean {
        if (metadataRole == "admin") return true
        return email.lowercase(Locale.US) in adminEmails
    }

    private fun resolveEmailByUsernameRpc(username: String): String? {
        if (!isSupabaseConfigured) return null
        val payload = buildJsonObject { put("p_username", username.lowercase(Locale.US)) }.toString()
        val req = Request.Builder()
            .url("$supabaseUrl/rest/v1/rpc/get_email_by_username")
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer $supabaseAnonKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string()?.trim().orEmpty()
                if (body.isEmpty() || body == "null") null
                else body.trim('"').lowercase(Locale.US).ifBlank { null }
            }
        }.getOrNull()
    }

    suspend fun signInWithUsername(usernameOrEmail: String, mpin: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isSupabaseConfigured) {
                error("Supabase is not configured. Add VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY in Secrets.")
            }
            val identifier = usernameOrEmail.trim().lowercase(Locale.US)
            if (identifier.isEmpty()) error("Enter your username.")
            var email = if (identifier.contains("@")) identifier else getUsernameEmailMap()[identifier]
            if (email.isNullOrBlank()) {
                email = resolveEmailByUsernameRpc(identifier)
            }
            if (email.isNullOrBlank()) {
                error("Username not found on this device. Sign up first or enter your email.")
            }
            val session = executePasswordSignIn(email, formatMpinPassword(mpin))
            if (!identifier.contains("@")) {
                saveUsernameEmail(identifier, email)
            }
            saveAuthSession(session)
            session
        }
    }

    suspend fun signInAdminWithPassword(usernameOrEmail: String, password: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isSupabaseConfigured) error("Supabase is not configured.")
            val trimmed = usernameOrEmail.trim()
            val email = if (trimmed.contains("@")) {
                trimmed.lowercase(Locale.US)
            } else {
                resolveEmailByUsernameRpc(trimmed) ?: "${trimmed.lowercase(Locale.US)}@admin.local"
            }
            executePasswordSignIn(email, password)
        }
    }

    private fun executePasswordSignIn(email: String, password: String): AuthSession {
        val payload = buildJsonObject {
            put("email", email)
            put("password", password)
        }.toString()
        val req = Request.Builder()
            .url("$supabaseUrl/auth/v1/token?grant_type=password")
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = extractErrorMessage(raw) ?: "Invalid credentials"
                error(msg)
            }
            val obj = json.parseToJsonElement(raw).jsonObject
            val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val userObj = obj["user"]?.jsonObject ?: error("Missing user in auth response")
            return parseAuthSession(userObj, accessToken, refreshToken)
        }
    }

    suspend fun signUpWithEmail(email: String, mpin: String, username: String): Result<AuthSession?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isSupabaseConfigured) {
                error("Supabase is not configured. Add VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY in Secrets.")
            }
            val trimmedUser = username.trim()
            if (trimmedUser.isEmpty()) error("Enter a username.")
            val normalizedEmail = email.trim().lowercase(Locale.US)
            val payload = buildJsonObject {
                put("email", normalizedEmail)
                put("password", formatMpinPassword(mpin))
                put("data", buildJsonObject {
                    put("username", trimmedUser.lowercase(Locale.US))
                    put("full_name", trimmedUser)
                })
            }.toString()
            val req = Request.Builder()
                .url("$supabaseUrl/auth/v1/signup")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error(extractErrorMessage(raw) ?: "Sign up failed")
                }
                saveUsernameEmail(trimmedUser, normalizedEmail)
                val obj = json.parseToJsonElement(raw).jsonObject
                val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull
                val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val userObj = obj["user"]?.jsonObject
                if (!accessToken.isNullOrBlank() && userObj != null) {
                    val session = parseAuthSession(userObj, accessToken, refreshToken)
                    saveAuthSession(session)
                    session
                } else {
                    null // Email confirmation required
                }
            }
        }
    }

    suspend fun signOut(session: AuthSession?) = withContext(Dispatchers.IO) {
        if (isSupabaseConfigured && session != null && session.accessToken.isNotBlank()) {
            runCatching {
                val req = Request.Builder()
                    .url("$supabaseUrl/auth/v1/logout")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer ${session.accessToken}")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().close()
            }
        }
        saveAuthSession(null)
        saveLastSyncedAt(null)
    }

    suspend fun loadUserAttendance(session: AuthSession): Result<Pair<AttendanceState, String?>?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isSupabaseConfigured) return@runCatching null
            val encodedUid = URLEncoder.encode(session.userId, "UTF-8")
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/attendance_data?select=entries,opening_balances,updated_at&user_id=eq.$encodedUid&limit=1")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(extractErrorMessage(raw) ?: "Failed to load attendance")
                val arr = json.parseToJsonElement(raw).jsonArray
                if (arr.isEmpty()) return@runCatching null
                val row = arr[0].jsonObject
                val entries = row["entries"]?.let {
                    runCatching { json.decodeFromJsonElement<Map<String, AttendanceEntry>>(it) }.getOrNull()
                } ?: emptyMap()
                val opening = row["opening_balances"]?.let {
                    runCatching { json.decodeFromJsonElement<OpeningBalances>(it) }.getOrNull()
                } ?: OpeningBalances()
                val updatedAt = row["updated_at"]?.jsonPrimitive?.contentOrNull
                AttendanceState(entries, opening) to updatedAt
            }
        }
    }

    suspend fun saveUserAttendance(
        targetUserId: String,
        accessToken: String,
        state: AttendanceState,
        fullName: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isSupabaseConfigured) error("Supabase is not configured")
            val updatedAt = nowIsoUtc()
            val entriesEl = json.parseToJsonElement(json.encodeToString(state.entries))
            val openingEl = json.parseToJsonElement(json.encodeToString(state.openingBalances))
            val bodyObj = buildJsonObject {
                put("user_id", targetUserId)
                put("entries", entriesEl)
                put("opening_balances", openingEl)
                put("updated_at", updatedAt)
                if (fullName.isNotBlank()) put("full_name", fullName)
            }
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/attendance_data?on_conflict=user_id")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(bodyObj.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error(extractErrorMessage(resp.body?.string().orEmpty()) ?: "Sync failed")
                }
                updatedAt
            }
        }
    }

    suspend fun loadAllUsersAttendance(accessToken: String): Result<List<AdminUserRow>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isSupabaseConfigured) return@runCatching emptyList()
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/attendance_data?select=user_id,full_name,entries,opening_balances,updated_at&order=updated_at.desc")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(extractErrorMessage(raw) ?: "Failed to load users")
                val arr: JsonArray = json.parseToJsonElement(raw).jsonArray
                arr.mapNotNull { el ->
                    val row = el as? JsonObject ?: return@mapNotNull null
                    val uid = row["user_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val name = row["full_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val entries = row["entries"]?.let {
                        runCatching { json.decodeFromJsonElement<Map<String, AttendanceEntry>>(it) }.getOrNull()
                    } ?: emptyMap()
                    val opening = row["opening_balances"]?.let {
                        runCatching { json.decodeFromJsonElement<OpeningBalances>(it) }.getOrNull()
                    } ?: OpeningBalances()
                    val updatedAt = row["updated_at"]?.jsonPrimitive?.contentOrNull
                    AdminUserRow(uid, name, entries, opening, updatedAt)
                }
            }
        }
    }

    private fun parseAuthSession(userObj: JsonObject, accessToken: String, refreshToken: String): AuthSession {
        val uid = userObj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val email = userObj["email"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val userMeta = userObj["user_metadata"] as? JsonObject
        val appMeta = userObj["app_metadata"] as? JsonObject
        val fullName = userMeta?.get("full_name")?.jsonPrimitive?.contentOrNull
            ?: userMeta?.get("name")?.jsonPrimitive?.contentOrNull
            ?: email.substringBefore("@").ifBlank { "there" }
        val role = appMeta?.get("role")?.jsonPrimitive?.contentOrNull
            ?: userMeta?.get("role")?.jsonPrimitive?.contentOrNull
        return AuthSession(
            userId = uid,
            email = email,
            fullName = fullName,
            accessToken = accessToken,
            refreshToken = refreshToken,
            isAdmin = isAdminEmail(email, role),
        )
    }

    private fun extractErrorMessage(raw: String): String? {
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["error_description"]?.jsonPrimitive?.contentOrNull
                ?: obj["msg"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: obj["error"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()
    }

    private fun nowIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}
