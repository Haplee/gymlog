package com.franvi.gymlog.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.BilboDecision
import com.franvi.gymlog.domain.BlockType
import com.franvi.gymlog.domain.CardioModality
import com.franvi.gymlog.domain.EquipmentType
import com.franvi.gymlog.domain.LoadType
import com.franvi.gymlog.domain.MuscleGroup
import com.franvi.gymlog.domain.SetType
import com.franvi.gymlog.domain.ThemeMode

data class AppStrings(
    val language: AppLanguage,
    // Nav
    val navTrain: String,
    val navStats: String,
    val navRoutines: String,
    val navLibrary: String,
    val navProfile: String,
    // Common
    val save: String,
    val cancel: String,
    val delete: String,
    val edit: String,
    val add: String,
    val close: String,
    val retry: String,
    val start: String,
    val finish: String,
    val confirm: String,
    val search: String,
    val notes: String,
    val all: String,
    val favorites: String,
    val today: String,
    val yesterday: String,
    val synced: String,
    val pendingSync: String,
    val offlineMode: String,
    val offlineQueued: String,
    val awaitingConfig: String,
    val minShort: String,
    val repsShort: String,
    val setsShort: String,
    val volShort: String,
    val oneRmShort: String,
    // Welcome / Auth
    val welcomeBadge: String,
    val welcomeTitle: String,
    val welcomeSubtitle: String,
    val signInTab: String,
    val signUpTab: String,
    val emailLabel: String,
    val passwordLabel: String,
    val displayNameLabel: String,
    val goalLabel: String,
    val signInAction: String,
    val signUpAction: String,
    val continueOffline: String,
    val supabaseNotConfiguredHint: String,
    val authInvalidInput: String,
    val forgotPassword: String,
    val recoverySentHint: String,
    val enterEmailFirst: String,
    val showPassword: String,
    val hidePassword: String,
    val goalHypertrophy: String,
    val goalStrength: String,
    val goalEndurance: String,
    val goalRecomp: String,
    val guestModeBadge: String,
    val openLoginLabel: String,
    val workoutDetailTitle: String,
    val deleteWorkoutConfirm: String,
    val deleteRoutineConfirm: String,
    val deleteCardioConfirm: String,
    val deleteMeasurementConfirm: String,
    val deleteExerciseConfirm: String,
    val editRoutineTitle: String,
    val trainNowWithExercise: String,
    val progressionTitle: String,
    val bilboActiveTitle: String,
    val restSecondsShort: String,
    val targetSetsLabel: String,
    val targetRepsLabel: String,
    val elapsedLabel: String,
    val measurementsHistoryTitle: String,
    val routinesCountLabel: String,
    val workoutsCountLabel: String,
    val exercisesCountLabel: String,
    val quickLaunchLabel: String,
    val readinessLabel: String,
    val readinessRecovered: String,
    val readinessOptimal: String,
    val readinessConnectHint: String,
    val readinessRestBasis: String,
    val weeklyGoalLabel: String,
    val ofGoalPrefix: String,
    val todayFocusLabel: String,
    val freeSessionAction: String,
    val restDayTitle: String,
    val restDayBody: String,
    val spotlightTitle: String,
    val topPrLabel: String,
    val viewProgressAction: String,
    val estimatedMinSuffix: String,
    val tapToInspectLabel: String,
    val scheduledLabel: String,
    // Train
    val trainGreeting: String,
    val activeSession: String,
    val quickStartTitle: String,
    val quickStartSubtitle: String,
    val startWorkout: String,
    val addExercise: String,
    val selectExercise: String,
    val addSet: String,
    val saveWorkout: String,
    val discardWorkout: String,
    val discardConfirmTitle: String,
    val discardConfirmBody: String,
    val workoutTitleHint: String,
    val lastSessionLabel: String,
    val suggestedLoadLabel: String,
    val noPriorSession: String,
    val warmupLabel: String,
    val weightLabel: String,
    val rirLabel: String,
    val rpeLabel: String,
    val restTimerTitle: String,
    val timerDone: String,
    val workoutSavedTitle: String,
    val workoutSavedSubtitle: String,
    val newPrUnlocked: String,
    val bilboTitle: String,
    val bilboCycleLabel: String,
    val bilboMaxRepsLabel: String,
    val bilboNextLoadLabel: String,
    val bilboEnable: String,
    val bilboReset: String,
    val recoveryStripTitle: String,
    val stepsLabel: String,
    val sleepLabel: String,
    val hrLabel: String,
    val connectWearableCta: String,
    val emptyWorkoutHint: String,
    // Stats
    val statsTitle: String,
    val statsSubtitle: String,
    val weeklyVolume: String,
    val currentStreak: String,
    val bestStreak: String,
    val daysUnit: String,
    val projectedVolume: String,
    val trendUp: String,
    val trendFlat: String,
    val trendDown: String,
    val volumeGridTitle: String,
    val muscleDistTitle: String,
    val personalRecordsTitle: String,
    val fatigueTitle: String,
    val fatigueEmptyHint: String,
    val statsEmptyTitle: String,
    val statsEmptyBody: String,
    val repBandLabel: String,
    val allRepBands: String,
    val prsCountLabel: String,
    // Routines & Cardio
    val routinesTab: String,
    val cardioTab: String,
    val routinesTitle: String,
    val newRoutine: String,
    val routineNameLabel: String,
    val scheduleDayLabel: String,
    val addBlock: String,
    val launchRoutine: String,
    val routinesEmptyTitle: String,
    val routinesEmptyBody: String,
    val cardioTitle: String,
    val logCardio: String,
    val modalityLabel: String,
    val durationMinLabel: String,
    val distanceKmLabel: String,
    val caloriesLabel: String,
    val avgHrLabel: String,
    val maxHrLabel: String,
    val cardioEmptyTitle: String,
    val cardioEmptyBody: String,
    val cardioHistoryTitle: String,
    // Library
    val libraryTitle: String,
    val librarySubtitle: String,
    val newExercise: String,
    val exerciseNameEsLabel: String,
    val exerciseNameEnLabel: String,
    val muscleGroupLabel: String,
    val equipmentLabel: String,
    val movementLabel: String,
    val loadTypeLabel: String,
    val bilateralLabel: String,
    val personalNotesLabel: String,
    val goalOneRmLabel: String,
    val publicBadge: String,
    val customBadge: String,
    val usageLabel: String,
    val libraryEmptyFiltered: String,
    // Profile & Settings
    val profileTitle: String,
    val cloudSyncTitle: String,
    val syncNow: String,
    val signOut: String,
    val signInToSync: String,
    val outboxCountLabel: String,
    val lastSyncedLabel: String,
    val neverSynced: String,
    val bodyTitle: String,
    val logMeasurement: String,
    val bulkImport: String,
    val bulkImportTitle: String,
    val bulkImportHint: String,
    val bulkImportPreview: String,
    val weightBodyLabel: String,
    val bodyFatLabel: String,
    val muscleMassLabel: String,
    val bodyEmptyHint: String,
    val healthConnectTitle: String,
    val healthConnectConnect: String,
    val healthConnectSync: String,
    val healthConnectConnected: String,
    val healthConnectUnavailable: String,
    val healthConnectRationale: String,
    val healthConnectPermDenied: String,
    val settingsTitle: String,
    val languageSetting: String,
    val unitsSetting: String,
    val themeSetting: String,
    val restSetting: String,
    val bilboIncSetting: String,
    val bilboDeloadSetting: String,
    val remindersSetting: String,
    val consentHealthSetting: String,
    val notifDeniedHint: String,
    val workoutCompletedToast: String,
    val pickDayToLaunch: String,
    val resetToTemplate: String,
    val resetTemplateConfirm: String,
    val exerciseTimerLabel: String,
    val blockRestAction: String,
    val healthConnectUpdateRequired: String,
    val metricHintVolume: String,
    val metricHintStreak: String,
    val metricHintOneRm: String,
    val metricHintFatigue: String,
    val metricHintBilbo: String
) {
    fun muscleName(group: MuscleGroup): String = when (language) {
        AppLanguage.ES -> when (group) {
            MuscleGroup.CHEST -> "Pecho"
            MuscleGroup.BACK -> "Espalda"
            MuscleGroup.LEGS -> "Piernas"
            MuscleGroup.SHOULDERS -> "Hombros"
            MuscleGroup.ARMS -> "Brazos"
            MuscleGroup.CORE -> "Core"
            MuscleGroup.FULL_BODY -> "Cuerpo completo"
        }
        AppLanguage.EN -> when (group) {
            MuscleGroup.CHEST -> "Chest"
            MuscleGroup.BACK -> "Back"
            MuscleGroup.LEGS -> "Legs"
            MuscleGroup.SHOULDERS -> "Shoulders"
            MuscleGroup.ARMS -> "Arms"
            MuscleGroup.CORE -> "Core"
            MuscleGroup.FULL_BODY -> "Full Body"
        }
    }

    fun equipmentName(eq: EquipmentType): String = when (language) {
        AppLanguage.ES -> when (eq) {
            EquipmentType.BARBELL -> "Barra"
            EquipmentType.DUMBBELL -> "Mancuerna"
            EquipmentType.MACHINE -> "Máquina"
            EquipmentType.CABLE -> "Polea"
            EquipmentType.BODYWEIGHT -> "Peso corporal"
            EquipmentType.KETTLEBELL -> "Kettlebell"
            EquipmentType.BAND -> "Banda"
            EquipmentType.OTHER -> "Otro"
        }
        AppLanguage.EN -> when (eq) {
            EquipmentType.BARBELL -> "Barbell"
            EquipmentType.DUMBBELL -> "Dumbbell"
            EquipmentType.MACHINE -> "Machine"
            EquipmentType.CABLE -> "Cable"
            EquipmentType.BODYWEIGHT -> "Bodyweight"
            EquipmentType.KETTLEBELL -> "Kettlebell"
            EquipmentType.BAND -> "Band"
            EquipmentType.OTHER -> "Other"
        }
    }

    fun loadTypeName(type: LoadType): String = when (language) {
        AppLanguage.ES -> when (type) {
            LoadType.EXTERNAL -> "Externa"
            LoadType.BODYWEIGHT -> "Corporal"
            LoadType.BODYWEIGHT_LOADED -> "Lastrado"
        }
        AppLanguage.EN -> when (type) {
            LoadType.EXTERNAL -> "External"
            LoadType.BODYWEIGHT -> "Bodyweight"
            LoadType.BODYWEIGHT_LOADED -> "Weighted BW"
        }
    }

    fun setTypeName(type: SetType): String = when (language) {
        AppLanguage.ES -> when (type) {
            SetType.NORMAL -> "Normal"
            SetType.DROPSET -> "Dropset"
            SetType.REST_PAUSE -> "Rest-Pause"
            SetType.AMRAP -> "AMRAP"
            SetType.BILBO -> "Bilbo"
        }
        AppLanguage.EN -> when (type) {
            SetType.NORMAL -> "Normal"
            SetType.DROPSET -> "Dropset"
            SetType.REST_PAUSE -> "Rest-Pause"
            SetType.AMRAP -> "AMRAP"
            SetType.BILBO -> "Bilbo"
        }
    }

    fun blockTypeName(type: BlockType): String = when (language) {
        AppLanguage.ES -> when (type) {
            BlockType.STRENGTH -> "Fuerza"
            BlockType.AMRAP -> "AMRAP"
            BlockType.CIRCUIT -> "Circuito"
            BlockType.INTERVAL_RUN -> "Intervalos"
            BlockType.TIMED_TEST -> "Test tiempo"
            BlockType.BILBO -> "Bilbo"
        }
        AppLanguage.EN -> when (type) {
            BlockType.STRENGTH -> "Strength"
            BlockType.AMRAP -> "AMRAP"
            BlockType.CIRCUIT -> "Circuit"
            BlockType.INTERVAL_RUN -> "Interval"
            BlockType.TIMED_TEST -> "Timed Test"
            BlockType.BILBO -> "Bilbo"
        }
    }

    fun cardioName(mod: CardioModality): String = when (language) {
        AppLanguage.ES -> when (mod) {
            CardioModality.RUN -> "Carrera"
            CardioModality.BIKE -> "Bici"
            CardioModality.ROW -> "Remo"
            CardioModality.WALK -> "Caminata"
            CardioModality.SWIM -> "Natación"
            CardioModality.HIIT -> "HIIT"
        }
        AppLanguage.EN -> when (mod) {
            CardioModality.RUN -> "Run"
            CardioModality.BIKE -> "Bike"
            CardioModality.ROW -> "Row"
            CardioModality.WALK -> "Walk"
            CardioModality.SWIM -> "Swim"
            CardioModality.HIIT -> "HIIT"
        }
    }

    fun bilboDecisionLabel(decision: BilboDecision): String = when (language) {
        AppLanguage.ES -> when (decision) {
            BilboDecision.ADVANCE -> "Subir carga"
            BilboDecision.CLOSE_CYCLE -> "Ciclo cerrado"
            BilboDecision.HOLD -> "Mantener"
            BilboDecision.DELOAD -> "Descarga"
        }
        AppLanguage.EN -> when (decision) {
            BilboDecision.ADVANCE -> "Advance Load"
            BilboDecision.CLOSE_CYCLE -> "Cycle Closed"
            BilboDecision.HOLD -> "Hold Load"
            BilboDecision.DELOAD -> "Deload"
        }
    }

    fun themeLabel(mode: ThemeMode): String = when (language) {
        AppLanguage.ES -> when (mode) {
            ThemeMode.DARK -> "Oscuro"
            ThemeMode.LIGHT -> "Claro"
            ThemeMode.SYSTEM -> "Sistema"
        }
        AppLanguage.EN -> when (mode) {
            ThemeMode.DARK -> "Dark"
            ThemeMode.LIGHT -> "Light"
            ThemeMode.SYSTEM -> "System"
        }
    }

    fun dayShortNames(): List<String> = when (language) {
        AppLanguage.ES -> listOf("L", "M", "X", "J", "V", "S", "D")
        AppLanguage.EN -> listOf("M", "T", "W", "T", "F", "S", "S")
    }

    val repsModeLabel: String get() = if (language == AppLanguage.ES) "REPS" else "REPS"
    val timeModeLabel: String get() = if (language == AppLanguage.ES) "TIEMPO" else "TIME"
    val startTimerCta: String get() = if (language == AppLanguage.ES) "EMPEZAR" else "START"
    val pauseTimerCta: String get() = if (language == AppLanguage.ES) "Pausar" else "Pause"
    val resumeTimerCta: String get() = if (language == AppLanguage.ES) "Reanudar" else "Resume"
    val skipRestCta: String get() = if (language == AppLanguage.ES) "Saltar" else "Skip"
    val restPanelTitle: String get() = if (language == AppLanguage.ES) "DESCANSO" else "REST"
    val restRemainingTitle: String get() = if (language == AppLanguage.ES) "DESCANSO RESTANTE" else "REST REMAINING"
    val autoOnLabel: String get() = if (language == AppLanguage.ES) "Auto activado" else "Auto on"
    val autoOffLabel: String get() = if (language == AppLanguage.ES) "Auto desactivado" else "Auto off"

    // Repeticiones aproximadas con el peso de la serie activa (RepEstimator)
    val repsEstimateNoData: String get() =
        if (language == AppLanguage.ES) "Aún no hay datos suficientes" else "Not enough data yet"
    val repsEstimateOutOfRange: String get() =
        if (language == AppLanguage.ES) "Peso fuera del rango fiable de estimación" else "Weight outside the reliable estimation range"
    fun repsEstimateHint(reps: Int): String =
        if (language == AppLanguage.ES) "≈ $reps reps con este peso" else "≈ $reps reps at this weight"

    // PR de ejercicio corporal/lastrado: carga total desglosada, no «1RM»
    val totalLoadLabel: String get() = if (language == AppLanguage.ES) "CARGA TOTAL" else "TOTAL LOAD"
    fun bwBreakdownLine(bodyText: String, addedText: String, totalText: String): String =
        if (language == AppLanguage.ES) "$bodyText cuerpo + $addedText = $totalText"
        else "$bodyText bodyweight + $addedText added = $totalText"

    // Serie confirmada en resumen compacto
    val editSetAction: String get() = if (language == AppLanguage.ES) "Editar serie" else "Edit set"
    fun setCompletedFormat(index: Int): String =
        if (language == AppLanguage.ES) "Serie $index completada" else "Set $index completed"

    // Alerta a pantalla completa de fin de descanso
    val restAlarmTitle: String get() = if (language == AppLanguage.ES) "¡Descanso terminado!" else "Rest finished!"
    val restAlarmHint: String get() =
        if (language == AppLanguage.ES) "Toca en cualquier lugar para cerrar" else "Tap anywhere to dismiss"

    // Reconfiguración de plan sin pisar rutinas
    val reconfigurePlanTitle: String get() = if (language == AppLanguage.ES) "Reconfigurar plan" else "Reconfigure plan"
    val reconfigurePlanBody: String get() =
        if (language == AppLanguage.ES) "Elige cuántos días entrenarás por semana. Instala el plan cuando quieras: se crearán rutinas nuevas y las actuales seguirán disponibles." else "Choose how many days a week you'll train. Install the plan whenever you like: new routines are created and your current ones stay available."
    fun installPlanCta(days: Int): String =
        if (language == AppLanguage.ES) "Instalar plan de $days días" else "Install $days-day plan"
    val installPlanConfirmTitle: String get() = if (language == AppLanguage.ES) "¿Instalar el plan?" else "Install the plan?"
    fun installPlanConfirmBody(count: Int): String =
        if (language == AppLanguage.ES) "Se crearán $count rutinas nuevas del plan. Tus rutinas actuales no se borran ni se modifican: podrás elegir cuál usar en «Gestionar». ¿Continuar?" else "$count new plan routines will be created. Your current routines are not deleted or modified: you can choose which one to use in «Manage». Continue?"
    val adjustLabel: String get() = if (language == AppLanguage.ES) "AJUSTAR" else "ADJUST"
    val saveShort: String get() = if (language == AppLanguage.ES) "Guardar" else "Save"
    val addSetShort: String get() = if (language == AppLanguage.ES) "+ Serie" else "+ Set"
    val failureRpeDesc: String get() = if (language == AppLanguage.ES) "Fallo muscular" else "Muscle failure"
    val signInWithGoogleAction: String get() = if (language == AppLanguage.ES) "Continuar con Google" else "Continue with Google"
    val loadingGoogle: String get() = if (language == AppLanguage.ES) "Conectando con Google..." else "Connecting with Google..."
    val errorGoogleCancelado: String get() = if (language == AppLanguage.ES) "Inicio de sesion con Google cancelado." else "Google sign-in was cancelled."
    val errorGoogleSinConexion: String get() = if (language == AppLanguage.ES) "Sin conexion para iniciar sesion con Google." else "No connection to sign in with Google."
    val errorGoogleProveedor: String get() = if (language == AppLanguage.ES) "Google no pudo completar el inicio de sesión. Inténtalo de nuevo." else "Google could not complete sign-in. Please try again."
    val accountSectionTitle: String get() = if (language == AppLanguage.ES) "Cuenta" else "Account"
    val signOutAction: String get() = if (language == AppLanguage.ES) "Cerrar sesión" else "Sign out"
    val signOutConfirmTitle: String get() = if (language == AppLanguage.ES) "¿Cerrar sesión?" else "Sign out?"
    val signOutConfirmBody: String get() = if (language == AppLanguage.ES) "Se cerrará tu sesión en este dispositivo y volverás a la pantalla de acceso." else "You will be signed out on this device and returned to the sign-in screen."
    val signOutPendingWarning: String get() = if (language == AppLanguage.ES) "Hay cambios pendientes sin sincronizar que podrían perderse si cierras sesión ahora." else "You have unsynced pending changes that could be lost if you sign out now."
    val caloriesShortLabel: String get() = if (language == AppLanguage.ES) "Cal." else "Cal"
    val avgHrShortLabel: String get() = if (language == AppLanguage.ES) "FC med." else "Avg HR"
    val maxHrShortLabel: String get() = if (language == AppLanguage.ES) "FC máx." else "Max HR"
    val decrementCd: String get() = if (language == AppLanguage.ES) "Decrementar" else "Decrement"
    val incrementCd: String get() = if (language == AppLanguage.ES) "Incrementar" else "Increment"
    val timerMinus15: String get() = if (language == AppLanguage.ES) "Restar 15 segundos" else "Subtract 15 seconds"
    val timerPlus15: String get() = if (language == AppLanguage.ES) "Sumar 15 segundos" else "Add 15 seconds"
    val exercisesCountShort: String get() = if (language == AppLanguage.ES) "ejercicios" else "exercises"

    /**
     * «N ejercicio» / «N ejercicios» con plural correcto Y el número incluido.
     *
     * La cadena fija devolvía «1 ejercicios» en el historial y en las plantillas
     * de rutina; y al ignorar el número, el historial mostraba «series ·
     * ejercicios» sin cifras (issue #126). Los llamadores NO deben anteponer
     * ya el número.
     */
    fun exercisesCount(count: Int): String =
        if (language == AppLanguage.ES) "$count ${if (count == 1) "ejercicio" else "ejercicios"}"
        else "$count ${if (count == 1) "exercise" else "exercises"}"

    /** Ídem para las series: «1 serie» / «4 series». */
    fun setsCount(count: Int): String =
        if (language == AppLanguage.ES) "$count ${if (count == 1) "serie" else "series"}"
        else "$count ${if (count == 1) "set" else "sets"}"
    val increaseShort: String get() = if (language == AppLanguage.ES) "SUBIR" else "INCREASE"
    val deloadShort: String get() = if (language == AppLanguage.ES) "DESCARGA" else "DELOAD"
    val minLabel: String get() = if (language == AppLanguage.ES) "Mín" else "Min"
    val actualLabel: String get() = if (language == AppLanguage.ES) "Actual" else "Actual"
    val peakLabel: String get() = if (language == AppLanguage.ES) "Pico" else "Peak"
    val dateFormatHint: String get() = if (language == AppLanguage.ES) "AAAA-MM-DD" else "YYYY-MM-DD"
    val gpsPointsShort: String get() = if (language == AppLanguage.ES) "pts GPS" else "GPS pts"
    val dayNumberPrefix: String get() = if (language == AppLanguage.ES) "Día" else "Day"
    val fatShort: String get() = if (language == AppLanguage.ES) "% grasa" else "% fat"
    val muscleShort: String get() = if (language == AppLanguage.ES) "masa muscular" else "muscle mass"
    val bilboAutoDeloadLabel: String get() = if (language == AppLanguage.ES) "Descarga automática Bilbo" else "Bilbo auto-deload"
    val noResultsTitle: String get() = if (language == AppLanguage.ES) "Sin resultados" else "No results"
    val noResultsBody: String get() = if (language == AppLanguage.ES) "No hay ejercicios que coincidan con la búsqueda." else "No exercises match your search."
    val clearSearchAction: String get() = if (language == AppLanguage.ES) "Limpiar búsqueda" else "Clear search"
    val menuCd: String get() = if (language == AppLanguage.ES) "Abrir menú" else "Open menu"
    val shareCd: String get() = if (language == AppLanguage.ES) "Compartir" else "Share"
    val deleteCd: String get() = if (language == AppLanguage.ES) "Eliminar" else "Delete"
    val backCd: String get() = if (language == AppLanguage.ES) "Volver" else "Back"
    val refreshCd: String get() = if (language == AppLanguage.ES) "Actualizar" else "Refresh"
    val clearSearchCd: String get() = if (language == AppLanguage.ES) "Limpiar búsqueda" else "Clear search"
    val moveUpCd: String get() = if (language == AppLanguage.ES) "Subir" else "Move up"
    val moveDownCd: String get() = if (language == AppLanguage.ES) "Bajar" else "Move down"
    val newPrCd: String get() = if (language == AppLanguage.ES) "Nuevo récord personal" else "New personal record"
    val pauseResumeCd: String get() = if (language == AppLanguage.ES) "Pausar o reanudar" else "Pause or resume"
    val gymLogCd: String get() = if (language == AppLanguage.ES) "GymLog" else "GymLog"
    fun avgMaxBpm(avgHr: Int?, maxHr: Int?): String {
        val avg = avgHr?.toString() ?: "—"
        val max = maxHr?.toString() ?: "—"
        return if (language == AppLanguage.ES) "FC med $avg / FC máx $max bpm" else "Avg $avg / Max $max bpm"
    }

    val historyTitle: String get() = if (language == AppLanguage.ES) "Historial" else "History"
    val historySubtitle: String get() = if (language == AppLanguage.ES) "Todos tus entrenamientos completados" else "All your completed workouts"
    val historyEmptyTitle: String get() = if (language == AppLanguage.ES) "Sin entrenamientos" else "No workouts yet"
    val historyEmptyBody: String get() = if (language == AppLanguage.ES) "Cuando finalices un entrenamiento aparecerá aquí con todos sus ejercicios y series." else "Finish a workout and it will show up here with all its exercises and sets."
    val historySearchHint: String get() = if (language == AppLanguage.ES) "Buscar por ejercicio..." else "Search by exercise..."
    val historyNoResultsBody: String get() = if (language == AppLanguage.ES) "Ningún entrenamiento coincide con la búsqueda." else "No workouts match your search."
    val historyTrainingsLabel: String get() = if (language == AppLanguage.ES) "Entrenamientos" else "Workouts"
    val historyVolumeLabel: String get() = if (language == AppLanguage.ES) "Volumen total" else "Total volume"
    val historyExpandCd: String get() = if (language == AppLanguage.ES) "Ver detalles" else "View details"
    val historyCollapseCd: String get() = if (language == AppLanguage.ES) "Ocultar detalles" else "Hide details"
    val freeWorkoutLabel: String get() = if (language == AppLanguage.ES) "Entreno libre" else "Free workout"
    val historyDeleteTitle: String get() = if (language == AppLanguage.ES) "¿Eliminar entrenamiento?" else "Delete workout?"
    val historyNoSetsBody: String get() = if (language == AppLanguage.ES) "Este entrenamiento no guardó series." else "This workout has no saved sets."

    // Permisos de la alarma de descanso (se piden en contexto al arrancar el primer descanso)
    val alarmNotifDialogTitle: String get() = if (language == AppLanguage.ES) "Avisa el fin del descanso" else "Rest-end alerts"
    val alarmNotifDialogBody: String get() = if (language == AppLanguage.ES) "GymLog usa una notificación-alarma para que suene el aviso al terminar tu descanso, aunque la app esté en segundo plano o cerrada." else "GymLog uses an alarm notification so your rest alert sounds even when the app is in the background or closed."
    val alarmFsiDialogTitle: String get() = if (language == AppLanguage.ES) "Alerta a pantalla completa" else "Full-screen alert"
    val alarmFsiDialogBody: String get() = if (language == AppLanguage.ES) "Para que el aviso del descanso encienda la pantalla y aparezca por encima del bloqueo, activa «Notificaciones a pantalla completa» para GymLog." else "To show the rest alert over the lock screen and wake the display, enable \"Full screen notifications\" for GymLog."
    val alarmDialogCta: String get() = if (language == AppLanguage.ES) "Activar" else "Enable"
    val alarmDialogLater: String get() = if (language == AppLanguage.ES) "Ahora no" else "Not now"
}

val SpanishStrings = AppStrings(
    language = AppLanguage.ES,
    navTrain = "Entrenar",
    navStats = "Progreso",
    navRoutines = "Rutinas",
    navLibrary = "Ejercicios",
    navProfile = "Perfil",
    save = "Guardar",
    cancel = "Cancelar",
    delete = "Eliminar",
    edit = "Editar",
    add = "Añadir",
    close = "Cerrar",
    retry = "Reintentar",
    start = "Iniciar",
    finish = "Finalizar",
    confirm = "Confirmar",
    search = "Buscar...",
    notes = "Notas",
    all = "Todos",
    favorites = "Favoritos",
    today = "Hoy",
    yesterday = "Ayer",
    synced = "Guardado",
    pendingSync = "Guardando…",
    offlineMode = "Sin internet (se guardará luego)",
    offlineQueued = "Guardado en local · en cola de Supabase",
    awaitingConfig = "Sin claves Supabase",
    minShort = "min",
    repsShort = "reps",
    setsShort = "series",
    volShort = "vol",
    oneRmShort = "1RM",
    welcomeBadge = "ESTUDIO DE FUERZA OFFLINE-FIRST",
    welcomeTitle = "Entrena con precisión. Progresa con datos.",
    welcomeSubtitle = "Registra cada serie, controla ciclos Bilbo, cardio, composición corporal y recuperación con sincronización Supabase.",
    signInTab = "Iniciar sesión",
    signUpTab = "Crear cuenta",
    emailLabel = "Correo electrónico",
    passwordLabel = "Contraseña",
    displayNameLabel = "Nombre",
    goalLabel = "Objetivo (ej. fuerza, hipertrofia)",
    signInAction = "Iniciar sesión",
    signUpAction = "Registrarse en Supabase",
    continueOffline = "Continuar en modo local",
    supabaseNotConfiguredHint = "Configura SUPABASE_URL y SUPABASE_ANON_KEY en el panel de Secrets para activar el sync en la nube.",
    authInvalidInput = "Introduce un correo válido y contraseña (mín. 6 caracteres).",
    forgotPassword = "¿Olvidaste tu contraseña?",
    recoverySentHint = "Te hemos enviado un correo para restablecer tu contraseña.",
    enterEmailFirst = "Escribe tu correo electrónico primero.",
    showPassword = "Mostrar contraseña",
    hidePassword = "Ocultar contraseña",
    goalHypertrophy = "Hipertrofia",
    goalStrength = "Fuerza",
    goalEndurance = "Resistencia",
    goalRecomp = "Recomposición",
    guestModeBadge = "Modo local",
    openLoginLabel = "Iniciar sesión",
    workoutDetailTitle = "Detalle del entreno",
    deleteWorkoutConfirm = "Se eliminará este entrenamiento y sus series registradas.",
    deleteRoutineConfirm = "Se eliminará esta rutina y todos sus bloques.",
    deleteCardioConfirm = "Se eliminará esta sesión de cardio.",
    deleteMeasurementConfirm = "Se eliminará este registro corporal.",
    deleteExerciseConfirm = "Se eliminará este ejercicio personalizado.",
    editRoutineTitle = "Editar rutina",
    trainNowWithExercise = "Entrenar ahora",
    progressionTitle = "Progresión 1RM",
    bilboActiveTitle = "Ciclos Bilbo activos",
    restSecondsShort = "seg desc.",
    targetSetsLabel = "Series",
    targetRepsLabel = "Reps",
    elapsedLabel = "Tiempo",
    measurementsHistoryTitle = "Registros recientes",
    routinesCountLabel = "Rutinas",
    workoutsCountLabel = "Entrenos",
    exercisesCountLabel = "Ejercicios",
    quickLaunchLabel = "Rutinas rápidas",
    readinessLabel = "Recuperación",
    readinessRecovered = "Óptimo",
    readinessOptimal = "Preparado",
    readinessConnectHint = "Conecta wearable",
    readinessRestBasis = "Según constancia",
    weeklyGoalLabel = "Volumen semanal",
    ofGoalPrefix = "de",
    todayFocusLabel = "ENFOQUE DE HOY",
    freeSessionAction = "Sesión libre",
    restDayTitle = "Día de recuperación",
    restDayBody = "Sin sesión registrada ni rutina programada. Ideal para movilidad o cardio suave.",
    spotlightTitle = "Destacado",
    topPrLabel = "Mejor PR",
    viewProgressAction = "Ver progreso",
    estimatedMinSuffix = "min est.",
    tapToInspectLabel = "Ver detalle",
    scheduledLabel = "Programada",
    trainGreeting = "Sesión de hoy",
    activeSession = "ENTRENAMIENTO ACTIVO",
    quickStartTitle = "Listo para levantar",
    quickStartSubtitle = "Inicia una sesión libre o lanza una rutina programada.",
    startWorkout = "Iniciar entreno",
    addExercise = "Añadir ejercicio",
    selectExercise = "Elegir ejercicio",
    addSet = "Añadir serie",
    saveWorkout = "Terminar entreno",
    discardWorkout = "Descartar",
    discardConfirmTitle = "¿Descartar entrenamiento?",
    discardConfirmBody = "Se perderán las series no guardadas de esta sesión.",
    workoutTitleHint = "Ej. Torso Fuerza",
    lastSessionLabel = "Última sesión",
    suggestedLoadLabel = "Carga sugerida",
    noPriorSession = "Sin historial previo en este ejercicio",
    warmupLabel = "Cal.",
    weightLabel = "Peso",
    rirLabel = "RIR",
    rpeLabel = "RPE",
    restTimerTitle = "Descanso",
    timerDone = "¡Descanso completado!",
    workoutSavedTitle = "Entrenamiento guardado",
    workoutSavedSubtitle = "Volumen calculado y sincronización en cola.",
    newPrUnlocked = "NUEVO PR",
    bilboTitle = "Ciclo Bilbo",
    bilboCycleLabel = "Ciclo",
    bilboMaxRepsLabel = "Máx reps",
    bilboNextLoadLabel = "Siguiente carga",
    bilboEnable = "Activar Bilbo",
    bilboReset = "Reiniciar ciclo",
    recoveryStripTitle = "Recuperación diaria",
    stepsLabel = "Pasos",
    sleepLabel = "Sueño",
    hrLabel = "FC media",
    connectWearableCta = "Conectar Health Connect",
    emptyWorkoutHint = "Añade tu primer ejercicio para comenzar a registrar series en tiempo real.",
    statsTitle = "Progreso",
    statsSubtitle = "Análisis cuantitativo, rachas y proyecciones.",
    weeklyVolume = "Volumen semanal",
    currentStreak = "Racha actual",
    bestStreak = "Mejor racha",
    daysUnit = "días",
    projectedVolume = "Proyección próx. sem.",
    trendUp = "Tendencia alcista",
    trendFlat = "Estable (< 2%)",
    trendDown = "Tendencia a la baja",
    volumeGridTitle = "Volumen últimos 7 días",
    muscleDistTitle = "Distribución muscular",
    personalRecordsTitle = "Récords Personales (PR)",
    fatigueTitle = "Fatiga y sugerencias",
    fatigueEmptyHint = "Registra RPE o RIR en tus series para desbloquear recomendaciones automáticas.",
    statsEmptyTitle = "Aún no hay datos de entrenamiento",
    statsEmptyBody = "Completa tu primera sesión en la pestaña Entrenar para ver volumen semanal, rachas, PRs y proyección lineal.",
    repBandLabel = "Banda de reps",
    allRepBands = "Todas",
    prsCountLabel = "PRs registrados",
    routinesTab = "Rutinas",
    cardioTab = "Cardio",
    routinesTitle = "Rutinas y bloques",
    newRoutine = "Nueva rutina",
    routineNameLabel = "Nombre de rutina",
    scheduleDayLabel = "Día programado",
    addBlock = "Añadir bloque",
    // Vocabulario único para empezar (issue #126): «Iniciar» en todas las
    // acciones de arranque; «Reanudar» queda solo para retomar un entreno
    // en curso, que es otra acción.
    launchRoutine = "Iniciar",
    routinesEmptyTitle = "Crea tu primera rutina",
    routinesEmptyBody = "Combina bloques de fuerza, AMRAP, circuito, intervalos, test por tiempo o Bilbo.",
    cardioTitle = "Seguimiento cardio",
    logCardio = "Registrar cardio",
    modalityLabel = "Modalidad",
    durationMinLabel = "Duración (min)",
    distanceKmLabel = "Distancia (km)",
    caloriesLabel = "Calorías (kcal)",
    avgHrLabel = "FC media",
    maxHrLabel = "FC máx",
    cardioEmptyTitle = "Sin sesiones de cardio",
    cardioEmptyBody = "Registra carrera, bici, remo, caminata, natación o HIIT.",
    cardioHistoryTitle = "Historial reciente",
    libraryTitle = "Biblioteca",
    librarySubtitle = "Ejercicios públicos y propios con notas y objetivos.",
    newExercise = "Nuevo ejercicio",
    exerciseNameEsLabel = "Nombre (ES)",
    exerciseNameEnLabel = "Nombre (EN)",
    muscleGroupLabel = "Grupo muscular",
    equipmentLabel = "Equipamiento",
    movementLabel = "Patrón de movimiento",
    loadTypeLabel = "Tipo de carga",
    bilateralLabel = "Bilateral",
    personalNotesLabel = "Notas personales",
    goalOneRmLabel = "Objetivo 1RM",
    publicBadge = "Público",
    customBadge = "Propio",
    usageLabel = "Usos",
    libraryEmptyFiltered = "No hay ejercicios que coincidan con este filtro.",
    profileTitle = "Perfil y ajustes",
    cloudSyncTitle = "Supabase Cloud",
    syncNow = "Sincronizar ahora",
    signOut = "Cerrar sesión",
    signInToSync = "Iniciar sesión para sincronizar",
    outboxCountLabel = "En cola",
    lastSyncedLabel = "Último sync",
    neverSynced = "Nunca",
    bodyTitle = "Cuerpo y medidas",
    logMeasurement = "Registrar peso",
    bulkImport = "Importar masivo",
    bulkImportTitle = "Importación masiva (solo huecos)",
    bulkImportHint = "Pega líneas YYYY-MM-DD,peso (ej. 2026-12-01,78.4). Solo se añadirán fechas que no existan.",
    bulkImportPreview = "nuevas entradas detectadas",
    weightBodyLabel = "Peso corporal",
    bodyFatLabel = "Grasa (%)",
    muscleMassLabel = "Masa muscular",
    bodyEmptyHint = "Registra tu peso corporal para seguir tu tendencia.",
    healthConnectTitle = "Health Connect",
    healthConnectConnect = "Conectar permisos",
    healthConnectSync = "Sincronizar hoy",
    healthConnectConnected = "Conectado",
    healthConnectUnavailable = "Health Connect no está disponible en este dispositivo o versión de Android (requiere Android 9+).",
    healthConnectRationale = "GymLog lee pasos, distancia, calorías, frecuencia cardíaca y sueño únicamente para mostrar tu recuperación diaria junto a tus entrenamientos.",
    healthConnectPermDenied = "Permisos de Health Connect denegados.",
    settingsTitle = "Preferencias",
    languageSetting = "Idioma",
    unitsSetting = "Unidades",
    themeSetting = "Tema visual",
    restSetting = "Descanso por defecto",
    bilboIncSetting = "Incremento Bilbo",
    bilboDeloadSetting = "Descarga automática Bilbo",
    remindersSetting = "Recordatorios de entreno",
    consentHealthSetting = "Consentimiento datos de salud",
    notifDeniedHint = "Activa las notificaciones del sistema para recibir recordatorios.",
    workoutCompletedToast = "Entreno guardado correctamente",
    pickDayToLaunch = "Elige el día para empezar",
    resetToTemplate = "Restablecer a plantilla",
    resetTemplateConfirm = "Se eliminarán las copias modificadas o aplanadas y se clonará la plantilla original por días.",
    exerciseTimerLabel = "Temporizador",
    blockRestAction = "Descanso",
    healthConnectUpdateRequired = "Health Connect necesita actualizarse desde Play Store.",
    metricHintVolume = "Suma total de peso × repeticiones movidos esta semana.",
    metricHintStreak = "Días seguidos o ritmo constante manteniendo tu entrenamiento.",
    metricHintOneRm = "Estimación del peso máximo que podrías levantar en 1 repetición.",
    metricHintFatigue = "Sugerencias de carga según tu recuperación y rendimiento reciente.",
    metricHintBilbo = "Series explosivas a altas reps para ganar fuerza progresivamente."
)

val EnglishStrings = AppStrings(
    language = AppLanguage.EN,
    navTrain = "Train",
    navStats = "Stats",
    navRoutines = "Routines",
    navLibrary = "Library",
    navProfile = "Profile",
    save = "Save",
    cancel = "Cancel",
    delete = "Delete",
    edit = "Edit",
    add = "Add",
    close = "Close",
    retry = "Retry",
    start = "Start",
    finish = "Finish",
    confirm = "Confirm",
    search = "Search...",
    notes = "Notes",
    all = "All",
    favorites = "Favorites",
    today = "Today",
    yesterday = "Yesterday",
    synced = "Saved",
    pendingSync = "Saving…",
    offlineMode = "Offline (saves later)",
    offlineQueued = "Saved locally · queued for Supabase",
    awaitingConfig = "Supabase keys missing",
    minShort = "min",
    repsShort = "reps",
    setsShort = "sets",
    volShort = "vol",
    oneRmShort = "1RM",
    welcomeBadge = "OFFLINE-FIRST STRENGTH STUDIO",
    welcomeTitle = "Train with precision. Progress with data.",
    welcomeSubtitle = "Log every set, run Bilbo cycles, track cardio, body composition, and daily recovery with Supabase sync.",
    signInTab = "Sign In",
    signUpTab = "Sign Up",
    emailLabel = "Email",
    passwordLabel = "Password",
    displayNameLabel = "Name",
    goalLabel = "Goal (e.g. strength, hypertrophy)",
    signInAction = "Sign in",
    signUpAction = "Create Supabase account",
    continueOffline = "Continue offline",
    supabaseNotConfiguredHint = "Add SUPABASE_URL and SUPABASE_ANON_KEY in the AI Studio Secrets panel to enable cloud sync.",
    authInvalidInput = "Enter a valid email and password (min. 6 characters).",
    forgotPassword = "Forgot password?",
    recoverySentHint = "We sent a password reset link to your email.",
    enterEmailFirst = "Enter your email address first.",
    showPassword = "Show password",
    hidePassword = "Hide password",
    goalHypertrophy = "Hypertrophy",
    goalStrength = "Strength",
    goalEndurance = "Endurance",
    goalRecomp = "Recomp",
    guestModeBadge = "Local mode",
    openLoginLabel = "Sign in",
    workoutDetailTitle = "Workout details",
    deleteWorkoutConfirm = "This workout and all its logged sets will be deleted.",
    deleteRoutineConfirm = "This routine and all its blocks will be deleted.",
    deleteCardioConfirm = "This cardio session will be deleted.",
    deleteMeasurementConfirm = "This body measurement entry will be deleted.",
    deleteExerciseConfirm = "This custom exercise will be deleted.",
    editRoutineTitle = "Edit routine",
    trainNowWithExercise = "Train now",
    progressionTitle = "1RM Progression",
    bilboActiveTitle = "Active Bilbo Cycles",
    restSecondsShort = "s rest",
    targetSetsLabel = "Sets",
    targetRepsLabel = "Reps",
    elapsedLabel = "Elapsed",
    measurementsHistoryTitle = "Recent entries",
    routinesCountLabel = "Routines",
    workoutsCountLabel = "Workouts",
    exercisesCountLabel = "Exercises",
    quickLaunchLabel = "Quick routines",
    readinessLabel = "Readiness",
    readinessRecovered = "Peak",
    readinessOptimal = "Ready",
    readinessConnectHint = "Connect wearable",
    readinessRestBasis = "From consistency",
    weeklyGoalLabel = "Weekly volume",
    ofGoalPrefix = "of",
    todayFocusLabel = "TODAY'S FOCUS",
    freeSessionAction = "Free session",
    restDayTitle = "Recovery day",
    restDayBody = "No logged workout or scheduled routine. Great window for mobility or light cardio.",
    spotlightTitle = "Spotlight",
    topPrLabel = "Top PR",
    viewProgressAction = "View stats",
    estimatedMinSuffix = "min est.",
    tapToInspectLabel = "View details",
    scheduledLabel = "Scheduled",
    trainGreeting = "Today's session",
    activeSession = "ACTIVE WORKOUT",
    quickStartTitle = "Ready to lift",
    quickStartSubtitle = "Start a free session or launch a scheduled routine.",
    startWorkout = "Start workout",
    addExercise = "Add exercise",
    selectExercise = "Pick exercise",
    addSet = "Add set",
    saveWorkout = "Finish workout",
    discardWorkout = "Discard",
    discardConfirmTitle = "Discard workout?",
    discardConfirmBody = "Unsaved sets in this session will be lost.",
    workoutTitleHint = "e.g. Upper Strength",
    lastSessionLabel = "Last session",
    suggestedLoadLabel = "Suggested load",
    noPriorSession = "No prior history for this exercise",
    warmupLabel = "Warm",
    weightLabel = "Weight",
    rirLabel = "RIR",
    rpeLabel = "RPE",
    restTimerTitle = "Rest",
    timerDone = "Rest complete!",
    workoutSavedTitle = "Workout saved",
    workoutSavedSubtitle = "Volume calculated and queued for sync.",
    newPrUnlocked = "NEW PR",
    bilboTitle = "Bilbo Cycle",
    bilboCycleLabel = "Cycle",
    bilboMaxRepsLabel = "Max reps",
    bilboNextLoadLabel = "Next load",
    bilboEnable = "Enable Bilbo",
    bilboReset = "Reset cycle",
    recoveryStripTitle = "Daily recovery",
    stepsLabel = "Steps",
    sleepLabel = "Sleep",
    hrLabel = "Avg HR",
    connectWearableCta = "Connect Health Connect",
    emptyWorkoutHint = "Add your first exercise to start logging sets in real time.",
    statsTitle = "Progress",
    statsSubtitle = "Quantitative analytics, streaks, and projections.",
    weeklyVolume = "Weekly volume",
    currentStreak = "Current streak",
    bestStreak = "Best streak",
    daysUnit = "days",
    projectedVolume = "Next week forecast",
    trendUp = "Trending up",
    trendFlat = "Flat (< 2%)",
    trendDown = "Trending down",
    volumeGridTitle = "7-day volume grid",
    muscleDistTitle = "Muscle distribution",
    personalRecordsTitle = "Personal Records (PR)",
    fatigueTitle = "Fatigue & load guidance",
    fatigueEmptyHint = "Log RPE or RIR on your sets to unlock automated load guidance.",
    statsEmptyTitle = "No workout data yet",
    statsEmptyBody = "Complete your first session in the Train tab to unlock weekly volume, streaks, PRs, and linear projection.",
    repBandLabel = "Rep band",
    allRepBands = "All",
    prsCountLabel = "PRs recorded",
    routinesTab = "Routines",
    cardioTab = "Cardio",
    routinesTitle = "Routines & blocks",
    newRoutine = "New routine",
    routineNameLabel = "Routine name",
    scheduleDayLabel = "Scheduled day",
    addBlock = "Add block",
    launchRoutine = "Start",
    routinesEmptyTitle = "Build your first routine",
    routinesEmptyBody = "Mix strength, AMRAP, circuit, interval, timed test, or Bilbo blocks.",
    cardioTitle = "Cardio tracking",
    logCardio = "Log cardio",
    modalityLabel = "Modality",
    durationMinLabel = "Duration (min)",
    distanceKmLabel = "Distance (km)",
    caloriesLabel = "Calories (kcal)",
    avgHrLabel = "Avg HR",
    maxHrLabel = "Max HR",
    cardioEmptyTitle = "No cardio sessions yet",
    cardioEmptyBody = "Log runs, rides, rows, walks, swims, or HIIT.",
    cardioHistoryTitle = "Recent history",
    libraryTitle = "Library",
    librarySubtitle = "Public & custom exercises with notes and goals.",
    newExercise = "New exercise",
    exerciseNameEsLabel = "Name (ES)",
    exerciseNameEnLabel = "Name (EN)",
    muscleGroupLabel = "Muscle group",
    equipmentLabel = "Equipment",
    movementLabel = "Movement pattern",
    loadTypeLabel = "Load type",
    bilateralLabel = "Bilateral",
    personalNotesLabel = "Personal notes",
    goalOneRmLabel = "Target 1RM",
    publicBadge = "Public",
    customBadge = "Custom",
    usageLabel = "Uses",
    libraryEmptyFiltered = "No exercises match this filter.",
    profileTitle = "Profile & settings",
    cloudSyncTitle = "Supabase Cloud",
    syncNow = "Sync now",
    signOut = "Sign out",
    signInToSync = "Sign in to sync",
    outboxCountLabel = "Queued",
    lastSyncedLabel = "Last sync",
    neverSynced = "Never",
    bodyTitle = "Body & measurements",
    logMeasurement = "Log weight",
    bulkImport = "Bulk import",
    bulkImportTitle = "Bulk import (gaps only)",
    bulkImportHint = "Paste lines YYYY-MM-DD,weight (e.g. 2026-12-01,78.4). Only missing dates are inserted.",
    bulkImportPreview = "new entries detected",
    weightBodyLabel = "Body weight",
    bodyFatLabel = "Body fat (%)",
    muscleMassLabel = "Muscle mass",
    bodyEmptyHint = "Log your body weight to track your trend line.",
    healthConnectTitle = "Health Connect",
    healthConnectConnect = "Grant permissions",
    healthConnectSync = "Sync today",
    healthConnectConnected = "Connected",
    healthConnectUnavailable = "Health Connect is unavailable on this device or Android version (requires Android 9+).",
    healthConnectRationale = "GymLog reads steps, distance, calories, heart rate, and sleep strictly to display daily recovery alongside your workouts.",
    healthConnectPermDenied = "Health Connect permissions were denied.",
    settingsTitle = "Preferences",
    languageSetting = "Language",
    unitsSetting = "Units",
    themeSetting = "Theme",
    restSetting = "Default rest timer",
    bilboIncSetting = "Bilbo increment",
    bilboDeloadSetting = "Bilbo auto-deload",
    remindersSetting = "Workout reminders",
    consentHealthSetting = "Health data consent",
    notifDeniedHint = "Enable system notifications to receive workout reminders.",
    workoutCompletedToast = "Workout saved successfully",
    pickDayToLaunch = "Choose day to launch",
    resetToTemplate = "Reset to template",
    resetTemplateConfirm = "Modified or flattened copies will be removed and replaced with a clean multi-day clone.",
    exerciseTimerLabel = "Exercise timer",
    blockRestAction = "Rest",
    healthConnectUpdateRequired = "Health Connect needs an update from Google Play.",
    metricHintVolume = "Total weight × reps lifted this week.",
    metricHintStreak = "Consecutive days or steady pace keeping up your training.",
    metricHintOneRm = "Estimated max weight you could lift for a single rep.",
    metricHintFatigue = "Load suggestions based on your recent recovery and performance.",
    metricHintBilbo = "High-rep explosive sets to build strength progressively."
)

fun stringsFor(language: AppLanguage): AppStrings =
    if (language == AppLanguage.ES) SpanishStrings else EnglishStrings

val LocalAppStrings = staticCompositionLocalOf { SpanishStrings }

