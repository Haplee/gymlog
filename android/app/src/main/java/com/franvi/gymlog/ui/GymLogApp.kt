package com.franvi.gymlog.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.clip
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.MuscleGroup
import com.franvi.gymlog.domain.PrepopulateRoutines
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.i18n.stringsFor
import com.franvi.gymlog.platform.AlarmPermissions
import com.franvi.gymlog.platform.GymLogWidgetStore
import com.franvi.gymlog.ui.components.ConfirmDialog
import com.franvi.gymlog.ui.components.GymLogLogo
import com.franvi.gymlog.ui.components.MuscleBodyMap
import com.franvi.gymlog.ui.components.RestTimerFloatingPill
import com.franvi.gymlog.ui.screens.DrawerPrivacyCenterScreen
import com.franvi.gymlog.ui.screens.DrawerSettingsScreen
import com.franvi.gymlog.ui.screens.DrawerUsageGuideScreen
import com.franvi.gymlog.ui.screens.DrawerWearablesScreen
import com.franvi.gymlog.ui.screens.GuidedOnboardingFlow
import com.franvi.gymlog.ui.screens.HistoryScreen
import com.franvi.gymlog.ui.screens.ProfileEvolutionScreen
import com.franvi.gymlog.ui.screens.RoutinesCardioScreen
import com.franvi.gymlog.ui.screens.TrainScreen
import com.franvi.gymlog.ui.screens.WelcomeAuthScreen
import com.franvi.gymlog.ui.screens.WorkoutHubScreen
import com.franvi.gymlog.ui.theme.GymLogTheme
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.LocalReducedMotion
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import com.franvi.gymlog.ui.theme.motionTween
import com.franvi.gymlog.ui.viewmodel.GymLogViewModel
import com.franvi.gymlog.ui.viewmodel.UiSyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class GymLogTab(
    val route: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home),
    HISTORY("history", Icons.Filled.History, Icons.Outlined.History),
    WORKOUT("workout", Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter),
    PROFILE("profile", Icons.Filled.Person, Icons.Outlined.Person)
}

enum class DrawerOverlay { NONE, WEARABLES, SETTINGS, PRIVACY, GUIDE, MANAGE_ROUTINES }

@Composable
fun GymLogApp(
    viewModel: GymLogViewModel,
    showHealthRationaleInitially: Boolean = false
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val workouts by viewModel.workouts.collectAsStateWithLifecycle()
    val workoutSets by viewModel.workoutSets.collectAsStateWithLifecycle()
    val personalRecords by viewModel.personalRecords.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val bilboCycles by viewModel.bilboCycles.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val routineBlocks by viewModel.routineBlocks.collectAsStateWithLifecycle()
    val cardioSessions by viewModel.cardioSessions.collectAsStateWithLifecycle()
    val bodyMeasurements by viewModel.bodyMeasurements.collectAsStateWithLifecycle()
    val progressPhotos by viewModel.progressPhotos.collectAsStateWithLifecycle()
    val wearables by viewModel.wearables.collectAsStateWithLifecycle()
    val outboxCount by viewModel.outboxCount.collectAsStateWithLifecycle()
    val activeWorkout by viewModel.activeWorkout.collectAsStateWithLifecycle()
    val isWorkoutMinimized by viewModel.isWorkoutMinimized.collectAsStateWithLifecycle()
    val notificationsInbox by viewModel.notificationsInbox.collectAsStateWithLifecycle()
    val privacySummary by viewModel.privacySummary.collectAsStateWithLifecycle()
    val restTimer by viewModel.restTimer.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val savedSummary by viewModel.savedSummary.collectAsStateWithLifecycle()
    val prCelebration by viewModel.prCelebration.collectAsStateWithLifecycle()
    val showAuthModal by viewModel.showAuthModal.collectAsStateWithLifecycle()
    val guestSessionActive by viewModel.guestSessionActive.collectAsStateWithLifecycle()

    val strings = stringsFor(prefs.language)
    val isEs = prefs.language == AppLanguage.ES
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var currentTab by rememberSaveable { mutableStateOf(GymLogTab.HOME) }
    var overlay by rememberSaveable { mutableStateOf(DrawerOverlay.NONE) }
    var showDrawerSignOutConfirm by remember { mutableStateOf(false) }
    // «Configurar» ya no reinicia el onboarding completo: abre este diálogo de
    // reconfiguración y, si hay rutinas, pide confirmación explícita antes de
    // instalar un plan (nunca borra ni sobrescribe rutinas existentes).
    var showReconfigurePlan by remember { mutableStateOf(false) }
    var reconfigurePlanFreq by remember { mutableIntStateOf(prefs.weeklyFrequency) }
    var showInstallPlanConfirm by remember { mutableStateOf(false) }
    var showRationaleDialog by remember { mutableStateOf(showHealthRationaleInitially) }

    // Permisos de la alarma de descanso: se piden en contexto, la primera vez
    // que arranca un temporizador. POST_NOTIFICATIONS (API 33+) sin el que no
    // suena nada, y el app-op USE_FULL_SCREEN_INTENT (API 34+) que el usuario
    // concede en ajustes para mostrar la alerta sobre el bloqueo. Cada aviso
    // se muestra una sola vez por instalación (prefs de AlarmPermissions).
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Sin permiso la alarma cae en heads-up + sonido; el usuario puede
             reactivarla desde Ajustes del perfil. */ }
    var showNotifPermissionDialog by remember { mutableStateOf(false) }
    var showFullScreenPermissionDialog by remember { mutableStateOf(false) }
    // Clave = instante de arranque de cada descanso: isVisible no vuelve a
    // false al terminar uno, así que con solo isVisible no habría re-disparo.
    LaunchedEffect(restTimer.startedAtMs) {
        if (!restTimer.isVisible || restTimer.startedAtMs == 0L) return@LaunchedEffect
        when {
            !AlarmPermissions.notificationsGranted(context) &&
                !AlarmPermissions.isNotifPromptAsked(context) -> {
                AlarmPermissions.markNotifPromptAsked(context)
                showNotifPermissionDialog = true
            }
            AlarmPermissions.needsFullScreenOptIn(context) &&
                !AlarmPermissions.isFsiPromptAsked(context) -> {
                AlarmPermissions.markFsiPromptAsked(context)
                showFullScreenPermissionDialog = true
            }
        }
    }
    if (showNotifPermissionDialog) {
        ConfirmDialog(
            title = strings.alarmNotifDialogTitle,
            body = strings.alarmNotifDialogBody,
            confirmLabel = strings.alarmDialogCta,
            cancelLabel = strings.alarmDialogLater,
            onConfirm = {
                showNotifPermissionDialog = false
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            },
            onDismiss = { showNotifPermissionDialog = false }
        )
    }
    if (showFullScreenPermissionDialog) {
        ConfirmDialog(
            title = strings.alarmFsiDialogTitle,
            body = strings.alarmFsiDialogBody,
            confirmLabel = strings.alarmDialogCta,
            cancelLabel = strings.alarmDialogLater,
            onConfirm = {
                showFullScreenPermissionDialog = false
                AlarmPermissions.openFullScreenSettings(context)
            },
            onDismiss = { showFullScreenPermissionDialog = false }
        )
    }

    val isSyncing = syncState is UiSyncState.Syncing

    // Live elapsed timer for the minimized "Entrenamiento en curso" bar (never pauses!)
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeWorkout?.startedAtMs) {
        while (activeWorkout != null) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Keep screen awake during active workout if enabled
    val shouldKeepAwake = prefs.keepScreenAwake && activeWorkout != null && !isWorkoutMinimized
    DisposableEffect(shouldKeepAwake) {
        val window = (context as? Activity)?.window
        if (shouldKeepAwake) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Collect toast events
    LaunchedEffect(Unit) {
        viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(Unit) {
        viewModel.openBrowserEvents.collect { url ->
            val opened = runCatching {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
            }.isSuccess
            if (!opened) {
                viewModel.onGoogleAuthError("provider")
            }
        }
    }
    // La alarma de fin de descanso ya no se dispara desde aquí: la gestiona
    // RestAlarmReceiver (AlarmManager) para que funcione con pantalla bloqueada
    // y app en segundo plano. Ver GymLogNotifications.fireRestAlarm.

    // El onboarding nunca debe reaparecer por encima de historial real: si la
    // bandera se pierde (reinstalación, reset) pero el usuario ya tiene entrenos
    // o rutinas, se marca completada en silencio y se le lleva directo a Inicio.
    LaunchedEffect(prefs.onboardingCompleted, workouts.size, routines.size) {
        if (!prefs.onboardingCompleted && (workouts.isNotEmpty() || routines.isNotEmpty())) {
            viewModel.completeOnboardingSilently()
        }
    }

    // Formato español consistente: coma decimal en pesos/volúmenes cuando el
    // idioma activo es ES (issue #126).
    LaunchedEffect(prefs.language) {
        com.franvi.gymlog.domain.UnitConverter.decimalComma = prefs.language == AppLanguage.ES
    }

    // Update Home Screen AppWidget with latest summary
    LaunchedEffect(workouts.size, personalRecords.size, prefs.language) {
        runCatching {
            val streaks = com.franvi.gymlog.domain.StatsAnalyticsEngine.computeStreaks(workouts.map { it.dateIso }, com.franvi.gymlog.domain.DateUtil.todayIso())
            val weekVol = workouts.take(7).sumOf { it.totalVolumeKg }
            GymLogWidgetStore.updateSummary(
                context = context,
                streakDays = streaks.currentDays,
                weeklyVolumeLabel = com.franvi.gymlog.domain.UnitConverter.formatVolume(weekVol, prefs.weightUnit),
                workoutsCount = workouts.size,
                langCode = prefs.language.code
            )
        }
    }

    fun shareText(title: String, body: String, mime: String = "text/plain") {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(send, title))
    }

    GymLogTheme(themeMode = prefs.themeMode, accentPalette = prefs.accentPalette) {
        val tokens = LocalGymLogColors.current
        val reducedMotion = LocalReducedMotion.current
        CompositionLocalProvider(LocalAppStrings provides strings) {
            if (!session.isSignedIn && !guestSessionActive) {
                WelcomeAuthScreen(
                    language = prefs.language,
                    isSupabaseConfigured = viewModel.isSupabaseConfigured,
                    authState = authState,
                    onLanguageChange = viewModel::setLanguage,
                    onSignIn = viewModel::signIn,
                    onSignUp = viewModel::signUp,
                    onRecoverPassword = viewModel::recoverPassword,
                    onGoogleSignIn = viewModel::startGoogleSignIn,
                    onClearAuthState = viewModel::clearAuthState,
                    onContinueOffline = viewModel::continueOffline
                )
            } else if (showAuthModal) {
                BackHandler { viewModel.closeAuthModal() }
                WelcomeAuthScreen(
                    language = prefs.language,
                    isSupabaseConfigured = viewModel.isSupabaseConfigured,
                    authState = authState,
                    onLanguageChange = viewModel::setLanguage,
                    onSignIn = viewModel::signIn,
                    onSignUp = viewModel::signUp,
                    onRecoverPassword = viewModel::recoverPassword,
                    onGoogleSignIn = viewModel::startGoogleSignIn,
                    onClearAuthState = viewModel::clearAuthState,
                    onContinueOffline = { _, _ -> viewModel.closeAuthModal() },
                    onClose = viewModel::closeAuthModal
                )
            } else if (!prefs.onboardingCompleted && workouts.isEmpty() && routines.isEmpty()) {
                // Solo onboarding real: usuario sin entrenos NI rutinas. Con datos
                // existentes se ignora la bandera (ver self-heal arriba) y se entra
                // directo a Inicio.
                GuidedOnboardingFlow(
                    language = prefs.language,
                    initialFrequency = prefs.weeklyFrequency,
                    initialUnit = prefs.weightUnit,
                    initialPlatesCsv = prefs.availablePlatesKg,
                    initialDumbbellStep = prefs.dumbbellStepKg,
                    initialMachineStep = prefs.machineStepKg,
                    onComplete = { freq, unit, plates, dbStep, mStep, templates, _ ->
                        viewModel.finishOnboardingSetup(freq, unit, plates, dbStep, mStep, templates)
                    }
                )
            } else {
                val showFullActiveLogger = activeWorkout != null && !isWorkoutMinimized
                if (overlay != DrawerOverlay.NONE) BackHandler { overlay = DrawerOverlay.NONE }
                else if (showFullActiveLogger) BackHandler { viewModel.minimizeWorkout() }
                else if (currentTab != GymLogTab.HOME) BackHandler { currentTab = GymLogTab.HOME }

                val labelForTab: (GymLogTab) -> String = { tab ->
                    when (tab) {
                        GymLogTab.HOME -> if (isEs) "Inicio" else "Home"
                        GymLogTab.HISTORY -> if (isEs) "Historial" else "History"
                        GymLogTab.WORKOUT -> if (isEs) "Entreno" else "Workout"
                        GymLogTab.PROFILE -> if (isEs) "Perfil" else "Profile"
                    }
                }

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(drawerContainerColor = tokens.glass1) {
                            Spacer(Modifier.height(16.dp))
                            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                                GymLogLogo()
                            }
                            HorizontalDivider(color = tokens.hairline, modifier = Modifier.padding(vertical = 8.dp))
                            NavigationDrawerItem(
                                label = { Text(if (isEs) "Reloj y Salud" else "Watch & Health") },
                                icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                                selected = overlay == DrawerOverlay.WEARABLES,
                                onClick = {
                                    overlay = DrawerOverlay.WEARABLES
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_wearables")
                            )
                            NavigationDrawerItem(
                                label = { Text(if (isEs) "Ajustes" else "Settings") },
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                selected = overlay == DrawerOverlay.SETTINGS,
                                onClick = {
                                    overlay = DrawerOverlay.SETTINGS
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_settings")
                            )
                            NavigationDrawerItem(
                                label = { Text(if (isEs) "Tus datos y privacidad" else "Your Data & Privacy") },
                                icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                                selected = overlay == DrawerOverlay.PRIVACY,
                                onClick = {
                                    overlay = DrawerOverlay.PRIVACY
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_privacy")
                            )
                            NavigationDrawerItem(
                                label = { Text(if (isEs) "Ayuda y guía rápida" else "Help & Quick Guide") },
                                icon = { Icon(Icons.Default.HelpOutline, contentDescription = null) },
                                selected = overlay == DrawerOverlay.GUIDE,
                                onClick = {
                                    overlay = DrawerOverlay.GUIDE
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_guide")
                            )
                            if (session.isSignedIn) {
                                HorizontalDivider(color = tokens.hairline, modifier = Modifier.padding(vertical = 8.dp))
                                NavigationDrawerItem(
                                    label = { Text(strings.signOutAction, color = MaterialTheme.colorScheme.error) },
                                    icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    selected = false,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        showDrawerSignOutConfirm = true
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_sign_out")
                                )
                            }
                        }
                    }
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isExpanded = maxWidth >= 720.dp
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            // Toast oscuro dentro del tema: el Snackbar por defecto
                            // de Material3 es claro (inverseSurface) y destacaba como
                            // una franja blanca fuera de paleta tapando controles.
                            snackbarHost = {
                                SnackbarHost(snackbarHostState) { data ->
                                    Snackbar(
                                        snackbarData = data,
                                        shape = RoundedCornerShape(12.dp),
                                        containerColor = tokens.glass3,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        actionColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            bottomBar = {
                                if (!isExpanded && overlay == DrawerOverlay.NONE && !showFullActiveLogger) {
                                    Column {
                                        // Persistent minimized "Entrenamiento en curso" bar above the 3 tabs
                                        AnimatedVisibility(
                                            visible = activeWorkout != null && isWorkoutMinimized,
                                            enter = slideInVertically { it } + fadeIn(),
                                            exit = slideOutVertically { it } + fadeOut()
                                        ) {
                                            activeWorkout?.let { draft ->
                                                val elapsedSec = ((nowMs - draft.startedAtMs).coerceAtLeast(0L) / 1000L).toInt()
                                                val timerText = "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
                                                Surface(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                        .clickable { viewModel.resumeWorkout() }
                                                        .testTag("minimized_workout_bar"),
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = tokens.glass3,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = if (isEs) "Entrenamiento en curso" else "Workout in progress",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                            Text(
                                                                text = draft.title.ifBlank { if (isEs) "Entreno libre" else "Free workout" },
                                                                style = MaterialTheme.typography.titleSmall,
                                                                maxLines = 1
                                                            )
                                                        }
                                                        Text(
                                                            text = timerText,
                                                            style = MonoNumericStyle.copy(
                                                                fontSize = 15.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        )
                                                        Spacer(Modifier.width(10.dp))
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = MaterialTheme.colorScheme.primary
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                                                Text(
                                                                    if (isEs) "Reanudar" else "Resume",
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                    color = MaterialTheme.colorScheme.onPrimary
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
                                        NavigationBar(
                                            containerColor = tokens.glass1,
                                            windowInsets = WindowInsets.navigationBars,
                                            tonalElevation = 0.dp
                                        ) {
                                            GymLogTab.entries.forEach { tab ->
                                                val selected = tab == currentTab
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { currentTab = tab },
                                                    icon = {
                                                        Icon(
                                                            if (selected) tab.activeIcon else tab.inactiveIcon,
                                                            contentDescription = labelForTab(tab)
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = labelForTab(tab),
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                            ),
                                                            maxLines = 1
                                                        )
                                                    },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                                        indicatorColor = tokens.accentSoft,
                                                        unselectedIconColor = tokens.mutedText,
                                                        unselectedTextColor = tokens.mutedText
                                                    ),
                                                    modifier = Modifier.testTag("nav_${tab.route}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                if (isExpanded && overlay == DrawerOverlay.NONE && !showFullActiveLogger) {
                                    NavigationRail(containerColor = tokens.glass1, modifier = Modifier.fillMaxHeight()) {
                                        Spacer(Modifier.weight(0.5f))
                                        GymLogTab.entries.forEach { tab ->
                                            val selected = tab == currentTab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(if (selected) tab.activeIcon else tab.inactiveIcon, contentDescription = labelForTab(tab))
                                                },
                                                label = { Text(labelForTab(tab), maxLines = 1) },
                                                colors = NavigationRailItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = tokens.accentSoft,
                                                    unselectedIconColor = tokens.mutedText,
                                                    unselectedTextColor = tokens.mutedText
                                                ),
                                                modifier = Modifier.testTag("rail_${tab.route}")
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                    }
                                }

                                Box(
                                    modifier = Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    val contentModifier = if (isExpanded) Modifier.widthIn(max = 820.dp) else Modifier
                                    Box(modifier = contentModifier.fillMaxSize()) {
                                        when {
                                            overlay == DrawerOverlay.WEARABLES -> DrawerWearablesScreen(
                                                language = prefs.language,
                                                wearables = wearables,
                                                healthConsentAccepted = prefs.healthConsentAccepted,
                                                healthConnectStatus = viewModel.healthConnectStatus(),
                                                healthConnectPermissions = viewModel.healthConnectPermissions,
                                                lastSyncedEpochMs = prefs.lastSyncedEpochMs,
                                                onSetConsent = viewModel::setHealthConsentAccepted,
                                                onSyncNow = viewModel::syncHealthConnect,
                                                onShowMessage = viewModel::emitMessage,
                                                onBack = { overlay = DrawerOverlay.NONE }
                                            )
                                            overlay == DrawerOverlay.SETTINGS -> DrawerSettingsScreen(
                                                prefs = prefs,
                                                inbox = notificationsInbox,
                                                onBack = { overlay = DrawerOverlay.NONE },
                                                onSetLanguage = viewModel::setLanguage,
                                                onSetThemeMode = viewModel::setThemeMode,
                                                onSetAccent = viewModel::setAccentPalette,
                                                onSetWeightUnit = viewModel::setWeightUnit,
                                                onSetSoundChime = viewModel::setSoundChimeEnabled,
                                                onSetShowWarmups = viewModel::setShowWarmupSets,
                                                onSetRestSeconds = viewModel::setRestTimerSeconds,
                                                onSetRestAutoStart = viewModel::setRestAutoStart,
                                                onSetRestByExercise = viewModel::setRestByExerciseEnabled,
                                                onSetRestBySet = viewModel::setRestBySetEnabled,
                                                onSetAutoFillWeights = viewModel::setAutoFillWeights,
                                                onSetAvailablePlates = viewModel::setAvailablePlatesKg,
                                                onSetDumbbellStep = viewModel::setDumbbellStepKg,
                                                onSetMachineStep = viewModel::setMachineStepKg,
                                                onSetOneRmFormula = viewModel::setOneRmFormula,
                                                onSetEffortScale = viewModel::setEffortScale,
                                                onSetTrainingPhase = viewModel::setTrainingPhase,
                                                onSetWearablesSyncOnOpen = viewModel::setWearablesSyncOnOpen,
                                                onSetKeepScreenAwake = viewModel::setKeepScreenAwake,
                                                onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                                                onSetRemindersEnabled = viewModel::setRemindersEnabled,
                                                onSetReminderTimes = viewModel::setReminderTimes,
                                                onSetQuietHours = viewModel::setQuietHours,
                                                onSetBilboIncrement = viewModel::setBilboIncrementKg,
                                                onSetBilboDeload = viewModel::setBilboDeloadEnabled,
                                                onMarkAllRead = viewModel::markAllNotificationsRead,
                                                onRemoveNotification = viewModel::removeNotification,
                                                onClearInbox = viewModel::clearNotifications,
                                                onRelaunchOnboarding = {
                                                    overlay = DrawerOverlay.NONE
                                                    showReconfigurePlan = true
                                                },
                                                onOpenGuide = { overlay = DrawerOverlay.GUIDE },
                                                onShowMessage = viewModel::emitMessage,
                                                isSignedIn = session.isSignedIn,
                                                userEmail = session.email,
                                                outboxCount = outboxCount,
                                                onSignOut = {
                                                    overlay = DrawerOverlay.NONE
                                                    viewModel.signOut()
                                                }
                                            )
                                            overlay == DrawerOverlay.PRIVACY -> DrawerPrivacyCenterScreen(
                                                language = prefs.language,
                                                privacySummary = privacySummary,
                                                onRefreshSummary = viewModel::refreshPrivacySummary,
                                                onFlushOutbox = viewModel::syncNow,
                                                onExportJson = {
                                                    scope.launch {
                                                        val json = viewModel.exportAllDataJson()
                                                        shareText("GymLog_Export.json", json, "application/json")
                                                    }
                                                },
                                                onExportCsv = {
                                                    scope.launch {
                                                        val csv = viewModel.exportWorkoutsCsv()
                                                        shareText("GymLog_Workouts.csv", csv, "text/csv")
                                                    }
                                                },
                                                onDeleteCategory = viewModel::deleteDataCategory,
                                                onDiscardOutbox = viewModel::discardPendingOutbox,
                                                onClearCache = viewModel::clearLocalCache,
                                                onRevokeHealthConsent = viewModel::revokeHealthConsent,
                                                onDeleteAccount = {
                                                    overlay = DrawerOverlay.NONE
                                                    viewModel.deleteAccount()
                                                },
                                                onBack = { overlay = DrawerOverlay.NONE }
                                            )
                                            overlay == DrawerOverlay.GUIDE -> DrawerUsageGuideScreen(
                                                language = prefs.language,
                                                onMarkSeen = { viewModel.setGuideSeen(true) },
                                                onBack = { overlay = DrawerOverlay.NONE }
                                            )
                                            overlay == DrawerOverlay.MANAGE_ROUTINES -> Column(Modifier.fillMaxSize()) {
                                                RoutinesCardioScreen(
                                                    prefs = prefs,
                                                    exercises = exercises,
                                                    routines = routines,
                                                    routineBlocks = routineBlocks,
                                                    cardioSessions = cardioSessions,
                                                    isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                                    isSignedIn = session.isSignedIn,
                                                    isSyncing = isSyncing,
                                                    outboxCount = outboxCount,
                                                    onSyncNow = viewModel::syncNow,
                                                    onSaveRoutine = viewModel::saveRoutine,
                                                    onDeleteRoutine = viewModel::deleteRoutine,
                                                    onLaunchRoutine = { r, blocks ->
                                                        overlay = DrawerOverlay.NONE
                                                        viewModel.launchRoutine(r, blocks)
                                                        viewModel.resumeWorkout()
                                                    },
                                                    onResetRoutineToTemplate = viewModel::resetRoutineToTemplate,
                                                    onSaveCardio = viewModel::saveCardio,
                                                    onDeleteCardio = viewModel::deleteCardio,
                                                    contentBottomPadding = 24.dp
                                                )
                                            }
                                            showFullActiveLogger -> Column(modifier = Modifier.fillMaxSize()) {
                                                // Hevy-style Minimize header bar above active workout logger
                                                val draft = activeWorkout!!
                                                val elapsedSec = ((nowMs - draft.startedAtMs).coerceAtLeast(0L) / 1000L).toInt()
                                                val exById = remember(exercises) { exercises.associateBy { it.id } }
                                                val primaryMuscles = remember(draft.blocks, exById) {
                                                    buildSet {
                                                        draft.blocks.mapNotNull { exById[it.exerciseId] }.forEach { ex ->
                                                            // Clave canónica: la BD remota guarda
                                                            // "Pecho"/"Espalda" y el mapa busca
                                                            // "chest"/"back" (issue #126).
                                                            add(MuscleGroup.normalizeKey(ex.muscleGroup))
                                                            if (com.franvi.gymlog.ui.components.isForearmFocused(ex.muscleDetail, ex.nameEs, ex.nameEn)) {
                                                                add("forearms")
                                                            }
                                                        }
                                                    }
                                                }
                                                val secondaryMuscles = remember(primaryMuscles) {
                                                    buildSet {
                                                        if ("chest" in primaryMuscles) { add("shoulders"); add("arms") }
                                                        if ("back" in primaryMuscles) { add("arms"); add("forearms"); add("core") }
                                                        if ("shoulders" in primaryMuscles) { add("arms"); add("chest") }
                                                        if ("arms" in primaryMuscles) { add("forearms") }
                                                        if ("legs" in primaryMuscles) { add("core") }
                                                        if ("full_body" in primaryMuscles) {
                                                            addAll(listOf("chest", "back", "shoulders", "arms", "forearms", "core", "legs"))
                                                        }
                                                    } - primaryMuscles
                                                }
                                                Surface(color = tokens.glass1, modifier = Modifier.fillMaxWidth()) {
                                                    Column {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                        ) {
                                                            IconButton(
                                                                onClick = viewModel::minimizeWorkout,
                                                                modifier = Modifier.align(Alignment.CenterStart).testTag("minimize_workout_btn")
                                                            ) {
                                                                Icon(Icons.Default.ExpandMore, contentDescription = if (isEs) "Minimizar" else "Minimize")
                                                            }
                                                            Text(
                                                                text = "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60),
                                                                style = MonoNumericStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary),
                                                                modifier = Modifier.align(Alignment.Center),
                                                                maxLines = 1
                                                            )
                                                            Text(
                                                                text = "${draft.completedCount} ${if (isEs) "series" else "sets"}",
                                                                style = MonoNumericStyle.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
                                                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
                                                                maxLines = 1
                                                            )
                                                        }
                                                        HorizontalDivider(color = tokens.hairline)
                                                    }
                                                }
                                                Box(modifier = Modifier.weight(1f)) {
                                                    TrainScreen(
                                                        prefs = prefs,
                                                        exercises = exercises,
                                                        routines = routines,
                                                        routineBlocks = routineBlocks,
                                                        bilboCycles = bilboCycles,
                                                        latestWearable = wearables.firstOrNull(),
                                                        recentWorkouts = workouts,
                                                        allWorkoutSets = workoutSets,
                                                        personalRecords = personalRecords,
                                                        cardioSessions = cardioSessions,
                                                        latestBodyWeightKg = bodyMeasurements.firstOrNull()?.weightKg,
                                                        latestBodyWeightDateIso = bodyMeasurements.firstOrNull()?.dateIso,
                                                        prCount = personalRecords.size,
                                                        activeWorkout = activeWorkout,
                                                        savedSummary = savedSummary,
                                                        prCelebration = prCelebration,
                                                        outboxCount = outboxCount,
                                                        isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                                        isSignedIn = session.isSignedIn,
                                                        isSyncing = isSyncing,
                                                        onSyncNow = viewModel::syncNow,
                                                        onOpenLogin = viewModel::openAuthModal,
                                                        onStartWorkout = { viewModel.startFreeWorkout() },
                                                        onStartRestTimer = { sec -> viewModel.startRestTimer(sec) },
                                                        restTimer = restTimer,
                                                        onStartBlockRestTimer = { blockIdx, sec -> viewModel.startRestTimer(sec, blockIdx) },
                                                        onToggleRestTimerPause = viewModel::toggleRestTimerPause,
                                                        onAdjustRestTimer = viewModel::adjustRestTimer,
                                                        onSwitchRestTimerPreset = viewModel::switchRestTimerPreset,
                                                        onDismissRestTimer = viewModel::dismissRestTimer,
                                                        onSetRestAutoStart = viewModel::setRestAutoStart,
                                                        onSetRestTimerSeconds = viewModel::setRestTimerSeconds,
                                                        onToggleFavorite = viewModel::toggleFavorite,
                                                        onLaunchRoutine = { r, blocks -> viewModel.launchRoutine(r, blocks) },
                                                        onUpdateTitle = viewModel::updateWorkoutTitle,
                                                        onAddExercise = viewModel::addExerciseToWorkout,
                                                        onAddExercises = viewModel::addExercisesToWorkout,
                                                        onApplySuggestedWeight = viewModel::applySuggestedWeight,
                                                        onSaveWeeklyBodyWeight = viewModel::saveWeeklyBodyWeight,
                                                        onDismissWeeklyWeightPrompt = viewModel::dismissWeeklyWeightPrompt,
                                                        onRemoveExercise = viewModel::removeExerciseFromWorkout,
                                                        onAddSet = viewModel::addSetToBlock,
                                                        onRemoveSet = viewModel::removeSet,
                                                        onUpdateSet = viewModel::updateSet,
                                                        onEnableBilbo = viewModel::enableOrResetBilbo,
                                                        onFinishWorkout = viewModel::finishAndSaveWorkout,
                                                        onDiscardWorkout = viewModel::discardWorkout,
                                                        onDeleteWorkout = viewModel::deleteWorkout,
                                                        onDismissSavedSummary = viewModel::dismissSavedSummary,
                                                        onDismissPrCelebration = viewModel::dismissPrCelebration,
                                                        onNavigateToHealth = { overlay = DrawerOverlay.WEARABLES },
                                                        onNavigateToRoutines = { currentTab = GymLogTab.WORKOUT },
                                                        onNavigateToStats = { currentTab = GymLogTab.PROFILE },
                                                        contentBottomPadding = 28.dp
                                                    )
                                                }
                                            }
                                            else -> AnimatedContent(
                                                targetState = currentTab,
                                                transitionSpec = {
                                                    fadeIn(motionTween(200, reducedMotion)) togetherWith fadeOut(motionTween(150, reducedMotion))
                                                },
                                                label = "main_tab"
                                            ) { tab ->
                                                when (tab) {
                                                    GymLogTab.HOME -> TrainScreen(
                                                        prefs = prefs,
                                                        exercises = exercises,
                                                        routines = routines,
                                                        routineBlocks = routineBlocks,
                                                        bilboCycles = bilboCycles,
                                                        latestWearable = wearables.firstOrNull(),
                                                        recentWorkouts = workouts,
                                                        allWorkoutSets = workoutSets,
                                                        personalRecords = personalRecords,
                                                        cardioSessions = cardioSessions,
                                                        latestBodyWeightKg = bodyMeasurements.firstOrNull()?.weightKg,
                                                        latestBodyWeightDateIso = bodyMeasurements.firstOrNull()?.dateIso,
                                                        prCount = personalRecords.size,
                                                        activeWorkout = null, // Home stays clean when minimized!
                                                        savedSummary = savedSummary,
                                                        prCelebration = prCelebration,
                                                        outboxCount = outboxCount,
                                                        isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                                        isSignedIn = session.isSignedIn,
                                                        isSyncing = isSyncing,
                                                        onSyncNow = viewModel::syncNow,
                                                        onOpenLogin = viewModel::openAuthModal,
                                                        onStartWorkout = {
                                                            viewModel.startFreeWorkout()
                                                            viewModel.resumeWorkout()
                                                        },
                                                        onStartRestTimer = { sec -> viewModel.startRestTimer(sec) },
                                                        onLaunchRoutine = { r, blocks ->
                                                            viewModel.launchRoutine(r, blocks)
                                                            viewModel.resumeWorkout()
                                                        },
                                                        onUpdateTitle = viewModel::updateWorkoutTitle,
                                                        onAddExercise = viewModel::addExerciseToWorkout,
                                                        onAddExercises = viewModel::addExercisesToWorkout,
                                                        onApplySuggestedWeight = viewModel::applySuggestedWeight,
                                                        onSaveWeeklyBodyWeight = viewModel::saveWeeklyBodyWeight,
                                                        onDismissWeeklyWeightPrompt = viewModel::dismissWeeklyWeightPrompt,
                                                        onRemoveExercise = viewModel::removeExerciseFromWorkout,
                                                        onAddSet = viewModel::addSetToBlock,
                                                        onRemoveSet = viewModel::removeSet,
                                                        onUpdateSet = viewModel::updateSet,
                                                        onEnableBilbo = viewModel::enableOrResetBilbo,
                                                        onFinishWorkout = viewModel::finishAndSaveWorkout,
                                                        onDiscardWorkout = viewModel::discardWorkout,
                                                        onDeleteWorkout = viewModel::deleteWorkout,
                                                        onDismissSavedSummary = viewModel::dismissSavedSummary,
                                                        onDismissPrCelebration = viewModel::dismissPrCelebration,
                                                        onNavigateToHealth = { overlay = DrawerOverlay.WEARABLES },
                                                        onNavigateToRoutines = { currentTab = GymLogTab.WORKOUT },
                                                        onNavigateToStats = { currentTab = GymLogTab.PROFILE },
                                                        contentBottomPadding = if (restTimer.isVisible) 100.dp else 24.dp
                                                    )

                                                    GymLogTab.WORKOUT -> WorkoutHubScreen(
                                                        prefs = prefs,
                                                        exercises = exercises,
                                                        routines = routines,
                                                        routineBlocks = routineBlocks,
                                                        workouts = workouts,
                                                        cardioSessions = cardioSessions,
                                                        personalRecords = personalRecords,
                                                        goals = goals,
                                                        bilboCycles = bilboCycles,
                                                        isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                                        isSignedIn = session.isSignedIn,
                                                        isSyncing = isSyncing,
                                                        outboxCount = outboxCount,
                                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                                        onSyncNow = viewModel::syncNow,
                                                        onStartFreeWorkout = {
                                                            viewModel.startFreeWorkout()
                                                            viewModel.resumeWorkout()
                                                        },
                                                        onSelectActiveRoutine = viewModel::setActiveRoutine,
                                                        onLaunchRoutine = { r, blocks ->
                                                            viewModel.launchRoutine(r, blocks)
                                                            viewModel.resumeWorkout()
                                                        },
                                                        onInstallTemplate = viewModel::installRoutineTemplate,
                                                        onResetRoutineToTemplate = viewModel::resetRoutineToTemplate,
                                                        onSaveGpsCardio = { mod, dur, dist, kcal, _ ->
                                                            viewModel.saveCardio(mod, dur, dist, kcal, null, null, "GPS")
                                                        },
                                                        onToggleFavorite = viewModel::toggleFavorite,
                                                        onSaveNote = viewModel::saveExerciseNote,
                                                        onSaveGoal = viewModel::saveExerciseGoal,
                                                        onEnableBilbo = viewModel::enableOrResetBilbo,
                                                        onCreateExercise = viewModel::createExercise,
                                                        onDeleteCustomExercise = viewModel::deleteCustomExercise,
                                                        onTrainExerciseNow = { exId ->
                                                            viewModel.startWorkoutWithExercise(exId)
                                                            viewModel.resumeWorkout()
                                                        },
                                                        onRelaunchOnboarding = { showReconfigurePlan = true },
                                                        onOpenLegacyRoutines = { overlay = DrawerOverlay.MANAGE_ROUTINES },
                                                        contentBottomPadding = if (restTimer.isVisible) 100.dp else 24.dp
                                                    )

                                                    // La pestaña Historial existed en la barra
                                                    // pero el `when` no la cubría: el módulo no
                                                    // compilaba y, si compilara, la pestaña se
                                                    // habría quedado en blanco.
                                                    GymLogTab.HISTORY -> HistoryScreen(
                                                        prefs = prefs,
                                                        exercises = exercises,
                                                        workouts = workouts,
                                                        workoutSets = workoutSets,
                                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                                        onDeleteWorkout = viewModel::deleteWorkout,
                                                        contentBottomPadding = if (restTimer.isVisible) 100.dp else 24.dp
                                                    )

                                                    GymLogTab.PROFILE -> ProfileEvolutionScreen(
                                                        prefs = prefs,
                                                        session = session,
                                                        exercises = exercises,
                                                        workouts = workouts,
                                                        workoutSets = workoutSets,
                                                        personalRecords = personalRecords,
                                                        bodyMeasurements = bodyMeasurements,
                                                        progressPhotos = progressPhotos,
                                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                                        onOpenLogin = viewModel::openAuthModal,
                                                        onSaveBodyWeight = viewModel::saveWeeklyBodyWeight,
                                                        onSaveProgressPhoto = viewModel::saveProgressPhoto,
                                                        onDeleteProgressPhoto = viewModel::deleteProgressPhoto,
                                                        contentBottomPadding = if (restTimer.isVisible) 100.dp else 24.dp
                                                    )
                                                }
                                            }
                                        }

                                        if (!showFullActiveLogger) {
                                            RestTimerFloatingPill(
                                                state = restTimer,
                                                onTogglePause = viewModel::toggleRestTimerPause,
                                                onAdjust = viewModel::adjustRestTimer,
                                                onDismiss = viewModel::dismissRestTimer,
                                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            fun installReconfiguredPlan() {
                viewModel.setWeeklyFrequency(reconfigurePlanFreq)
                PrepopulateRoutines.buildDaySplitPlan(reconfigurePlanFreq).forEach {
                    viewModel.installRoutineTemplate(it)
                }
                showReconfigurePlan = false
                viewModel.emitMessage(
                    if (isEs) "Plan instalado (${reconfigurePlanFreq} días/sem)"
                    else "Plan installed (${reconfigurePlanFreq} days/wk)"
                )
            }

            if (showReconfigurePlan) {
                AlertDialog(
                    onDismissRequest = { showReconfigurePlan = false },
                    title = { Text(strings.reconfigurePlanTitle) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                strings.reconfigurePlanBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (1..7).forEach { d ->
                                    val selected = d == reconfigurePlanFreq
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { reconfigurePlanFreq = d }
                                            .testTag("reconfigure_freq_$d"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else tokens.glass2,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else tokens.border
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                "$d",
                                                style = MonoNumericStyle.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (routines.isNotEmpty()) showInstallPlanConfirm = true
                                else installReconfiguredPlan()
                            },
                            modifier = Modifier.testTag("reconfigure_install_btn")
                        ) {
                            Text(strings.installPlanCta(reconfigurePlanFreq))
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showReconfigurePlan = false }) {
                            Text(strings.cancel)
                        }
                    }
                )
            }

            if (showInstallPlanConfirm) {
                AlertDialog(
                    onDismissRequest = { showInstallPlanConfirm = false },
                    title = { Text(strings.installPlanConfirmTitle) },
                    text = { Text(strings.installPlanConfirmBody(reconfigurePlanFreq)) },
                    confirmButton = {
                        Button(
                            onClick = {
                                showInstallPlanConfirm = false
                                installReconfiguredPlan()
                            },
                            modifier = Modifier.testTag("install_plan_confirm_btn")
                        ) {
                            Text(if (isEs) "Instalar" else "Install")
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showInstallPlanConfirm = false }) {
                            Text(strings.cancel)
                        }
                    }
                )
            }

            if (showDrawerSignOutConfirm) {
                val signOutBody = buildString {
                    append(strings.signOutConfirmBody)
                    if (outboxCount > 0) {
                        append("\n\n")
                        append(strings.signOutPendingWarning)
                        append(" ($outboxCount)")
                    }
                }
                AlertDialog(
                    onDismissRequest = { showDrawerSignOutConfirm = false },
                    title = { Text(strings.signOutConfirmTitle) },
                    text = { Text(signOutBody) },
                    confirmButton = {
                        Button(
                            onClick = {
                                showDrawerSignOutConfirm = false
                                overlay = DrawerOverlay.NONE
                                viewModel.signOut()
                            },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text(strings.signOutAction)
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showDrawerSignOutConfirm = false }) {
                            Text(strings.cancel)
                        }
                    }
                )
            }

            if (showRationaleDialog) {
                AlertDialog(
                    onDismissRequest = { showRationaleDialog = false },
                    title = { Text(strings.healthConnectTitle) },
                    text = { Text(strings.healthConnectRationale) },
                    confirmButton = { Button(onClick = { showRationaleDialog = false }) { Text(strings.close) } }
                )
            }
        }
    }
}


