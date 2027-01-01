package com.franvi.gymlog

import com.franvi.gymlog.data.remote.CardioPayloadBuilder
import com.franvi.gymlog.data.remote.OutboxAction
import com.franvi.gymlog.data.remote.OutboxErrorClassifier
import com.franvi.gymlog.data.remote.SupabaseContractConstants
import com.franvi.gymlog.data.remote.UserRoutinesMerger
import com.franvi.gymlog.data.remote.WORKOUT_UPLOAD_ENABLED
import com.franvi.gymlog.data.remote.WorkoutPayloadBuilder
import com.franvi.gymlog.data.remote.WorkoutSetRpcInput
import com.franvi.gymlog.domain.BilboCalculator
import com.franvi.gymlog.domain.BilboDecision
import com.franvi.gymlog.domain.BlockType
import com.franvi.gymlog.domain.BulkWeightParser
import com.franvi.gymlog.domain.CardioFatigueInput
import com.franvi.gymlog.domain.ExerciseSearchEngine
import com.franvi.gymlog.domain.FatigueLevel
import com.franvi.gymlog.domain.OneRmCalculator
import com.franvi.gymlog.domain.PrEvaluationEngine
import com.franvi.gymlog.domain.PrecedingBlockSummary
import com.franvi.gymlog.domain.WearableFatigueInput
import com.franvi.gymlog.domain.WeightSuggestionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GymLogContractsTest {

    // ---- Contract #9: Epley 1RM & Bilbo ----

    @Test
    fun epleyOneRm_matchesContractFormula() {
        assertEquals(100.0, OneRmCalculator.epley(100.0, 1), 0.001)
        assertEquals(133.333, OneRmCalculator.epley(100.0, 10), 0.01)
        assertEquals(0.0, OneRmCalculator.epley(0.0, 10), 0.001)
        assertEquals(0.0, OneRmCalculator.epley(80.0, 0), 0.001)
        // Unified falls back to Epley when DB one_rm missing
        assertEquals(OneRmCalculator.epley(80.0, 8), OneRmCalculator.unified(null, "one_rm", null, 80.0, 8), 0.001)
    }

    @Test
    fun bilbo_above15Advances_15OrLessClosesCycle_47Point5PercentStart() {
        assertEquals(47.5, BilboCalculator.initialWeightFromOneRm(100.0), 0.001)

        val advance = BilboCalculator.proposeNext(currentWeightKg = 50.0, achievedReps = 16, incrementKg = 2.5)
        assertEquals(BilboDecision.ADVANCE, advance.decision)
        assertFalse(advance.closesCycle)
        assertEquals(52.5, advance.nextWeightKg, 0.001)

        val closeExact15 = BilboCalculator.proposeNext(currentWeightKg = 60.0, achievedReps = 15, incrementKg = 2.5, oneRmKg = 100.0)
        assertEquals(BilboDecision.CLOSE_CYCLE, closeExact15.decision)
        assertTrue(closeExact15.closesCycle)
        assertEquals(47.5, closeExact15.nextWeightKg, 0.001)

        val closeUnder15 = BilboCalculator.proposeNext(currentWeightKg = 70.0, achievedReps = 12, incrementKg = 2.5, oneRmKg = 120.0)
        assertEquals(BilboDecision.CLOSE_CYCLE, closeUnder15.decision)
        assertTrue(closeUnder15.closesCycle)
        assertEquals(57.0, closeUnder15.nextWeightKg, 0.001)
    }

    // ---- Contract #2: Workout RPC payload & gate ----

    @Test
    fun workoutUploadGate_isEnabled() {
        assertTrue(WORKOUT_UPLOAD_ENABLED)
    }

    @Test
    fun workoutPayload_omitsNullsAndBlanks_andForcesWarmupNormal() {
        val payload = WorkoutPayloadBuilder.buildSaveWorkoutPayload(
            userId = "user-123",
            primaryExerciseId = "11111111-1111-1111-1111-111111111111",
            startedAtIso = "2026-12-21T10:00:00.000Z",
            finishedAtIso = "2026-12-21T11:00:00.000Z",
            clientId = "22222222-2222-2222-2222-222222222222",
            notes = "   ",
            rating = null,
            sets = listOf(
                WorkoutSetRpcInput(
                    exerciseId = "11111111-1111-1111-1111-111111111111",
                    setNum = 1,
                    reps = 10,
                    weight = 40.0,
                    isWarmup = true,
                    setType = "bilbo", // must be overridden to "normal"
                    blockType = "interval", // legacy key must map to "interval_run"
                    notes = ""
                )
            )
        )
        assertFalse(payload.containsKey("p_notes"))
        assertFalse(payload.containsKey("p_rating"))
        assertEquals("22222222-2222-2222-2222-222222222222", payload["p_client_id"])

        @Suppress("UNCHECKED_CAST")
        val sets = payload["p_sets"] as List<Map<String, Any>>
        assertEquals(1, sets.size)
        val first = sets[0]
        assertEquals(true, first["is_warmup"])
        assertEquals("normal", first["set_type"])
        assertEquals(BlockType.INTERVAL_RUN.key, first["block_type"])
        assertFalse(first.containsKey("notes"))
        assertFalse(first.containsKey("rpe"))
        assertFalse(first.containsKey("rir"))
    }

    // ---- Contract #7: Cardio RPC payload ----

    @Test
    fun cardioPayload_omitsBlankNotesAndZeroOptionals() {
        val payload = CardioPayloadBuilder.buildSaveCardioPayload(
            userId = "user-1",
            clientId = "33333333-3333-3333-3333-333333333333",
            type = "run",
            startedAtIso = "2026-12-21T08:00:00.000Z",
            duration = 35,
            distance = 0.0,
            calories = 0,
            notes = ""
        )
        assertEquals("run", payload["p_type"])
        assertEquals(35, payload["p_duration"])
        assertNull(payload["p_distance"])
        assertNull(payload["p_calories"])
        assertNull(payload["p_notes"])
    }

    // ---- Outbox Error Classifier ----

    @Test
    fun outboxClassifier_handlesGate_401_permanent_and_transientErrors() {
        assertEquals(
            OutboxAction.HoldWorkoutUpload,
            OutboxErrorClassifier.classify(200, "workout", "upsert", 0, workoutUploadEnabled = false)
        )
        assertEquals(
            OutboxAction.MarkSynced,
            OutboxErrorClassifier.classify(200, "workout", "upsert", 0, workoutUploadEnabled = true)
        )
        assertEquals(
            OutboxAction.RefreshAndRetryOnce,
            OutboxErrorClassifier.classify(401, "cardio", "upsert", 0)
        )
        assertEquals(
            OutboxAction.PermanentFailure(400),
            OutboxErrorClassifier.classify(400, "user_routines", "upsert", 0)
        )
        assertEquals(
            OutboxAction.PermanentFailure(422),
            OutboxErrorClassifier.classify(422, "exercise_goal", "upsert", 0)
        )
        val transient = OutboxErrorClassifier.classify(503, "cardio", "upsert", 4)
        assertTrue(transient is OutboxAction.TransientFailure && transient.autoRetryExhausted)
    }

    // ---- Contract #1: user_routines Timestamp Merge & Unknown Key Preservation ----

    @Test
    fun userRoutinesMerger_preservesUnknownKeysAndMergesByTimestamp() {
        val remote = mapOf<String, Any?>(
            "unknownServerFlag" to true,
            "activeRoutineId" to "r_old",
            "activeRoutineUpdatedAt" to "2026-12-20T10:00:00.000Z",
            "weekPlan" to mapOf("monday" to "r_remote"),
            "weekPlanUpdatedAt" to "2026-12-21T12:00:00.000Z",
            "routines" to listOf(
                mapOf("id" to "r1", "name" to "Old Name", "updatedAt" to "2026-12-19T10:00:00.000Z", "customMeta" to 42),
                mapOf("id" to "r2", "name" to "Remote Only", "updatedAt" to "2026-12-20T10:00:00.000Z")
            )
        )
        val local = mapOf<String, Any?>(
            "unknownLocalKey" to "keep-me",
            "activeRoutineId" to "r_new",
            "activeRoutineUpdatedAt" to "2026-12-21T11:00:00.000Z",
            "weekPlan" to mapOf("monday" to "r_local"),
            "weekPlanUpdatedAt" to "2026-12-18T09:00:00.000Z",
            "routines" to listOf(
                mapOf("id" to "r1", "name" to "New Name", "updatedAt" to "2026-12-21T10:00:00.000Z")
            )
        )
        val merged = UserRoutinesMerger.mergeEnvelopes(remote, local)
        assertEquals(true, merged["unknownServerFlag"])
        assertEquals("keep-me", merged["unknownLocalKey"])
        assertEquals("r_new", merged["activeRoutineId"])
        assertEquals(mapOf("monday" to "r_remote"), merged["weekPlan"])

        @Suppress("UNCHECKED_CAST")
        val routines = merged["routines"] as List<Map<String, Any?>>
        assertEquals(2, routines.size)
        val r1 = routines.first { it["id"] == "r1" }
        assertEquals("New Name", r1["name"])
        assertEquals(42, r1["customMeta"])
    }

    // ---- Strict PR Evaluation (Zero False PRs) ----

    @Test
    fun prEvaluation_rejectsWarmups_missingBaseline_andRoundingNoise() {
        // Warmup never triggers PR
        val warmup = PrEvaluationEngine.evaluate(100.0, 5, isWarmup = true, historicalBestOneRmKg = 80.0)
        assertFalse(warmup.isPr)

        // First-ever baseline set does NOT trigger a false PR
        val firstTime = PrEvaluationEngine.evaluate(60.0, 10, isWarmup = false, historicalBestOneRmKg = 0.0, hasPriorHistory = false)
        assertFalse(firstTime.isPr)
        assertTrue(firstTime.isBaseline)

        // Rounding noise (+0.1 kg over 100 kg) does NOT trigger PR
        val noise = PrEvaluationEngine.evaluate(100.1, 1, isWarmup = false, historicalBestOneRmKg = 100.0)
        assertFalse(noise.isPr)

        // Genuine PR beats both historical and current session best by >0.5%
        val realPr = PrEvaluationEngine.evaluate(102.5, 5, isWarmup = false, historicalBestOneRmKg = 110.0, currentSessionBestOneRmKg = 115.0)
        assertTrue(realPr.isPr)
        assertTrue(realPr.deltaKg > 4.0)

        // Excessive >20 reps rejected from 1RM PR extrapolation
        val highReps = PrEvaluationEngine.evaluate(40.0, 30, isWarmup = false, historicalBestOneRmKg = 60.0)
        assertFalse(highReps.isPr)
    }

    // ---- Fatigue-Aware Weight Suggestion Engine ----

    @Test
    fun weightSuggestion_appliesOrder_sameMuscle_weeklyVolume_andCardioFatigue() {
        val freshFirst = WeightSuggestionEngine.compute(
            targetMuscleGroup = "legs",
            equipment = "barbell",
            targetReps = 8,
            positionIndex = 0,
            historicalOneRmKg = 140.0
        )
        val fatiguedLate = WeightSuggestionEngine.compute(
            targetMuscleGroup = "legs",
            equipment = "barbell",
            targetReps = 8,
            positionIndex = 4,
            precedingBlocks = listOf(
                PrecedingBlockSummary("legs", 4, avgRpe = 9.0),
                PrecedingBlockSummary("legs", 3, avgRpe = 8.5),
                PrecedingBlockSummary("core", 3),
                PrecedingBlockSummary("back", 3)
            ),
            historicalOneRmKg = 140.0,
            weeklyMuscleSets = 18,
            hoursSinceSameMuscle = 20,
            recentCardio = listOf(CardioFatigueInput("run", durationMinutes = 45, caloriesKcal = 500, daysAgo = 0)),
            wearable = WearableFatigueInput(sleepMinutes = 320, restingHr = 78)
        )
        assertTrue(freshFirst.hasBaseline)
        assertTrue(fatiguedLate.suggestedWeightKg < freshFirst.suggestedWeightKg)
        assertEquals(FatigueLevel.HIGH, fatiguedLate.fatigueLevel)
        assertTrue(fatiguedLate.factors.size >= 4)

        // Cardio impacts legs significantly more than upper-body isolation
        val cardio = listOf(CardioFatigueInput("hiit", durationMinutes = 40, caloriesKcal = 520, daysAgo = 0))
        val legPenalty = WeightSuggestionEngine.computeCardioPenaltyPct("legs", cardio).first
        val armPenalty = WeightSuggestionEngine.computeCardioPenaltyPct("arms", cardio).first
        assertTrue(legPenalty < armPenalty)
    }

    @Test
    fun weightSuggestion_keepsBilboLoadLockedWhileShowingFatigue() {
        val bilboSuggestion = WeightSuggestionEngine.compute(
            targetMuscleGroup = "chest",
            equipment = "barbell",
            targetReps = 18,
            positionIndex = 2,
            bilboWeightKg = 52.5,
            weeklyMuscleSets = 16
        )
        assertTrue(bilboSuggestion.isBilboTarget)
        assertEquals(52.5, bilboSuggestion.suggestedWeightKg, 0.001)
        assertTrue(bilboSuggestion.totalFatiguePct < 0.0)
    }

    // ---- Smart Bilingual Exercise Search Engine ----

    @Test
    fun exerciseSearch_handlesAccentsSynonymsAndFavoriteRanking() {
        val catalog = listOf(
            ExerciseSearchEngine.SearchItem("1", "Press de banca con barra", "Barbell Bench Press", "chest", "barbell", isFavorite = false, usageCount = 2),
            ExerciseSearchEngine.SearchItem("2", "Press inclinado con mancuernas", "Incline Dumbbell Press", "chest", "dumbbell", isFavorite = true, usageCount = 5),
            ExerciseSearchEngine.SearchItem("3", "Sentadilla trasera", "Back Squat", "legs", "barbell", isFavorite = false, usageCount = 4),
            ExerciseSearchEngine.SearchItem("4", "Dominadas pronas", "Pull-ups", "back", "bodyweight", isFavorite = true, usageCount = 1)
        )
        val benchHits = ExerciseSearchEngine.filterAndRank(catalog, "bench")
        assertTrue(benchHits.any { it.id == "1" })

        val squatAccentHits = ExerciseSearchEngine.filterAndRank(catalog, "sentadilla")
        assertEquals("3", squatAccentHits.first().id)

        val favsOnly = ExerciseSearchEngine.filterAndRank(catalog, "", favoritesOnly = true)
        assertEquals(2, favsOnly.size)
        assertTrue(favsOnly.all { it.isFavorite })
    }

    // ---- Existing Utilities & UUID Helper ----

    @Test
    fun bulkWeightParser_skipsExistingAndInvalidRows() {
        val parsed = BulkWeightParser.parseGapsOnly(
            raw = "2026-12-01,80.5\n2026-12-02,81.0\nbad-line\n2026-12-03,999",
            existingDates = setOf("2026-12-01")
        )
        assertEquals(1, parsed.size)
        assertEquals("2026-12-02", parsed.first().dateIso)
        assertEquals(81.0, parsed.first().weightKg, 0.001)
    }

    @Test
    fun uuidValidator_distinguishesServerUuidsFromLocalIds() {
        assertTrue(SupabaseContractConstants.isServerUuid("550e8400-e29b-41d4-a716-446655440000"))
        assertFalse(SupabaseContractConstants.isServerUuid("pub_bench_barbell"))
        assertNotNull(WeightSuggestionEngine.parseTargetReps("8-12"))
        assertEquals(10, WeightSuggestionEngine.parseTargetReps("8-12"))
    }

    // ---- Effective Load (External / Bodyweight / Ballast) & Weekly Weight Prompt ----

    @Test
    fun effectiveLoad_includesUserBodyWeightForBodyweightAndBallast() {
        val bw = 78.0
        assertEquals(60.0, com.franvi.gymlog.domain.EffectiveLoadCalculator.effectiveLoadKg("external", 60.0, bw), 0.001)
        assertEquals(78.0, com.franvi.gymlog.domain.EffectiveLoadCalculator.effectiveLoadKg("bodyweight", 0.0, bw), 0.001)
        assertEquals(93.0, com.franvi.gymlog.domain.EffectiveLoadCalculator.effectiveLoadKg("bodyweight_loaded", 15.0, bw), 0.001)
        assertEquals(15.0, com.franvi.gymlog.domain.EffectiveLoadCalculator.ballastFromTotalKg("bodyweight_loaded", 93.0, bw), 0.001)
    }

    @Test
    fun weeklyWeightPrompt_triggersAfter7DaysAndRespectsDismissSnooze() {
        assertTrue(com.franvi.gymlog.domain.EffectiveLoadCalculator.shouldPromptWeeklyWeight(null, null, "2026-12-21"))
        assertTrue(com.franvi.gymlog.domain.EffectiveLoadCalculator.shouldPromptWeeklyWeight("2026-12-14", null, "2026-12-21"))
        assertFalse(com.franvi.gymlog.domain.EffectiveLoadCalculator.shouldPromptWeeklyWeight("2026-12-18", null, "2026-12-21"))
        // Dismissed today -> snoozed
        assertFalse(com.franvi.gymlog.domain.EffectiveLoadCalculator.shouldPromptWeeklyWeight("2026-12-01", "2026-12-21", "2026-12-21"))
        // Dismissed 3 days ago -> prompt returns
        assertTrue(com.franvi.gymlog.domain.EffectiveLoadCalculator.shouldPromptWeeklyWeight("2026-12-01", "2026-12-18", "2026-12-21"))
    }

    @Test
    fun timedWeightedSet_sendsDurationSecondsAndOmitsEmptyReps() {
        val payload = WorkoutPayloadBuilder.buildSaveWorkoutPayload(
            userId = "user-1",
            primaryExerciseId = "11111111-1111-1111-1111-111111111111",
            startedAtIso = "2026-12-21T10:00:00.000Z",
            finishedAtIso = "2026-12-21T10:30:00.000Z",
            clientId = "44444444-4444-4444-4444-444444444444",
            sets = listOf(
                WorkoutSetRpcInput(
                    exerciseId = "11111111-1111-1111-1111-111111111111",
                    setNum = 1,
                    reps = null,
                    weight = 12.0,
                    blockType = "timed_test",
                    durationSeconds = 45
                )
            )
        )
        @Suppress("UNCHECKED_CAST")
        val sets = payload["p_sets"] as List<Map<String, Any>>
        assertEquals(45, sets[0]["duration_seconds"])
        assertEquals(12.0, sets[0]["weight"])
        assertFalse(sets[0].containsKey("reps"))
        assertEquals("timed_test", sets[0]["block_type"])
    }

    // ---- Prompt Maestro Evolution Tests ----

    @Test
    fun progressionEngine_consolidatesAtMaxEffortAndDeloadsSafely() {
        // Hit repMax at RPE 9.5 -> MUST consolidate, not increase load
        val consolidate = com.franvi.gymlog.domain.WeightProgressionEngine.recommend(
            lastWeightKg = 100.0,
            lastReps = 10,
            repMin = 8,
            repMax = 10,
            equipment = "barbell",
            trainingPhase = com.franvi.gymlog.domain.TrainingPhase.OVERLOAD,
            lastAvgRpe = 9.5
        )
        assertEquals("consolidate", consolidate.action)
        assertEquals(100.0, consolidate.suggestedWeightKg, 0.001)

        // Hit repMax at RPE 8.0 -> increases by barbell step (2 * 1.25 = 2.5 kg)
        val advance = com.franvi.gymlog.domain.WeightProgressionEngine.recommend(
            lastWeightKg = 100.0,
            lastReps = 10,
            repMin = 8,
            repMax = 10,
            equipment = "barbell",
            trainingPhase = com.franvi.gymlog.domain.TrainingPhase.OVERLOAD,
            lastAvgRpe = 8.0,
            availablePlatesKg = listOf(20.0, 10.0, 5.0, 2.5, 1.25)
        )
        assertEquals("increase", advance.action)
        assertEquals(102.5, advance.suggestedWeightKg, 0.001)

        // Deload phase -> -12.5%, quantized to barbell plates (87.5 kg)
        val deload = com.franvi.gymlog.domain.WeightProgressionEngine.recommend(
            lastWeightKg = 100.0,
            lastReps = 8,
            repMin = 8,
            repMax = 10,
            equipment = "barbell",
            trainingPhase = com.franvi.gymlog.domain.TrainingPhase.DELOAD,
            availablePlatesKg = listOf(20.0, 10.0, 5.0, 2.5, 1.25)
        )
        assertEquals("deload", deload.action)
        assertEquals(87.5, deload.suggestedWeightKg, 0.001)

        // 2 consecutive sessions below repMin -> steps down 1 equipment increment
        val stepDown = com.franvi.gymlog.domain.WeightProgressionEngine.recommend(
            lastWeightKg = 40.0,
            lastReps = 6,
            repMin = 8,
            repMax = 12,
            equipment = "dumbbell",
            consecutiveSessionsBelowMin = 2,
            dumbbellStepKg = 2.0
        )
        assertEquals("decrease", stepDown.action)
        assertEquals(38.0, stepDown.suggestedWeightKg, 0.001)
    }

    @Test
    fun quietHours_detectsOvernightConflictsAccurately() {
        val qh = com.franvi.gymlog.domain.QuietHours(enabled = true, startHour = 22, startMinute = 30, endHour = 7, endMinute = 30)
        val ok = com.franvi.gymlog.domain.ReminderTimes(routineHour = 18, routineMinute = 0, streakHour = 20, streakMinute = 30, summaryHour = 19, summaryMinute = 0)
        assertTrue(qh.conflicts(ok).isEmpty())

        val bad = ok.copy(streakHour = 23, streakMinute = 0, routineHour = 6, routineMinute = 45)
        val conflicts = qh.conflicts(bad)
        assertTrue("routine" in conflicts)
        assertTrue("streak" in conflicts)
        assertFalse("summary" in conflicts)
        assertNotNull(qh.conflictDesc(bad, com.franvi.gymlog.domain.AppLanguage.ES))
    }

    @Test
    fun csvExport_includesUtf8BomForExcelAndHevy() {
        val csv = com.franvi.gymlog.domain.CsvExcelExporter.toCsv(
            listOf(
                com.franvi.gymlog.domain.CsvWorkoutRow(
                    dateIso = "2026-12-22",
                    title = "Empuje",
                    exerciseName = "Press de banca",
                    weightKg = 80.0,
                    reps = 8,
                    durationSeconds = null,
                    isWarmup = false,
                    setType = "normal",
                    rpe = 8.0,
                    rir = 2.0,
                    notes = ""
                )
            )
        )
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("Press de banca"))
    }

    @Test
    fun daySplitTemplates_matchEveryFrequencyOneThroughSeven() {
        (1..7).forEach { freq ->
            val plan = com.franvi.gymlog.domain.PrepopulateRoutines.buildDaySplitPlan(freq)
            assertEquals(freq, plan.size)
        }
    }

    @Test
    fun accentPalettes_has25PresetsWithEmeraldDefault() {
        assertEquals(25, com.franvi.gymlog.domain.AccentPalette.entries.size)
        assertEquals(com.franvi.gymlog.domain.AccentPalette.EMERALD, com.franvi.gymlog.domain.AccentPalette.fromKey("unknown"))
        assertEquals(com.franvi.gymlog.domain.AccentPalette.EMERALD, com.franvi.gymlog.domain.UserPreferences().accentPalette)
    }

    @Test
    fun decimalWeightHelpers_handleDotCommaAndLargeValues() {
        val uc = com.franvi.gymlog.domain.UnitConverter

        // Parsing dot, comma, whitespace, and large values
        assertEquals(7.5, uc.parseDecimalInput("7.5")!!, 0.0001)
        assertEquals(7.5, uc.parseDecimalInput("7,5")!!, 0.0001)
        assertEquals(127.25, uc.parseDecimalInput("  127,25  ")!!, 0.0001)
        assertEquals(1050.5, uc.parseDecimalInput("1050.5")!!, 0.0001)
        assertNull(uc.parseDecimalInput(""))
        assertNull(uc.parseDecimalInput("   "))
        assertNull(uc.parseDecimalInput("abc"))

        // Live input sanitization keeps only digits and at most one separator
        assertEquals("7,5", uc.sanitizeDecimalInput("7,5"))
        assertEquals("7.5", uc.sanitizeDecimalInput("7.5"))
        assertEquals("127,52", uc.sanitizeDecimalInput("12a7,5.2"))
        assertEquals("7.52", uc.sanitizeDecimalInput("7.5.2"))

        // Clean formatting preserves comma preference and strips IEEE-754 noise
        assertEquals("7.5", uc.formatDecimalInput(7.5, useComma = false))
        assertEquals("7,5", uc.formatDecimalInput(7.5, useComma = true))
        assertEquals("10", uc.formatDecimalInput(7.5 + 2.5, useComma = true))
        assertEquals("8,75", uc.formatDecimalInput(7.5 + 1.25, useComma = true))
        assertEquals("1.25", uc.formatDecimalInput(1.2500000000000002, useComma = false))
        assertEquals("127,5", uc.formatDecimalInput(127.5, useComma = true))

        // Small micro-plate decimals (0.1, 0.25, etc.)
        assertEquals(0.1, uc.parseDecimalInput("0.1")!!, 0.0001)
        assertEquals(0.1, uc.parseDecimalInput("0,1")!!, 0.0001)
        assertEquals(0.25, uc.parseDecimalInput("0.25")!!, 0.0001)
        assertEquals(0.25, uc.parseDecimalInput("0,25")!!, 0.0001)
        assertEquals(0.5, uc.parseDecimalInput(",5")!!, 0.0001)
        assertEquals("0,1", uc.formatDecimalInput(0.1, useComma = true))
        assertEquals("0,25", uc.formatDecimalInput(0.25, useComma = true))
        assertEquals("0.1 kg", uc.formatWeight(0.1, com.franvi.gymlog.domain.WeightUnit.KG))
        assertEquals("0.25 kg", uc.formatWeight(0.25, com.franvi.gymlog.domain.WeightUnit.KG))
        assertEquals("1.25 kg", uc.formatWeight(1.25, com.franvi.gymlog.domain.WeightUnit.KG))
        assertEquals("7.25 kg", uc.formatWeight(7.25, com.franvi.gymlog.domain.WeightUnit.KG))
        assertEquals("10 kg", uc.formatWeight(10.0, com.franvi.gymlog.domain.WeightUnit.KG))
    }

    @Test
    fun equipmentStepResolver_handlesAllTypesFallbacksAndMicroDecimals() {
        val engine = com.franvi.gymlog.domain.WeightProgressionEngine
        val kg = com.franvi.gymlog.domain.WeightUnit.KG
        val lbs = com.franvi.gymlog.domain.WeightUnit.LBS

        // Missing / blank / non-loaded equipment -> explicit 2.5 kg / 5 lb fallback
        assertEquals(2.5, engine.resolveStepDisplay(null, kg), 0.0001)
        assertEquals(2.5, engine.resolveStepDisplay("", kg), 0.0001)
        assertEquals(2.5, engine.resolveStepDisplay("   ", kg), 0.0001)
        assertEquals(5.0, engine.resolveStepDisplay(null, lbs), 0.0001)
        assertEquals(5.0, engine.resolveStepDisplay("bodyweight", lbs), 0.0001)
        assertEquals(2.5, engine.resolveStepDisplay("band", kg), 0.0001)

        // Barbell uses smallest plate * 2
        assertEquals(2.5, engine.resolveStepDisplay("barbell", kg, availablePlatesKg = listOf(20.0, 5.0, 1.25)), 0.0001)
        assertEquals(0.5, engine.resolveStepDisplay("barbell", kg, availablePlatesKg = listOf(10.0, 0.25)), 0.0001)
        assertEquals(0.2, engine.resolveStepDisplay("barbell", kg, availablePlatesKg = listOf(5.0, 0.1)), 0.0001)
        assertEquals(2.5, engine.resolveStepDisplay("barbell", kg, availablePlatesKg = emptyList()), 0.0001)

        // Dumbbell & machine/cable honor exact preferences including 0.1 and 0.25
        assertEquals(2.0, engine.resolveStepDisplay("dumbbell", kg, dumbbellStepKg = 2.0), 0.0001)
        assertEquals(0.25, engine.resolveStepDisplay("dumbbell", kg, dumbbellStepKg = 0.25), 0.0001)
        assertEquals(0.1, engine.resolveStepDisplay("dumbbell", kg, dumbbellStepKg = 0.1), 0.0001)
        assertEquals(5.0, engine.resolveStepDisplay("machine", kg, machineStepKg = 5.0), 0.0001)
        assertEquals(1.25, engine.resolveStepDisplay("cable", kg, machineStepKg = 1.25), 0.0001)
        assertEquals(0.25, engine.resolveStepDisplay("machine", kg, machineStepKg = 0.25), 0.0001)

        // LBS conversion for configured equipment
        val dbLbs = engine.resolveStepDisplay("dumbbell", lbs, dumbbellStepKg = 2.0)
        assertEquals(4.41, dbLbs, 0.01)

        // quantizeToEquipment respects micro-decimals (no longer clamped at 0.5)
        val (qDumbbell, qLabel) = engine.quantizeToEquipment(7.5, "dumbbell", dumbbellStepKg = 0.25)
        assertEquals(7.5, qDumbbell, 0.0001)
        assertEquals("±0.25 kg", qLabel)
        val (qMicro, qMicroLabel) = engine.quantizeToEquipment(0.3, "machine", machineStepKg = 0.1)
        assertEquals(0.3, qMicro, 0.0001)
        assertEquals("±0.1 kg", qMicroLabel)
    }
}
