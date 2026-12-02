import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import { DEFAULT_PLATES_KG } from '@shared/lib/plates';
import {
  DEFAULT_DUMBBELL_STEP_KG,
  DEFAULT_MACHINE_STEP_KG,
  normalizeSteps,
  STARTER_DUMBBELL_STEPS_KG,
  STARTER_MACHINE_STEPS_KG,
} from '@shared/lib/loadStep';

/** Familia de material con escalera propia en Ajustes. */
export type EquipmentFamilyKey = 'dumbbell' | 'machine';

interface EquipmentState {
  availablePlatesKg: number[];
  dumbbellStepKg: number;
  machineStepKg: number;
  dumbbellStepsKg: number[];
  machineStepsKg: number[];
  setAvailablePlatesKg: (plates: number[]) => void;
  setDumbbellStepKg: (step: number) => void;
  setMachineStepKg: (step: number) => void;
  addEquipmentStep: (family: EquipmentFamilyKey, stepKg: number) => void;
  removeEquipmentStep: (family: EquipmentFamilyKey, stepKg: number) => void;
}

export const useEquipmentStore = create<EquipmentState>()(
  persist(
    (set, get) => ({
      availablePlatesKg: [...DEFAULT_PLATES_KG],
      dumbbellStepKg: DEFAULT_DUMBBELL_STEP_KG,
      machineStepKg: DEFAULT_MACHINE_STEP_KG,
      dumbbellStepsKg: [...STARTER_DUMBBELL_STEPS_KG],
      machineStepsKg: [...STARTER_MACHINE_STEPS_KG],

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
    }),
    {
      name: 'gymlog-equipment',
      onRehydrateStorage: () => (state) => {
        if (!state) return;
        state.dumbbellStepsKg = normalizeSteps(state.dumbbellStepsKg);
        state.machineStepsKg = normalizeSteps(state.machineStepsKg);
      },
    },
  ),
);
