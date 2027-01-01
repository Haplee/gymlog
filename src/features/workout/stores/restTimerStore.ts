import { create } from 'zustand';
import { persist, createJSONStorage } from 'zustand/middleware';
import { scheduleTimerNotification, cancelTimerNotification } from '@shared/lib/notifications';
import { startAlarm, stopAlarm } from '@shared/lib/alarm';
import { useSettingsStore } from '@shared/stores/settingsStore';

interface RestTimerState {
  endTime: number | null;
  duration: number;
  isRunning: boolean;
  /** La alarma está sonando y espera una acción explícita del usuario. */
  alarmRinging: boolean;
  /** Milisegundos restantes cuando el descanso está en pausa. */
  pausedRemainingMs: number | null;
  /** ID del ejercicio actual para descanso granular. */
  currentExerciseId: string | null;
  /** Índice de la serie actual para descanso por serie. */
  currentSetIndex: number | null;
  start: (seconds: number) => void;
  /** Inicia el timer con descanso granular para un ejercicio/serie específico. */
  startForExercise: (exerciseId: string, setIndex: number) => void;
  stop: () => void;
  extend: (seconds: number) => void;
  /** Pausa el descanso conservando el remanente. */
  pause: () => void;
  /** Reanuda un descanso pausado. */
  resume: () => void;
  /** Salta el descanso sin hacer sonar la alarma. */
  skip: () => void;
  /** El descanso ha llegado a 0: para el timer y arranca la alarma en bucle. */
  complete: () => void;
  /** Silencia la alarma (botón "Detener"). */
  dismissAlarm: () => void;
  remaining: () => number;
}

export const useRestTimerStore = create<RestTimerState>()(
  persist(
    (set, get) => ({
      endTime: null,
      duration: 90,
      isRunning: false,
      alarmRinging: false,
      pausedRemainingMs: null,
      currentExerciseId: null,
      currentSetIndex: null,
      start: (seconds) => {
        // Reiniciar el descanso silencia una alarma previa: si no, seguiría
        // sonando sobre el nuevo temporizador.
        stopAlarm();
        const endTime = Date.now() + seconds * 1000;
        set({
          endTime,
          duration: seconds,
          isRunning: true,
          alarmRinging: false,
          pausedRemainingMs: null,
          currentExerciseId: null,
          currentSetIndex: null,
        });
        // Alarma del sistema: suena aunque la app esté en background
        void scheduleTimerNotification(endTime);
      },
      /** Inicia el timer con descanso granular para un ejercicio/serie específico. */
      startForExercise: (exerciseId: string, setIndex: number) => {
        const settings = useSettingsStore.getState();
        let seconds = settings.restDuration;

        // Si hay descanso por serie para este ejercicio
        if (settings.restBySet[exerciseId]?.[setIndex] != null) {
          seconds = settings.restBySet[exerciseId][setIndex];
        }
        // Si hay descanso por ejercicio
        else if (settings.restByExercise && settings.restDurations[exerciseId] != null) {
          seconds = settings.restDurations[exerciseId];
        }
        // Si es ejercicio compuesto y restByExercise está activo, usar 2x
        else if (settings.restByExercise) {
          // Nota: esto se maneja en WorkoutPage al llamar startForExercise
        }

        stopAlarm();
        const endTime = Date.now() + seconds * 1000;
        set({
          endTime,
          duration: seconds,
          isRunning: true,
          alarmRinging: false,
          pausedRemainingMs: null,
          currentExerciseId: exerciseId,
          currentSetIndex: setIndex,
        });
        void scheduleTimerNotification(endTime);
      },
      stop: () => {
        stopAlarm();
        set({
          endTime: null,
          isRunning: false,
          alarmRinging: false,
          pausedRemainingMs: null,
          currentExerciseId: null,
          currentSetIndex: null,
        });
        void cancelTimerNotification();
      },
      extend: (seconds) => {
        const { endTime, duration, isRunning, pausedRemainingMs } = get();
        const nextDuration = Math.max(1, duration + seconds);

        if (pausedRemainingMs !== null) {
          set({
            duration: nextDuration,
            pausedRemainingMs: Math.max(1000, pausedRemainingMs + seconds * 1000),
          });
          return;
        }

        if (!isRunning || !endTime) return;
        stopAlarm();
        const newEnd = Math.max(Date.now() + 1000, endTime + seconds * 1000);
        set({ endTime: newEnd, duration: nextDuration, alarmRinging: false });
        void scheduleTimerNotification(newEnd);
      },
      pause: () => {
        const { endTime, isRunning, pausedRemainingMs } = get();
        if (!isRunning || !endTime || pausedRemainingMs !== null) return;
        stopAlarm();
        set({
          endTime: null,
          isRunning: false,
          pausedRemainingMs: Math.max(0, endTime - Date.now()),
          alarmRinging: false,
        });
        void cancelTimerNotification();
      },
      resume: () => {
        const { pausedRemainingMs } = get();
        if (pausedRemainingMs === null) return;
        if (pausedRemainingMs <= 0) {
          set({ pausedRemainingMs: null });
          get().complete();
          return;
        }
        stopAlarm();
        const endTime = Date.now() + pausedRemainingMs;
        set({
          endTime,
          isRunning: true,
          pausedRemainingMs: null,
          alarmRinging: false,
        });
        void scheduleTimerNotification(endTime);
      },
      skip: () => {
        get().stop();
      },
      complete: () => {
        if (get().alarmRinging) return;
        set({
          endTime: null,
          isRunning: false,
          alarmRinging: true,
          pausedRemainingMs: null,
        });
        // La notificación nativa ya no hace falta: la app está en foreground y
        // suena la alarma in-app.
        void cancelTimerNotification();
        startAlarm({
          sound: useSettingsStore.getState().sound,
          // Si nadie la para, la alarma se apaga sola: hay que retirar también
          // el aviso a pantalla entera, que si no se queda esperando un toque
          // sobre algo que ya no suena.
          onAutoStop: () => set({ alarmRinging: false }),
        });
      },
      dismissAlarm: () => {
        stopAlarm();
        set({ alarmRinging: false });
        // La notificación nativa es `ongoing`: si llegó a dispararse (app en
        // background), sigue en la bandeja hasta que la retiremos aquí.
        void cancelTimerNotification();
      },
      remaining: () => {
        const { endTime, pausedRemainingMs } = get();
        if (pausedRemainingMs !== null) {
          return Math.max(0, Math.ceil(pausedRemainingMs / 1000));
        }
        if (!endTime) return 0;
        return Math.max(0, Math.ceil((endTime - Date.now()) / 1000));
      },
    }),
    {
      name: 'gymlog-rest-timer',
      version: 2,
      storage: createJSONStorage(() => localStorage),
      partialize: (s) => ({
        endTime: s.endTime,
        duration: s.duration,
        isRunning: s.isRunning,
        pausedRemainingMs: s.pausedRemainingMs,
      }),
      migrate: (persistedState, version) => {
        const saved = persistedState as
          | Partial<{
              endTime: number | null;
              duration: number;
              isRunning: boolean;
              pausedRemainingMs: number | null;
            }>
          | undefined;
        if (!saved) return persistedState;

        const isRunning = saved.isRunning === true;
        return {
          ...saved,
          endTime: isRunning ? (saved.endTime ?? null) : null,
          duration: saved.duration ?? 90,
          isRunning,
          pausedRemainingMs:
            version < 2
              ? null
              : typeof saved.pausedRemainingMs === 'number'
                ? saved.pausedRemainingMs
                : null,
        };
      },
      onRehydrateStorage: () => (state) => {
        // Timer expirado mientras la app estaba cerrada: no rearmar
        // (la notificación del sistema ya avisó en su momento)
        if (state && state.endTime !== null && state.endTime < Date.now()) {
          state.endTime = null;
          state.isRunning = false;
          state.pausedRemainingMs = null;
        }
      },
    },
  ),
);
