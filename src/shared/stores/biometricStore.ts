import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface BiometricState {
  biometricEnabled: boolean;
  guideSeen: boolean;
  setBiometricEnabled: (enabled: boolean) => void;
  setGuideSeen: (seen: boolean) => void;
}

export const useBiometricStore = create<BiometricState>()(
  persist(
    (set) => ({
      biometricEnabled: false,
      guideSeen: false,

      setBiometricEnabled: (biometricEnabled) => set({ biometricEnabled }),
      setGuideSeen: (guideSeen) => set({ guideSeen }),
    }),
    {
      name: 'gymlog-biometric',
    },
  ),
);
