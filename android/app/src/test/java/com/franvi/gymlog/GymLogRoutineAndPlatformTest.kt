package com.franvi.gymlog

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.TextView
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.franvi.gymlog.data.health.HealthConnectManager
import com.franvi.gymlog.data.health.HealthConnectStatus
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.GymLogDatabase
import com.franvi.gymlog.data.local.PreferencesStore
import com.franvi.gymlog.data.local.PrepopulateExercises
import com.franvi.gymlog.data.local.RoutineBlockEntity
import com.franvi.gymlog.data.local.RoutineEntity
import com.franvi.gymlog.data.local.UserRoutineStateEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import com.franvi.gymlog.data.remote.RemoteWorkoutParser
import com.franvi.gymlog.data.remote.UserRoutinesMerger
import com.franvi.gymlog.data.repository.GymLogRepository
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.ExerciseHistoryResolver
import com.franvi.gymlog.domain.PrepopulateRoutines
import com.franvi.gymlog.platform.BootReminderReceiver
import com.franvi.gymlog.platform.GymLogWidgetProvider
import com.franvi.gymlog.platform.GymLogWidgetStore
import com.franvi.gymlog.platform.ReminderScheduler
import com.franvi.gymlog.ui.viewmodel.GymLogViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GymLogRoutineAndPlatformTest {

    private lateinit var context: Context
    private lateinit var db: GymLogDatabase
    private lateinit var prefs: PreferencesStore
    private lateinit var repo: GymLogRepository
    private val testDispatcher = StandardTestDispatcher()
    private val createdViewModels = mutableListOf<GymLogViewModel>()

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GymLogDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.exerciseDao().upsertAll(PrepopulateExercises.publicCatalog)
        prefs = PreferencesStore(context)
        repo = GymLogRepository(db, prefs, HealthConnectManager(context), context)
        // Ensure the DataStore file is loaded before any ViewModel init/collector
        // coroutine starts writing to it (Windows rename race in FileStorage).
        prefs.preferencesFlow.first()
    }

    @After
    fun tearDown() {
        createdViewModels.forEach { it.viewModelScope.cancel() }
        createdViewModels.clear()
        db.close()
        Dispatchers.resetMain()
    }

    private fun newViewModel(): GymLogViewModel =
        GymLogViewModel(repo).also { createdViewModels += it }

    private suspend fun kotlinx.coroutines.test.TestScope.awaitUntil(condition: () -> Boolean) {
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3000) {
                while (!condition()) {
                    testScheduler.advanceUntilIdle()
                    kotlinx.coroutines.yield()
                }
            }
        }
    }

    private suspend fun kotlinx.coroutines.test.TestScope.drainBackgroundWrites() {
        // DataStore serializes edits: each barrier edit completes only after any
        // previously submitted ViewModel write. Run the scheduler first so queued
        // ViewModel collectors submit their pending edit, then settle any emission
        // left pending in StateFlow.
        repeat(3) {
            testScheduler.runCurrent()
            prefs.setActiveWorkoutDraftJson("")
        }
        testScheduler.runCurrent()
    }

    // ---- Tombstones & Multi-Day Envelope Merge ----

    @Test
    fun merger_respectsDeletedRoutineTombstonesUnlessRecreatedNewer() {
        val remote = mapOf<String, Any?>(
            "activeRoutineId" to "r_del",
            "activeRoutineUpdatedAt" to "2026-12-20T10:00:00.000Z",
            "deletedRoutineIds" to listOf("r_del"),
            "deletedRoutinesUpdatedAt" to "2026-12-21T12:00:00.000Z",
            "routines" to listOf(
                mapOf("id" to "r_del", "name" to "Stale Deleted", "updatedAt" to "2026-12-19T08:00:00.000Z"),
                mapOf("id" to "r_keep", "name" to "Kept", "updatedAt" to "2026-12-20T08:00:00.000Z")
            )
        )
        val local = mapOf<String, Any?>(
            "deletedRoutineIds" to listOf("r_old_del"),
            "deletedRoutinesUpdatedAt" to "2026-12-21T11:00:00.000Z",
            "routines" to listOf(
                mapOf("id" to "r_old_del", "name" to "Recreated", "updatedAt" to "2026-12-22T09:00:00.000Z")
            )
        )

        val merged = UserRoutinesMerger.mergeEnvelopes(remote, local)
        @Suppress("UNCHECKED_CAST")
        val routines = merged["routines"] as List<Map<String, Any?>>
        val ids = routines.mapNotNull { it["id"]?.toString() }

        assertFalse("Tombstoned older routine must be excluded", "r_del" in ids)
        assertTrue("Non-tombstoned routine must remain", "r_keep" in ids)
        assertTrue("Newer re-creation after tombstone must survive", "r_old_del" in ids)
        assertEquals("Stale activeRoutineId should fall back to surviving routine", "r_keep", merged["activeRoutineId"])
    }

    // ---- Repository Multi-Day Persistence, Tombstones & Reset to Template ----

    @Test
    fun repository_installPivote5PreservesAll5Days_andResetFixesFlattenedCopy() = runTest {
        val pivoteTemplate = PrepopulateRoutines.templates.first { it.id == "tpl_pivote_5" }
        val installedId = repo.installRoutineTemplate(pivoteTemplate, AppLanguage.ES)
        assertTrue(installedId.startsWith("custom-"))

        val blocks = db.routineDao().getBlocksForRoutine(installedId)
        val days = blocks.mapNotNull { it.dayOfWeek }.distinct().sorted()
        assertEquals(listOf(0, 1, 2, 3, 4), days)

        // Simulate corrupted/flattened copy where all blocks were placed on Monday (0)
        val corruptedId = "custom-flattened-1"
        val flattenedRoutine = RoutineEntity(
            id = corruptedId,
            name = "Pivote — 5 días (copia)",
            scheduledDay = 0,
            notes = "Aplanada",
            createdAtMs = 1000L,
            templateId = "tpl_pivote_5"
        )
        val flattenedBlocks = blocks.mapIndexed { idx, b ->
            b.copy(id = "flat-$idx", routineId = corruptedId, dayOfWeek = 0)
        }
        db.routineDao().saveRoutineWithBlocks(flattenedRoutine, flattenedBlocks)

        val resetOk = repo.resetRoutineToTemplate(corruptedId, AppLanguage.ES)
        assertTrue(resetOk)

        val routinesAfter = db.routineDao().getRoutinesOnce()
        assertFalse(routinesAfter.any { it.id == corruptedId })
        assertFalse(routinesAfter.any { it.id == installedId })
        assertEquals(1, routinesAfter.size)

        val cleanRoutine = routinesAfter.first()
        assertTrue(cleanRoutine.id.startsWith("custom-"))
        assertEquals("tpl_pivote_5", cleanRoutine.templateId)

        val cleanBlocks = db.routineDao().getBlocksForRoutine(cleanRoutine.id)
        assertEquals(listOf(0, 1, 2, 3, 4), cleanBlocks.mapNotNull { it.dayOfWeek }.distinct().sorted())

        // Verify local envelope state recorded tombstones for deleted copies
        val stateJson = db.routineDao().getUserRoutineState("local")?.routineJson.orEmpty()
        assertTrue(stateJson.contains(corruptedId))
        assertTrue(stateJson.contains("deletedRoutineIds"))
    }

    @Test
    fun repository_deleteRoutineWritesTombstoneAndBlocksStaleRemoteResurrection() = runTest {
        val sampleBlocks = listOf(
            RoutineBlockEntity(
                routineId = "",
                exerciseId = "pub_bench_barbell",
                blockOrder = 0,
                blockType = "strength",
                targetSets = 3,
                targetReps = "8",
                restSeconds = 120,
                dayOfWeek = 2
            )
        )
        repo.saveRoutine("Mi Rutina", 2, "Notas", sampleBlocks, existingId = "custom-keep-check")
        assertEquals(1, db.routineDao().getRoutinesOnce().size)

        repo.deleteRoutine("custom-keep-check")
        assertTrue(db.routineDao().getRoutinesOnce().isEmpty())

        // Simulate projecting an older remote envelope still carrying custom-keep-check alongside a tombstone
        val state = db.routineDao().getUserRoutineState("local")
        assertNotNull(state)
        assertTrue(state!!.routineJson.contains("custom-keep-check"))

        val staleRemoteWithTombstone = mapOf<String, Any?>(
            "deletedRoutineIds" to listOf("custom-keep-check"),
            "deletedRoutinesUpdatedAt" to "2026-12-30T10:00:00.000Z",
            "routines" to listOf(
                mapOf(
                    "id" to "custom-keep-check",
                    "name" to "Mi Rutina",
                    "updatedAt" to "2026-12-20T10:00:00.000Z",
                    "exercises" to emptyList<Any>()
                )
            )
        )
        repo.projectRemoteEnvelopeToLocalTables(staleRemoteWithTombstone)
        assertTrue("Tombstoned routine must stay deleted after envelope projection", db.routineDao().getRoutinesOnce().isEmpty())
    }

    // ---- ViewModel: Day-Filtered Launch & Exercise/Default Rest Timer Rules ----

    @Test
    fun viewModel_launchRoutineDayFilter_andUpdateSetRestTimerRespectPreferences() = runTest {
        prefs.setRestAutoStart(true)
        prefs.setRestByExerciseEnabled(true)
        prefs.setRestTimerSeconds(90)

        val viewModel = newViewModel()
        val collectorJob = backgroundScope.launch { viewModel.preferences.collect {} }
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3000) {
                while (!viewModel.preferences.value.restAutoStart || !viewModel.preferences.value.restByExerciseEnabled || viewModel.preferences.value.restTimerSeconds != 90) {
                    kotlinx.coroutines.delay(10)
                }
            }
        }

        val routine = RoutineEntity(id = "r_multi", name = "Torso/Pierna", scheduledDay = 0, templateId = "tpl_pivote_5")
        val day0Block = RoutineBlockEntity(
            routineId = "r_multi",
            exerciseId = "pub_bench_barbell",
            blockOrder = 0,
            targetSets = 2,
            targetReps = "8",
            restSeconds = 150,
            dayOfWeek = 0
        )
        val day1Block = RoutineBlockEntity(
            routineId = "r_multi",
            exerciseId = "pub_squat",
            blockOrder = 1,
            targetSets = 2,
            targetReps = "5",
            restSeconds = 210,
            dayOfWeek = 1
        )

        viewModel.launchRoutine(
            routine = routine,
            blocks = listOf(day0Block, day1Block),
            dayFilter = 1,
            dayLabel = "Martes"
        )
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3000) {
                while (viewModel.activeWorkout.value == null) {
                    testScheduler.advanceUntilIdle()
                    kotlinx.coroutines.delay(10)
                }
            }
        }

        val draft = viewModel.activeWorkout.value
        assertNotNull(draft)
        assertEquals("Torso/Pierna · Martes", draft!!.title)
        assertEquals(1, draft.blocks.size)
        assertEquals("pub_squat", draft.blocks.first().exerciseId)
        assertEquals(210, draft.blocks.first().restSeconds)

        // Complete first set with restByExerciseEnabled = true -> starts 210s timer
        val firstSetId = draft.blocks.first().sets.first().id
        viewModel.updateSet(0, firstSetId) { it.copy(weightInput = "100", repsInput = "5", completed = true) }
        assertEquals(210, viewModel.restTimer.value.totalSeconds)
        assertTrue(viewModel.restTimer.value.isRunning)
        assertEquals(0, viewModel.restTimer.value.blockIndex)

        // Switch restByExerciseEnabled = false -> uses default 90s
        prefs.setRestByExerciseEnabled(false)
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3000) {
                while (viewModel.preferences.value.restByExerciseEnabled) {
                    kotlinx.coroutines.delay(10)
                }
            }
        }
        val secondSetId = viewModel.activeWorkout.value!!.blocks.first().sets[1].id
        viewModel.updateSet(0, secondSetId) { it.copy(weightInput = "100", repsInput = "5", completed = true) }
        assertEquals(90, viewModel.restTimer.value.totalSeconds)

        // Turn restAutoStart = false -> timer does not overwrite dismissed state
        viewModel.dismissRestTimer()
        prefs.setRestAutoStart(false)
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3000) {
                while (viewModel.preferences.value.restAutoStart) {
                    kotlinx.coroutines.delay(10)
                }
            }
        }
        viewModel.addSetToBlock(0)
        val thirdSetId = viewModel.activeWorkout.value!!.blocks.first().sets.last().id
        viewModel.updateSet(0, thirdSetId) { it.copy(weightInput = "100", repsInput = "5", completed = true) }
        assertFalse(viewModel.restTimer.value.isRunning)

        viewModel.dismissRestTimer()
        collectorJob.cancel()
        drainBackgroundWrites()
    }

    @Test
    fun viewModel_parseRpeNumeric_supportsFailureCommaAndInvalidInput() = runTest {
        val viewModel = newViewModel()

        assertEquals(10.0, viewModel.parseRpeNumeric("F") ?: -1.0, 0.0001)
        assertEquals(10.0, viewModel.parseRpeNumeric("f") ?: -1.0, 0.0001)
        assertEquals(7.5, viewModel.parseRpeNumeric("7,5") ?: -1.0, 0.0001)
        assertEquals(7.5, viewModel.parseRpeNumeric("7.5") ?: -1.0, 0.0001)
        assertNull(viewModel.parseRpeNumeric("abc"))
        assertNull(viewModel.parseRpeNumeric(""))
    }

    @Test
    fun viewModel_restTimerBlockIndex_andSwitchPresetPreservesElapsed() = runTest {
        prefs.setRestTimerSeconds(90)
        val viewModel = newViewModel()

        viewModel.startRestTimer(90, 2)
        assertEquals(2, viewModel.restTimer.value.blockIndex)
        assertTrue(viewModel.restTimer.value.isVisible)
        assertTrue(viewModel.restTimer.value.isRunning)

        testScheduler.advanceTimeBy(5_000)
        testScheduler.runCurrent()
        assertEquals(85, viewModel.restTimer.value.remainingSeconds)

        viewModel.switchRestTimerPreset(180)
        assertEquals(180, viewModel.restTimer.value.totalSeconds)
        assertEquals(175, viewModel.restTimer.value.remainingSeconds)
        assertEquals(2, viewModel.restTimer.value.blockIndex)
        assertTrue(viewModel.restTimer.value.isRunning)

        viewModel.switchRestTimerPreset(999)
        assertEquals(600, viewModel.restTimer.value.totalSeconds)
        assertEquals(595, viewModel.restTimer.value.remainingSeconds)
        assertEquals(2, viewModel.restTimer.value.blockIndex)
        assertTrue(viewModel.restTimer.value.isRunning)

        viewModel.dismissRestTimer()
        assertFalse(viewModel.restTimer.value.isVisible)

        viewModel.switchRestTimerPreset(10)
        assertTrue(viewModel.restTimer.value.isVisible)
        assertEquals(15, viewModel.restTimer.value.totalSeconds)
        assertEquals(15, viewModel.restTimer.value.remainingSeconds)
        assertTrue(viewModel.restTimer.value.isRunning)
        assertNull(viewModel.restTimer.value.blockIndex)

        viewModel.dismissRestTimer()
        viewModel.startRestTimer(5)
        assertEquals(15, viewModel.restTimer.value.totalSeconds)
        assertNull(viewModel.restTimer.value.blockIndex)

        viewModel.dismissRestTimer()
        viewModel.startRestTimer(90, 3)
        testScheduler.advanceTimeBy(80_000)
        testScheduler.runCurrent()
        assertEquals(10, viewModel.restTimer.value.remainingSeconds)
        viewModel.switchRestTimerPreset(15)
        assertEquals(15, viewModel.restTimer.value.totalSeconds)
        assertEquals(5, viewModel.restTimer.value.remainingSeconds)
        assertEquals(3, viewModel.restTimer.value.blockIndex)
        assertTrue(viewModel.restTimer.value.isRunning)
        viewModel.dismissRestTimer()

        viewModel.startRestTimer(90, 4)
        testScheduler.advanceTimeBy(10_000)
        testScheduler.runCurrent()
        assertEquals(80, viewModel.restTimer.value.remainingSeconds)
        viewModel.toggleRestTimerPause()
        assertFalse(viewModel.restTimer.value.isRunning)
        viewModel.switchRestTimerPreset(120)
        assertFalse(viewModel.restTimer.value.isRunning)
        assertEquals(120, viewModel.restTimer.value.totalSeconds)
        assertEquals(110, viewModel.restTimer.value.remainingSeconds)
        assertEquals(4, viewModel.restTimer.value.blockIndex)
        viewModel.dismissRestTimer()
        drainBackgroundWrites()
    }

    @Test
    fun viewModel_updateSetPassesBlockIndexToRestTimer() = runTest {
        prefs.setRestAutoStart(true)
        prefs.setRestByExerciseEnabled(true)
        prefs.setRestTimerSeconds(90)

        val viewModel = newViewModel()
        val collectorJob = backgroundScope.launch { viewModel.preferences.collect {} }
        awaitUntil {
            viewModel.preferences.value.restAutoStart &&
                viewModel.preferences.value.restByExerciseEnabled &&
                viewModel.preferences.value.restTimerSeconds == 90
        }

        val routine = RoutineEntity(id = "r_two", name = "Dos bloques", scheduledDay = 0)
        val block0 = RoutineBlockEntity(
            routineId = "r_two",
            exerciseId = "pub_bench_barbell",
            blockOrder = 0,
            targetSets = 2,
            targetReps = "8",
            restSeconds = 150,
            dayOfWeek = 0
        )
        val block1 = RoutineBlockEntity(
            routineId = "r_two",
            exerciseId = "pub_squat",
            blockOrder = 1,
            targetSets = 2,
            targetReps = "5",
            restSeconds = 210,
            dayOfWeek = 0
        )

        viewModel.launchRoutine(routine = routine, blocks = listOf(block0, block1))
        awaitUntil { viewModel.activeWorkout.value != null }

        val draft = viewModel.activeWorkout.value
        assertNotNull(draft)
        assertEquals(2, draft!!.blocks.size)
        val secondBlockSetId = draft.blocks[1].sets.first().id
        viewModel.updateSet(1, secondBlockSetId) { it.copy(weightInput = "100", repsInput = "5", completed = true) }
        assertEquals(210, viewModel.restTimer.value.totalSeconds)
        assertEquals(1, viewModel.restTimer.value.blockIndex)
        assertTrue(viewModel.restTimer.value.isRunning)

        viewModel.dismissRestTimer()
        collectorJob.cancel()
        drainBackgroundWrites()
    }

    @Test
    fun viewModel_finishAndSaveWorkout_parsesFailureRpeAsTen() = runTest {
        val viewModel = newViewModel()
        val collectorJob = backgroundScope.launch { viewModel.preferences.collect {} }

        viewModel.startWorkoutWithExercise("pub_bench_barbell")
        awaitUntil { viewModel.activeWorkout.value?.blocks?.isNotEmpty() == true }

        val setId = viewModel.activeWorkout.value!!.blocks.first().sets.first().id
        viewModel.updateSet(0, setId) {
            it.copy(weightInput = "60", repsInput = "5", completed = true, rirInput = "2", rpeInput = "F")
        }
        viewModel.finishAndSaveWorkout()

        awaitUntil { viewModel.savedSummary.value != null }

        val result = viewModel.savedSummary.value
        assertNotNull(result)
        val saved = db.workoutDao().getSetsForWorkout(result!!.workout.id).firstOrNull { it.id == setId }
        assertNotNull(saved)
        assertEquals(10.0, saved!!.rpe ?: -1.0, 0.0001)
        assertEquals(2.0, saved.rir ?: -1.0, 0.0001)

        viewModel.dismissSavedSummary()
        collectorJob.cancel()
        drainBackgroundWrites()
    }

    // ---- Platform: BootReceiver, ReminderScheduler, HealthConnect, AppWidget ----

    @Test
    fun bootReminderReceiver_reschedulesAlarmOnlyWhenEnabled() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAm = shadowOf(alarmManager)
        val receiver = BootReminderReceiver()

        // Initially disabled
        ReminderScheduler.cancel(context)
        val beforeCount = shadowAm.scheduledAlarms.size
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(beforeCount, shadowAm.scheduledAlarms.size)

        // Schedule and reboot -> AlarmManager receives repeating alarm
        ReminderScheduler.scheduleDaily(context, 19, 30)
        assertTrue(shadowAm.scheduledAlarms.isNotEmpty())
        assertTrue(ReminderScheduler.rescheduleIfEnabled(context))
    }

    @Test
    fun healthConnectManager_exposesValidStatusAndReadPermissions() {
        val hc = HealthConnectManager(context)
        assertEquals(5, hc.readPermissions.size)
        val status = hc.getStatus()
        assertTrue(
            status == HealthConnectStatus.AVAILABLE ||
                status == HealthConnectStatus.UPDATE_REQUIRED ||
                status == HealthConnectStatus.UNAVAILABLE
        )
    }

    @Test
    fun widgetStoreAndProvider_persistStatsAndRenderRemoteViews() {
        GymLogWidgetStore.updateSummary(
            context = context,
            streakDays = 6,
            weeklyVolumeLabel = "14.2k kg",
            workoutsCount = 12,
            langCode = "es"
        )
        val sp = context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
        assertEquals(6, sp.getInt("streak", 0))
        assertEquals("14.2k kg", sp.getString("weekly_vol", ""))
        assertEquals(12, sp.getInt("workouts", 0))

        val manager = AppWidgetManager.getInstance(context)
        val shadowWidgetMgr = shadowOf(manager)
        val widgetId = shadowWidgetMgr.createWidget(
            GymLogWidgetProvider::class.java,
            R.layout.widget_gymlog
        )
        val provider = GymLogWidgetProvider()
        provider.onUpdate(context, manager, intArrayOf(widgetId))

        val view = shadowWidgetMgr.getViewFor(widgetId)
        val vol = view.findViewById<TextView>(R.id.widget_volume)?.text?.toString()
        val meta = view.findViewById<TextView>(R.id.widget_meta)?.text?.toString()
        assertEquals("14.2k kg", vol)
        assertEquals("Racha 6d · 12 entrenos", meta)
    }

    // ---- Regressions: Onboarding Split Indices, Exercise Matching & Non-Empty Catalog Seeding ----

    @Test
    fun buildDaySplitPlan_3DaysUsesPushPullLegsAndNotPivote() {
        val plan = PrepopulateRoutines.buildDaySplitPlan(3)
        assertEquals(listOf("tpl_push", "tpl_pull", "tpl_legs"), plan.map { it.id })
        assertTrue(plan.none { it.isMultiDay })
    }

    @Test
    fun installRoutineTemplate_pullDayMatchesLatPulldownAndBarbellCurl() = runTest {
        val pull = PrepopulateRoutines.templates.first { it.id == "tpl_pull" }
        val id = repo.installRoutineTemplate(pull, AppLanguage.ES)
        val blocks = db.routineDao().getBlocksForRoutine(id)
        val exerciseIds = blocks.map { it.exerciseId }
        assertTrue("Expected pub_lat_pulldown in $exerciseIds", "pub_lat_pulldown" in exerciseIds)
        assertTrue("Expected pub_barbell_curl in $exerciseIds", "pub_barbell_curl" in exerciseIds)
        assertFalse("Must not fall back to bench press", "pub_bench_barbell" in exerciseIds)
        assertFalse("Must not match lying leg curl", "pub_leg_curl" in exerciseIds)
    }

    @Test
    fun ensureSeedExercises_seedsMissingCatalogWhenCustomExerciseAlreadyExists() = runTest {
        db.clearAllTables()
        db.exerciseDao().upsert(
            com.franvi.gymlog.data.local.ExerciseEntity(
                id = "custom_1",
                nameEs = "Press custom",
                nameEn = "Custom Press",
                muscleGroup = "chest",
                equipment = "barbell",
                isPublic = false
            )
        )
        repo.ensureSeedExercises()
        val allIds = db.exerciseDao().getAllOnce().map { it.id }.toSet()
        assertTrue("custom_1" in allIds)
        assertTrue("pub_bench_barbell" in allIds)
        assertTrue("pub_lat_pulldown" in allIds)
        assertEquals(1 + PrepopulateExercises.publicCatalog.size, allIds.size)
    }

    @Test
    fun repository_setActiveRoutinePersistsAcrossPreferencesAndEnvelope() = runTest {
        val blocks = listOf(
            RoutineBlockEntity(
                routineId = "",
                exerciseId = "pub_bench_barbell",
                blockOrder = 0,
                targetSets = 3,
                targetReps = "8",
                dayOfWeek = 0
            )
        )
        repo.saveRoutine("Rutina A", 0, "", blocks, existingId = "r_a")
        repo.saveRoutine("Rutina B", 1, "", blocks, existingId = "r_b")

        repo.setActiveRoutine("r_b")
        val updatedPrefs = prefs.preferencesFlow.first()
        assertEquals("r_b", updatedPrefs.activeRoutineId)
        assertTrue(updatedPrefs.activeRoutineSelectedAtMs > 0L)

        val stateJson = db.routineDao().getUserRoutineState("local")?.routineJson.orEmpty()
        assertTrue(stateJson.contains("\"activeRoutineId\":\"r_b\""))
    }

    @Test
    fun authRepository_signInWithGoogleCodeFailsSafelyWithoutCodeOrPkceConfig() = runTest {
        val authRepo = com.franvi.gymlog.data.repository.AuthRepository(repo)
        val blankRes = authRepo.signInWithGoogleCode("   ")
        assertTrue(blankRes.isFailure)
        assertEquals("GOOGLE_AUTH_CANCELLED", blankRes.exceptionOrNull()?.message)

        val codeRes = authRepo.signInWithGoogleCode("valid_code_123")
        assertTrue(codeRes.isFailure)
        assertTrue(
            codeRes.exceptionOrNull()?.message in setOf(
                "SUPABASE_NOT_CONFIGURED",
                "GOOGLE_PKCE_VERIFIER_MISSING"
            )
        )
    }

    @Test
    fun authRepository_pkceCodeChallengeAndAuthorizeUrlMatchRfc7636() = runTest {
        // RFC 7636 Appendix B test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(
            expectedChallenge,
            com.franvi.gymlog.data.repository.AuthRepository.computeCodeChallenge(verifier)
        )

        val url = com.franvi.gymlog.data.repository.AuthRepository.buildGoogleAuthorizeUrl(
            supabaseUrl = "https://demo.supabase.co/",
            codeChallenge = expectedChallenge
        )
        assertTrue(url.startsWith("https://demo.supabase.co/auth/v1/authorize?"))
        assertTrue(url.contains("provider=google"))
        assertTrue(url.contains("redirect_to=gymlog%3A%2F%2Fauth%2Fcallback"))
        assertTrue(url.contains("code_challenge=$expectedChallenge"))
        assertTrue(url.contains("code_challenge_method=s256"))
    }

    @Test
    fun authRepository_signInWithGoogleCode_exchangesTokenAndHandlesErrors() = runTest {
        var nextCode = 200
        var nextBody = """
            {
              "access_token": "acc_123",
              "refresh_token": "ref_456",
              "expires_at": 1999999999,
              "user": {
                "id": "usr_789",
                "email": "google@gymlog.app",
                "user_metadata": { "display_name": "Fran", "goal": "strength" }
              }
            }
        """.trimIndent()
        val fakeClient = okhttp3.OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                assertEquals("test-anon-key", req.header("apikey"))
                assertTrue(req.url.toString().endsWith("/auth/v1/token?grant_type=pkce"))
                okhttp3.Response.Builder()
                    .request(req)
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(nextCode)
                    .message(if (nextCode in 200..299) "OK" else "Bad Request")
                    .body(nextBody.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val authRepo = com.franvi.gymlog.data.repository.AuthRepository(
            gymLogRepository = repo,
            httpClient = fakeClient,
            supabaseUrlProvider = { "https://demo.supabase.co" },
            supabaseAnonKeyProvider = { "test-anon-key" },
            isConfiguredProvider = { true }
        )

        // 1. Missing verifier fails safely
        prefs.clearPkceCodeVerifier()
        val missingRes = authRepo.signInWithGoogleCode("code_missing")
        assertTrue(missingRes.isFailure)
        assertEquals("GOOGLE_PKCE_VERIFIER_MISSING", missingRes.exceptionOrNull()?.message)

        // 2. HTTP error fails safely and clears verifier
        prefs.setPkceCodeVerifier("verifier_err")
        nextCode = 400
        nextBody = """{"error":"invalid_grant"}"""
        val errRes = authRepo.signInWithGoogleCode("code_err")
        assertTrue(errRes.isFailure)
        assertEquals("GOOGLE_AUTH_HTTP_400", errRes.exceptionOrNull()?.message)
        assertEquals("", prefs.getPkceCodeVerifier())

        // 3. Success parses session, persists it, and clears verifier
        prefs.setPkceCodeVerifier("verifier_ok")
        nextCode = 200
        nextBody = """
            {
              "access_token": "acc_123",
              "refresh_token": "ref_456",
              "expires_at": 1999999999,
              "user": {
                "id": "usr_789",
                "email": "google@gymlog.app",
                "user_metadata": { "display_name": "Fran", "goal": "strength" }
              }
            }
        """.trimIndent()
        val okRes = authRepo.signInWithGoogleCode("code_ok")
        assertTrue("Expected success, got ${okRes.exceptionOrNull()}", okRes.isSuccess)
        val session = okRes.getOrThrow()
        assertEquals("usr_789", session.userId)
        assertEquals("google@gymlog.app", session.email)
        assertEquals("acc_123", session.accessToken)
        assertEquals("ref_456", session.refreshToken)
        assertEquals("", prefs.getPkceCodeVerifier())
        assertEquals("usr_789", prefs.sessionFlow.first().userId)
    }

    @Test
    fun appStrings_googleSignInStringsExistInSpanishAndEnglish() {
        val es = com.franvi.gymlog.i18n.stringsFor(AppLanguage.ES)
        val en = com.franvi.gymlog.i18n.stringsFor(AppLanguage.EN)
        assertEquals("Continuar con Google", es.signInWithGoogleAction)
        assertEquals("Continue with Google", en.signInWithGoogleAction)
        assertTrue(es.loadingGoogle.isNotBlank() && en.loadingGoogle.isNotBlank())
        assertTrue(es.errorGoogleCancelado.isNotBlank() && en.errorGoogleCancelado.isNotBlank())
        assertTrue(es.errorGoogleSinConexion.isNotBlank() && en.errorGoogleSinConexion.isNotBlank())
        assertTrue(es.errorGoogleProveedor.isNotBlank() && en.errorGoogleProveedor.isNotBlank())
    }

    @Test
    fun appStrings_signOutStringsExistInSpanishAndEnglish() {
        val es = com.franvi.gymlog.i18n.stringsFor(AppLanguage.ES)
        val en = com.franvi.gymlog.i18n.stringsFor(AppLanguage.EN)
        assertEquals("Cerrar sesión", es.signOutAction)
        assertEquals("Sign out", en.signOutAction)
        assertTrue(es.accountSectionTitle.isNotBlank() && en.accountSectionTitle.isNotBlank())
        assertTrue(es.signOutConfirmTitle.isNotBlank() && en.signOutConfirmTitle.isNotBlank())
        assertTrue(es.signOutConfirmBody.isNotBlank() && en.signOutConfirmBody.isNotBlank())
        assertTrue(es.signOutPendingWarning.isNotBlank() && en.signOutPendingWarning.isNotBlank())
    }

    // ---- Remote workout pull: flat RPC shape, null-tolerant parsing & history hydration ----

    @Test
    fun remoteWorkoutParser_parsesFlatRowsWithNullOptionalColumnsAndGroupsByWorkout() {
        // Realistic flat response of get_workouts_with_sets (migration
        // 20261210120000_bilbo_method): one row per set, workout data repeated,
        // optional columns NULL on old sessions.
        val rows = listOf(
            mapOf<String, Any?>(
                "workout_id" to "w-1",
                "exercise_id" to "ex-uuid-1",
                "exercise_name" to "Press Banca",
                "muscle_group" to "Pecho",
                "started_at" to "2026-12-20T10:00:00.123456+00:00",
                "finished_at" to "2026-12-20T10:45:00+00:00",
                "notes" to null,
                "rating" to null,
                "set_id" to "s-1",
                "set_num" to 1,
                "reps" to 8,
                "weight" to 100.0,
                "is_warmup" to false,
                "set_notes" to null,
                "rpe" to 7.5,
                "rir" to 2,
                "set_type" to "normal",
                "block_type" to "strength",
                "block_index" to 0,
                "round_index" to 0,
                "target_duration_seconds" to null,
                "target_distance_meters" to null,
                "rest_after_seconds" to null,
                "station_order" to null,
                "rpe_smallint" to 7,
                "duration_seconds" to null
            ),
            mapOf<String, Any?>(
                "workout_id" to "w-1",
                "exercise_id" to "ex-uuid-1",
                "started_at" to "2026-12-20T10:00:00.123456+00:00",
                "set_id" to "s-2",
                "set_num" to 2,
                "reps" to 6,
                "weight" to 102.5,
                "is_warmup" to null,
                "rpe" to null,
                "rir" to null
            ),
            mapOf<String, Any?>(
                // Timed-only set from an older session: reps NULL, no exercise_name
                // (LEFT JOIN miss), no notes, no rating — every optional column NULL.
                "workout_id" to "w-2",
                "exercise_id" to "ex-uuid-2",
                "exercise_name" to null,
                "started_at" to "2026-12-18T09:30:00+00:00",
                "finished_at" to null,
                "set_id" to "s-3",
                "set_num" to 1,
                "reps" to null,
                "weight" to 0.0,
                "duration_seconds" to 60,
                "is_warmup" to null,
                "set_type" to null,
                "notes" to null
            )
        )

        val page = RemoteWorkoutParser.parse(rows)

        assertEquals(2, page.workouts.size)
        val w1 = page.workouts[0]
        assertEquals("w-1", w1.id)
        assertEquals("2026-12-20T10:00:00.123456+00:00", w1.startedAt)
        assertEquals(2, w1.sets?.size)
        val s1 = w1.sets!![0]
        assertEquals("s-1", s1.id)
        assertEquals("ex-uuid-1", s1.exerciseId)
        assertEquals(1, s1.setNum)
        assertEquals(8, s1.reps)
        assertEquals(100.0, s1.weight, 0.0001)
        assertEquals(7.5, s1.rpe ?: -1.0, 0.0001)
        assertEquals(2.0, s1.rir ?: -1.0, 0.0001)
        assertFalse(s1.isWarmup)
        assertEquals("normal", s1.setType)
        val s2 = w1.sets!![1]
        assertEquals("s-2", s2.id)
        assertEquals(6, s2.reps)
        assertFalse("is_warmup NULL must default to false", s2.isWarmup)
        assertNull(s2.rpe)
        assertNull(s2.rir)

        val w2 = page.workouts[1]
        assertEquals("w-2", w2.id)
        val timed = w2.sets!!.first()
        assertEquals("reps NULL (timed set) must parse as 0 without dropping the row", 0, timed.reps)
        assertEquals(60, timed.durationSeconds)
        assertNull(timed.rpe)
        assertEquals("set_type NULL must default to normal", "normal", timed.setType)
        // Rows arrive ordered started_at DESC: the cursor is the oldest timestamp seen.
        assertEquals("2026-12-18T09:30:00+00:00", page.lastRowStartedAt)
    }

    @Test
    fun remoteWorkoutParser_nextCursorAddsOneSecondAndSurvivesMissingTimestamps() {
        // parseTimestamp truncates to the second; +1s keeps a workout split across
        // the page boundary inside the next page instead of skipping it.
        assertEquals(
            "2026-12-20T10:00:01.000Z",
            RemoteWorkoutParser.nextCursorFor("2026-12-20T10:00:00.500000+00:00")
        )
        assertNull(RemoteWorkoutParser.nextCursorFor(null))
        assertNull(RemoteWorkoutParser.nextCursorFor("not-a-date"))
    }

    @Test
    fun remoteWorkoutParser_parsesLegacyNestedShapeWithoutLosingSets() {
        // Old deployments answer with one jsonb object per workout (sets nested).
        val rows = listOf(
            mapOf<String, Any?>(
                "id" to "w-legacy",
                "started_at" to "2026-01-05T08:00:00+00:00",
                "finished_at" to "2026-01-05T08:40:00+00:00",
                "notes" to "legacy session",
                "rating" to 4,
                "sets" to listOf(
                    mapOf<String, Any?>(
                        "id" to "ls-1",
                        "exercise_id" to "ex-legacy",
                        "set_num" to 1,
                        "reps" to 10,
                        "weight" to 60.0,
                        "is_warmup" to false,
                        "rpe" to 8.0,
                        "rir" to 1,
                        "duration_seconds" to null,
                        "notes" to null
                    )
                )
            )
        )
        val page = RemoteWorkoutParser.parse(rows)
        assertEquals(1, page.workouts.size)
        val w = page.workouts[0]
        assertEquals("w-legacy", w.id)
        assertEquals("legacy session", w.notes)
        assertEquals(4, w.rating)
        assertEquals(1, w.sets?.size)
        assertEquals(10, w.sets!!.first().reps)
        assertEquals("ex-legacy", w.sets!!.first().exerciseId)
        assertEquals("2026-01-05T08:00:00+00:00", page.lastRowStartedAt)
    }

    @Test
    fun remoteWorkoutParser_deserializesActualRpcJsonWithTheAppsMoshiConfig() {
        // Mirrors SupabaseClient's Moshi setup: proves the JSON the RPC actually
        // serves deserializes into the row maps the parser consumes. A required-field
        // failure (the old typed DTO demanded a missing "id") surfaces here instead
        // of silently emptying the history three screens later.
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val rowType = com.squareup.moshi.Types.newParameterizedType(
            Map::class.java, String::class.java, Any::class.java
        )
        val listType = com.squareup.moshi.Types.newParameterizedType(List::class.java, rowType)
        val adapter = moshi.adapter<List<Map<String, Any?>>>(listType)
        val json = """
            [
              {"workout_id":"w-1","exercise_id":"ex-1","set_id":"s-1","set_num":1,"reps":8,"weight":100.0,"is_warmup":false,"rpe":7.5,"rir":2,"started_at":"2026-12-20T10:00:00+00:00","finished_at":"2026-12-20T10:45:00+00:00","duration_seconds":null,"notes":null},
              {"workout_id":"w-1","exercise_id":"ex-1","set_id":"s-2","set_num":2,"reps":null,"weight":0.0,"is_warmup":null,"started_at":"2026-12-20T10:00:00+00:00","duration_seconds":60}
            ]
        """.trimIndent()
        val rows = adapter.fromJson(json).orEmpty()
        val page = RemoteWorkoutParser.parse(rows)
        assertEquals(1, page.workouts.size)
        assertEquals(2, page.workouts[0].sets?.size)
        val timed = page.workouts[0].sets!!.last()
        assertEquals(0, timed.reps)
        assertEquals(60, timed.durationSeconds)
        assertFalse(timed.isWarmup)
    }

    @Test
    fun repository_pulledHistoryHydratesRecentSetsAndLastSessionPerExercise() = runTest {
        // State after a successful pull: the remote exercise lands as a UUID row
        // next to the seeded pub_* catalog, and remote workout_sets are keyed by
        // server UUID. Per-exercise history must hydrate from either side.
        val serverUuid = "3f2b8c1e-9d4a-4e7f-8b6c-1a2d3e4f5a6b"
        db.exerciseDao().upsert(
            ExerciseEntity(
                id = serverUuid,
                nameEs = "Press de banca con barra",
                nameEn = "Barbell Bench Press",
                muscleGroup = "chest",
                equipment = "barbell",
                isPublic = true,
                usageCount = 42
            )
        )
        db.workoutDao().upsertWorkout(
            WorkoutEntity(
                id = "w-remote-1",
                clientId = "w-remote-1",
                title = "Press",
                dateIso = "2026-12-20",
                startedAtMs = 1_734_691_200_000L,
                finishedAtMs = 1_734_694_000_000L,
                durationMinutes = 46,
                totalVolumeKg = 800.0,
                completedSets = 1,
                syncState = "synced"
            )
        )
        db.workoutDao().upsertSets(
            listOf(
                WorkoutSetEntity(
                    id = "s-remote-1",
                    workoutId = "w-remote-1",
                    exerciseId = serverUuid,
                    setOrder = 0,
                    weightKg = 100.0,
                    reps = 8,
                    rpe = 7.5,
                    rir = 2.0,
                    completed = true
                )
            )
        )

        // Canonical resolution: the seeded pub_* id maps to the server UUID row by name.
        assertEquals(serverUuid, repo.canonicalExerciseId("pub_bench_barbell"))
        // Reverse lookup: history keyed by UUID is found from the pub_* id too.
        val recent = repo.getRecentSetsForExercise("pub_bench_barbell")
        assertEquals(1, recent.size)
        assertEquals("s-remote-1", recent.first().id)
        // Last-session hydration (same rule TrainScreen uses) picks the working set.
        val workouts = db.workoutDao().observeWorkouts().first()
        val allSets = db.workoutDao().observeAllSets().first()
        val lastByExercise = ExerciseHistoryResolver.lastWorkingSetByExercise(allSets, workouts)
        val last = lastByExercise[serverUuid]
        assertNotNull(last)
        assertEquals(100.0, last!!.weightKg, 0.0001)
        assertEquals(8, last.reps)
    }

    @Test
    fun viewModel_launchRoutineResolvesCanonicalExerciseIdAndHydratesLastSession() = runTest {
        // A template routine block carries the local pub_* id while the pulled
        // history lives under the server UUID: launching the routine must resolve
        // the canonical id and hydrate the last-session summary.
        val serverUuid = "7c9e2f44-5b6a-4c0d-9e8f-0a1b2c3d4e5f"
        db.exerciseDao().upsert(
            ExerciseEntity(
                id = serverUuid,
                nameEs = "Sentadilla trasera",
                nameEn = "Back Squat",
                muscleGroup = "legs",
                equipment = "barbell",
                isPublic = true
            )
        )
        db.workoutDao().upsertWorkout(
            WorkoutEntity(
                id = "w-squat-1",
                clientId = "w-squat-1",
                title = "Pierna",
                dateIso = "2026-12-22",
                startedAtMs = 1_734_864_000_000L,
                finishedAtMs = 1_734_867_600_000L,
                durationMinutes = 60,
                totalVolumeKg = 600.0,
                completedSets = 1,
                syncState = "synced"
            )
        )
        db.workoutDao().upsertSets(
            listOf(
                WorkoutSetEntity(
                    id = "s-squat-1",
                    workoutId = "w-squat-1",
                    exerciseId = serverUuid,
                    setOrder = 0,
                    weightKg = 120.0,
                    reps = 5,
                    completed = true
                )
            )
        )

        val viewModel = newViewModel()
        val routine = RoutineEntity(id = "r_squat", name = "Pierna", scheduledDay = 0)
        val block = RoutineBlockEntity(
            routineId = "r_squat",
            exerciseId = "pub_squat",
            blockOrder = 0,
            targetSets = 2,
            targetReps = "5",
            restSeconds = 180,
            dayOfWeek = 0
        )
        viewModel.launchRoutine(routine = routine, blocks = listOf(block))
        awaitUntil { viewModel.activeWorkout.value != null }

        val draft = viewModel.activeWorkout.value
        assertNotNull(draft)
        val activeBlock = draft!!.blocks.first()
        assertEquals(
            "Block must carry the canonical id remote history uses",
            serverUuid,
            activeBlock.exerciseId
        )
        assertTrue(
            "Last session summary must hydrate from UUID-keyed history, got '${activeBlock.lastSessionSummary}'",
            activeBlock.lastSessionSummary.contains("120")
        )
        assertTrue(activeBlock.lastSessionSummary.contains("5"))
        drainBackgroundWrites()
    }
}
