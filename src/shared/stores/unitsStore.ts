import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface UnitsState {
  unitSystem: 'kg' | 'lb';
  language: string;
  setUnitSystem: (unit: 'kg' | 'lb') => void;
  setLanguage: (lang: string) => void;
}

export const useUnitsStore = create<UnitsState>()(
  persist(
    (set) => ({
      unitSystem: 'kg',
      language: 'es',

      setUnitSystem: (unitSystem) => set({ unitSystem }),

      setLanguage: (language) => {
        set({ language });
        import('../lib/i18n').then((m) => m.default.changeLanguage(language));
      },
    }),
    {
      name: 'gymlog-units',
    },
  ),
);
