import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import type { TrainingPhase } from './settingsStore';

/** Fase de entrenamiento actual del mesociclo. */
export type { TrainingPhase };

interface TrainingState {
  trainingPhase: TrainingPhase;
  showWarmupSets: boolean;
  restAutoStart: boolean;
  restDuration: number;
  restByExercise: boolean;
  restDurations: Record<string, number>;
  restBySet: Record<string, number[]>;
  autoFillWeights: boolean;
  keepScreenAwake: boolean;
  sound: boolean;
  setTrainingPhase: (phase: TrainingPhase) => void;
  setShowWarmupSets: (show: boolean) => void;
  setRestAutoStart: (auto: boolean) => void;
  setRestDuration: (seconds: number) => void;
  setRestByExercise: (enabled: boolean) => void;
  setRestDurationForExercise: (exerciseId: string, seconds: number) => void;
  removeRestDurationForExercise: (exerciseId: string) => void;
  setRestBySetForExercise: (exerciseId: string, secondsArray: number[]) => void;
  setAutoFillWeights: (enabled: boolean) => void;
  setKeepScreenAwake: (enabled: boolean) => void;
  setSound: (sound: boolean) => void;
}

export const useTrainingStore = create<TrainingState>()(
  persist(
    (set) => ({
      trainingPhase: 'overload',
      showWarmupSets: true,
      restAutoStart: false,
      restDuration: 90,
      restByExercise: true,
      restDurations: {},
      restBySet: {},
      autoFillWeights: true,
      keepScreenAwake: true,
      sound: true,

      setTrainingPhase: (trainingPhase) => set({ trainingPhase }),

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
      setKeepScreenAwake: (keepScreenAwake) => set({ keepScreenAwake }),
      setSound: (sound) => set({ sound }),
    }),
    {
      name: 'gymlog-training',
    },
  ),
);
