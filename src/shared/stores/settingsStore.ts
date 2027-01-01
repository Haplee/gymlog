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
import { resolveTheme } from './themeStore';
import {
  useInAppNotificationsStore,
  type NotificationItem,
  type NotificationType,
} from './inAppNotificationsStore';
import { useThemeStore } from './themeStore';
import { useSystemNotificationsStore } from './notificationsStore';
import { useTrainingStore } from './trainingStore';
import { useEquipmentStore } from './equipmentStore';
import { useUnitsStore } from './unitsStore';
import { useBiometricStore } from './biometricStore';
import { useWearablesStore } from './wearablesStore';

/** Tema elegido por el usuario: 'system' sigue al modo claro/oscuro del sistema. */
export type Theme = 'dark' | 'light' | 'system';

/** Fase de entrenamiento actual del mesociclo. */
export type TrainingPhase = 'overload' | 'maintenance' | 'deload';

/** Familia de material con escalera propia en Ajustes. */
export type EquipmentFamilyKey = 'dumbbell' | 'machine';

/** Color de chrome (status bar / theme-color) por tema; coincide con --bg-canvas. */
const THEME_CHROME: Record<'dark' | 'light', string> = {
  dark: '#09090b',
  light: '#f4f5f7',
};

/** Evita registrar la escucha del modo del sistema más de una vez por sesión. */
let systemThemeSyncStarted = false;

interface SettingsState {
  biometricEnabled: boolean;
  notificationsEnabled: boolean;
  trainingReminders: boolean;
  trainingPhase: TrainingPhase;
  reminderTimes: ReminderTimes;
  quietHours: QuietHours;
  sound: boolean;
  language: string;
  theme: Theme;
  systemDark: boolean;
  unitSystem: 'kg' | 'lb';
  showWarmupSets: boolean;
  restAutoStart: boolean;
  restDuration: number;
  restByExercise: boolean;
  restDurations: Record<string, number>;
  restBySet: Record<string, number[]>;
  autoFillWeights: boolean;
  wearablesSyncOnOpen: boolean;
  keepScreenAwake: boolean;
  guideSeen: boolean;
  accentColor: AccentId;
  appIcon: AccentId;
  availablePlatesKg: number[];
  dumbbellStepKg: number;
  machineStepKg: number;
  dumbbellStepsKg: number[];
  machineStepsKg: number[];
  // In-app notifications (delegated to useInAppNotificationsStore)
  items: NotificationItem[];
  add: (title: string, body: string, options?: { type?: NotificationType; url?: string }) => void;
  markAllRead: () => void;
  markRead: (id: string) => void;
  remove: (id: string) => void;
  clear: () => void;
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
  setSystemDark: (dark: boolean) => void;
  initSystemThemeSync: () => void;
  setUnitSystem: (unit: 'kg' | 'lb') => void;
  setShowWarmupSets: (show: boolean) => void;
  setRestAutoStart: (auto: boolean) => void;
  setRestDuration: (seconds: number) => void;
  setRestByExercise: (enabled: boolean) => void;
  setRestDurationForExercise: (exerciseId: string, seconds: number) => void;
  removeRestDurationForExercise: (exerciseId: string) => void;
  setRestBySetForExercise: (exerciseId: string, secondsArray: number[]) => void;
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
  addEquipmentStep: (family: EquipmentFamilyKey, stepKg: number) => void;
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

      setNotificationsEnabled: (notificationsEnabled) => {
        set({ notificationsEnabled });
        if (notificationsEnabled) localStorage.removeItem('notif_disabled');
        else localStorage.setItem('notif_disabled', 'true');
      },

      setTrainingReminders: (trainingReminders) => set({ trainingReminders }),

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
          void getSystemDark().then((dark) => setSystemDark(dark));
          onSystemDarkChange((dark) => setSystemDark(dark));
        });
      },

      setUnitSystem: (unitSystem) => set({ unitSystem }),
      setShowWarmupSets: (showWarmupSets) => set({ showWarmupSets }),
      setRestAutoStart: (restAutoStart) => set({ restAutoStart }),
      setRestDuration: (restDuration) => set({ restDuration }),
      setRestByExercise: (restByExercise) => set({ restByExercise }),
      setRestDurationForExercise: (exerciseId: string, seconds: number) =>
        set((state) => ({
          restDurations: { ...state.restDurations, [exerciseId]: seconds },
        })),
      removeRestDurationForExercise: (exerciseId: string) =>
        set((state) => {
          const next = { ...state.restDurations };
          delete next[exerciseId];
          return { restDurations: next };
        }),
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

      setAppIcon: (appIcon) => set({ appIcon }),

      setAvailablePlatesKg: (plates) =>
        set({ availablePlatesKg: [...new Set(plates)].sort((a, b) => b - a) }),

      setDumbbellStepKg: (step) => {
        if (Number.isFinite(step) && step > 0) set({ dumbbellStepKg: step });
      },
      setMachineStepKg: (step) => {
        if (Number.isFinite(step) && step > 0) set({ machineStepKg: step });
      },

      addEquipmentStep: (family, stepKg) => {
        if (!Number.isFinite(stepKg) || stepKg <= 0) return;
        const key = family === 'dumbbell' ? 'dumbbellStepsKg' : 'machineStepsKg';
        set({ [key]: normalizeSteps([...get()[key], stepKg]) });
      },
      removeEquipmentStep: (family, stepKg) => {
        const key = family === 'dumbbell' ? 'dumbbellStepsKg' : 'machineStepsKg';
        set({ [key]: get()[key].filter((s) => s !== stepKg) });
      },

      // In-app notifications - delegated to useInAppNotificationsStore
      get items() {
        return useInAppNotificationsStore.getState().items;
      },
      add: (title, body, options) =>
        useInAppNotificationsStore.getState().add(title, body, options),
      markAllRead: () => useInAppNotificationsStore.getState().markAllRead(),
      markRead: (id) => useInAppNotificationsStore.getState().markRead(id),
      remove: (id) => useInAppNotificationsStore.getState().remove(id),
      clear: () => useInAppNotificationsStore.getState().clear(),

      applyTheme: () => {
        const { theme, systemDark, accentColor } = get();
        const resolved = resolveTheme(theme, systemDark);
        const root = document.documentElement;
        root.classList.remove('light', 'dark');
        root.classList.add(resolved);

        const accent = getAccentPreset(accentColor)[resolved];
        root.style.setProperty('--accent', accent.primary);
        root.style.setProperty('--accent-strong', accent.dim);
        root.style.setProperty('--accent-dim', accent.dim);
        root.style.setProperty('--accent-subtle', `rgb(${accent.rgb} / 0.12)`);
        root.style.setProperty('--accent-border', `rgb(${accent.rgb} / 0.4)`);
        root.style.setProperty('--accent-on', accent.fg);
        root.style.setProperty('--interactive-primary', accent.primary);
        root.style.setProperty('--interactive-primary-dim', accent.dim);
        root.style.setProperty('--interactive-primary-fg', accent.fg);
        root.style.setProperty('--accent-rgb', accent.rgb);

        const chrome = THEME_CHROME[resolved];
        document.querySelector('meta[name="theme-color"]')?.setAttribute('content', chrome);
        document.body.style.backgroundColor = chrome;

        if (Capacitor.isNativePlatform()) {
          void import('../lib/systemTheme').then(({ syncNativeTheme }) => {
            syncNativeTheme(theme, chrome);
          });
        }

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
      onRehydrateStorage: () => (state) => {
        if (!state) return;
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
        state.dumbbellStepsKg = normalizeSteps(state.dumbbellStepsKg);
        state.machineStepsKg = normalizeSteps(state.machineStepsKg);
        if (state.notificationsEnabled) localStorage.removeItem('notif_disabled');
        else localStorage.setItem('notif_disabled', 'true');
      },
    },
  ),
);

// Export individual stores for direct access (new code should use these)
export {
  useThemeStore,
  useSystemNotificationsStore,
  useInAppNotificationsStore,
  useTrainingStore,
  useEquipmentStore,
  useUnitsStore,
  useBiometricStore,
  useWearablesStore,
};

// Re-export types and utilities from inAppNotificationsStore
export type { NotificationItem, NotificationType } from './inAppNotificationsStore';
export { selectUnreadCount, migrateNotifications } from './inAppNotificationsStore';
export { resolveTheme } from './themeStore';
