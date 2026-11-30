import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import { Capacitor } from '@capacitor/core';
import { DEFAULT_ACCENT, getAccentPreset, type AccentId } from '@shared/constants/accents';
import { DEFAULT_PLATES_KG } from '@shared/lib/plates';
import {
  DEFAULT_DUMBBELL_STEP_KG,
  DEFAULT_MACHINE_STEP_KG,
  normalizeSteps,
  STARTER_DUMBBELL_STEPS_KG,
  STARTER_MACHINE_STEPS_KG,
} from '@shared/lib/loadStep';
import {
  DEFAULT_QUIET_HOURS,
  DEFAULT_REMINDER_TIMES,
  normalizeTime,
  normalizeWeekly,
  type QuietHours,
  type ReminderTime,
  type ReminderTimes,
  type WeeklyReminderTime,
} from '@shared/lib/reminderTimes';

/** Tema elegido por el usuario: 'system' sigue al modo claro/oscuro del sistema. */
export type Theme = 'dark' | 'light' | 'system';

/** Fase de entrenamiento actual del mesociclo. */
export type TrainingPhase = 'overload' | 'maintenance' | 'deload';

/** Familia de material con escalera propia en Ajustes. */
export type EquipmentFamilyKey = 'dumbbell' | 'machine';

/** Color de chrome (status bar / theme-color) por tema; coincide con --bg-canvas. */ const THEME_CHROME: Record<
  'dark' | 'light',
  string
> = {
  dark: '#0a0a0b',
  light: '#e9ebe8',
};

/** Tema efectivo a aplicar: 'system' resuelve contra el modo del sistema. */
export function resolveTheme(theme: Theme, systemDark: boolean): 'dark' | 'light' {
  return theme === 'system' ? (systemDark ? 'dark' : 'light') : theme;
}

/** Evita registrar la escucha del modo del sistema más de una vez por sesión. */
let systemThemeSyncStarted = false;

interface SettingsState {
  biometricEnabled: boolean;
  notificationsEnabled: boolean;
  trainingReminders: boolean;
  /** Fase actual del mesociclo: 'overload' (Superación), 'maintenance' (Mantenimiento), 'deload' (Descarga). */
  trainingPhase: TrainingPhase;
  /**
   * A qué hora suena cada aviso recurrente. Antes eran constantes de módulo en
   * notifications.ts; ahora las elige el usuario y `reconcileReminders` las
   * lleva al sistema operativo.
   */
  reminderTimes: ReminderTimes;
  /** Rango en el que no se emite ningún aviso (puede cruzar la medianoche). */
  quietHours: QuietHours;
  sound: boolean;
  language: string;
  theme: Theme;
  /** Modo oscuro del sistema (solo relevante cuando theme === 'system'). */
  systemDark: boolean;
  unitSystem: 'kg' | 'lb';
  showWarmupSets: boolean;
  restAutoStart: boolean;
  restDuration: number;
  restByExercise: boolean;
  /** Tiempos de descanso por ejercicio (clave: exerciseId, valor: segundos). */
  restDurations: Record<string, number>;
  /** Tiempos de descanso por serie por ejercicio (clave: exerciseId, valor: array de segundos por serie). */
  restBySet: Record<string, number[]>;
  /** Precargar el peso de la última sesión al empezar una rutina. */
  autoFillWeights: boolean;
  wearablesSyncOnOpen: boolean;
  /**
   * Mantener la pantalla encendida mientras hay un entrenamiento en curso.
   *
   * Por defecto activo: entre serie y serie el móvil se bloquea y hay que
   * desbloquearlo y buscar por dónde ibas, que es justo la fricción que hace
   * que la gente deje de registrar las series.
   */
  keepScreenAwake: boolean;
  /** La guía de uso solo se abre sola la primera vez; luego se entra desde Ajustes. */
  guideSeen: boolean;
  /** Color de acento elegido por el usuario (Ajustes → Preferencias). */
  accentColor: AccentId;
  /**
   * Icono del lanzador. Va aparte del acento a propósito: cambiarlo saca el
   * icono de la pantalla de inicio, así que no puede ser un efecto colateral
   * de probar colores.
   */
  appIcon: AccentId;
  /**
   * Discos que hay en el gimnasio del usuario, en kg. La calculadora sin esto
   * asume el juego olímpico estándar y propone discos que no existen en su sala.
   */
  availablePlatesKg: number[];
  /**
   * Salto entre las mancuernas del gimnasio, en kg. Los discos no lo describen:
   * una sala con discos de 1,25 puede tener mancuernas de dos en dos.
   *
   * Se conserva como respaldo de los ajustes guardados antes de que existiera la
   * tabla de escalones; con tabla llena manda la tabla.
   */
  dumbbellStepKg: number;
  /** Salto entre las placas de las máquinas, en kg. Respaldo, igual que el anterior. */
  machineStepKg: number;
  /**
   * Escalera real de mancuernas de la sala, en kg.
   *
   * Vacía por defecto: sin tabla, la progresión se queda como estaba. Es
   * deliberado — no se le inventa a nadie el material de su gimnasio.
   */
  dumbbellStepsKg: number[];
  /** Escalera real de placas de máquina, en kg. Vacía por defecto. */
  machineStepsKg: number[];
  setBiometricEnabled: (enabled: boolean) => void;
  setNotificationsEnabled: (enabled: boolean) => void;
  setTrainingReminders: (enabled: boolean) => void;
  setRoutineReminderTime: (time: ReminderTime) => void;
  setStreakReminderTime: (time: ReminderTime) => void;
  setSummaryReminderTime: (time: WeeklyReminderTime) => void;
  setQuietHours: (quiet: Partial<QuietHours>) => void;
  setSound: (sound: boolean) => void;
  setLanguage: (lang: string) => void;
  setTheme: (theme: Theme) => void;
  /** Actualiza el modo oscuro del sistema detectado (usado por theme 'system'). */
  setSystemDark: (dark: boolean) => void;
  /** Arranca la escucha del modo del sistema y lo sincroniza una vez. */
  initSystemThemeSync: () => void;
  setUnitSystem: (unit: 'kg' | 'lb') => void;
  setShowWarmupSets: (show: boolean) => void;
  setRestAutoStart: (auto: boolean) => void;
  setRestDuration: (seconds: number) => void;
  setRestByExercise: (enabled: boolean) => void;
  setAutoFillWeights: (enabled: boolean) => void;
  setWearablesSyncOnOpen: (enabled: boolean) => void;
  setKeepScreenAwake: (enabled: boolean) => void;
  setGuideSeen: (seen: boolean) => void;
  setAccentColor: (accent: AccentId) => void;
  setAppIcon: (icon: AccentId) => void;
  setTrainingPhase: (phase: TrainingPhase) => void;
  setAvailablePlatesKg: (plates: number[]) => void;
  setDumbbellStepKg: (step: number) => void;
  setMachineStepKg: (step: number) => void;
  /** Añade un peldaño a la escalera real de la familia. */
  addEquipmentStep: (family: EquipmentFamilyKey, stepKg: number) => void;
  /** Quita un peldaño de la escalera real de la familia. */
  removeEquipmentStep: (family: EquipmentFamilyKey, stepKg: number) => void;
  applyTheme: () => void;
}

export const useSettingsStore = create<SettingsState>()(
  persist(
    (set, get) => ({
      biometricEnabled: false,
      notificationsEnabled: true,
      trainingReminders: true,
      reminderTimes: DEFAULT_REMINDER_TIMES,
      quietHours: DEFAULT_QUIET_HOURS,
      sound: true,
      language: 'es',
      theme: 'dark',
      systemDark: false,
      unitSystem: 'kg',
      showWarmupSets: true,
      restAutoStart: false,
      restDuration: 90,
      restByExercise: true,
      restDurations: {},
      restBySet: {},
      autoFillWeights: true,
      wearablesSyncOnOpen: true,
      keepScreenAwake: true,
      guideSeen: false,
      trainingPhase: 'overload',
      accentColor: DEFAULT_ACCENT,
      appIcon: DEFAULT_ACCENT,
      availablePlatesKg: [...DEFAULT_PLATES_KG],
      dumbbellStepKg: DEFAULT_DUMBBELL_STEP_KG,
      machineStepKg: DEFAULT_MACHINE_STEP_KG,
      dumbbellStepsKg: [...STARTER_DUMBBELL_STEPS_KG],
      machineStepsKg: [...STARTER_MACHINE_STEPS_KG],

      setBiometricEnabled: (biometricEnabled) => set({ biometricEnabled }),

      // Espeja el flag en localStorage('notif_disabled') para que las utilidades
      // de notifications.ts (isNotificationsDisabled) lean el valor correcto sin
      // depender del store. Fuente de verdad cliente: este store persistido.
      setNotificationsEnabled: (notificationsEnabled) => {
        set({ notificationsEnabled });
        if (notificationsEnabled) localStorage.removeItem('notif_disabled');
        else localStorage.setItem('notif_disabled', 'true');
      },

      setTrainingReminders: (trainingReminders) => set({ trainingReminders }),

      // Las horas se normalizan al entrar, no al usarse: así lo que queda
      // persistido siempre es válido y quien lo lee (notifications.ts) no tiene
      // que defenderse de un 25:70 escrito por una versión anterior.
      setRoutineReminderTime: (time) =>
        set((state) => ({
          reminderTimes: {
            ...state.reminderTimes,
            routine: normalizeTime(time, DEFAULT_REMINDER_TIMES.routine),
          },
        })),

      setStreakReminderTime: (time) =>
        set((state) => ({
          reminderTimes: {
            ...state.reminderTimes,
            streak: normalizeTime(time, DEFAULT_REMINDER_TIMES.streak),
          },
        })),

      setSummaryReminderTime: (time) =>
        set((state) => ({
          reminderTimes: {
            ...state.reminderTimes,
            summary: normalizeWeekly(time, DEFAULT_REMINDER_TIMES.summary),
          },
        })),

      setQuietHours: (quiet) =>
        set((state) => {
          const merged = { ...state.quietHours, ...quiet };
          return {
            quietHours: {
              enabled: merged.enabled,
              start: normalizeTime(merged.start, DEFAULT_QUIET_HOURS.start),
              end: normalizeTime(merged.end, DEFAULT_QUIET_HOURS.end),
            },
          };
        }),

      setSound: (sound) => set({ sound }),

      setLanguage: (language) => {
        set({ language });
        import('../lib/i18n').then((m) => m.default.changeLanguage(language));
      },

      setTheme: (theme) => {
        set({ theme });
        get().applyTheme();
        if (theme === 'system') get().initSystemThemeSync();
      },

      setSystemDark: (systemDark) => {
        set({ systemDark });
        if (get().theme === 'system') get().applyTheme();
      },

      initSystemThemeSync: () => {
        if (systemThemeSyncStarted) return;
        systemThemeSyncStarted = true;

        const { setSystemDark } = get();
        import('../lib/systemTheme').then(({ getSystemDark, onSystemDarkChange }) => {
          // Valor inicial (evita un arranque con el tema equivocado si el
          // usuario eligió «Sistema» y el modo real es distinto del por defecto).
          void getSystemDark().then((dark) => setSystemDark(dark));

          // Cambios posteriores del sistema (cambio de modo claro/oscuro).
          onSystemDarkChange((dark) => setSystemDark(dark));
        });
      },

      setUnitSystem: (unitSystem) => set({ unitSystem }),
      setShowWarmupSets: (showWarmupSets) => set({ showWarmupSets }),
      setRestAutoStart: (restAutoStart) => set({ restAutoStart }),
      setRestDuration: (restDuration) => set({ restDuration }),
      setRestByExercise: (restByExercise) => set({ restByExercise }),
      /** Establece el descanso para un ejercicio específico (en segundos). */
      setRestDurationForExercise: (exerciseId: string, seconds: number) =>
        set((state) => ({
          restDurations: { ...state.restDurations, [exerciseId]: seconds },
        })),
      /** Elimina el descanso personalizado de un ejercicio, volviendo al global. */
      removeRestDurationForExercise: (exerciseId: string) =>
        set((state) => {
          const next = { ...state.restDurations };
          delete next[exerciseId];
          return { restDurations: next };
        }),
      /** Establece los tiempos de descanso por serie para un ejercicio. */
      setRestBySetForExercise: (exerciseId: string, secondsArray: number[]) =>
        set((state) => ({
          restBySet: { ...state.restBySet, [exerciseId]: secondsArray },
        })),
      setAutoFillWeights: (autoFillWeights) => set({ autoFillWeights }),
      setWearablesSyncOnOpen: (wearablesSyncOnOpen) => set({ wearablesSyncOnOpen }),
      setKeepScreenAwake: (keepScreenAwake) => set({ keepScreenAwake }),
      setGuideSeen: (guideSeen) => set({ guideSeen }),

      setTrainingPhase: (trainingPhase) => set({ trainingPhase }),

      setAccentColor: (accentColor) => {
        set({ accentColor });
        get().applyTheme();
      },

      // El cambio nativo lo dispara la pantalla de Ajustes, que es quien puede
      // avisar del efecto en la pantalla de inicio y mostrar el error si falla.
      setAppIcon: (appIcon) => set({ appIcon }),
      // Ordenados de mayor a menor y sin duplicados: la calculadora los recorre
      // en ese orden y así no depende de cómo los haya ido tocando el usuario.
      setAvailablePlatesKg: (plates) =>
        set({ availablePlatesKg: [...new Set(plates)].sort((a, b) => b - a) }),

      // Un escalón de 0 o negativo dejaría la progresión sin salto montable y
      // el motor devolvería siempre «por carga no toca». Se ignora en vez de
      // guardarlo: es un valor que no significa nada.
      setDumbbellStepKg: (step) => {
        if (Number.isFinite(step) && step > 0) set({ dumbbellStepKg: step });
      },
      setMachineStepKg: (step) => {
        if (Number.isFinite(step) && step > 0) set({ machineStepKg: step });
      },

      // La tabla se guarda saneada: ordenada, sin repetidos y sin pesos que no
      // signifiquen nada. Así lo que se pinta en Ajustes es exactamente lo que
      // va a recorrer el motor de progresión.
      addEquipmentStep: (family, stepKg) => {
        if (!Number.isFinite(stepKg) || stepKg <= 0) return;
        const key = family === 'dumbbell' ? 'dumbbellStepsKg' : 'machineStepsKg';
        set({ [key]: normalizeSteps([...get()[key], stepKg]) });
      },
      removeEquipmentStep: (family, stepKg) => {
        const key = family === 'dumbbell' ? 'dumbbellStepsKg' : 'machineStepsKg';
        set({ [key]: get()[key].filter((s) => s !== stepKg) });
      },

      applyTheme: () => {
        const { theme, systemDark, accentColor } = get();
        const resolved = resolveTheme(theme, systemDark);
        const root = document.documentElement;
        root.classList.remove('light', 'dark');
        root.classList.add(resolved);

        // El acento elegido se inyecta como estilo inline en :root, que gana a
        // los valores de tokens.css en ambos temas. Cada preset trae su pareja
        // oscuro/claro porque en claro el acento también se usa como texto y
        // tiene que ser oscuro para cumplir el contraste AA sobre blanco.
        const accent = getAccentPreset(accentColor)[resolved];
        root.style.setProperty('--interactive-primary', accent.primary);
        root.style.setProperty('--interactive-primary-dim', accent.dim);
        root.style.setProperty('--interactive-primary-fg', accent.fg);
        root.style.setProperty('--accent-rgb', accent.rgb);

        // Sincroniza el chrome del navegador/PWA con el tema activo
        const chrome = THEME_CHROME[resolved];
        document.querySelector('meta[name="theme-color"]')?.setAttribute('content', chrome);
        // El <body> tiene un fondo #0a0a0b inline en index.html que no adapta;
        // forzarlo aquí evita franjas oscuras en las safe-area en modo claro.
        document.body.style.backgroundColor = chrome;

        // Capa nativa (Android): fondo de la ventana + preferencia persistida
        // para que el splash del próximo arranque salga con el tema correcto.
        if (Capacitor.isNativePlatform()) {
          void import('../lib/systemTheme').then(({ syncNativeTheme }) => {
            syncNativeTheme(theme, chrome);
          });
        }

        // Status bar nativa (Capacitor): texto oscuro en tema claro, claro en oscuro
        if (Capacitor.isNativePlatform()) {
          void import('@capacitor/status-bar')
            .then(({ StatusBar, Style }) => {
              void StatusBar.setStyle({ style: resolved === 'light' ? Style.Light : Style.Dark });
              void StatusBar.setBackgroundColor({ color: chrome });
            })
            .catch(() => {
              /* status-bar no disponible — ignorar en web/iOS sin plugin */
            });
        }
      },
    }),
    {
      name: 'gymlog-settings',
      // Al rehidratar, espeja el flag persistido en localStorage('notif_disabled')
      // para que notifications.ts vea el estado correcto desde el primer arranque,
      // antes de que la sincronización con la DB termine.
      onRehydrateStorage: () => (state) => {
        if (!state) return;
        // Un estado guardado por una versión anterior no trae estas claves, y
        // el merge de `persist` es superficial: sin esto quedarían `undefined`
        // y la programación de avisos fallaría al leer `.hour`.
        state.reminderTimes = {
          routine: normalizeTime(state.reminderTimes?.routine, DEFAULT_REMINDER_TIMES.routine),
          streak: normalizeTime(state.reminderTimes?.streak, DEFAULT_REMINDER_TIMES.streak),
          summary: normalizeWeekly(state.reminderTimes?.summary, DEFAULT_REMINDER_TIMES.summary),
        };
        state.quietHours = {
          enabled: state.quietHours?.enabled ?? DEFAULT_QUIET_HOURS.enabled,
          start: normalizeTime(state.quietHours?.start, DEFAULT_QUIET_HOURS.start),
          end: normalizeTime(state.quietHours?.end, DEFAULT_QUIET_HOURS.end),
        };
        // Las tablas de escalones también pueden venir de una versión anterior
        // sin la clave, y el motor las recorre: saneadas aquí, nunca llega una
        // tabla con basura a la progresión.
        state.dumbbellStepsKg = normalizeSteps(state.dumbbellStepsKg);
        state.machineStepsKg = normalizeSteps(state.machineStepsKg);
        if (state.notificationsEnabled) localStorage.removeItem('notif_disabled');
        else localStorage.setItem('notif_disabled', 'true');
      },
    },
  ),
);
