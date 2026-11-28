package com.attendance.worklog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.attendance.worklog.data.AdminUserRow
import com.attendance.worklog.data.AttendanceEntry
import com.attendance.worklog.data.MONTH_NAMES_FULL
import com.attendance.worklog.data.STATUS_OPTIONS
import com.attendance.worklog.ui.theme.LocalAttendanceColors
import com.attendance.worklog.viewmodel.AttendanceUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelSheet(
    uiState: AttendanceUiState,
    onAdminSignIn: (username: String, password: String) -> Unit,
    onAdminSignOut: () -> Unit,
    onUpdateUserEntry: (userId: String, dateKey: String, patch: (AttendanceEntry) -> AttendanceEntry) -> Unit,
    onSaveUser: (userId: String) -> Unit,
    onExportCsv: (filename: String, content: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAttendanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var year by remember { mutableIntStateOf(uiState.currentYear) }
    var month by remember { mutableIntStateOf(uiState.currentMonthIndex) }
    var selectedUserId by remember { mutableStateOf<String?>(null) }

    val monthPrefix = String.format(Locale.US, "%04d-%02d", year, month + 1)
    val selectedUser = uiState.adminUsers.firstOrNull { it.userId == selectedUserId }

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
                Column {
                    Text("ADMIN", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                    Text(
                        text = selectedUser?.fullName?.ifBlank { selectedUser.userId } ?: "Admin Panel",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                    )
                }
                Row {
                    if (uiState.adminSession != null) {
                        IconButton(onClick = {
                            selectedUserId = null
                            onAdminSignOut()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Admin sign out", tint = colors.dangerRed)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close admin panel", tint = colors.muted)
                    }
                }
            }

            if (uiState.adminSession == null) {
                Text(
                    "Sign in with your admin username and password.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = { Text("Username") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_username_input"),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_password_input"),
                )
                if (!uiState.adminError.isNullOrBlank()) {
                    Text(uiState.adminError, style = MaterialTheme.typography.bodySmall, color = colors.dangerRed)
                }
                Button(
                    onClick = { onAdminSignIn(username.trim(), password) },
                    enabled = !uiState.adminLoading && username.isNotBlank() && password.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) colors.accent else Color(0xFF173023),
                        contentColor = if (colors.isDark) colors.accentInk else Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_signin_button"),
                ) {
                    Text(if (uiState.adminLoading) "Signing in..." else "Sign in")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${MONTH_NAMES_FULL[month]} $year", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Row {
                        IconButton(onClick = {
                            if (month == 0) {
                                year--; month = 11
                            } else month--
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        IconButton(onClick = {
                            if (month == 11) {
                                year++; month = 0
                            } else month++
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                }

                if (selectedUser == null) {
                    Button(
                        onClick = {
                            val csv = buildAllUsersCsv(uiState.adminUsers, monthPrefix)
                            onExportCsv("attendance-all-$monthPrefix.csv", csv)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentInk,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("admin_export_all_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export All Users (${MONTH_NAMES_FULL[month]})")
                    }

                    if (uiState.adminLoading) {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(uiState.adminUsers, key = { it.userId }) { u ->
                                val summary = summarizeEntries(u.entries, monthPrefix)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surfaceRaised.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedUserId = u.userId },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                u.fullName.ifBlank { u.userId },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.text,
                                            )
                                            Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                        }
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.muted)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { selectedUserId = null },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back")
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = buildSingleUserCsv(selectedUser, monthPrefix)
                                val safeName = selectedUser.fullName.ifBlank { selectedUser.userId }.replace(Regex("\\s+"), "_")
                                onExportCsv("attendance-$safeName-$monthPrefix.csv", csv)
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV")
                        }
                        Button(
                            onClick = { onSaveUser(selectedUser.userId) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentInk,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save")
                        }
                    }

                    val userEntries = remember(selectedUser.entries, monthPrefix) {
                        selectedUser.entries.entries
                            .filter { it.key.startsWith(monthPrefix) }
                            .sortedByDescending { it.key }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(userEntries, key = { it.key }) { (dateKey, entry) ->
                            var menuExpanded by remember { mutableStateOf(false) }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surfaceRaised.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(dateKey, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Box {
                                            OutlinedButton(onClick = { menuExpanded = true }) {
                                                Text(entry.status.ifBlank { "None" })
                                            }
                                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                                DropdownMenuItem(
                                                    text = { Text("None") },
                                                    onClick = {
                                                        menuExpanded = false
                                                        onUpdateUserEntry(selectedUser.userId, dateKey) { it.copy(status = "") }
                                                    },
                                                )
                                                STATUS_OPTIONS.forEach { opt ->
                                                    DropdownMenuItem(
                                                        text = { Text("${opt.code} — ${opt.label}") },
                                                        onClick = {
                                                            menuExpanded = false
                                                            onUpdateUserEntry(selectedUser.userId, dateKey) { it.copy(status = opt.code) }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = entry.notes,
                                        onValueChange = { note ->
                                            onUpdateUserEntry(selectedUser.userId, dateKey) { it.copy(notes = note) }
                                        },
                                        placeholder = { Text("Notes...") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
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

private fun summarizeEntries(entries: Map<String, AttendanceEntry>, monthPrefix: String): String {
    var p = 0; var a = 0; var sl = 0; var pl = 0; var co = 0
    entries.forEach { (k, e) ->
        if (!k.startsWith(monthPrefix)) return@forEach
        when (e.status) {
            "P", "OD", "WOH" -> p++
            "A" -> a++
            "SL" -> sl++
            "PL" -> pl++
            "CO" -> co++
        }
    }
    return "P: $p • A: $a • SL: $sl • PL: $pl • CO: $co"
}

private fun buildAllUsersCsv(users: List<AdminUserRow>, monthPrefix: String): String {
    val sb = StringBuilder()
    sb.appendLine("\"User\",\"User ID\",\"Date\",\"Status\",\"Check In\",\"Check Out\",\"Notes\"")
    users.forEach { u ->
        val name = u.fullName.ifBlank { u.userId }
        u.entries.entries
            .filter { it.key.startsWith(monthPrefix) }
            .sortedBy { it.key }
            .forEach { (dk, e) ->
                sb.appendLine(
                    listOf(name, u.userId, dk, e.status, e.checkInTime.orEmpty(), e.checkOutTime.orEmpty(), e.notes)
                        .joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
                )
            }
    }
    return sb.toString()
}

private fun buildSingleUserCsv(u: AdminUserRow, monthPrefix: String): String {
    val sb = StringBuilder()
    sb.appendLine("\"Date\",\"Status\",\"Check In\",\"Check Out\",\"Notes\"")
    u.entries.entries
        .filter { it.key.startsWith(monthPrefix) }
        .sortedBy { it.key }
        .forEach { (dk, e) ->
            sb.appendLine(
                listOf(dk, e.status, e.checkInTime.orEmpty(), e.checkOutTime.orEmpty(), e.notes)
                    .joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
            )
        }
    return sb.toString()
}
