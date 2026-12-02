import { create } from 'zustand';
import { persist } from 'zustand/middleware';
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

export type { QuietHours, ReminderTime, ReminderTimes, WeeklyReminderTime };

interface SystemNotificationsState {
  notificationsEnabled: boolean;
  trainingReminders: boolean;
  reminderTimes: ReminderTimes;
  quietHours: QuietHours;
  setNotificationsEnabled: (enabled: boolean) => void;
  setTrainingReminders: (enabled: boolean) => void;
  setRoutineReminderTime: (time: ReminderTime) => void;
  setStreakReminderTime: (time: ReminderTime) => void;
  setSummaryReminderTime: (time: WeeklyReminderTime) => void;
  setQuietHours: (quiet: Partial<QuietHours>) => void;
}

export const useSystemNotificationsStore = create<SystemNotificationsState>()(
  persist(
    (set) => ({
      notificationsEnabled: true,
      trainingReminders: true,
      reminderTimes: DEFAULT_REMINDER_TIMES,
      quietHours: DEFAULT_QUIET_HOURS,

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
    }),
    {
      name: 'gymlog-system-notifications',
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
        if (state.notificationsEnabled) localStorage.removeItem('notif_disabled');
        else localStorage.setItem('notif_disabled', 'true');
      },
    },
  ),
);
