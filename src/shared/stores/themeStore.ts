import { create } from 'zustand';
import { Capacitor } from '@capacitor/core';
import { DEFAULT_ACCENT, getAccentPreset, type AccentId } from '@shared/constants/accents';

/** Tema elegido por el usuario: 'system' sigue al modo claro/oscuro del sistema. */
export type Theme = 'dark' | 'light' | 'system';
export type { AccentId } from '@shared/constants/accents';

/** Fase de entrenamiento actual del mesociclo. */
export type TrainingPhase = 'overload' | 'maintenance' | 'deload';

/** Familia de material con escalera propia en Ajustes. */
export type EquipmentFamilyKey = 'dumbbell' | 'machine';

/** Color de chrome (status bar / theme-color) por tema; coincide con --bg-canvas. */
const THEME_CHROME: Record<'dark' | 'light', string> = {
  dark: '#09090b',
  light: '#f4f5f7',
};

/** Tema efectivo a aplicar: 'system' resuelve contra el modo del sistema. */
export function resolveTheme(theme: Theme, systemDark: boolean): 'dark' | 'light' {
  return theme === 'system' ? (systemDark ? 'dark' : 'light') : theme;
}

/** Evita registrar la escucha del modo del sistema más de una vez por sesión. */
let systemThemeSyncStarted = false;

interface ThemeState {
  theme: Theme;
  systemDark: boolean;
  accentColor: AccentId;
  appIcon: AccentId;
  setTheme: (theme: Theme) => void;
  setSystemDark: (dark: boolean) => void;
  initSystemThemeSync: () => void;
  setAccentColor: (accent: AccentId) => void;
  setAppIcon: (icon: AccentId) => void;
  applyTheme: () => void;
}

export const useThemeStore = create<ThemeState>()((set, get) => ({
  theme: 'dark',
  systemDark: false,
  accentColor: DEFAULT_ACCENT,
  appIcon: DEFAULT_ACCENT,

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

  setAccentColor: (accentColor) => {
    set({ accentColor });
    get().applyTheme();
  },

  setAppIcon: (appIcon) => set({ appIcon }),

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
}));
