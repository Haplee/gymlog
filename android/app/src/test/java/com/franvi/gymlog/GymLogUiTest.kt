package com.franvi.gymlog

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.franvi.gymlog.data.health.HealthConnectStatus
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.RoutineBlockEntity
import com.franvi.gymlog.data.local.RoutineEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import com.franvi.gymlog.domain.AccentPalette
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.ThemeMode
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.i18n.stringsFor
import com.franvi.gymlog.ui.screens.DrawerSettingsScreen
import com.franvi.gymlog.ui.screens.DrawerWearablesScreen
import com.franvi.gymlog.ui.screens.HistoryScreen
import com.franvi.gymlog.ui.screens.RoutinesCardioScreen
import com.franvi.gymlog.ui.screens.TrainScreen
import com.franvi.gymlog.ui.screens.WelcomeAuthScreen
import com.franvi.gymlog.ui.screens.WorkoutHubScreen
import com.franvi.gymlog.ui.theme.GymLogTheme
import com.franvi.gymlog.ui.viewmodel.ActiveExerciseBlock
import com.franvi.gymlog.ui.viewmodel.ActiveWorkoutDraft
import com.franvi.gymlog.ui.viewmodel.AuthUiState
import com.franvi.gymlog.ui.viewmodel.DraftSet
import com.franvi.gymlog.ui.viewmodel.RestTimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class GymLogUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleExercises = listOf(
        ExerciseEntity(
            id = "ex_bench",
            nameEs = "Press Banca",
            nameEn = "Bench Press",
            muscleGroup = "chest",
            equipment = "barbell",
            movement = "compound",
            loadType = "external",
            isPublic = true
        ),
        ExerciseEntity(
            id = "ex_plank",
            nameEs = "Plancha",
            nameEn = "Plank",
            muscleGroup = "core",
            equipment = "bodyweight",
            movement = "isolation",
            loadType = "bodyweight",
            isPublic = true
        )
    )

    @Test
    fun routinesScreen_multiDayRoutineShowsDayPickerOnLaunch_andFiltersSelectedDay() {
        val routine = RoutineEntity(
            id = "r_pivote",
            name = "Pivote — 5 días",
            scheduledDay = 0,
            templateId = "tpl_pivote_5"
        )
        val blocks = listOf(
            RoutineBlockEntity(id = "b0", routineId = "r_pivote", exerciseId = "ex_bench", blockOrder = 0, targetSets = 3, targetReps = "8", restSeconds = 120, dayOfWeek = 0),
            RoutineBlockEntity(id = "b1", routineId = "r_pivote", exerciseId = "ex_plank", blockOrder = 1, targetSets = 3, targetReps = "45s", restSeconds = 60, dayOfWeek = 1, blockType = "timed_test")
        )

        var launchedBlocks: List<RoutineBlockEntity>? = null
        var resetCalledForId: String? = null

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    RoutinesCardioScreen(
                        prefs = UserPreferences(language = AppLanguage.ES),
                        exercises = sampleExercises,
                        routines = listOf(routine),
                        routineBlocks = blocks,
                        cardioSessions = emptyList(),
                        isSupabaseConfigured = false,
                        isSignedIn = false,
                        isSyncing = false,
                        outboxCount = 0,
                        onSyncNow = {},
                        onSaveRoutine = { _, _, _, _, _ -> },
                        onDeleteRoutine = {},
                        onLaunchRoutine = { _, picked -> launchedBlocks = picked },
                        onResetRoutineToTemplate = { id -> resetCalledForId = id },
                        onSaveCardio = { _, _, _, _, _, _, _ -> },
                        onDeleteCardio = {}
                    )
                }
            }
        }

        // Verify active-days badge is rendered ("L · M")
        composeRule.onNodeWithText("L · M").assertIsDisplayed()

        // Tap Launch -> multi-day picker BottomSheet must open
        composeRule.onNodeWithTag("launch_routine_r_pivote")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        val sheetNodes = composeRule.onAllNodes(
            androidx.compose.ui.test.hasTestTag("launch_day_picker_sheet"),
            useUnmergedTree = true
        ).fetchSemanticsNodes()
        if (sheetNodes.isEmpty()) {
            val tree = composeRule.onRoot().printToString()
            throw AssertionError("Sheet missing; launchedBlocks=${launchedBlocks?.size}; tree=\n$tree")
        }

        // Pick day 1 (Tuesday) -> launches ONLY day 1 block
        composeRule.onNode(
            androidx.compose.ui.test.hasTestTag("day_picker_option_1"),
            useUnmergedTree = true
        ).performClick()
        composeRule.waitForIdle()
        assertEquals(1, launchedBlocks?.size)
        assertEquals("ex_plank", launchedBlocks?.first()?.exerciseId)

        // Tap Reset button & confirm dialog
        composeRule.onNodeWithTag("reset_routine_r_pivote")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasText("Restablecer a plantilla") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()
        assertEquals("r_pivote", resetCalledForId)
    }

    @Test
    fun trainScreen_timedExerciseBlockShowsExerciseTimer_andBlockRestTriggerUsesBlockRestSeconds() {
        var startedRestSeconds: Int? = null
        val draft = ActiveWorkoutDraft(
            title = "Core & Empuje",
            blocks = listOf(
                ActiveExerciseBlock(
                    exerciseId = "ex_plank",
                    blockType = "timed_test",
                    restSeconds = 135,
                    sets = listOf(
                        DraftSet(
                            id = "set_1",
                            exerciseId = "ex_plank",
                            mode = "time",
                            durationInput = "45",
                            durationSeconds = 45
                        )
                    )
                )
            )
        )

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    TrainScreen(
                        prefs = UserPreferences(language = AppLanguage.ES),
                        exercises = sampleExercises,
                        routines = emptyList(),
                        routineBlocks = emptyList(),
                        bilboCycles = emptyList(),
                        latestWearable = null,
                        recentWorkouts = emptyList(),
                        allWorkoutSets = emptyList(),
                        personalRecords = emptyList(),
                        prCount = 0,
                        activeWorkout = draft,
                        savedSummary = null,
                        outboxCount = 0,
                        isSupabaseConfigured = false,
                        isSignedIn = false,
                        isSyncing = false,
                        onSyncNow = {},
                        onOpenLogin = {},
                        onStartWorkout = {},
                        onStartRestTimer = { sec -> startedRestSeconds = sec },
                        onLaunchRoutine = { _, _ -> },
                        onUpdateTitle = {},
                        onAddExercise = {},
                        onRemoveExercise = {},
                        onAddSet = {},
                        onRemoveSet = { _, _ -> },
                        onUpdateSet = { _, _, _ -> },
                        onEnableBilbo = { _, _ -> },
                        onFinishWorkout = {},
                        onDiscardWorkout = {},
                        onDeleteWorkout = {},
                        onDismissSavedSummary = {},
                        onNavigateToHealth = {},
                        onNavigateToRoutines = {},
                        onNavigateToStats = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("exercise_timer_bar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_timer_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_timer_reset").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_timer_apply").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("block_rest_timer_btn").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(135, startedRestSeconds)
    }

    @Test
    fun trainScreen_setProgression_rpeSelector_stopwatchMode_andRestPanelTransitions() {
        val initialSets = listOf(
            DraftSet(id = "s1", exerciseId = "ex_bench", weightInput = "60", repsInput = "10", isPr = true),
            DraftSet(id = "s2", exerciseId = "ex_bench", weightInput = "70", repsInput = "8"),
            DraftSet(id = "s3", exerciseId = "ex_bench", weightInput = "80", repsInput = "6")
        )
        var savedRestAutoStart = false
        var liveRestState by mutableStateOf(RestTimerState(isVisible = false))
        var draftState by mutableStateOf(
            ActiveWorkoutDraft(
                title = "Empuje",
                blocks = listOf(
                    ActiveExerciseBlock(
                        exerciseId = "ex_bench",
                        restSeconds = 120,
                        sets = initialSets
                    )
                )
            )
        )
        var prefsState by mutableStateOf(
            UserPreferences(language = AppLanguage.ES, restAutoStart = false, restTimerSeconds = 120)
        )

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    TrainScreen(
                        prefs = prefsState,
                        exercises = sampleExercises,
                        routines = emptyList(),
                        routineBlocks = emptyList(),
                        bilboCycles = emptyList(),
                        latestWearable = null,
                        recentWorkouts = emptyList(),
                        allWorkoutSets = emptyList(),
                        personalRecords = emptyList(),
                        prCount = 0,
                        activeWorkout = draftState,
                        savedSummary = null,
                        outboxCount = 0,
                        isSupabaseConfigured = false,
                        isSignedIn = false,
                        isSyncing = false,
                        onSyncNow = {},
                        onOpenLogin = {},
                        onStartWorkout = {},
                        onStartRestTimer = {},
                        restTimer = liveRestState,
                        onStartBlockRestTimer = { idx, sec ->
                            liveRestState = RestTimerState(
                                totalSeconds = sec,
                                remainingSeconds = sec,
                                isRunning = true,
                                isVisible = true,
                                blockIndex = idx
                            )
                        },
                        onToggleRestTimerPause = {
                            liveRestState = liveRestState.copy(isRunning = !liveRestState.isRunning)
                        },
                        onAdjustRestTimer = { delta ->
                            val next = (liveRestState.remainingSeconds + delta).coerceIn(5, 600)
                            liveRestState = liveRestState.copy(
                                remainingSeconds = next,
                                totalSeconds = maxOf(liveRestState.totalSeconds, next)
                            )
                        },
                        onSwitchRestTimerPreset = { sec ->
                            liveRestState = liveRestState.copy(totalSeconds = sec, remainingSeconds = sec)
                        },
                        onDismissRestTimer = {
                            liveRestState = RestTimerState(isVisible = false)
                        },
                        onSetRestAutoStart = { enabled ->
                            savedRestAutoStart = enabled
                            prefsState = prefsState.copy(restAutoStart = enabled)
                        },
                        onSetRestTimerSeconds = { sec ->
                            prefsState = prefsState.copy(restTimerSeconds = sec)
                        },
                        onLaunchRoutine = { _, _ -> },
                        onUpdateTitle = {},
                        onAddExercise = {},
                        onRemoveExercise = {},
                        onAddSet = { blockIdx ->
                            val blocks = draftState.blocks.toMutableList()
                            val b = blocks[blockIdx]
                            blocks[blockIdx] = b.copy(sets = b.sets + DraftSet(id = "s_${b.sets.size + 1}", exerciseId = "ex_bench"))
                            draftState = draftState.copy(blocks = blocks)
                        },
                        onRemoveSet = { blockIdx, setId ->
                            val blocks = draftState.blocks.toMutableList()
                            val b = blocks[blockIdx]
                            blocks[blockIdx] = b.copy(sets = b.sets.filterNot { it.id == setId })
                            draftState = draftState.copy(blocks = blocks)
                        },
                        onUpdateSet = { blockIdx, setId, updater ->
                            val blocks = draftState.blocks.toMutableList()
                            val b = blocks[blockIdx]
                            blocks[blockIdx] = b.copy(sets = b.sets.map { if (it.id == setId) updater(it) else it })
                            draftState = draftState.copy(blocks = blocks)
                        },
                        onEnableBilbo = { _, _ -> },
                        onFinishWorkout = {},
                        onDiscardWorkout = {},
                        onDeleteWorkout = {},
                        onDismissSavedSummary = {},
                        onNavigateToHealth = {},
                        onNavigateToRoutines = {},
                        onNavigateToStats = {}
                    )
                }
            }
        }

        // Diseño actual: solo se muestra una serie editable a la vez (la
        // primera sin confirmar); las confirmadas se resumen en filas
        // compactas y las pendientes aparecen cuando les toca.
        composeRule.onNodeWithTag("set_card_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pr_badge_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("set_card_2").assertDoesNotExist()

        // RPE de la serie activa (1): seleccionar 8 y después fallo (F).
        composeRule.onNodeWithTag("rpe_chip_1_8").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("8", draftState.blocks.first().sets.first().rpeInput)
        composeRule.onNodeWithTag("rpe_chip_1_F").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("F", draftState.blocks.first().sets.first().rpeInput)

        // Al confirmar la serie 1 aparece la siguiente pendiente (2).
        composeRule.onNodeWithTag("complete_set_button_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(draftState.blocks.first().sets.first().completed)
        composeRule.onNodeWithTag("set_card_2").performScrollTo().assertIsDisplayed()

        // «+ Serie» añade al final del plan (4 series en total).
        composeRule.onNodeWithTag("add_set_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(4, draftState.blocks.first().sets.size)

        // Eliminar la serie activa (2) la quita de la lista (quedan 3).
        val removeSet2 = composeRule.onNodeWithTag("remove_set_button_2").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        try {
            removeSet2.performClick()
            composeRule.mainClock.advanceTimeBy(300L)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        assertEquals(3, draftState.blocks.first().sets.size)

        composeRule.onNodeWithTag("mode_time_tab").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("exercise_timer_bar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_timer_display").assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_timer_toggle").assertIsDisplayed()

        composeRule.onNodeWithTag("rest_auto_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(savedRestAutoStart)

        composeRule.onNodeWithTag("rest_preset_90").performScrollTo().performClick()
        composeRule.onNodeWithTag("block_rest_timer_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rest_panel_active").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rest_countdown_text").assertTextEquals("01:30")

        composeRule.onNodeWithTag("rest_live_preset_180").performScrollTo().performClick()
        composeRule.onNodeWithTag("rest_live_plus").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rest_countdown_text").assertTextEquals("03:15")

        composeRule.onNodeWithTag("rest_pause_resume_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(liveRestState.isRunning)
        assertTrue(liveRestState.isVisible)
        composeRule.onNodeWithTag("rest_panel_active").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rest_skip_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rest_panel_idle").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trainScreen_restTimerRemainsVisibleAndControllableWhenManualOrHostCollapsed() {
        val draft = ActiveWorkoutDraft(
            title = "Empuje",
            blocks = listOf(
                ActiveExerciseBlock(
                    exerciseId = "ex_bench",
                    restSeconds = 120,
                    sets = listOf(
                        DraftSet(id = "s1", exerciseId = "ex_bench", weightInput = "60", repsInput = "10")
                    )
                ),
                ActiveExerciseBlock(
                    exerciseId = "ex_plank",
                    restSeconds = 60,
                    blockType = "timed_test",
                    sets = listOf(
                        DraftSet(
                            id = "s2",
                            exerciseId = "ex_plank",
                            mode = "time",
                            durationInput = "45",
                            durationSeconds = 45
                        )
                    )
                )
            )
        )
        var restState by mutableStateOf(RestTimerState(isVisible = false))
        var startedBlockIdx: Int? = null

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    TrainScreen(
                        prefs = UserPreferences(language = AppLanguage.ES, restAutoStart = false, restTimerSeconds = 120),
                        exercises = sampleExercises,
                        routines = emptyList(),
                        routineBlocks = emptyList(),
                        bilboCycles = emptyList(),
                        latestWearable = null,
                        recentWorkouts = emptyList(),
                        allWorkoutSets = emptyList(),
                        personalRecords = emptyList(),
                        prCount = 0,
                        activeWorkout = draft,
                        savedSummary = null,
                        outboxCount = 0,
                        isSupabaseConfigured = false,
                        isSignedIn = false,
                        isSyncing = false,
                        onSyncNow = {},
                        onOpenLogin = {},
                        onStartWorkout = {},
                        onStartRestTimer = {},
                        restTimer = restState,
                        onStartBlockRestTimer = { idx, sec ->
                            startedBlockIdx = idx
                            restState = RestTimerState(
                                totalSeconds = sec,
                                remainingSeconds = sec,
                                isRunning = true,
                                isVisible = true,
                                blockIndex = idx
                            )
                        },
                        onToggleRestTimerPause = {
                            restState = restState.copy(isRunning = !restState.isRunning)
                        },
                        onDismissRestTimer = {
                            restState = RestTimerState(isVisible = false)
                        },
                        onLaunchRoutine = { _, _ -> },
                        onUpdateTitle = {},
                        onAddExercise = {},
                        onRemoveExercise = {},
                        onAddSet = {},
                        onRemoveSet = { _, _ -> },
                        onUpdateSet = { _, _, _ -> },
                        onEnableBilbo = { _, _ -> },
                        onFinishWorkout = {},
                        onDiscardWorkout = {},
                        onDeleteWorkout = {},
                        onDismissSavedSummary = {},
                        onNavigateToHealth = {},
                        onNavigateToRoutines = {},
                        onNavigateToStats = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("manual_rest_timer_button"))
        composeRule.onNodeWithTag("manual_rest_timer_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, startedBlockIdx)
        composeRule.onAllNodesWithTag("rest_panel_active").assertCountEquals(1)
        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("rest_panel_active"))
        composeRule.onNodeWithTag("rest_panel_active").assertIsDisplayed()
        composeRule.onNodeWithTag("rest_countdown_text").assertTextEquals("02:00")

        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("exercise_list_item_ex_plank"))
        composeRule.onNodeWithTag("exercise_list_item_ex_plank").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("rest_panel_active").assertCountEquals(1)
        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("rest_panel_active"))
        composeRule.onNodeWithTag("rest_panel_active").assertIsDisplayed()
        composeRule.onNodeWithTag("rest_countdown_text").assertTextEquals("02:00")
        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("rest_skip_btn"))
        composeRule.onNodeWithTag("rest_skip_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("exercise_list_item_ex_bench"))
        composeRule.onNodeWithTag("exercise_list_item_ex_bench").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("rest_panel_active").assertCountEquals(1)
        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("rest_countdown_text"))
        composeRule.onNodeWithTag("rest_countdown_text").assertTextEquals("02:00")
        composeRule.onNodeWithTag("train_screen_list").performScrollToNode(hasTestTag("rest_skip_btn"))
        composeRule.onNodeWithTag("rest_skip_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("rest_skip_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("rest_panel_active").assertCountEquals(0)
    }

    @Test
    fun drawerWearablesScreen_displaysPermissionsControlsWhenAvailableAndNoticeWhenUnavailable() {
        var consentChanged = false
        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    DrawerWearablesScreen(
                        language = AppLanguage.ES,
                        wearables = emptyList(),
                        healthConsentAccepted = false,
                        healthConnectStatus = HealthConnectStatus.AVAILABLE,
                        healthConnectPermissions = setOf("perm_steps"),
                        onSetConsent = { consentChanged = it },
                        onSyncNow = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("connect_hc_button").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_hc_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hc_consent_switch").performClick()
        assertTrue(consentChanged)
    }

    @Test
    fun welcomeAuthScreen_googleButtonDisplaysAndHandlesClickAndLoadingErrorStates() {
        var googleClicks = 0
        var authState by mutableStateOf<AuthUiState>(AuthUiState.Idle)

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    WelcomeAuthScreen(
                        language = AppLanguage.ES,
                        isSupabaseConfigured = false,
                        authState = authState,
                        onLanguageChange = {},
                        onSignIn = { _, _ -> },
                        onSignUp = { _, _, _, _ -> },
                        onRecoverPassword = {},
                        onGoogleSignIn = { googleClicks++ },
                        onClearAuthState = {},
                        onContinueOffline = { _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("auth_google_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, googleClicks)

        authState = AuthUiState.Loading
        composeRule.waitForIdle()
        composeRule.onNodeWithText(stringsFor(AppLanguage.ES).loadingGoogle).assertIsDisplayed()

        authState = AuthUiState.Error(stringsFor(AppLanguage.ES).errorGoogleCancelado)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(stringsFor(AppLanguage.ES).errorGoogleCancelado).assertIsDisplayed()
    }

    @Test
    fun trainScreen_emptyFreeWorkoutShowsQuickSearchAndWarmupPreservesEffort() {
        var addedId: String? = null
        var warmupSet by mutableStateOf(
            DraftSet(id = "w1", exerciseId = "ex_bench", weightInput = "40", repsInput = "10", isWarmup = true)
        )
        var showEmptyDraft by mutableStateOf(true)

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    TrainScreen(
                        prefs = UserPreferences(language = AppLanguage.ES, restAutoStart = false),
                        exercises = sampleExercises,
                        routines = emptyList(),
                        routineBlocks = emptyList(),
                        bilboCycles = emptyList(),
                        latestWearable = null,
                        recentWorkouts = emptyList(),
                        allWorkoutSets = emptyList(),
                        personalRecords = emptyList(),
                        prCount = 0,
                        activeWorkout = if (showEmptyDraft) {
                            ActiveWorkoutDraft(title = "Libre")
                        } else {
                            ActiveWorkoutDraft(
                                title = "Libre",
                                blocks = listOf(ActiveExerciseBlock(exerciseId = "ex_bench", sets = listOf(warmupSet)))
                            )
                        },
                        savedSummary = null,
                        outboxCount = 0,
                        isSupabaseConfigured = false,
                        isSignedIn = false,
                        isSyncing = false,
                        onSyncNow = {},
                        onOpenLogin = {},
                        onStartWorkout = {},
                        onStartRestTimer = {},
                        onLaunchRoutine = { _, _ -> },
                        onUpdateTitle = {},
                        onAddExercise = { addedId = it },
                        onRemoveExercise = {},
                        onAddSet = {},
                        onRemoveSet = { _, _ -> },
                        onUpdateSet = { _, _, updater -> warmupSet = updater(warmupSet) },
                        onEnableBilbo = { _, _ -> },
                        onFinishWorkout = {},
                        onDiscardWorkout = {},
                        onDeleteWorkout = {},
                        onDismissSavedSummary = {},
                        onNavigateToHealth = {},
                        onNavigateToRoutines = {},
                        onNavigateToStats = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("free_workout_quick_search").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_exercise_empty_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("quick_add_exercise_ex_bench").performScrollTo().performClick()
        assertEquals("ex_bench", addedId)

        showEmptyDraft = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rpe_chip_1_7").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(warmupSet.isWarmup)
        assertEquals("7", warmupSet.rpeInput)
    }

    @Test
    fun workoutHubScreen_persistsActiveRoutineSelectionAcrossMultipleRoutines() {
        var selectedRoutineId: String? = null
        val r1 = RoutineEntity(id = "r1", name = "Torso", scheduledDay = 0)
        val r2 = RoutineEntity(id = "r2", name = "Pierna", scheduledDay = 1)
        val blocks = listOf(
            RoutineBlockEntity(routineId = "r1", exerciseId = "ex_bench", blockOrder = 0, dayOfWeek = 0),
            RoutineBlockEntity(routineId = "r2", exerciseId = "ex_plank", blockOrder = 0, dayOfWeek = 1)
        )

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    WorkoutHubScreen(
                        prefs = UserPreferences(language = AppLanguage.ES, activeRoutineId = "r2"),
                        exercises = sampleExercises,
                        routines = listOf(r1, r2),
                        routineBlocks = blocks,
                        workouts = emptyList(),
                        cardioSessions = emptyList(),
                        personalRecords = emptyList(),
                        goals = emptyList(),
                        bilboCycles = emptyList(),
                        isSupabaseConfigured = false,
                        isSignedIn = false,
                        isSyncing = false,
                        outboxCount = 0,
                        onOpenDrawer = {},
                        onSyncNow = {},
                        onStartFreeWorkout = {},
                        onSelectActiveRoutine = { selectedRoutineId = it },
                        onLaunchRoutine = { _, _ -> },
                        onInstallTemplate = {},
                        onSaveGpsCardio = { _, _, _, _, _ -> },
                        onToggleFavorite = { _, _ -> },
                        onSaveNote = { _, _ -> },
                        onSaveGoal = { _, _ -> },
                        onEnableBilbo = { _, _ -> },
                        onCreateExercise = { _, _, _, _, _, _, _, _ -> },
                        onDeleteCustomExercise = {},
                        onTrainExerciseNow = {},
                        onRelaunchOnboarding = {},
                        onOpenLegacyRoutines = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("free_empty_workout_secondary_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("active_routine_chip_0").assertIsDisplayed().performClick()
        assertEquals("r1", selectedRoutineId)
    }

    @Test
    fun drawerSettingsScreen_signOutButtonVisibilityAndConfirmDialog() {
        var signedIn by mutableStateOf(false)
        var signOutCount = 0

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ES)) {
                    DrawerSettingsScreen(
                        prefs = UserPreferences(language = AppLanguage.ES),
                        inbox = emptyList(),
                        onBack = {},
                        onSetLanguage = {},
                        onSetThemeMode = {},
                        onSetAccent = {},
                        onSetWeightUnit = {},
                        onSetSoundChime = {},
                        onSetShowWarmups = {},
                        onSetRestSeconds = {},
                        onSetRestAutoStart = {},
                        onSetRestByExercise = {},
                        onSetRestBySet = {},
                        onSetAutoFillWeights = {},
                        onSetAvailablePlates = {},
                        onSetDumbbellStep = {},
                        onSetMachineStep = {},
                        onSetOneRmFormula = {},
                        onSetEffortScale = {},
                        onSetTrainingPhase = {},
                        onSetWearablesSyncOnOpen = {},
                        onSetKeepScreenAwake = {},
                        onSetNotificationsEnabled = {},
                        onSetRemindersEnabled = {},
                        onSetReminderTimes = {},
                        onSetQuietHours = {},
                        onSetBilboIncrement = {},
                        onSetBilboDeload = {},
                        onMarkAllRead = {},
                        onRemoveNotification = {},
                        onClearInbox = {},
                        onRelaunchOnboarding = {},
                        onOpenGuide = {},
                        isSignedIn = signedIn,
                        userEmail = "athlete@gymlog.app",
                        outboxCount = 2,
                        onSignOut = { signOutCount++ }
                    )
                }
            }
        }

        // Hidden when signed out
        composeRule.onAllNodesWithTag("sign_out_button").assertCountEquals(0)

        // Visible when signed in, opens confirmation with pending warning, invokes callback on confirm
        signedIn = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sign_out_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(stringsFor(AppLanguage.ES).signOutConfirmTitle).assertIsDisplayed()
        composeRule.onNodeWithTag("sign_out_confirm_button").assertIsDisplayed().performClick()
        assertEquals(1, signOutCount)
    }

    @Test
    fun historyScreen_listsCompletedWorkouts_expandsSets_andFiltersByExercise() {
        val strings = stringsFor(AppLanguage.ES)
        val workout = WorkoutEntity(
            id = "w1",
            title = "Torso",
            dateIso = "2026-12-20",
            startedAtMs = 1_766_272_000_000,
            finishedAtMs = 1_766_275_600_000,
            durationMinutes = 60,
            totalVolumeKg = 5000.0,
            completedSets = 2,
            status = "completed"
        )
        val discarded = workout.copy(id = "w2", status = "discarded")
        val sets = listOf(
            WorkoutSetEntity(id = "s1", workoutId = "w1", exerciseId = "ex_bench", setOrder = 0, weightKg = 80.0, reps = 10),
            WorkoutSetEntity(id = "s2", workoutId = "w1", exerciseId = "ex_bench", setOrder = 1, weightKg = 82.5, reps = 8),
            WorkoutSetEntity(id = "s3", workoutId = "w2", exerciseId = "ex_plank", setOrder = 0, weightKg = 0.0, reps = 0, durationSeconds = 45)
        )

        var deletedId: String? = null

        composeRule.setContent {
            GymLogTheme(themeMode = ThemeMode.DARK, accentPalette = AccentPalette.EMERALD) {
                CompositionLocalProvider(LocalAppStrings provides strings) {
                    HistoryScreen(
                        prefs = UserPreferences(language = AppLanguage.ES),
                        exercises = sampleExercises,
                        workouts = listOf(workout, discarded),
                        workoutSets = sets,
                        onOpenDrawer = {},
                        onDeleteWorkout = { deletedId = it }
                    )
                }
            }
        }

        // Only completed workouts are listed; discarded ones never appear
        composeRule.onNodeWithTag("history_workout_w1").assertIsDisplayed()
        composeRule.onNodeWithText("Torso").assertIsDisplayed()
        composeRule.onNodeWithTag("history_workout_w2").assertDoesNotExist()

        // Expanding a workout reveals its exercises and sets
        composeRule.onNodeWithTag("history_workout_w1").performClick()
        composeRule.onNodeWithTag("history_workout_sets_w1").assertIsDisplayed()
        composeRule.onNodeWithText("Press Banca").assertIsDisplayed()

        // Searching by an exercise that is not in the workout hides it (no results state)
        composeRule.onNodeWithTag("history_search_field").performTextInput("plancha")
        composeRule.onNodeWithText(strings.noResultsTitle).assertIsDisplayed()
        composeRule.onNodeWithTag("history_clear_search_btn").performClick()
        composeRule.onNodeWithTag("history_workout_w1").assertIsDisplayed()

        // The workout is still expanded after clearing; delete opens the confirmation dialog
        composeRule.onNodeWithTag("history_delete_w1").performScrollTo().performClick()
        composeRule.onNodeWithText(strings.historyDeleteTitle).assertIsDisplayed()
        composeRule.onNodeWithText(strings.cancel).performClick()
        composeRule.waitForIdle()
        assertEquals(null, deletedId)
        composeRule.onNodeWithTag("history_workout_w1").assertIsDisplayed()
    }
}
