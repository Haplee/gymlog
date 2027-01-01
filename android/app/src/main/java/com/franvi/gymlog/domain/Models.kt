package com.franvi.gymlog.domain

enum class AppLanguage(val code: String, val label: String) {
    ES("es", "ES"),
    EN("en", "EN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ES
    }
}

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DARK
    }
}

enum class WeightUnit(val key: String, val symbol: String) {
    KG("kg", "kg"),
    LBS("lbs", "lbs");

    companion object {
        fun fromKey(key: String?): WeightUnit =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: KG
    }
}

enum class OneRmFormula(val key: String, val labelEs: String, val labelEn: String) {
    EPLEY("epley", "Epley", "Epley"),
    BRZYCKI("brzycki", "Brzycki", "Brzycki");

    companion object {
        fun fromKey(key: String?): OneRmFormula =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: EPLEY
    }
}

enum class EffortScale(val key: String, val labelEs: String, val labelEn: String) {
    RPE("rpe", "RPE (1-10)", "RPE (1-10)"),
    RIR("rir", "RIR (0-5)", "RIR (0-5)");

    companion object {
        fun fromKey(key: String?): EffortScale =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: RPE
    }
}

enum class TrainingPhase(val key: String, val labelEs: String, val labelEn: String) {
    OVERLOAD("overload", "Sobrecarga", "Overload"),
    MAINTENANCE("maintenance", "Mantenimiento", "Maintenance"),
    DELOAD("deload", "Descarga (-12%)", "Deload (-12%)");

    companion object {
        fun fromKey(key: String?): TrainingPhase =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OVERLOAD
    }
}

enum class SetType(val key: String) {
    NORMAL("normal"),
    DROPSET("dropset"),
    REST_PAUSE("rest_pause"),
    AMRAP("amrap"),
    BILBO("bilbo");

    companion object {
        fun fromKey(key: String?): SetType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NORMAL
    }
}

enum class LoadType(val key: String) {
    EXTERNAL("external"),
    BODYWEIGHT("bodyweight"),
    BODYWEIGHT_LOADED("bodyweight_loaded");

    companion object {
        fun fromKey(key: String?): LoadType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: EXTERNAL
    }
}

enum class BlockType(val key: String) {
    STRENGTH("strength"),
    AMRAP("amrap"),
    CIRCUIT("circuit"),
    INTERVAL_RUN("interval_run"),
    TIMED_TEST("timed_test"),
    BILBO("bilbo");

    companion object {
        fun fromKey(key: String?): BlockType = when {
            key.equals("interval", ignoreCase = true) -> INTERVAL_RUN
            else -> entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: STRENGTH
        }
    }
}

enum class SyncState(val key: String) {
    PENDING("pending"),
    SYNCED("synced"),
    FAILED("failed");

    companion object {
        fun fromKey(key: String?): SyncState =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PENDING
    }
}

enum class RepBand(val key: String) {
    ONE_TO_THREE("1-3"),
    FOUR_TO_SIX("4-6"),
    SEVEN_TO_TEN("7-10"),
    ELEVEN_TO_FIFTEEN("11-15"),
    SIXTEEN_PLUS("16+");

    companion object {
        fun fromReps(reps: Int): RepBand = when {
            reps <= 3 -> ONE_TO_THREE
            reps <= 6 -> FOUR_TO_SIX
            reps <= 10 -> SEVEN_TO_TEN
            reps <= 15 -> ELEVEN_TO_FIFTEEN
            else -> SIXTEEN_PLUS
        }
    }
}

enum class BilboDecision(val key: String) {
    ADVANCE("advance"),
    CLOSE_CYCLE("cycle_closed"),
    HOLD("hold"),
    DELOAD("deload");

    companion object {
        fun fromKey(key: String?): BilboDecision =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: HOLD
    }
}

enum class CardioModality(val key: String) {
    RUN("run"),
    BIKE("bike"),
    ROW("row"),
    WALK("walk"),
    SWIM("swim"),
    HIIT("hiit");

    companion object {
        fun fromKey(key: String?): CardioModality =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: RUN
    }
}

enum class MuscleGroup(val key: String) {
    CHEST("chest"),
    BACK("back"),
    LEGS("legs"),
    SHOULDERS("shoulders"),
    ARMS("arms"),
    CORE("core"),
    FULL_BODY("full_body");

    companion object {
        /**
         * Normaliza cualquier valor de grupo muscular del catálogo —clave inglesa
         * ("chest"), valor español de la BD de Supabase ("Pecho", "Espalda (Dorsal)")
         * o texto libre compuesto ("Isquiotibiales / Femoral")— a la clave canónica
         * del enum. Sin esto, todo ejercicio sincronizado del remoto caía en el
         * fallback CHEST y la biblioteca mostraba «Pecho + Barra» en casi todo.
         */
        fun normalizeKey(raw: String?): String {
            val n = foldAccents(raw?.trim()?.lowercase().orEmpty())
            if (n.isBlank()) return CHEST.key
            entries.firstOrNull { it.key == n }?.let { return it.key }
            return when {
                n.contains("pecho") || n.contains("pectoral") || n.contains("chest") -> CHEST.key
                n.contains("espalda") || n.contains("dorsal") || n.contains("back") ||
                    n.contains("lat") || n.contains("remo") -> BACK.key
                n.contains("hombro") || n.contains("deltoid") || n.contains("trap") ||
                    n.contains("shoulder") -> SHOULDERS.key
                n.contains("pierna") || n.contains("isquio") || n.contains("femoral") ||
                    n.contains("hamstring") || n.contains("gemelo") || n.contains("soleo") ||
                    n.contains("cuadri") || n.contains("quads") || n.contains("gluteo") ||
                    n.contains("glute") || n.contains("leg") || n.contains("abduct") ||
                    n.contains("aduct") || n.contains("pantorrilla") || n.contains("squat") -> LEGS.key
                n.contains("bicep") || n.contains("tricep") || n.contains("brazo") ||
                    n.contains("antebrazo") || n.contains("braquiorradial") ||
                    n.contains("forearm") || n.contains("arm") -> ARMS.key
                n.contains("core") || n.contains("abdomen") || n.contains("abdominal") ||
                    n.contains("lumbar") || n.contains("oblicuo") || n.contains("plancha") -> CORE.key
                n.contains("cardio") || n.contains("full") || n.contains("cuerpo completo") ||
                    n.contains("total body") || n.contains("otro") || n.contains("other") -> FULL_BODY.key
                else -> FULL_BODY.key
            }
        }

        fun fromKey(key: String?): MuscleGroup =
            entries.firstOrNull { it.key == normalizeKey(key) } ?: CHEST

        /** Quita acentos para comparar "Glúteo"/"Tríceps"/"Máquina" sin depender del casing. */
        internal fun foldAccents(s: String): String = s
            .replace('á', 'a').replace('é', 'e').replace('í', 'i')
            .replace('ó', 'o').replace('ú', 'u').replace('ü', 'u').replace('ñ', 'n')
    }
}

enum class EquipmentType(val key: String) {
    BARBELL("barbell"),
    DUMBBELL("dumbbell"),
    MACHINE("machine"),
    CABLE("cable"),
    BODYWEIGHT("bodyweight"),
    KETTLEBELL("kettlebell"),
    BAND("band"),
    OTHER("otro");

    companion object {
        /** Igual que [MuscleGroup.normalizeKey]: acepta claves inglesas y los valores
         *  españoles/libres de la BD ("Máquina", "Peso corporal", "Barra Z", "Goma / Compañero"…). */
        fun normalizeKey(raw: String?): String {
            val n = MuscleGroup.foldAccents(raw?.trim()?.lowercase().orEmpty())
            if (n.isBlank()) return BARBELL.key
            entries.firstOrNull { it.key == n }?.let { return it.key }
            return when {
                n.contains("maquina") || n.contains("machine") -> MACHINE.key
                n.contains("polea") || n.contains("cable") || n.contains("pulley") -> CABLE.key
                n.contains("mancuerna") || n.contains("dumbbell") || n.contains("halter") -> DUMBBELL.key
                n.contains("corporal") || n.contains("bodyweight") -> BODYWEIGHT.key
                n.contains("banda") || n.contains("goma") || n.contains("band") ||
                    n.contains("elastic") || n.contains("liga") -> BAND.key
                n.contains("kettlebell") || n.contains("kettle") || n.contains("ballena") -> KETTLEBELL.key
                n.contains("barra") || n.contains("barbell") -> BARBELL.key
                else -> OTHER.key
            }
        }

        fun fromKey(key: String?): EquipmentType =
            entries.firstOrNull { it.key == normalizeKey(key) } ?: BARBELL
    }
}

/** 25 athletic accent presets. Default is EMERALD (Charcoal Slate + Emerald Sport). */
enum class AccentPalette(
    val key: String,
    val labelEs: String,
    val labelEn: String,
    val darkHex: Long,
    val brightHex: Long,
    val lightHex: Long,
    val darkInkLight: Boolean = false
) {
    EMERALD("emerald", "Esmeralda Sport", "Emerald Sport", 0xFF10B981, 0xFF34D399, 0xFF047857),
    LIME("lime", "Lima Eléctrico", "Electric Lime", 0xFFA3E635, 0xFFBEF264, 0xFF4D7C0F),
    MINT("mint", "Menta Acero", "Steel Mint", 0xFF2DD4BF, 0xFF5EEAD4, 0xFF0F766E),
    TEAL("teal", "Turquesa Profundo", "Deep Teal", 0xFF14B8A6, 0xFF2DD4BF, 0xFF0F766E),
    CYAN("cyan", "Cian Sprint", "Sprint Cyan", 0xFF06B6D4, 0xFF22D3EE, 0xFF0E7490),
    SKY("sky", "Cielo Pista", "Track Sky", 0xFF38BDF8, 0xFF7DD3FC, 0xFF0284C7),
    COBALT("cobalt", "Cobalto Eléctrico", "Electric Cobalt", 0xFF3B82F6, 0xFF60A5FA, 0xFF1D4ED8, darkInkLight = true),
    ROYAL("royal", "Azul Real", "Royal Blue", 0xFF2563EB, 0xFF60A5FA, 0xFF1E40AF, darkInkLight = true),
    INDIGO("indigo", "Índigo Pulso", "Pulse Indigo", 0xFF6366F1, 0xFF818CF8, 0xFF4338CA, darkInkLight = true),
    VIOLET("violet", "Amatista Pizarra", "Slate Amethyst", 0xFF8B5CF6, 0xFFA78BFA, 0xFF6D28D9, darkInkLight = true),
    PURPLE("purple", "Púrpura Titanio", "Titanium Purple", 0xFFA855F7, 0xFFC084FC, 0xFF7E22CE, darkInkLight = true),
    FUCHSIA("fuchsia", "Fucsia Cardio", "Cardio Fuchsia", 0xFFD946EF, 0xFFE879F9, 0xFFA21CAF, darkInkLight = true),
    PINK("pink", "Rosa Energía", "Energy Pink", 0xFFEC4899, 0xFFF472B6, 0xFFBE185D, darkInkLight = true),
    CRIMSON("crimson", "Carmesí Grafito", "Graphite Crimson", 0xFFF43F5E, 0xFFFB7185, 0xFFBE123C, darkInkLight = true),
    RED("red", "Rojo Fuerza", "Strength Red", 0xFFEF4444, 0xFFF87171, 0xFFB91C1C, darkInkLight = true),
    CORAL("coral", "Coral Dinámico", "Dynamic Coral", 0xFFFB7185, 0xFFFDA4AF, 0xFFE11D48),
    ORANGE("orange", "Naranja Fuego", "Fire Orange", 0xFFF97316, 0xFFFB923C, 0xFFC2410C),
    AMBER("amber", "Ámbar Potencia", "Power Amber", 0xFFF59E0B, 0xFFFBBF24, 0xFFB45309),
    CHAMPAGNE("champagne", "Oro Champán", "Champagne Gold", 0xFFE5C07B, 0xFFF0D5A0, 0xFF9A6F22),
    GOLD("gold", "Oro Atlético", "Athletic Gold", 0xFFEAB308, 0xFFFACC15, 0xFFA16207),
    CHARTREUSE("chartreuse", "Voltio Pista", "Track Volt", 0xFF84CC16, 0xFFA3E635, 0xFF4D7C0F),
    FOREST("forest", "Bosque Hierro", "Iron Forest", 0xFF22C55E, 0xFF4ADE80, 0xFF15803D),
    ICE("ice", "Hielo Alpino", "Alpine Ice", 0xFF67E8F9, 0xFFA5F3FC, 0xFF0891B2),
    SLATE("slate", "Titanio Claro", "Light Titanium", 0xFF94A3B8, 0xFFCBD5E1, 0xFF475569),
    COPPER("copper", "Cobre Forja", "Forged Copper", 0xFFD97706, 0xFFF59E0B, 0xFF92400E);

    companion object {
        fun fromKey(key: String?): AccentPalette =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: EMERALD
    }
}

data class ReminderTimes(
    val routineHour: Int = 18,
    val routineMinute: Int = 0,
    val streakHour: Int = 20,
    val streakMinute: Int = 30,
    val summaryHour: Int = 19,
    val summaryMinute: Int = 0,
    /** 1 = Monday .. 7 = Sunday */
    val summaryWeekday: Int = 7
) {
    fun formatRoutine(): String = "%02d:%02d".format(routineHour, routineMinute)
    fun formatStreak(): String = "%02d:%02d".format(streakHour, streakMinute)
    fun formatSummary(): String = "%02d:%02d".format(summaryHour, summaryMinute)
}

data class QuietHours(
    val enabled: Boolean = true,
    val startHour: Int = 22,
    val startMinute: Int = 30,
    val endHour: Int = 7,
    val endMinute: Int = 30
) {
    private fun toMinutes(h: Int, m: Int): Int = h.coerceIn(0, 23) * 60 + m.coerceIn(0, 59)

    fun isInside(hour: Int, minute: Int): Boolean {
        if (!enabled) return false
        val t = toMinutes(hour, minute)
        val s = toMinutes(startHour, startMinute)
        val e = toMinutes(endHour, endMinute)
        return if (s <= e) t in s until e else (t >= s || t < e)
    }

    fun conflicts(times: ReminderTimes): List<String> {
        if (!enabled) return emptyList()
        val list = mutableListOf<String>()
        if (isInside(times.routineHour, times.routineMinute)) list.add("routine")
        if (isInside(times.streakHour, times.streakMinute)) list.add("streak")
        if (isInside(times.summaryHour, times.summaryMinute)) list.add("summary")
        return list
    }

    fun conflictDesc(times: ReminderTimes, lang: AppLanguage): String? {
        val c = conflicts(times)
        if (c.isEmpty()) return null
        val labels = c.map {
            when (it) {
                "routine" -> if (lang == AppLanguage.ES) "rutina" else "routine"
                "streak" -> if (lang == AppLanguage.ES) "racha" else "streak"
                else -> if (lang == AppLanguage.ES) "resumen semanal" else "weekly summary"
            }
        }.joinToString(", ")
        return if (lang == AppLanguage.ES) {
            "Aviso: el horario silencioso (${formatRange()}) bloquea: $labels."
        } else {
            "Warning: quiet hours (${formatRange()}) silence: $labels."
        }
    }

    fun formatRange(): String = "%02d:%02d – %02d:%02d".format(startHour, startMinute, endHour, endMinute)
}

data class InAppNotification(
    val id: String,
    val title: String,
    val body: String,
    val category: String = "info",
    val timestampMs: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ES,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.EMERALD,
    val soundChimeEnabled: Boolean = true,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val showWarmupSets: Boolean = true,
    val restTimerSeconds: Int = 90,
    val restAutoStart: Boolean = true,
    val restByExerciseEnabled: Boolean = true,
    val restBySetEnabled: Boolean = false,
    val autoFillWeights: Boolean = true,
    val availablePlatesKg: String = "25,20,15,10,5,2.5,1.25",
    val dumbbellStepKg: Double = 2.0,
    val machineStepKg: Double = 5.0,
    val oneRmFormula: OneRmFormula = OneRmFormula.EPLEY,
    val effortScale: EffortScale = EffortScale.RPE,
    val trainingPhase: TrainingPhase = TrainingPhase.OVERLOAD,
    val weeklyFrequency: Int = 4,
    val wearablesSyncOnOpen: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val guideSeen: Boolean = false,
    val bilboIncrementKg: Double = 2.5,
    val bilboDeloadEnabled: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val reminderTimes: ReminderTimes = ReminderTimes(),
    val quietHours: QuietHours = QuietHours(),
    val healthConsentAccepted: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val isOfflineGuest: Boolean = false,
    val privacyAnalyticsEnabled: Boolean = false,
    val displayName: String = "",
    val avatarUri: String = "",
    val trainingGoal: String = "hypertrophy",
    val appIconStyle: String = "default",
    val lastSyncedEpochMs: Long = 0L,
    val lastWeightPromptDismissedIso: String = "",
    val activeWorkoutDraftJson: String = "",
    val activeRoutineId: String = "",
    val activeRoutineSelectedAtMs: Long = 0L
) {
    val parsedAvailablePlatesKg: List<Double>
        get() = availablePlatesKg.split(',')
            .mapNotNull { it.trim().replace(',', '.').toDoubleOrNull() }
            .filter { it > 0.0 }
            .sortedDescending()
            .ifEmpty { listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25) }
}

data class AuthSession(
    val userId: String = "",
    val email: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtEpochSec: Long = 0L
) {
    val isSignedIn: Boolean get() = userId.isNotBlank() && accessToken.isNotBlank()
}

