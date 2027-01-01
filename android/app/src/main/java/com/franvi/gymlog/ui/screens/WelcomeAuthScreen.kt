package com.franvi.gymlog.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.R
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.components.BrandCrestHero
import com.franvi.gymlog.ui.components.LanguageTogglePill
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.LocalReducedMotion
import com.franvi.gymlog.ui.theme.SpaceGroteskFontFamily
import com.franvi.gymlog.ui.theme.motionTween
import com.franvi.gymlog.ui.viewmodel.AuthUiState

@Composable
fun WelcomeAuthScreen(
    language: AppLanguage,
    isSupabaseConfigured: Boolean,
    authState: AuthUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String, String, String) -> Unit,
    onRecoverPassword: (String) -> Unit,
    onGoogleSignIn: () -> Unit = {},
    onClearAuthState: () -> Unit,
    onContinueOffline: (String, String) -> Unit,
    onClose: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val reducedMotion = LocalReducedMotion.current
    val focusManager = LocalFocusManager.current
    val isEs = language == AppLanguage.ES

    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var selectedGoal by remember { mutableStateOf("hypertrophy") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var contentVisible by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(Unit) {
        contentVisible = true
    }

    val pulseAlpha = if (reducedMotion) {
        1f
    } else {
        val infinite = rememberInfiniteTransition(label = "auth_pulse")
        infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lime_dot_alpha"
        ).value
    }

    val isEmailValid = remember(email) {
        val t = email.trim()
        val at = t.indexOf('@')
        at > 0 && t.indexOf('.', at + 1) > at + 1 && !t.contains(' ')
    }

    val passwordStrength = remember(password) {
        computePasswordStrength(password)
    }

    val goalOptions = listOf(
        GoalChoice("hypertrophy", strings.goalHypertrophy, Icons.Rounded.FitnessCenter),
        GoalChoice("strength", strings.goalStrength, Icons.Rounded.Bolt),
        GoalChoice("recomp", strings.goalRecomp, Icons.Rounded.Tune),
        GoalChoice("endurance", strings.goalEndurance, Icons.Rounded.DirectionsRun)
    )

    val canvasColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentBright = if (tokens.isDark) Color(0xFF34D399) else primaryColor
    val limeDot = tokens.prAccent
    val heroTextColor = if (tokens.isDark) Color(0xFFF5F7F8) else MaterialTheme.colorScheme.onBackground
    val heroSubColor = if (tokens.isDark) Color(0xFFB4C0C7) else MaterialTheme.colorScheme.onSurfaceVariant

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = primaryColor,
        unfocusedBorderColor = tokens.borderStrong,
        focusedContainerColor = if (tokens.isDark) Color(0xFF0E1316) else tokens.glass1,
        unfocusedContainerColor = if (tokens.isDark) Color(0xFF0B1013) else tokens.glass1,
        focusedLabelColor = primaryColor,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = primaryColor,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = primaryColor
    )

    val submitAction: () -> Unit = {
        focusManager.clearFocus()
        if (!email.contains("@") || password.length < 6) {
            validationError = strings.authInvalidInput
        } else if (isSignUp) {
            onSignUp(email.trim(), password, displayName.trim(), selectedGoal)
        } else {
            onSignIn(email.trim(), password)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
    ) {
        // Full-bleed atmospheric Olympic barbell photography fading seamlessly into canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .align(Alignment.TopCenter)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_auth_hero_1797935486120),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
            // Dramatic studio vertical scrim fading into canvas in both dark & light themes
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xA60D1012),
                            0.26f to Color(0x280D1012),
                            0.58f to canvasColor.copy(alpha = if (tokens.isDark) 0.72f else 0.85f),
                            0.84f to canvasColor.copy(alpha = 0.96f),
                            1.0f to canvasColor
                        )
                    )
            )
            // Ambient emerald zenith glow matching the upgraded G-barbell mark
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (tokens.isDark) 0.16f else 0.08f),
                                Color.Transparent
                            ),
                            radius = 780f
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                // Ultra-clean top bar: quiet typographic brand mark left, language + close right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "GYM",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            letterSpacing = 2.0.sp,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        Text(
                            text = "LOG",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            letterSpacing = 2.0.sp,
                            color = Color(0xFF34D399)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LanguageTogglePill(current = language, onSelect = onLanguageChange)
                        if (onClose != null) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (tokens.isDark) Color(0x990D1012) else Color(0xCCFFFFFF))
                                    .testTag("auth_close_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = strings.close,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Breathing window showcasing the Olympic barbell knurling & emerald chalk light
                Spacer(Modifier.height(if (isSignUp) 28.dp else 64.dp))

                // Hero centerpiece: Upgraded V4 GymLog Crest + Display Headline
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(motionTween(320, reducedMotion)) +
                        slideInVertically(motionTween(380, reducedMotion)) { it / 4 }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Machined crest with soft emerald ambient halo behind it
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                primaryColor.copy(alpha = if (tokens.isDark) 0.28f else 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            BrandCrestHero(size = 54.dp)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .alpha(pulseAlpha)
                                        .clip(CircleShape)
                                        .background(limeDot)
                                )
                                Text(
                                    text = if (isEs) "FUERZA · PROGRESIÓN · CONTROL" else "STRENGTH · PROGRESS · CONTROL",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.6.sp
                                    ),
                                    color = accentBright
                                )
                            }

                            Text(
                                text = buildAnnotatedString {
                                    if (isEs) {
                                        append("Cada serie,\n")
                                        withStyle(SpanStyle(color = accentBright)) {
                                            append("más fuerte.")
                                        }
                                    } else {
                                        append("Every set,\n")
                                        withStyle(SpanStyle(color = accentBright)) {
                                            append("stronger.")
                                        }
                                    }
                                },
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                lineHeight = 37.sp,
                                letterSpacing = (-1.1).sp,
                                color = heroTextColor
                            )

                            Text(
                                text = if (isEs) {
                                    "Progresión real, fatiga muscular y récords personales en un solo lugar."
                                } else {
                                    "Real progression, muscle fatigue and personal records in one place."
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = heroSubColor
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Elevated frosted glass Auth Sheet with top specular hairline highlight
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (tokens.isDark) Color(0xEB12171B) else tokens.glass2,
                    border = BorderStroke(
                        1.dp,
                        Brush.verticalGradient(
                            colors = listOf(
                                if (tokens.isDark) Color(0x5534D399) else primaryColor.copy(alpha = 0.28f),
                                if (tokens.isDark) Color(0x1FFFFFFF) else tokens.borderStrong
                            )
                        )
                    ),
                    shadowElevation = if (tokens.isDark) 16.dp else 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuthSlidingToggle(
                            signInLabel = strings.signInTab,
                            signUpLabel = strings.signUpTab,
                            isSignUp = isSignUp,
                            reducedMotion = reducedMotion,
                            onSelect = { signUpSelected ->
                                isSignUp = signUpSelected
                                validationError = null
                                onClearAuthState()
                            }
                        )

                        AnimatedContent(
                            targetState = isSignUp,
                            transitionSpec = {
                                fadeIn(motionTween(200, reducedMotion)) togetherWith
                                    fadeOut(motionTween(140, reducedMotion))
                            },
                            label = "auth_mode_fields"
                        ) { signUpMode ->
                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                if (signUpMode) {
                                    OutlinedTextField(
                                        value = displayName,
                                        onValueChange = { displayName = it },
                                        label = { Text(strings.displayNameLabel) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(19.dp))
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                        modifier = Modifier.fillMaxWidth().testTag("auth_name_input")
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = strings.goalLabel.substringBefore(" ("),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            goalOptions.chunked(2).forEach { pair ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    pair.forEach { goal ->
                                                        GoalMiniTile(
                                                            choice = goal,
                                                            selected = selectedGoal == goal.key,
                                                            onClick = { selectedGoal = goal.key },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it; validationError = null; onClearAuthState() },
                                    label = { Text(strings.emailLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(19.dp))
                                    },
                                    trailingIcon = if (isEmailValid) {
                                        {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = accentBright,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it; validationError = null; onClearAuthState() },
                                        label = { Text(strings.passwordLabel) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(19.dp))
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                Icon(
                                                    if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = if (passwordVisible) strings.hidePassword else strings.showPassword,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { submitAction() }),
                                        modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                                    )

                                    if (signUpMode && password.isNotEmpty()) {
                                        PasswordStrengthMeter(
                                            score = passwordStrength,
                                            isEs = isEs,
                                            reducedMotion = reducedMotion
                                        )
                                    }

                                    if (!signUpMode) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    if (!email.contains("@")) {
                                                        validationError = strings.enterEmailFirst
                                                    } else {
                                                        validationError = null
                                                        onRecoverPassword(email.trim())
                                                    }
                                                },
                                                modifier = Modifier.testTag("auth_forgot_password_button")
                                            ) {
                                                Text(
                                                    text = strings.forgotPassword,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    color = accentBright
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (authState is AuthUiState.RecoverySent) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.successContainer,
                                border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tokens.success, modifier = Modifier.size(18.dp))
                                    Text(strings.recoverySentHint, style = MaterialTheme.typography.bodySmall, color = tokens.success)
                                }
                            }
                        }

                        val errorText = validationError ?: (authState as? AuthUiState.Error)?.message
                        if (!errorText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }

                        // Primary Emerald Gradient CTA
                        val isLoading = authState is AuthUiState.Loading
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF0EA571), accentBright)
                                    )
                                )
                                .clickable(enabled = !isLoading, onClick = submitAction)
                                .testTag("auth_submit_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.2.dp,
                                    color = Color(0xFF061B12)
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isSignUp) strings.signUpAction else strings.signInAction,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        ),
                                        color = Color(0xFF061B12)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF061B12),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = tokens.hairline)
                            Text(
                                text = if (isEs) "o empieza ya" else "or start now",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.mutedText
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = tokens.hairline)
                        }

                        // Google Sign-In CTA (52dp height matching primary CTA, 48dp min target, WCAG >= 4.5:1 contrast)
                        val googleButtonBg = if (tokens.isDark) Color(0xFF1A2228) else Color(0xFFFFFFFF)
                        val googleButtonText = if (tokens.isDark) Color(0xFFF5F7F8) else Color(0xFF111827)
                        val googleButtonBorder = if (tokens.isDark) tokens.borderStrong else Color(0xFFCBD5E1)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = googleButtonBg,
                            border = BorderStroke(1.dp, googleButtonBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isLoading, onClick = onGoogleSignIn)
                                .testTag("auth_google_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = googleButtonText
                                    )
                                    Text(
                                        text = strings.loadingGoogle,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        ),
                                        color = googleButtonText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_google_g),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.signInWithGoogleAction,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        ),
                                        color = googleButtonText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Tactile guest / offline entry card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.glass1,
                            border = BorderStroke(1.dp, tokens.borderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onContinueOffline(displayName.trim(), selectedGoal) }
                                .testTag("continue_offline_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tokens.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = primaryColor,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = onClose?.let { strings.close } ?: strings.continueOffline,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (onClose == null) {
                                        Text(
                                            text = if (isEs) "Funciona en este móvil; con cuenta tendrás copia en la nube" else "Works on this phone; an account adds cloud backup",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Subtle trust & privacy footer matching GymLog's 100% free RGPD promise
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = accentBright.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isEs) {
                            "100% gratis · Sin anuncios · Tus datos son tuyos"
                        } else {
                            "100% free · No ads · Your data stays yours"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = (-0.1).sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isSupabaseConfigured) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.warningContainer.copy(alpha = 0.65f))
                            .border(1.dp, tokens.warning.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = tokens.warning, modifier = Modifier.size(15.dp))
                        Text(
                            text = strings.supabaseNotConfiguredHint,
                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

private data class GoalChoice(
    val key: String,
    val label: String,
    val icon: ImageVector
)

private fun computePasswordStrength(password: String): Int {
    if (password.isEmpty()) return 0
    var score = 0
    if (password.length >= 6) score++
    if (password.length >= 10) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() } || password.any { !it.isLetterOrDigit() }) score++
    return score.coerceIn(1, 4)
}

@Composable
private fun PasswordStrengthMeter(
    score: Int,
    isEs: Boolean,
    reducedMotion: Boolean
) {
    val tokens = LocalGymLogColors.current
    val (label, activeColor) = when (score) {
        1 -> (if (isEs) "Débil" else "Weak") to MaterialTheme.colorScheme.error
        2 -> (if (isEs) "Media" else "Fair") to tokens.warning
        3 -> (if (isEs) "Buena" else "Good") to Color(0xFF10B981)
        else -> (if (isEs) "Fuerte" else "Strong") to tokens.prAccent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(4) { idx ->
                val filled = idx < score
                val segColor by animateColorAsState(
                    targetValue = if (filled) activeColor else tokens.border,
                    animationSpec = motionTween(180, reducedMotion),
                    label = "pw_seg_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(segColor)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = activeColor
        )
    }
}

@Composable
private fun AuthSlidingToggle(
    signInLabel: String,
    signUpLabel: String,
    isSignUp: Boolean,
    reducedMotion: Boolean,
    onSelect: (Boolean) -> Unit
) {
    val tokens = LocalGymLogColors.current
    val primaryColor = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (tokens.isDark) Color(0xFF0B0F12) else tokens.glass1)
            .border(1.dp, tokens.border, RoundedCornerShape(14.dp))
            .padding(4.dp)
    ) {
        val tabWidth = maxWidth / 2
        val targetOffset = if (isSignUp) tabWidth else 0.dp
        val indicatorOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = if (reducedMotion) motionTween(0, true) else spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "auth_tab_slide"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(tokens.glass3)
                .border(1.dp, primaryColor.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
        )

        Row(modifier = Modifier.fillMaxSize()) {
            listOf(false to signInLabel, true to signUpLabel).forEachIndexed { idx, (target, text) ->
                val active = isSignUp == target
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(target) }
                        .testTag("auth_mode_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (active) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalMiniTile(
    choice: GoalChoice,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGymLogColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val bg = if (selected) tokens.accentSoft else tokens.glass1
    val border = if (selected) primaryColor.copy(alpha = 0.6f) else tokens.border
    val tint = if (selected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = choice.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = choice.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

