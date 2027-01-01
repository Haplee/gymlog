package com.franvi.gymlog.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Strict PR evaluation result preventing false PRs from warmups, missing baselines, or rounding noise. */
data class PrEvaluation(
    val isPr: Boolean,
    val isBaseline: Boolean,
    val candidateOneRmKg: Double,
    val previousBestOneRmKg: Double,
    val deltaKg: Double,
    val repBand: RepBand
)

object PrEvaluationEngine {
    const val MIN_ABSOLUTE_DELTA_KG = 0.25
    const val MIN_RELATIVE_DELTA = 0.005 // +0.5%
    const val MAX_EXTRAPOLATION_REPS = 20

    fun isValidCandidate(weightKg: Double, reps: Int, isWarmup: Boolean): Boolean =
        !isWarmup && weightKg > 0.0 && reps in 1..MAX_EXTRAPOLATION_REPS

    /**
     * Evaluates whether a set is a genuine Personal Record.
     * - Rejects warmups, zero/negative weight, 0 reps, or >20 reps (where linear 1RM formulas distort).
     * - Requires a real prior baseline (>0 kg); first-ever logged sets establish baseline instead of firing false PRs.
     * - Requires exceeding max(historicalBest, currentSessionBest) by at least max(0.25 kg, 0.5%).
     */
    fun evaluate(
        weightKg: Double,
        reps: Int,
        isWarmup: Boolean,
        historicalBestOneRmKg: Double,
        currentSessionBestOneRmKg: Double = 0.0,
        hasPriorHistory: Boolean = historicalBestOneRmKg > 0.0
    ): PrEvaluation {
        val safeReps = reps.coerceAtLeast(1)
        val band = RepBand.fromReps(safeReps)
        if (!isValidCandidate(weightKg, reps, isWarmup)) {
            return PrEvaluation(
                isPr = false,
                isBaseline = false,
                candidateOneRmKg = 0.0,
                previousBestOneRmKg = maxOf(historicalBestOneRmKg, currentSessionBestOneRmKg),
                deltaKg = 0.0,
                repBand = band
            )
        }
        val candidate = OneRmCalculator.epley(weightKg, reps)
        val baseline = maxOf(historicalBestOneRmKg, currentSessionBestOneRmKg)
        if (!hasPriorHistory || historicalBestOneRmKg <= 0.0) {
            return PrEvaluation(
                isPr = false,
                isBaseline = true,
                candidateOneRmKg = candidate,
                previousBestOneRmKg = 0.0,
                deltaKg = 0.0,
                repBand = band
            )
        }
        val requiredDelta = maxOf(MIN_ABSOLUTE_DELTA_KG, baseline * MIN_RELATIVE_DELTA)
        val diff = candidate - baseline
        return PrEvaluation(
            isPr = diff >= requiredDelta,
            isBaseline = false,
            candidateOneRmKg = candidate,
            previousBestOneRmKg = baseline,
            deltaKg = if (diff > 0.0) diff else 0.0,
            repBand = band
        )
    }
}

enum class FatigueLevel { LOW, MODERATE, HIGH }

enum class FatigueSource {
    ORDER,
    LOCAL_MUSCLE,
    WEEKLY_VOLUME,
    RECENT_MUSCLE,
    CARDIO,
    WEARABLE,
    BILBO
}

data class FatigueFactor(
    val source: FatigueSource,
    val deltaPct: Double, // negative = fatigue penalty (e.g., -3.0 means -3%)
    val labelEs: String,
    val labelEn: String
)

data class PrecedingBlockSummary(
    val muscleGroup: String,
    val completedWorkingSets: Int,
    val avgRpe: Double? = null
)

data class CardioFatigueInput(
    val modality: String,
    val durationMinutes: Int,
    val caloriesKcal: Int = 0,
    val daysAgo: Int // 0 = today, 1 = yesterday, ...
)

data class WearableFatigueInput(
    val sleepMinutes: Int? = null,
    val restingHr: Int? = null,
    val avgHr: Int? = null
)

data class WeightSuggestion(
    val hasBaseline: Boolean,
    val suggestedWeightKg: Double,
    val baseWeightKg: Double,
    val targetReps: Int,
    val readinessPct: Int,
    val totalFatiguePct: Double, // 0 or negative percentage, e.g. -6.5
    val fatigueLevel: FatigueLevel,
    val isBilboTarget: Boolean = false,
    val factors: List<FatigueFactor> = emptyList()
)

data class OverallReadiness(
    val readinessPct: Int,
    val fatigueLevel: FatigueLevel,
    val cardioLoadScore: Int, // 0..100
    val weeklyHardSets: Int,
    val subtitleEs: String,
    val subtitleEn: String
)

object WeightSuggestionEngine {

    private val synergistsByMuscle = mapOf(
        "chest" to setOf("shoulders", "arms"),
        "shoulders" to setOf("chest", "arms"),
        "back" to setOf("arms", "core"),
        "arms" to setOf("chest", "back", "shoulders"),
        "legs" to setOf("full_body", "core"),
        "full_body" to setOf("legs", "back", "chest"),
        "core" to setOf("legs", "back")
    )

    fun parseTargetReps(repsText: String?): Int {
        if (repsText.isNullOrBlank()) return 10
        val nums = Regex("\\d+").findAll(repsText).mapNotNull { it.value.toIntOrNull() }.toList()
        return when {
            nums.isEmpty() -> 10
            nums.size == 1 -> nums.first().coerceIn(1, 50)
            else -> ((nums[0] + nums[1]) / 2.0).roundToInt().coerceIn(1, 50)
        }
    }

    fun roundToPracticalPlate(weightKg: Double, equipment: String, isBilbo: Boolean = false): Double {
        if (weightKg <= 0.0) return 0.0
        val step = when {
            isBilbo -> 0.5
            equipment.equals("barbell", true) -> 2.5
            equipment.equals("dumbbell", true) -> if (weightKg < 12.0) 1.0 else 2.0
            else -> 1.0
        }
        return ((weightKg / step).roundToInt() * step).coerceAtLeast(step)
    }

    fun compute(
        targetMuscleGroup: String,
        equipment: String,
        targetReps: Int = 10,
        positionIndex: Int = 0,
        precedingBlocks: List<PrecedingBlockSummary> = emptyList(),
        historicalOneRmKg: Double = 0.0,
        lastWorkingWeightKg: Double = 0.0,
        lastWorkingReps: Int = 0,
        bilboWeightKg: Double? = null,
        weeklyMuscleSets: Int = 0,
        hoursSinceSameMuscle: Int? = null,
        recentCardio: List<CardioFatigueInput> = emptyList(),
        wearable: WearableFatigueInput? = null
    ): WeightSuggestion {
        val safeTargetReps = targetReps.coerceIn(1, 40)
        val factors = mutableListOf<FatigueFactor>()
        var totalDeltaPct = 0.0

        // 1. Intra-session exercise order (CNS/systemic fatigue)
        if (positionIndex > 0) {
            val completedFactor = if (precedingBlocks.isNotEmpty()) {
                val activeCount = precedingBlocks.count { it.completedWorkingSets > 0 }
                if (activeCount > 0) 0.55 + (activeCount.toDouble() / precedingBlocks.size) * 0.45 else 0.70
            } else 1.0
            val orderPct = (-positionIndex * 1.5 * completedFactor).coerceAtLeast(-9.0)
            if (abs(orderPct) >= 0.4) {
                totalDeltaPct += orderPct
                factors.add(
                    FatigueFactor(
                        source = FatigueSource.ORDER,
                        deltaPct = round1(orderPct),
                        labelEs = "Orden #${positionIndex + 1} en la sesión",
                        labelEn = "Exercise #${positionIndex + 1} in session"
                    )
                )
            }
        }

        // 2. Intra-session same-muscle & synergist fatigue
        val normMuscle = targetMuscleGroup.lowercase(Locale.ROOT)
        val synergists = synergistsByMuscle[normMuscle].orEmpty()
        var localPct = 0.0
        var sameCount = 0
        var synCount = 0
        precedingBlocks.forEach { prev ->
            val m = prev.muscleGroup.lowercase(Locale.ROOT)
            val intensityMult = when {
                prev.avgRpe != null && prev.avgRpe >= 9.0 -> 1.25
                prev.completedWorkingSets >= 4 -> 1.15
                else -> 1.0
            }
            when {
                m == normMuscle -> {
                    localPct -= 2.5 * intensityMult
                    sameCount++
                }
                m in synergists -> {
                    localPct -= 1.2 * intensityMult
                    synCount++
                }
            }
        }
        localPct = localPct.coerceAtLeast(-10.0)
        if (abs(localPct) >= 0.4) {
            totalDeltaPct += localPct
            val es = if (sameCount > 0) "Músculo ya fatigado hoy ($sameCount ej.)" else "Sinergistas previos ($synCount ej.)"
            val en = if (sameCount > 0) "Same muscle trained today ($sameCount ex.)" else "Synergist fatigue today ($synCount ex.)"
            factors.add(FatigueFactor(FatigueSource.LOCAL_MUSCLE, round1(localPct), es, en))
        }

        // 3. Weekly accumulated volume for this muscle group (last 7 days)
        val weeklyPct = when {
            weeklyMuscleSets >= 21 -> -5.0
            weeklyMuscleSets >= 16 -> -3.0
            weeklyMuscleSets >= 11 -> -1.5
            else -> 0.0
        }
        if (weeklyPct < 0.0) {
            totalDeltaPct += weeklyPct
            factors.add(
                FatigueFactor(
                    source = FatigueSource.WEEKLY_VOLUME,
                    deltaPct = weeklyPct,
                    labelEs = "Carga semanal: $weeklyMuscleSets series",
                    labelEn = "Weekly volume: $weeklyMuscleSets sets"
                )
            )
        }

        // 4. Recent same-muscle recovery window (<48h)
        if (hoursSinceSameMuscle != null && hoursSinceSameMuscle in 0..47) {
            val recPct = if (hoursSinceSameMuscle <= 24) -3.0 else -1.5
            totalDeltaPct += recPct
            factors.add(
                FatigueFactor(
                    source = FatigueSource.RECENT_MUSCLE,
                    deltaPct = recPct,
                    labelEs = "Músculo entrenado hace ${hoursSinceSameMuscle}h",
                    labelEn = "Muscle trained ${hoursSinceSameMuscle}h ago"
                )
            )
        }

        // 5. Cardio fatigue regulation (last 72h; stronger impact on legs/full_body than upper body)
        val cardioDelta = computeCardioPenaltyPct(normMuscle, recentCardio)
        if (abs(cardioDelta.first) >= 0.4) {
            totalDeltaPct += cardioDelta.first
            factors.add(
                FatigueFactor(
                    source = FatigueSource.CARDIO,
                    deltaPct = round1(cardioDelta.first),
                    labelEs = "Cardio 72h: ${cardioDelta.second} min",
                    labelEn = "Cardio 72h: ${cardioDelta.second} min"
                )
            )
        }

        // 6. Optional Health Connect recovery context
        if (wearable != null) {
            var wPct = 0.0
            val reasonsEs = mutableListOf<String>()
            val reasonsEn = mutableListOf<String>()
            wearable.sleepMinutes?.let { sleep ->
                if (sleep in 1..359) {
                    wPct -= 2.0
                    reasonsEs.add("sueño ${DateUtil.formatMinutesAsHours(sleep)}")
                    reasonsEn.add("sleep ${DateUtil.formatMinutesAsHours(sleep)}")
                }
            }
            val hrRef = wearable.restingHr ?: wearable.avgHr
            if (hrRef != null && hrRef >= 75) {
                wPct -= 1.5
                reasonsEs.add("FC ${hrRef} bpm")
                reasonsEn.add("HR ${hrRef} bpm")
            }
            if (wPct < 0.0) {
                totalDeltaPct += wPct
                factors.add(
                    FatigueFactor(
                        source = FatigueSource.WEARABLE,
                        deltaPct = round1(wPct),
                        labelEs = "Recuperación: ${reasonsEs.joinToString(", ")}",
                        labelEn = "Recovery: ${reasonsEn.joinToString(", ")}"
                    )
                )
            }
        }

        val clampedDeltaPct = totalDeltaPct.coerceIn(-22.0, 2.0)
        val readinessPct = (100.0 + clampedDeltaPct).roundToInt().coerceIn(55, 100)
        val fatigueLevel = when {
            clampedDeltaPct <= -9.0 -> FatigueLevel.HIGH
            clampedDeltaPct <= -4.0 -> FatigueLevel.MODERATE
            else -> FatigueLevel.LOW
        }

        // Bilbo cycles follow their strict prescribed progression load; show fatigue context alongside.
        if (bilboWeightKg != null && bilboWeightKg > 0.0) {
            val bilboRounded = roundToPracticalPlate(bilboWeightKg, equipment, isBilbo = true)
            factors.add(
                0,
                FatigueFactor(
                    source = FatigueSource.BILBO,
                    deltaPct = 0.0,
                    labelEs = "Carga fijada por ciclo Bilbo",
                    labelEn = "Load locked by Bilbo cycle"
                )
            )
            return WeightSuggestion(
                hasBaseline = true,
                suggestedWeightKg = bilboRounded,
                baseWeightKg = bilboRounded,
                targetReps = safeTargetReps,
                readinessPct = readinessPct,
                totalFatiguePct = round1(clampedDeltaPct),
                fatigueLevel = fatigueLevel,
                isBilboTarget = true,
                factors = factors
            )
        }

        val baseFrom1Rm = if (historicalOneRmKg > 0.0) {
            historicalOneRmKg / (1.0 + safeTargetReps / 30.0)
        } else 0.0
        val baseFromLast = if (lastWorkingWeightKg > 0.0 && lastWorkingReps > 0) {
            val lastE1Rm = OneRmCalculator.epley(lastWorkingWeightKg, lastWorkingReps)
            lastE1Rm / (1.0 + safeTargetReps / 30.0)
        } else lastWorkingWeightKg

        val baseWeight = when {
            baseFromLast > 0.0 && baseFrom1Rm > 0.0 -> (baseFromLast * 0.60) + (baseFrom1Rm * 0.40)
            baseFromLast > 0.0 -> baseFromLast
            baseFrom1Rm > 0.0 -> baseFrom1Rm
            else -> 0.0
        }

        if (baseWeight <= 0.0) {
            return WeightSuggestion(
                hasBaseline = false,
                suggestedWeightKg = 0.0,
                baseWeightKg = 0.0,
                targetReps = safeTargetReps,
                readinessPct = readinessPct,
                totalFatiguePct = round1(clampedDeltaPct),
                fatigueLevel = fatigueLevel,
                factors = factors
            )
        }

        val adjusted = baseWeight * (1.0 + clampedDeltaPct / 100.0)
        val rounded = roundToPracticalPlate(adjusted, equipment, isBilbo = false)
        return WeightSuggestion(
            hasBaseline = true,
            suggestedWeightKg = rounded,
            baseWeightKg = round1(baseWeight),
            targetReps = safeTargetReps,
            readinessPct = readinessPct,
            totalFatiguePct = round1(clampedDeltaPct),
            fatigueLevel = fatigueLevel,
            factors = factors
        )
    }

    /** Returns Pair(negativeDeltaPct, totalMinutesIn72h). */
    fun computeCardioPenaltyPct(
        muscleGroup: String,
        recentCardio: List<CardioFatigueInput>
    ): Pair<Double, Int> {
        val window = recentCardio.filter { it.daysAgo in 0..3 && it.durationMinutes > 0 }
        if (window.isEmpty()) return 0.0 to 0

        val isLowerOrFull = muscleGroup == "legs" || muscleGroup == "full_body"
        var weightedScore = 0.0
        var totalMin = 0

        window.forEach { c ->
            totalMin += c.durationMinutes
            val modWeight = when (c.modality.lowercase(Locale.ROOT)) {
                "hiit" -> 1.4
                "run" -> 1.2
                "row" -> 1.0
                "bike", "swim" -> 0.8
                "walk" -> 0.25
                else -> 0.7
            }
            val recency = when (c.daysAgo) {
                0 -> 1.0
                1 -> 0.65
                2 -> 0.35
                else -> 0.15
            }
            val intensityBoost = if (c.caloriesKcal > 450) 1.2 else 1.0
            weightedScore += (c.durationMinutes / 30.0) * modWeight * recency * intensityBoost
        }

        val rawPenalty = if (isLowerOrFull) {
            (-weightedScore * 2.2).coerceAtLeast(-6.5)
        } else {
            (-weightedScore * 0.85).coerceAtLeast(-2.8)
        }
        return rawPenalty to totalMin
    }

    fun computeOverallReadiness(
        weeklyHardSets: Int,
        recentCardio: List<CardioFatigueInput>,
        wearable: WearableFatigueInput?,
        daysSinceLastStrength: Int?
    ): OverallReadiness {
        var score = 96.0
        // Strength weekly load penalty
        score -= when {
            weeklyHardSets >= 85 -> 16.0
            weeklyHardSets >= 60 -> 10.0
            weeklyHardSets >= 35 -> 4.0
            else -> 0.0
        }
        // Same-day / fresh strength recovery
        when (daysSinceLastStrength) {
            0 -> score -= 8.0
            1 -> score += 1.0
            2 -> score += 3.0
        }
        // Cardio 72h impact
        val (cardioPenalty, cardioMin) = computeCardioPenaltyPct("legs", recentCardio)
        score += cardioPenalty * 1.4
        val cardioLoad = ((-cardioPenalty / 6.5) * 100.0).roundToInt().coerceIn(0, 100)

        // Optional Health Connect sleep/HR modulation
        if (wearable != null) {
            wearable.sleepMinutes?.let { sleep ->
                score += ((sleep - 420) / 30.0).coerceIn(-12.0, 6.0)
            }
            val hrRef = wearable.restingHr ?: wearable.avgHr
            if (hrRef != null && hrRef > 0) {
                score -= ((hrRef - 62) * 0.35).coerceIn(-4.0, 10.0)
            }
        }

        val finalPct = score.roundToInt().coerceIn(38, 100)
        val level = when {
            finalPct >= 82 -> FatigueLevel.LOW
            finalPct >= 66 -> FatigueLevel.MODERATE
            else -> FatigueLevel.HIGH
        }
        val esParts = mutableListOf("$weeklyHardSets series/7d")
        val enParts = mutableListOf("$weeklyHardSets sets/7d")
        if (cardioMin > 0) {
            esParts.add("${cardioMin}m cardio")
            enParts.add("${cardioMin}m cardio")
        }
        wearable?.sleepMinutes?.let {
            val s = DateUtil.formatMinutesAsHours(it)
            esParts.add(s)
            enParts.add(s)
        }
        return OverallReadiness(
            readinessPct = finalPct,
            fatigueLevel = level,
            cardioLoadScore = cardioLoad,
            weeklyHardSets = weeklyHardSets,
            subtitleEs = esParts.joinToString(" · "),
            subtitleEn = enParts.joinToString(" · ")
        )
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
}

/** Accent-insensitive, bilingual synonym-aware search & ranking for intuitive exercise selection. */
object ExerciseSearchEngine {
    data class SearchItem(
        val id: String,
        val nameEs: String,
        val nameEn: String,
        val muscleGroup: String,
        val equipment: String,
        val isFavorite: Boolean = false,
        val usageCount: Int = 0
    )

    private val synonymGroups = listOf(
        setOf("banca", "bench", "pecho", "chest", "press"),
        setOf("sentadilla", "squat", "cuadriceps", "quads", "pierna", "legs"),
        setOf("peso muerto", "deadlift", "pm", "isquios", "hamstring", "femoral"),
        setOf("dominada", "dominadas", "pull up", "pullup", "chin up", "dorsal", "espalda", "back"),
        setOf("remo", "row", "espalda", "back"),
        setOf("militar", "hombro", "hombros", "shoulder", "ohp", "overhead"),
        setOf("mancuerna", "mancuernas", "dumbbell", "db"),
        setOf("barra", "barbell", "bb"),
        setOf("polea", "cable", "pulley"),
        setOf("maquina", "machine"),
        setOf("abdomen", "abdominales", "abs", "core", "plancha", "plank"),
        setOf("biceps", "bicep", "curl", "brazo", "arms"),
        setOf("triceps", "tricep", "extension", "fondos", "dip", "dips"),
        setOf("gemelo", "gemelos", "calf", "calves"),
        setOf("gluteo", "gluteos", "hip thrust", "glute", "bridge")
    )

    fun normalize(text: String): String =
        text.trim().lowercase(Locale.ROOT)
            .replace(Regex("[áàäâ]"), "a")
            .replace(Regex("[éèëê]"), "e")
            .replace(Regex("[íìïî]"), "i")
            .replace(Regex("[óòöô]"), "o")
            .replace(Regex("[úùüû]"), "u")
            .replace(Regex("ñ"), "n")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    fun expandToken(token: String): Set<String> {
        val out = mutableSetOf(token)
        for (group in synonymGroups) {
            if (group.any { it.contains(token) || token == it }) {
                out.addAll(group)
            }
        }
        return out
    }

    fun filterAndRank(
        items: List<SearchItem>,
        query: String,
        muscleFilter: String? = null,
        equipmentFilter: String? = null,
        favoritesOnly: Boolean = false,
        recentOnly: Boolean = false
    ): List<SearchItem> {
        val normQuery = normalize(query)
        val tokens = normQuery.split(" ").filter { it.isNotBlank() }

        return items.asSequence()
            .filter { item ->
                (!favoritesOnly || item.isFavorite) &&
                    (!recentOnly || item.usageCount > 0) &&
                    // Comparación normalizada: la BD remota guarda valores españoles
                    // ("Pecho", "Máquina") y los chips filtran por clave inglesa ("chest",
                    // "machine"); con equals exacto el filtro no encontraba nada.
                    (muscleFilter == null || MuscleGroup.normalizeKey(item.muscleGroup) == MuscleGroup.normalizeKey(muscleFilter)) &&
                    (equipmentFilter == null || EquipmentType.normalizeKey(item.equipment) == EquipmentType.normalizeKey(equipmentFilter))
            }
            .mapNotNull { item ->
                if (tokens.isEmpty()) {
                    val baseScore = (if (item.isFavorite) 100 else 0) + item.usageCount.coerceAtMost(50)
                    return@mapNotNull item to baseScore
                }
                val nEs = normalize(item.nameEs)
                val nEn = normalize(item.nameEn)
                val haystack = "$nEs $nEn ${normalize(item.muscleGroup)} ${normalize(item.equipment)}"

                var score = 0
                var allMatched = true
                for (tok in tokens) {
                    val directEs = nEs.contains(tok)
                    val directEn = nEn.contains(tok)
                    val directAny = haystack.contains(tok)
                    if (directEs || directEn) {
                        score += when {
                            nEs.startsWith(tok) || nEn.startsWith(tok) -> 45
                            else -> 30
                        }
                    } else if (directAny) {
                        score += 18
                    } else {
                        val expanded = expandToken(tok)
                        if (expanded.any { haystack.contains(it) }) {
                            score += 10
                        } else {
                            allMatched = false
                            break
                        }
                    }
                }
                if (!allMatched) null else {
                    if (item.isFavorite) score += 20
                    score += item.usageCount.coerceAtMost(30)
                    item to score
                }
            }
            .sortedWith(compareByDescending<Pair<SearchItem, Int>> { it.second }.thenBy { it.first.nameEs })
            .map { it.first }
            .toList()
    }
}

/**
 * Resolves true system load taking into account user body weight for bodyweight and loaded/ballast exercises,
 * and determines when the weekly body-weight check-in prompt should appear.
 */
object EffectiveLoadCalculator {
    const val WEEKLY_CHECKIN_DAYS = 7L
    const val DISMISS_SNOOZE_DAYS = 2L

    fun effectiveLoadKg(
        loadType: String,
        enteredWeightKg: Double,
        userBodyWeightKg: Double?
    ): Double {
        val bw = userBodyWeightKg?.takeIf { it > 0.0 } ?: 0.0
        val ext = enteredWeightKg.coerceAtLeast(0.0)
        return when (LoadType.fromKey(loadType)) {
            LoadType.EXTERNAL -> ext
            LoadType.BODYWEIGHT -> if (bw > 0.0) bw else ext
            LoadType.BODYWEIGHT_LOADED -> bw + ext
        }
    }

    /** Converts a target total system load back into external ballast to strap on. */
    fun ballastFromTotalKg(
        loadType: String,
        totalTargetKg: Double,
        userBodyWeightKg: Double?
    ): Double {
        val bw = userBodyWeightKg?.takeIf { it > 0.0 } ?: 0.0
        return when (LoadType.fromKey(loadType)) {
            LoadType.BODYWEIGHT_LOADED -> (totalTargetKg - bw).coerceAtLeast(0.0)
            LoadType.BODYWEIGHT -> 0.0
            LoadType.EXTERNAL -> totalTargetKg.coerceAtLeast(0.0)
        }
    }

    fun shouldPromptWeeklyWeight(
        latestMeasurementDateIso: String?,
        lastDismissedIso: String?,
        todayIso: String = DateUtil.todayIso()
    ): Boolean {
        val today = DateUtil.parseEpochDay(todayIso) ?: return false
        if (!lastDismissedIso.isNullOrBlank()) {
            val dismissed = DateUtil.parseEpochDay(lastDismissedIso)
            if (dismissed != null && (today - dismissed) < DISMISS_SNOOZE_DAYS) {
                return false
            }
        }
        if (latestMeasurementDateIso.isNullOrBlank()) return true
        val latest = DateUtil.parseEpochDay(latestMeasurementDateIso) ?: return true
        return (today - latest) >= WEEKLY_CHECKIN_DAYS
    }
}

/**
 * High-precision safe weight progression engine calibrated to real equipment inventory,
 * training phase (overload | maintenance | deload), RPE/RIR autoregulation, and double progression.
 */
data class ProgressionRecommendation(
    val suggestedWeightKg: Double,
    val action: String, // "increase" | "consolidate" | "deload" | "decrease" | "hold"
    val reasonEs: String,
    val reasonEn: String,
    val quantizedStepLabel: String
)

object WeightProgressionEngine {
    fun quantizeToEquipment(
        targetKg: Double,
        equipment: String,
        availablePlatesKg: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25),
        dumbbellStepKg: Double = 2.0,
        machineStepKg: Double = 5.0
    ): Pair<Double, String> {
        if (targetKg <= 0.0) return 0.0 to "0 kg"
        return when (equipment.lowercase(Locale.ROOT)) {
            "barbell" -> {
                val smallestPlate = availablePlatesKg.filter { it > 0.0 }.minOrNull() ?: 1.25
                val step = (smallestPlate * 2.0).coerceAtLeast(0.1)
                val rounded = ((targetKg / step).roundToInt() * step).coerceAtLeast(step)
                rounded to "±${UnitConverter.formatDecimalInput(step)} kg"
            }
            "dumbbell" -> {
                val step = dumbbellStepKg.coerceAtLeast(0.1)
                val rounded = ((targetKg / step).roundToInt() * step).coerceAtLeast(step)
                rounded to "±${UnitConverter.formatDecimalInput(step)} kg"
            }
            "machine", "cable" -> {
                val step = machineStepKg.coerceAtLeast(0.1)
                val rounded = ((targetKg / step).roundToInt() * step).coerceAtLeast(step)
                rounded to "±${UnitConverter.formatDecimalInput(step)} kg"
            }
            else -> {
                val step = 1.0
                val rounded = ((targetKg / step).roundToInt() * step).coerceAtLeast(step)
                rounded to "±1 kg"
            }
        }
    }

    /**
     * Resolves the real +/- quick-adjust increment for the given equipment in the user's
     * display unit ([WeightUnit.KG] or [WeightUnit.LBS]).
     * Falls back explicitly to 2.5 kg / 5 lb when equipment is null, blank, or non-loaded.
     */
    fun resolveStepDisplay(
        equipment: String?,
        unit: WeightUnit,
        availablePlatesKg: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25),
        dumbbellStepKg: Double = 2.0,
        machineStepKg: Double = 5.0
    ): Double {
        val fallback = if (unit == WeightUnit.KG) 2.5 else 5.0
        val normalized = equipment?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (normalized.isEmpty()) return fallback

        val stepKg = when (normalized) {
            "barbell" -> {
                val smallestPlate = availablePlatesKg.filter { it > 0.0 }.minOrNull() ?: 1.25
                (smallestPlate * 2.0).coerceAtLeast(0.1)
            }
            "dumbbell" -> dumbbellStepKg.coerceAtLeast(0.1)
            "machine", "cable" -> machineStepKg.coerceAtLeast(0.1)
            else -> return fallback
        }
        return if (unit == WeightUnit.KG) {
            (stepKg * 100.0).roundToInt() / 100.0
        } else {
            val lbs = UnitConverter.kgToDisplay(stepKg, WeightUnit.LBS)
            (lbs * 100.0).roundToInt() / 100.0
        }
    }

    fun recommend(
        lastWeightKg: Double,
        lastReps: Int,
        repMin: Int,
        repMax: Int,
        equipment: String,
        trainingPhase: TrainingPhase = TrainingPhase.OVERLOAD,
        lastAvgRpe: Double? = null,
        lastAvgRir: Double? = null,
        consecutiveSessionsBelowMin: Int = 0,
        availablePlatesKg: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25),
        dumbbellStepKg: Double = 2.0,
        machineStepKg: Double = 5.0
    ): ProgressionRecommendation {
        if (lastWeightKg <= 0.0) {
            return ProgressionRecommendation(
                suggestedWeightKg = 0.0,
                action = "hold",
                reasonEs = "Sin registro previo: elige una carga técnica cómoda (RPE 7).",
                reasonEn = "No prior log: pick a comfortable technical load (RPE 7).",
                quantizedStepLabel = "—"
            )
        }
        val (_, stepLabel) = quantizeToEquipment(lastWeightKg, equipment, availablePlatesKg, dumbbellStepKg, machineStepKg)
        val stepVal = when (equipment.lowercase(Locale.ROOT)) {
            "barbell" -> (availablePlatesKg.filter { it > 0.0 }.minOrNull() ?: 1.25) * 2.0
            "dumbbell" -> dumbbellStepKg.coerceAtLeast(0.5)
            "machine", "cable" -> machineStepKg.coerceAtLeast(0.5)
            else -> 1.0
        }

        // Deload phase always scales down 12.5% and quantizes cleanly
        if (trainingPhase == TrainingPhase.DELOAD) {
            val (q, label) = quantizeToEquipment(lastWeightKg * 0.875, equipment, availablePlatesKg, dumbbellStepKg, machineStepKg)
            return ProgressionRecommendation(
                suggestedWeightKg = q,
                action = "deload",
                reasonEs = "Fase de descarga: -12,5% para disipar fatiga acumulada.",
                reasonEn = "Deload phase: -12.5% to dissipate accumulated fatigue.",
                quantizedStepLabel = label
            )
        }

        if (trainingPhase == TrainingPhase.MAINTENANCE) {
            val (q, label) = quantizeToEquipment(lastWeightKg, equipment, availablePlatesKg, dumbbellStepKg, machineStepKg)
            return ProgressionRecommendation(
                suggestedWeightKg = q,
                action = "hold",
                reasonEs = "Fase de mantenimiento: conserva carga y técnica limpia.",
                reasonEn = "Maintenance phase: keep load and crisp technique.",
                quantizedStepLabel = label
            )
        }

        // Safety gate: 2 consecutive sessions below repMin -> step down 1 equipment increment
        if (consecutiveSessionsBelowMin >= 2) {
            val (q, label) = quantizeToEquipment((lastWeightKg - stepVal).coerceAtLeast(stepVal), equipment, availablePlatesKg, dumbbellStepKg, machineStepKg)
            return ProgressionRecommendation(
                suggestedWeightKg = q,
                action = "decrease",
                reasonEs = "2 sesiones bajo $repMin reps: baja 1 escalón ($label) para recuperar técnica.",
                reasonEn = "2 sessions under $repMin reps: drop 1 step ($label) to restore form.",
                quantizedStepLabel = label
            )
        }

        val hitCeiling = lastReps >= repMax
        val tooMaxEffort = (lastAvgRpe != null && lastAvgRpe >= 9.5) || (lastAvgRir != null && lastAvgRir <= 0.5)

        if (hitCeiling && tooMaxEffort) {
            val (q, label) = quantizeToEquipment(lastWeightKg, equipment, availablePlatesKg, dumbbellStepKg, machineStepKg)
            return ProgressionRecommendation(
                suggestedWeightKg = q,
                action = "consolidate",
                reasonEs = "Esfuerzo límite (RPE ≥9,5 / RIR ≤0,5): consolida $q kg antes de subir.",
                reasonEn = "Near-max effort (RPE ≥9.5 / RIR ≤0.5): consolidate $q kg before increasing.",
                quantizedStepLabel = label
            )
        }

        if (hitCeiling) {
            val (q, label) = quantizeToEquipment(lastWeightKg + stepVal, equipment, availablePlatesKg, dumbbellStepKg, machineStepKg)
            return ProgressionRecommendation(
                suggestedWeightKg = q,
                action = "increase",
                reasonEs = "Tope de $repMax reps logrado con margen: sube 1 escalón ($label).",
                reasonEn = "Hit $repMax reps with margin: increase by 1 step ($label).",
                quantizedStepLabel = label
            )
        }

        val (q, label) = quantizeToEquipment(lastWeightKg, equipment, availablePlatesKg, dumbbellStepKg, machineStepKg)
        return ProgressionRecommendation(
            suggestedWeightKg = q,
            action = "hold",
            reasonEs = "Mantén $q kg y busca +1–2 reps hasta llegar a $repMax.",
            reasonEn = "Hold $q kg and push +1–2 reps toward $repMax.",
            quantizedStepLabel = stepLabel
        )
    }
}



