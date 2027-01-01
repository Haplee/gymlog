package com.franvi.gymlog.domain

import com.franvi.gymlog.data.remote.SupabaseContractConstants
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// ---- Plate Calculator ----

data class PlateCount(val weight: Double, val count: Int)

data class PlateBreakdown(
    val barWeight: Double,
    val targetWeight: Double,
    val achievedWeight: Double,
    val platesPerSide: List<PlateCount>,
    val unit: WeightUnit
) {
    val remainder: Double get() = (targetWeight - achievedWeight).coerceAtLeast(0.0)
}

object PlateCalculator {
    val DEFAULT_KG_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    val DEFAULT_LBS_PLATES = listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)

    fun calculate(
        targetWeight: Double,
        barWeight: Double,
        unit: WeightUnit,
        availablePlates: List<Double> = if (unit == WeightUnit.KG) DEFAULT_KG_PLATES else DEFAULT_LBS_PLATES
    ): PlateBreakdown {
        val safeBar = barWeight.coerceAtLeast(0.0)
        val safeTarget = targetWeight.coerceAtLeast(0.0)
        if (safeTarget <= safeBar) {
            return PlateBreakdown(safeBar, safeTarget, safeBar, emptyList(), unit)
        }
        var perSide = (safeTarget - safeBar) / 2.0
        val sorted = availablePlates.filter { it > 0.0 }.sortedDescending()
        val chosen = mutableListOf<PlateCount>()
        for (plate in sorted) {
            val count = floor((perSide + 1e-6) / plate).toInt()
            if (count > 0) {
                chosen.add(PlateCount(plate, count))
                perSide -= count * plate
            }
        }
        val achieved = safeBar + chosen.sumOf { it.weight * it.count } * 2.0
        return PlateBreakdown(
            barWeight = safeBar,
            targetWeight = safeTarget,
            achievedWeight = achieved,
            platesPerSide = chosen,
            unit = unit
        )
    }
}

// ---- CSV & Excel SpreadsheetML Export / Import ----

data class CsvWorkoutRow(
    val dateIso: String,
    val title: String,
    val exerciseName: String,
    val weightKg: Double,
    val reps: Int,
    val durationSeconds: Int?,
    val isWarmup: Boolean,
    val setType: String,
    val rpe: Double?,
    val rir: Double?,
    val notes: String
)

object CsvExcelExporter {
    private const val HEADER = "date,title,exercise,weight_kg,reps,duration_seconds,is_warmup,set_type,rpe,rir,notes"

    fun escapeCsv(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else value

    fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun toCsv(rows: List<CsvWorkoutRow>): String = buildString {
        append('\uFEFF') // UTF-8 BOM for direct Excel / Hevy compatibility
        appendLine(HEADER)
        rows.forEach { r ->
            append(r.dateIso).append(',')
            append(escapeCsv(r.title)).append(',')
            append(escapeCsv(r.exerciseName)).append(',')
            append(r.weightKg).append(',')
            append(r.reps).append(',')
            append(r.durationSeconds?.toString().orEmpty()).append(',')
            append(r.isWarmup).append(',')
            append(r.setType).append(',')
            append(r.rpe?.toString().orEmpty()).append(',')
            append(r.rir?.toString().orEmpty()).append(',')
            appendLine(escapeCsv(r.notes))
        }
    }

    /** Generates a real Excel-compatible SpreadsheetML (.xls) XML workbook with no extra libraries. */
    fun toExcelXml(rows: List<CsvWorkoutRow>, sheetName: String = "GymLog"): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<?mso-application progid="Excel.Sheet"?>""")
        appendLine("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
        appendLine("""<Worksheet ss:Name="${escapeXml(sheetName.take(31))}"><Table>""")
        val headers = HEADER.split(',')
        append("<Row>")
        headers.forEach { h -> append("""<Cell><Data ss:Type="String">${escapeXml(h)}</Data></Cell>""") }
        appendLine("</Row>")
        rows.forEach { r ->
            append("<Row>")
            append("""<Cell><Data ss:Type="String">${escapeXml(r.dateIso)}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${escapeXml(r.title)}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${escapeXml(r.exerciseName)}</Data></Cell>""")
            append("""<Cell><Data ss:Type="Number">${r.weightKg}</Data></Cell>""")
            append("""<Cell><Data ss:Type="Number">${r.reps}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${r.durationSeconds?.toString().orEmpty()}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${r.isWarmup}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${escapeXml(r.setType)}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${escapeXml(r.rpe?.toString().orEmpty())}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${escapeXml(r.rir?.toString().orEmpty())}</Data></Cell>""")
            append("""<Cell><Data ss:Type="String">${escapeXml(r.notes)}</Data></Cell>""")
            appendLine("</Row>")
        }
        appendLine("</Table></Worksheet></Workbook>")
    }

    fun parseCsv(raw: String): List<CsvWorkoutRow> {
        val lines = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) return emptyList()
        val startIndex = if (lines.first().lowercase().startsWith("date,")) 1 else 0
        val out = mutableListOf<CsvWorkoutRow>()
        for (i in startIndex until lines.size) {
            val cols = splitCsvLine(lines[i])
            if (cols.size < 5) continue
            val date = cols[0].trim()
            if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(date)) continue
            val title = cols.getOrNull(1)?.trim().orEmpty().ifBlank { "Imported Workout" }
            val exName = cols.getOrNull(2)?.trim().orEmpty()
            if (exName.isBlank()) continue
            val weight = cols.getOrNull(3)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: continue
            val reps = cols.getOrNull(4)?.trim()?.toIntOrNull() ?: 0
            val dur = cols.getOrNull(5)?.trim()?.toIntOrNull()
            val warmup = cols.getOrNull(6)?.trim()?.equals("true", ignoreCase = true) == true
            val setType = cols.getOrNull(7)?.trim().orEmpty().ifBlank { "normal" }
            val rpe = cols.getOrNull(8)?.trim()?.replace(',', '.')?.toDoubleOrNull()
            val rir = cols.getOrNull(9)?.trim()?.replace(',', '.')?.toDoubleOrNull()
            val notes = cols.getOrNull(10)?.trim().orEmpty()
            out.add(CsvWorkoutRow(date, title, exName, weight, reps, dur, warmup, setType, rpe, rir, notes))
        }
        return out
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var idx = 0
        while (idx < line.length) {
            val ch = line[idx]
            when {
                ch == '"' && inQuotes && idx + 1 < line.length && line[idx + 1] == '"' -> {
                    sb.append('"')
                    idx++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            idx++
        }
        result.add(sb.toString())
        return result
    }
}

// ---- GPS Route Math ----

data class GpsPoint(val lat: Double, val lon: Double, val timestampMs: Long)

object GpsRouteMath {
    private const val EARTH_RADIUS_KM = 6371.0

    fun haversineKm(a: GpsPoint, b: GpsPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun totalDistanceKm(points: List<GpsPoint>): Double {
        if (points.size < 2) return 0.0
        var sum = 0.0
        for (i in 1 until points.size) {
            val seg = haversineKm(points[i - 1], points[i])
            if (seg in 0.002..0.5) sum += seg // ignore GPS jitter & teleport spikes
        }
        return sum
    }

    fun formatPace(durationMinutes: Double, distanceKm: Double): String {
        if (distanceKm < 0.05 || durationMinutes <= 0.0) return "—"
        val paceMin = durationMinutes / distanceKm
        val mins = paceMin.toInt()
        val secs = ((paceMin - mins) * 60).roundToInt().coerceIn(0, 59)
        return "%d:%02d /km".format(mins, secs)
    }

    fun encodePoints(points: List<GpsPoint>): String =
        points.takeLast(600).joinToString(";") { "${it.lat},${it.lon},${it.timestampMs}" }

    fun decodePoints(raw: String): List<GpsPoint> =
        raw.split(';').mapNotNull { seg ->
            val parts = seg.split(',')
            if (parts.size < 3) return@mapNotNull null
            val lat = parts[0].toDoubleOrNull() ?: return@mapNotNull null
            val lon = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            val ts = parts[2].toLongOrNull() ?: return@mapNotNull null
            GpsPoint(lat, lon, ts)
        }
}

// ---- Stats Analytics, Streaks, Projections & Achievements ----

data class StreakSummary(val currentDays: Int, val longestDays: Int)

data class HeatmapDay(val dateIso: String, val intensity: Int) // 0=none, 1=light, 2=mod, 3=high, 4=peak

data class AchievementItem(
    val id: String,
    val titleEs: String,
    val titleEn: String,
    val subtitleEs: String,
    val subtitleEn: String,
    val unlocked: Boolean,
    val progress: Float
)

object StatsAnalyticsEngine {
    fun computeStreaks(workoutDatesIso: Collection<String>, todayIso: String): StreakSummary {
        val (current, longest) = ProgressionCalculator.calculateStreaks(workoutDatesIso, todayIso)
        return StreakSummary(current, longest)
    }

    /** Linear 4-week projection from recent weekly volumes (oldest -> newest). */
    fun projectVolumeNext4Weeks(weeklyVolumesKg: List<Double>): List<Double> {
        if (weeklyVolumesKg.isEmpty()) return listOf(0.0, 0.0, 0.0, 0.0)
        if (weeklyVolumesKg.size == 1) return List(4) { weeklyVolumesKg.first() }
        val proj = ProgressionCalculator.projectNextWeek(weeklyVolumesKg)
        val clampedSlope = proj.slopePerWeekKg.coerceIn(-proj.meanWeeklyKg * 0.15, proj.meanWeeklyKg * 0.15 + 250.0)
        val last = weeklyVolumesKg.last()
        return (1..4).map { step -> (last + clampedSlope * step).coerceAtLeast(0.0) }
    }

    fun buildHeatmap(
        workoutVolumeByDate: Map<String, Double>,
        days: Int = 84,
        todayIso: String
    ): List<HeatmapDay> {
        val maxVol = workoutVolumeByDate.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val anchor = runCatching { sdf.parse(todayIso) }.getOrNull() ?: return emptyList()
        val cal = java.util.Calendar.getInstance()
        return (days - 1 downTo 0).map { ago ->
            cal.time = anchor
            cal.add(java.util.Calendar.DAY_OF_YEAR, -ago)
            val iso = sdf.format(cal.time)
            val vol = workoutVolumeByDate[iso] ?: 0.0
            val level = when {
                vol <= 0.0 -> 0
                vol / maxVol < 0.25 -> 1
                vol / maxVol < 0.5 -> 2
                vol / maxVol < 0.8 -> 3
                else -> 4
            }
            HeatmapDay(iso, level)
        }
    }

    fun computeAchievements(
        workoutCount: Int,
        completedSets: Int,
        totalVolumeKg: Double,
        prCount: Int,
        longestStreak: Int,
        bilboCyclesCount: Int,
        cardioCount: Int,
        bodyLogsCount: Int
    ): List<AchievementItem> = listOf(
        AchievementItem(
            "first_workout", "Primera sesión", "First Session",
            "Completa tu primer entreno", "Log your first workout",
            workoutCount >= 1, (workoutCount / 1f).coerceIn(0f, 1f)
        ),
        AchievementItem(
            "streak_7", "Racha de 7 días", "7-Day Streak",
            "Entrena 7 días seguidos", "Train 7 consecutive days",
            longestStreak >= 7, (longestStreak / 7f).coerceIn(0f, 1f)
        ),
        AchievementItem(
            "sets_100", "Centurión de series", "100 Sets Club",
            "Alcanza 100 series completadas", "Reach 100 completed sets",
            completedSets >= 100, (completedSets / 100f).coerceIn(0f, 1f)
        ),
        AchievementItem(
            "volume_10t", "10 toneladas", "10 Ton Club",
            "Acumula 10.000 kg de volumen", "Accumulate 10,000 kg volume",
            totalVolumeKg >= 10_000.0, (totalVolumeKg / 10_000.0).toFloat().coerceIn(0f, 1f)
        ),
        AchievementItem(
            "first_pr", "Primer récord", "First PR",
            "Registra un récord personal", "Set your first personal record",
            prCount >= 1, (prCount / 1f).coerceIn(0f, 1f)
        ),
        AchievementItem(
            "bilbo_master", "Método Bilbo", "Bilbo Method",
            "Activa un ciclo Bilbo", "Activate a Bilbo cycle",
            bilboCyclesCount >= 1, (bilboCyclesCount / 1f).coerceIn(0f, 1f)
        ),
        AchievementItem(
            "cardio_5", "Motor híbrido", "Hybrid Engine",
            "Completa 5 sesiones de cardio", "Complete 5 cardio sessions",
            cardioCount >= 5, (cardioCount / 5f).coerceIn(0f, 1f)
        ),
        AchievementItem(
            "body_4", "Control corporal", "Body Tracker",
            "Registra 4 medidas de peso", "Log 4 body weight entries",
            bodyLogsCount >= 4, (bodyLogsCount / 4f).coerceIn(0f, 1f)
        )
    )
}

// ---- Predefined Starter Routines ----

data class RoutineTemplate(
    val id: String,
    val nameEs: String,
    val nameEn: String,
    val descEs: String,
    val descEn: String,
    val scheduledDay: Int,
    val exercises: List<TemplateExercise>,
    val dayExercises: Map<Int, List<TemplateExercise>> = emptyMap()
) {
    fun resolvedDays(): Map<Int, List<TemplateExercise>> =
        if (dayExercises.isNotEmpty()) dayExercises.toSortedMap()
        else mapOf(scheduledDay.coerceIn(0, 6) to exercises)

    val isMultiDay: Boolean get() = resolvedDays().size > 1
}

data class TemplateExercise(
    val matchNameEs: String,
    val sets: Int,
    val reps: String,
    val blockType: String = "strength",
    val restSeconds: Int = 90
)

object PrepopulateRoutines {
    /** Shared pure check for whether a routine originated from a built-in template. */
    fun matchesTemplate(routineName: String, templateId: String?): Boolean {
        if (!templateId.isNullOrBlank()) return true
        val normName = SupabaseContractConstants.normalizeExerciseKey(routineName)
        return templates.any { tpl ->
            val es = SupabaseContractConstants.normalizeExerciseKey(tpl.nameEs).substringBefore("—").trim()
            val en = SupabaseContractConstants.normalizeExerciseKey(tpl.nameEn).substringBefore("—").trim()
            (es.length >= 5 && normName.contains(es)) || (en.length >= 5 && normName.contains(en))
        }
    }

    val templates: List<RoutineTemplate> = listOf(
        RoutineTemplate(
            id = "tpl_pivote_5",
            nameEs = "Pivote — 5 días",
            nameEn = "Pivot — 5 Days",
            descEs = "Split semanal de 5 días (Torso, Pierna, Push, Pull, Full/Pierna)",
            descEn = "5-day weekly split (Upper, Lower, Push, Pull, Full/Legs)",
            scheduledDay = 0,
            exercises = listOf(
                TemplateExercise("Press de banca", 4, "6-8", restSeconds = 120),
                TemplateExercise("Remo con barra", 4, "8-10", restSeconds = 105),
                TemplateExercise("Press militar", 3, "8-10", restSeconds = 90)
            ),
            dayExercises = linkedMapOf(
                0 to listOf(
                    TemplateExercise("Press de banca", 4, "6-8", restSeconds = 120),
                    TemplateExercise("Remo con barra", 4, "8-10", restSeconds = 105),
                    TemplateExercise("Press militar", 3, "8-10", restSeconds = 90),
                    TemplateExercise("Dominadas", 3, "6-10", restSeconds = 90)
                ),
                1 to listOf(
                    TemplateExercise("Sentadilla", 4, "6-8", restSeconds = 150),
                    TemplateExercise("Peso muerto rumano", 3, "8-10", restSeconds = 120),
                    TemplateExercise("Prensa", 3, "10-12", restSeconds = 90),
                    TemplateExercise("Plancha", 3, "45s", blockType = "timed_test", restSeconds = 60)
                ),
                2 to listOf(
                    TemplateExercise("Press inclinado", 4, "8-10", restSeconds = 90),
                    TemplateExercise("Elevaciones laterales", 4, "12-15", restSeconds = 60),
                    TemplateExercise("Fondos", 3, "8-12", restSeconds = 90)
                ),
                3 to listOf(
                    TemplateExercise("Dominadas", 4, "6-10", restSeconds = 120),
                    TemplateExercise("Jalón al pecho", 3, "10-12", restSeconds = 75),
                    TemplateExercise("Curl con barra", 3, "10-12", restSeconds = 60)
                ),
                4 to listOf(
                    TemplateExercise("Sentadilla", 3, "8-10", restSeconds = 120),
                    TemplateExercise("Press de banca", 3, "8-12", restSeconds = 90),
                    TemplateExercise("Peso muerto rumano", 3, "8-10", restSeconds = 120),
                    TemplateExercise("Plancha", 3, "60s", blockType = "timed_test", restSeconds = 60)
                )
            )
        ),
        RoutineTemplate(
            id = "tpl_push",
            nameEs = "Empuje (Push)",
            nameEn = "Push Day",
            descEs = "Pecho, hombro y tríceps con sobrecarga progresiva",
            descEn = "Chest, shoulders and triceps progressive overload",
            scheduledDay = 0,
            exercises = listOf(
                TemplateExercise("Press de banca", 4, "6-8", restSeconds = 120),
                TemplateExercise("Press militar", 3, "8-10", restSeconds = 90),
                TemplateExercise("Press inclinado", 3, "10-12", restSeconds = 90),
                TemplateExercise("Elevaciones laterales", 3, "12-15", restSeconds = 60),
                TemplateExercise("Fondos", 3, "8-12", restSeconds = 90)
            )
        ),
        RoutineTemplate(
            id = "tpl_pull",
            nameEs = "Tirón (Pull)",
            nameEn = "Pull Day",
            descEs = "Espalda, deltoide posterior y bíceps",
            descEn = "Back, rear delts and biceps",
            scheduledDay = 2,
            exercises = listOf(
                TemplateExercise("Dominadas", 4, "6-10", restSeconds = 120),
                TemplateExercise("Remo con barra", 4, "8-10", restSeconds = 105),
                TemplateExercise("Jalón al pecho", 3, "10-12", restSeconds = 75),
                TemplateExercise("Curl con barra", 3, "10-12", restSeconds = 60)
            )
        ),
        RoutineTemplate(
            id = "tpl_legs",
            nameEs = "Pierna completa",
            nameEn = "Full Legs",
            descEs = "Cuádriceps, femoral, glúteo y core",
            descEn = "Quads, hamstrings, glutes and core",
            scheduledDay = 4,
            exercises = listOf(
                TemplateExercise("Sentadilla", 4, "6-8", restSeconds = 150),
                TemplateExercise("Peso muerto rumano", 3, "8-10", restSeconds = 120),
                TemplateExercise("Prensa", 3, "10-12", restSeconds = 90),
                TemplateExercise("Plancha", 3, "45s", blockType = "timed_test", restSeconds = 60)
            )
        ),
        RoutineTemplate(
            id = "tpl_bilbo",
            nameEs = "Bilbo Fuerza-Explosión",
            nameEn = "Bilbo Power-Strength",
            descEs = "1 serie Bilbo explosiva (>15 reps sube) + accesorios",
            descEn = "1 explosive Bilbo set (>15 reps advances) + accessories",
            scheduledDay = 1,
            exercises = listOf(
                TemplateExercise("Press de banca", 1, "15-30", blockType = "bilbo", restSeconds = 180),
                TemplateExercise("Press inclinado", 3, "8-12", restSeconds = 90),
                TemplateExercise("Remo", 3, "10-12", restSeconds = 90)
            )
        )
    )

    /** Builds a day-split starter plan strictly matching weekly frequency 1..7. */
    fun buildDaySplitPlan(daysPerWeek: Int): List<RoutineTemplate> {
        val d = daysPerWeek.coerceIn(1, 7)
        val push = templates.first { it.id == "tpl_push" }
        val pull = templates.first { it.id == "tpl_pull" }
        val legs = templates.first { it.id == "tpl_legs" }
        val fullA = RoutineTemplate(
            id = "tpl_fb_a",
            nameEs = "Día 1 · Full Body A",
            nameEn = "Day 1 · Full Body A",
            descEs = "Sentadilla, press banca y remo",
            descEn = "Squat, bench press and row",
            scheduledDay = 0,
            exercises = listOf(
                TemplateExercise("Sentadilla", 3, "6-8", restSeconds = 150),
                TemplateExercise("Press de banca", 3, "8-10", restSeconds = 120),
                TemplateExercise("Remo con barra", 3, "8-10", restSeconds = 90),
                TemplateExercise("Plancha", 3, "45s", blockType = "timed_test", restSeconds = 60)
            )
        )
        val fullB = RoutineTemplate(
            id = "tpl_fb_b",
            nameEs = "Día 2 · Full Body B",
            nameEn = "Day 2 · Full Body B",
            descEs = "Peso muerto, press militar y dominadas",
            descEn = "Deadlift, overhead press and pull-ups",
            scheduledDay = 3,
            exercises = listOf(
                TemplateExercise("Peso muerto rumano", 3, "8-10", restSeconds = 120),
                TemplateExercise("Press militar", 3, "8-10", restSeconds = 90),
                TemplateExercise("Dominadas", 3, "6-10", restSeconds = 120),
                TemplateExercise("Elevaciones laterales", 3, "12-15", restSeconds = 60)
            )
        )
        val upper = RoutineTemplate(
            id = "tpl_upper",
            nameEs = "Torso (Fuerza)",
            nameEn = "Upper Body",
            descEs = "Pecho, espalda, hombro y brazos",
            descEn = "Chest, back, shoulders and arms",
            scheduledDay = 0,
            exercises = listOf(
                TemplateExercise("Press de banca", 4, "6-8", restSeconds = 120),
                TemplateExercise("Remo con barra", 4, "8-10", restSeconds = 105),
                TemplateExercise("Press militar", 3, "8-10", restSeconds = 90),
                TemplateExercise("Dominadas", 3, "6-10", restSeconds = 90)
            )
        )
        val coreCardio = RoutineTemplate(
            id = "tpl_core_cond",
            nameEs = "Core y Acondicionamiento",
            nameEn = "Core & Conditioning",
            descEs = "Estabilidad, potencia y movilidad",
            descEn = "Stability, power and mobility",
            scheduledDay = 6,
            exercises = listOf(
                TemplateExercise("Plancha", 3, "60s", blockType = "timed_test", restSeconds = 60),
                TemplateExercise("Elevaciones laterales", 3, "15", restSeconds = 60),
                TemplateExercise("Curl con barra", 3, "12", restSeconds = 60)
            )
        )
        return when (d) {
            1 -> listOf(fullA)
            2 -> listOf(fullA, fullB)
            3 -> listOf(
                push.copy(nameEs = "Día 1 · Empuje", nameEn = "Day 1 · Push", scheduledDay = 0),
                pull.copy(nameEs = "Día 2 · Tirón", nameEn = "Day 2 · Pull", scheduledDay = 2),
                legs.copy(nameEs = "Día 3 · Pierna", nameEn = "Day 3 · Legs", scheduledDay = 4)
            )
            4 -> listOf(
                upper.copy(id = "tpl_u1", nameEs = "Día 1 · Torso A", nameEn = "Day 1 · Upper A", scheduledDay = 0),
                legs.copy(id = "tpl_l1", nameEs = "Día 2 · Pierna A", nameEn = "Day 2 · Lower A", scheduledDay = 1),
                push.copy(id = "tpl_u2", nameEs = "Día 3 · Torso B", nameEn = "Day 3 · Upper B", scheduledDay = 3),
                legs.copy(id = "tpl_l2", nameEs = "Día 4 · Pierna B", nameEn = "Day 4 · Lower B", scheduledDay = 4)
            )
            5 -> listOf(
                upper.copy(id = "tpl_5_1", nameEs = "Día 1 · Torso", nameEn = "Day 1 · Upper", scheduledDay = 0),
                legs.copy(id = "tpl_5_2", nameEs = "Día 2 · Pierna", nameEn = "Day 2 · Lower", scheduledDay = 1),
                push.copy(id = "tpl_5_3", nameEs = "Día 3 · Push", nameEn = "Day 3 · Push", scheduledDay = 2),
                pull.copy(id = "tpl_5_4", nameEs = "Día 4 · Pull", nameEn = "Day 4 · Pull", scheduledDay = 4),
                legs.copy(id = "tpl_5_5", nameEs = "Día 5 · Pierna B", nameEn = "Day 5 · Legs B", scheduledDay = 5)
            )
            6 -> listOf(
                push.copy(id = "tpl_6_1", nameEs = "Día 1 · Push A", nameEn = "Day 1 · Push A", scheduledDay = 0),
                pull.copy(id = "tpl_6_2", nameEs = "Día 2 · Pull A", nameEn = "Day 2 · Pull A", scheduledDay = 1),
                legs.copy(id = "tpl_6_3", nameEs = "Día 3 · Pierna A", nameEn = "Day 3 · Legs A", scheduledDay = 2),
                push.copy(id = "tpl_6_4", nameEs = "Día 4 · Push B", nameEn = "Day 4 · Push B", scheduledDay = 3),
                pull.copy(id = "tpl_6_5", nameEs = "Día 5 · Pull B", nameEn = "Day 5 · Pull B", scheduledDay = 4),
                legs.copy(id = "tpl_6_6", nameEs = "Día 6 · Pierna B", nameEn = "Day 6 · Legs B", scheduledDay = 5)
            )
            else -> listOf(
                push.copy(id = "tpl_7_1", nameEs = "Día 1 · Push A", nameEn = "Day 1 · Push A", scheduledDay = 0),
                pull.copy(id = "tpl_7_2", nameEs = "Día 2 · Pull A", nameEn = "Day 2 · Pull A", scheduledDay = 1),
                legs.copy(id = "tpl_7_3", nameEs = "Día 3 · Pierna A", nameEn = "Day 3 · Legs A", scheduledDay = 2),
                push.copy(id = "tpl_7_4", nameEs = "Día 4 · Push B", nameEn = "Day 4 · Push B", scheduledDay = 3),
                pull.copy(id = "tpl_7_5", nameEs = "Día 5 · Pull B", nameEn = "Day 5 · Pull B", scheduledDay = 4),
                legs.copy(id = "tpl_7_6", nameEs = "Día 6 · Pierna B", nameEn = "Day 6 · Legs B", scheduledDay = 5),
                coreCardio.copy(id = "tpl_7_7", nameEs = "Día 7 · Core y Movilidad", nameEn = "Day 7 · Core & Mobility", scheduledDay = 6)
            )
        }
    }
}

