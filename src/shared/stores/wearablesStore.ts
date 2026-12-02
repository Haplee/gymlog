import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface WearablesState {
  wearablesSyncOnOpen: boolean;
  setWearablesSyncOnOpen: (enabled: boolean) => void;
}

export const useWearablesStore = create<WearablesState>()(
  persist(
    (set) => ({
      wearablesSyncOnOpen: true,
      setWearablesSyncOnOpen: (wearablesSyncOnOpen) => set({ wearablesSyncOnOpen }),
    }),
    {
      name: 'gymlog-wearables',
    },
  ),
);
