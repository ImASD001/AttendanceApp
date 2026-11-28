package com.attendance.worklog.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendance.worklog.ui.theme.LocalAttendanceColors

@Composable
fun AuthScreen(
    authLoading: Boolean,
    authSubmitting: Boolean,
    onSignIn: (username: String, mpin: String) -> Unit,
    onSignUp: (username: String, email: String, mpin: String, onConfirmNeeded: () -> Unit) -> Unit,
    onShowError: (String) -> Unit,
) {
    val colors = LocalAttendanceColors.current
    var isSignUp by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var mpin by remember { mutableStateOf("") }
    var confirmMpin by remember { mutableStateOf("") }
    var showMpin by remember { mutableStateOf(false) }

    val emailFocusRequester = remember { FocusRequester() }
    val mpinFocusRequester = remember { FocusRequester() }
    val confirmMpinFocusRequester = remember { FocusRequester() }

    val submitForm = {
        when {
            username.isBlank() -> onShowError("Enter your username")
            isSignUp && email.isBlank() -> onShowError("Enter your email address")
            mpin.length != 4 -> onShowError("MPIN must be 4 digits")
            isSignUp && mpin != confirmMpin -> onShowError("MPINs do not match")
            isSignUp -> {
                onSignUp(username, email, mpin) {
                    isSignUp = false
                    mpin = ""
                    confirmMpin = ""
                }
            }
            else -> onSignIn(username, mpin)
        }
    }

    val confirmMismatch = isSignUp && confirmMpin.length == 4 && mpin.length == 4 && mpin != confirmMpin

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF13281D), Color(0xFF0C140F))
                )
            )
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1B3829)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = "Attendance and Work Log logo",
                    tint = colors.accent,
                    modifier = Modifier.size(30.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Attendance &\nWork Log",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = Color.White,
                )
                Text(
                    text = if (authLoading) {
                        "Checking your session..."
                    } else {
                        "Your check-ins, leave and work notes, all in one place."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFB5C7BC),
                )
            }

            if (authLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AuthFeatureRow("1", "One-tap daily check-in")
                    AuthFeatureRow("2", "Live leave balances")
                    AuthFeatureRow("3", "Work notes synced to cloud")
                }

                Spacer(modifier = Modifier.height(4.dp))

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = Color(0xFF2D4235),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedPlaceholderColor = Color(0xFF789184),
                    unfocusedPlaceholderColor = Color(0xFF789184),
                    focusedContainerColor = Color(0xFF162019),
                    unfocusedContainerColor = Color(0xFF162019),
                    cursorColor = colors.accent,
                )

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        placeholder = { Text("Username") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                if (isSignUp) {
                                    emailFocusRequester.requestFocus()
                                } else {
                                    mpinFocusRequester.requestFocus()
                                }
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_username_input"),
                    )

                    if (isSignUp) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            placeholder = { Text("Email address") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { mpinFocusRequester.requestFocus() }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(emailFocusRequester)
                                .testTag("auth_email_input"),
                        )
                    }

                    MpinBoxInput(
                        label = "4-digit MPIN",
                        value = mpin,
                        onValueChange = { next ->
                            mpin = next
                            if (isSignUp && next.length == 4) {
                                confirmMpinFocusRequester.requestFocus()
                            }
                        },
                        showDigits = showMpin,
                        onToggleShowDigits = { showMpin = !showMpin },
                        imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done,
                        onImeAction = {
                            if (isSignUp) {
                                confirmMpinFocusRequester.requestFocus()
                            } else if (!authSubmitting) {
                                submitForm()
                            }
                        },
                        focusRequester = mpinFocusRequester,
                        testTagPrefix = "auth_mpin",
                        inputTestTag = "auth_mpin_input",
                    )

                    if (isSignUp) {
                        MpinBoxInput(
                            label = "Confirm 4-digit MPIN",
                            value = confirmMpin,
                            onValueChange = { confirmMpin = it },
                            showDigits = showMpin,
                            onToggleShowDigits = null,
                            isError = confirmMismatch,
                            errorMessage = if (confirmMismatch) "MPINs do not match" else null,
                            imeAction = ImeAction.Done,
                            onImeAction = {
                                if (!authSubmitting) submitForm()
                            },
                            focusRequester = confirmMpinFocusRequester,
                            testTagPrefix = "auth_confirm_mpin",
                            inputTestTag = "auth_confirm_mpin_input",
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Button(
                        onClick = submitForm,
                        enabled = !authSubmitting,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentInk,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("auth_submit_button"),
                    ) {
                        Text(
                            text = when {
                                authSubmitting -> "Please wait..."
                                isSignUp -> "Create account"
                                else -> "Sign in"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    TextButton(
                        onClick = {
                            isSignUp = !isSignUp
                            mpin = ""
                            confirmMpin = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_switch_mode_button"),
                    ) {
                        Text(
                            text = if (isSignUp) {
                                "Already have an account? Sign in"
                            } else {
                                "Don't have an account? Create one"
                            },
                            color = colors.accent,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MpinBoxInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    showDigits: Boolean,
    onToggleShowDigits: (() -> Unit)?,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    focusRequester: FocusRequester,
    testTagPrefix: String,
    inputTestTag: String,
    isError: Boolean = false,
    errorMessage: String? = null,
) {
    val colors = LocalAttendanceColors.current
    var isFocused by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "mpin_cursor")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mpin_cursor_alpha",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFB5C7BC),
            )
            if (onToggleShowDigits != null) {
                TextButton(
                    onClick = onToggleShowDigits,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("auth_toggle_mpin"),
                ) {
                    Icon(
                        imageVector = if (showDigits) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showDigits) "Hide MPIN" else "Show MPIN",
                        tint = Color(0xFF94A89C),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showDigits) "Hide" else "Show",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFB5C7BC),
                    )
                }
            }
        }

        BasicTextField(
            value = TextFieldValue(
                text = value,
                selection = TextRange(value.length),
            ),
            onValueChange = { fieldValue ->
                val digits = fieldValue.text.filter { it.isDigit() }.take(4)
                if (digits != value) {
                    onValueChange(digits)
                }
            },
            singleLine = true,
            cursorBrush = SolidColor(Color.Transparent),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(
                onNext = { onImeAction() },
                onDone = { onImeAction() },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .semantics { contentDescription = label }
                .testTag(inputTestTag),
            decorationBox = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    repeat(4) { index ->
                        val digit = value.getOrNull(index)
                        val isFilled = digit != null
                        val isActiveSlot = isFocused && (
                            index == value.length || (value.length == 4 && index == 3)
                        )

                        val borderColor by animateColorAsState(
                            targetValue = when {
                                isError -> colors.dangerRed
                                isActiveSlot -> colors.accent
                                isFilled -> colors.accent.copy(alpha = 0.55f)
                                else -> Color(0xFF2D4235)
                            },
                            label = "mpin_box_border_$index",
                        )

                        val containerColor by animateColorAsState(
                            targetValue = when {
                                isError -> Color(0xFF28181A)
                                isActiveSlot -> Color(0xFF1D2E23)
                                isFilled -> Color(0xFF1A2820)
                                else -> Color(0xFF162019)
                            },
                            label = "mpin_box_bg_$index",
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(containerColor)
                                .border(
                                    width = if (isActiveSlot || isError) 2.dp else 1.2.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .testTag("${testTagPrefix}_box_$index"),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                isFilled && showDigits -> {
                                    Text(
                                        text = digit.toString(),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = Color.White,
                                    )
                                }
                                isFilled -> {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(if (isError) colors.dangerRed else colors.accent)
                                    )
                                }
                                isActiveSlot -> {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(22.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(colors.accent.copy(alpha = cursorAlpha))
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.dangerRed,
            )
        }
    }
}

@Composable
private fun AuthFeatureRow(step: String, text: String) {
    val colors = LocalAttendanceColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF24351F)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = step,
                color = colors.accent,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Text(
            text = text,
            color = Color(0xFFE5EDE7),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
