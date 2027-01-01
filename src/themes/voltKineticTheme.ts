import { defineTheme } from '@astryxdesign/core/theme';
import { neutralTheme } from '@astryxdesign/theme-neutral/built';

/**
 * Tema Volt Kinetic para @astryxdesign/core.
 * Extiende neutralTheme con la paleta OLED + Volt (#d4ff00 / #4a6600).
 */
export const voltKineticTheme = defineTheme({
  name: 'volt-kinetic',
  extends: neutralTheme,
  tokens: {
    '--color-background-body': ['#e8ebef', '#09090b'],
    '--color-background-surface': ['#ffffff', '#1b1b22'],
    '--color-accent': ['#4a6600', '#d4ff00'],
  },
});
