package com.franvi.gymlog.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object UnitConverter {
    private const val KG_TO_LBS = 2.2046226218

    /**
     * Separador decimal de los pesos/volumenes mostrados. La app es es-ES por
     * defecto y el usuario pidió coma decimal consistente (issue #126):
     * GymLogApp lo fija según el idioma activo. El valor por defecto (false)
     * conserva el punto histórico para tests y otros consumidores.
     */
    var decimalComma: Boolean = false

    fun kgToDisplay(kg: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) kg else kg * KG_TO_LBS

    fun displayToKg(value: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) value else value / KG_TO_LBS

    /**
     * Parses a decimal number accepting both dot (7.5) and comma (7,5) separators,
     * surrounding whitespace, and large values (e.g. 127,25).
     */
    fun parseDecimalInput(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /**
     * Filters live text input to digits and at most one decimal separator ('.' or ','),
     * preserving whichever separator the user typed.
     */
    fun sanitizeDecimalInput(raw: String): String {
        val sb = StringBuilder(raw.length)
        var hasSeparator = false
        for (ch in raw) {
            when {
                ch.isDigit() -> sb.append(ch)
                (ch == '.' || ch == ',') && !hasSeparator -> {
                    sb.append(ch)
                    hasSeparator = true
                }
            }
        }
        return sb.toString()
    }

    /**
     * Formats a decimal value cleanly without IEEE-754 noise (e.g. 7.5, 1.25, 10).
     * Preserves a comma separator when [useComma] is true.
     */
    fun formatDecimalInput(value: Double, useComma: Boolean = false): String {
        val rounded = (value * 100.0).roundToLong() / 100.0
        val formatted = if (rounded % 1.0 == 0.0) {
            rounded.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
        return if (useComma) formatted.replace('.', ',') else formatted
    }

    fun formatWeight(kg: Double, unit: WeightUnit, includeUnit: Boolean = true): String {
        val v = kgToDisplay(kg, unit)
        val rounded = (v * 100.0).roundToLong() / 100.0
        val text = if (rounded % 1.0 == 0.0) {
            rounded.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
        val localized = if (decimalComma) text.replace('.', ',') else text
        return if (includeUnit) "$localized ${unit.symbol}" else localized
    }

    fun formatVolume(kg: Double, unit: WeightUnit): String {
        val v = kgToDisplay(kg, unit)
        // Una sola forma de mostrar kg: redondos con separador de miles del
        // idioma activo. Antes se mezclaba «3.7k kg» con «646 kg» sin criterio
        // y con punto decimal en español (issue #126).
        val locale = if (decimalComma) Locale("es", "ES") else Locale.US
        return "${String.format(locale, "%,d", v.roundToInt())} ${unit.symbol}"
    }
}

object OneRmCalculator {
    /** Brzycki formula — accurate for 1–12 reps; falls back to Epley above 12 reps. */
    fun brzycki(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        if (reps >= 37) return epley(weightKg, reps)
        val raw = weightKg * (36.0 / (37.0 - reps))
        return if (reps > 12) (raw + epley(weightKg, reps)) / 2.0 else raw
    }

    /** Epley formula — used for legacy weight + reps PR entries. */
    fun epley(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }

    /** Unified 1RM supporting DB one_rm, legacy Epley, and max_weight records. Client formula: Epley. */
    fun unified(
        dbOneRm: Double?,
        recordType: String,
        valueNum: Double?,
        weightKg: Double?,
        reps: Int?
    ): Double {
        if (dbOneRm != null && dbOneRm > 0.0) return dbOneRm
        if (recordType == "max_weight" && valueNum != null && valueNum > 0.0) return valueNum
        val w = weightKg ?: valueNum ?: 0.0
        val r = reps ?: 1
        return epley(w, r)
    }
}

data class BilboProposal(
    val nextWeightKg: Double,
    val decision: BilboDecision,
    val noteEs: String,
    val noteEn: String,
    val closesCycle: Boolean = false
)

object BilboCalculator {
    const val INITIAL_ONE_RM_RATIO = 0.475

    /** Computes initial Bilbo cycle load as 47.5% of 1RM, rounded to nearest 0.5 kg. */
    fun initialWeightFromOneRm(oneRmKg: Double): Double {
        if (oneRmKg <= 0.0) return 20.0
        val raw = oneRmKg * INITIAL_ONE_RM_RATIO
        return ((raw * 2.0).roundToInt() / 2.0).coerceAtLeast(10.0)
    }

    /**
     * Backend-compatible Bilbo progression rule:
     * - achievedReps > 15: advance by incrementKg
     * - achievedReps <= 15: close the cycle (next cycle restarts at 47.5% of 1RM)
     */
    fun proposeNext(
        currentWeightKg: Double,
        achievedReps: Int,
        incrementKg: Double = 2.5,
        oneRmKg: Double? = null
    ): BilboProposal {
        val inc = incrementKg.coerceAtLeast(0.5)
        return if (achievedReps > 15) {
            val next = ((currentWeightKg + inc) * 2.0).roundToInt() / 2.0
            BilboProposal(
                nextWeightKg = next,
                decision = BilboDecision.ADVANCE,
                noteEs = "$achievedReps reps (>15): sube +${inc} kg.",
                noteEn = "$achievedReps reps (>15): advance +${inc} kg.",
                closesCycle = false
            )
        } else {
            val effective1Rm = oneRmKg?.takeIf { it > 0.0 }
                ?: OneRmCalculator.epley(currentWeightKg, achievedReps)
            val restartLoad = initialWeightFromOneRm(effective1Rm)
            BilboProposal(
                nextWeightKg = restartLoad,
                decision = BilboDecision.CLOSE_CYCLE,
                noteEs = "$achievedReps reps (≤15): ciclo cerrado. Próximo inicio (47,5% 1RM): $restartLoad kg.",
                noteEn = "$achievedReps reps (≤15): cycle closed. Next start (47.5% 1RM): $restartLoad kg.",
                closesCycle = true
            )
        }
    }
}

enum class ProjectionTrend { UP, FLAT, DOWN }

data class VolumeProjection(
    val nextWeekKg: Double,
    val slopePerWeekKg: Double,
    val meanWeeklyKg: Double,
    val trend: ProjectionTrend
)

object ProgressionCalculator {
    /**
     * Ordinary least-squares linear regression over weekly volume totals.
     * "Flat" threshold defined as |slope| < 2% of the mean weekly volume.
     */
    fun projectNextWeek(weeklyVolumesKg: List<Double>): VolumeProjection {
        val clean = weeklyVolumesKg.filter { it >= 0.0 }
        if (clean.isEmpty()) return VolumeProjection(0.0, 0.0, 0.0, ProjectionTrend.FLAT)
        val mean = clean.average()
        if (clean.size == 1) {
            return VolumeProjection(clean.first(), 0.0, mean, ProjectionTrend.FLAT)
        }
        val n = clean.size.toDouble()
        val sumX = (0 until clean.size).sumOf { it.toDouble() }
        val sumY = clean.sum()
        val sumXY = clean.indices.sumOf { i -> i.toDouble() * clean[i] }
        val sumX2 = clean.indices.sumOf { i -> i.toDouble() * i.toDouble() }
        val denom = n * sumX2 - sumX * sumX
        val slope = if (denom == 0.0) 0.0 else (n * sumXY - sumX * sumY) / denom
        val intercept = (sumY - slope * sumX) / n
        val next = (intercept + slope * n).coerceAtLeast(0.0)
        val flatThreshold = mean * 0.02
        val trend = when {
            abs(slope) < flatThreshold -> ProjectionTrend.FLAT
            slope > 0 -> ProjectionTrend.UP
            else -> ProjectionTrend.DOWN
        }
        return VolumeProjection(next, slope, mean, trend)
    }

    /** Calculates current and best consecutive training day streaks from yyyy-MM-dd dates. */
    fun calculateStreaks(workoutDates: Collection<String>, todayIso: String = DateUtil.todayIso()): Pair<Int, Int> {
        if (workoutDates.isEmpty()) return 0 to 0
        val sortedDays = workoutDates.mapNotNull { DateUtil.parseEpochDay(it) }.distinct().sorted()
        if (sortedDays.isEmpty()) return 0 to 0

        var best = 1
        var run = 1
        for (i in 1 until sortedDays.size) {
            if (sortedDays[i] - sortedDays[i - 1] == 1L) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }

        val today = DateUtil.parseEpochDay(todayIso) ?: return 0 to best
        val latest = sortedDays.last()
        val current = if (today - latest > 1L) {
            0
        } else {
            var c = 1
            for (i in sortedDays.lastIndex downTo 1) {
                if (sortedDays[i] - sortedDays[i - 1] == 1L) c++ else break
            }
            c
        }
        return current to best
    }

    /** Simple readiness/load recommendation derived from recent average RPE and RIR. */
    fun suggestNextLoad(
        lastWeightKg: Double,
        avgRpe: Double?,
        avgRir: Double?,
        incrementKg: Double = 2.5
    ): Pair<Double, String> {
        if (lastWeightKg <= 0.0) return 0.0 to "start"
        return when {
            (avgRpe != null && avgRpe >= 9.3) || (avgRir != null && avgRir <= 0.5) ->
                (lastWeightKg * 0.95).roundToHalf() to "deload"
            (avgRpe != null && avgRpe <= 7.5) || (avgRir != null && avgRir >= 3.0) ->
                (lastWeightKg + incrementKg).roundToHalf() to "increase"
            else ->
                lastWeightKg.roundToHalf() to "maintain"
        }
    }

    private fun Double.roundToHalf(): Double = (this * 2.0).roundToInt() / 2.0
}

object BulkWeightParser {
    data class ParsedEntry(val dateIso: String, val weightKg: Double)

    private val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    /** Parses CSV/whitespace lines of YYYY-MM-DD,weight and skips invalid or existing dates. */
    fun parseGapsOnly(raw: String, existingDates: Set<String>): List<ParsedEntry> {
        val seen = existingDates.toMutableSet()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split(',', ';', '\t', ' ').map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.size < 2) return@mapNotNull null
                val date = parts[0]
                val weight = parts[1].replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
                if (!dateRegex.matches(date) || weight !in 20.0..350.0) return@mapNotNull null
                if (!seen.add(date)) return@mapNotNull null
                ParsedEntry(date, weight)
            }
            .sortedBy { it.dateIso }
            .toList()
    }
}

object DateUtil {
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayIso(): String = isoFormat.format(Date())

    fun isoForDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return isoFormat.format(cal.time)
    }

    fun currentWeekDates(): List<String> {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        val diffFromMonday = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        cal.add(Calendar.DAY_OF_YEAR, -diffFromMonday)
        return (0..6).map { offset ->
            val d = cal.clone() as Calendar
            d.add(Calendar.DAY_OF_YEAR, offset)
            isoFormat.format(d.time)
        }
    }

    fun weekIndexKey(dateIso: String): String {
        val date = runCatching { isoFormat.parse(dateIso) }.getOrNull() ?: return dateIso
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.time = date
        return "${cal.get(Calendar.YEAR)}-W${cal.get(Calendar.WEEK_OF_YEAR)}"
    }

    fun parseEpochDay(dateIso: String): Long? {
        val date = runCatching { isoFormat.parse(dateIso) }.getOrNull() ?: return null
        return (date.time / 86_400_000.0).roundToLong()
    }

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(epochMs))
    }

    fun formatDisplayDate(dateIso: String, language: AppLanguage = AppLanguage.ES): String {
        val date = runCatching { isoFormat.parse(dateIso) }.getOrNull() ?: return dateIso
        val pattern = if (language == AppLanguage.ES) "d MMM" else "MMM d"
        val locale = if (language == AppLanguage.ES) Locale("es", "ES") else Locale.US
        return SimpleDateFormat(pattern, locale).format(date)
    }

    fun formatMonthYear(dateIso: String, language: AppLanguage = AppLanguage.ES): String {
        val date = runCatching { isoFormat.parse(dateIso) }.getOrNull() ?: return dateIso
        val locale = if (language == AppLanguage.ES) Locale("es", "ES") else Locale.US
        return SimpleDateFormat("MMMM yyyy", locale).format(date)
    }

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    /**
     * Minutos como «8 h 7 min».
     *
     * Un sueño de 487 min o una sesión de 566 min se leen como un error; en horas
     * se leen como lo que son. En español la unidad va con espacio y completa,
     * que es como se escribe aquí el resto de cantidades.
     */
    fun formatMinutesAsHours(minutes: Int, language: AppLanguage = AppLanguage.ES): String {
        val h = minutes / 60
        val m = minutes % 60
        if (h <= 0) return "$m min"
        return if (language == AppLanguage.ES) "$h h $m min" else "${h}h ${m}m"
    }
}

