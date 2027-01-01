import js from '@eslint/js';
import globals from 'globals';
import reactHooks from 'eslint-plugin-react-hooks';
import reactRefresh from 'eslint-plugin-react-refresh';
import tseslint from 'typescript-eslint';
import { defineConfig, globalIgnores } from 'eslint/config';
import jsxA11y from 'eslint-plugin-jsx-a11y';
import i18nextPlugin from 'eslint-plugin-i18next';

export default defineConfig([
  globalIgnores([
    'dist',
    'node_modules',
    'coverage',
    '*.config.js',
    'dev-dist',
    'android/app/build',
    'android/app/src/main/assets',
    'graphify-out',
    // App Expo aparte, con su propio package.json y tsconfig: no pertenece a
    // esta configuración (usa `require()` y otros convenciones propias) y sus
    // errores bloqueaban el lint de GymLog.
    'gymlog/**',
    // Entorno de Python del analizador de vídeo: algunas librerías (matplotlib)
    // traen JS propio dentro, y ESLint entraba a lintarlo.
    'tools/**/.venv',
  ]),
  {
    files: ['**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended,
      tseslint.configs.recommended,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
    ],
    plugins: {
      'jsx-a11y': jsxA11y,
      i18next: i18nextPlugin,
    },
    rules: {
      // Accesibilidad
      'jsx-a11y/alt-text': 'error',
      'jsx-a11y/aria-props': 'error',
      'jsx-a11y/aria-proptypes': 'error',
      'jsx-a11y/aria-unsupported-elements': 'error',
      'jsx-a11y/role-has-required-aria-props': 'error',
      'jsx-a11y/interactive-supports-focus': 'error',
      'jsx-a11y/click-events-have-key-events': 'error',
      'jsx-a11y/no-noninteractive-element-interactions': 'error',

      // Console — solo warn/error en producción
      'no-console': ['warn', { allow: ['warn', 'error'] }],

      // TypeScript
      '@typescript-eslint/no-explicit-any': 'error',
      '@typescript-eslint/no-unused-vars': ['error', { argsIgnorePattern: '^_' }],
      '@typescript-eslint/consistent-type-imports': 'error',
      '@typescript-eslint/no-non-null-assertion': 'warn',
    },
    languageOptions: {
      ecmaVersion: 2020,
      globals: globals.browser,
    },
  },
  {
    files: ['src/features/stats/**/*.{ts,tsx}'],
    plugins: {
      i18next: i18nextPlugin,
    },
    rules: {
      'i18next/no-literal-string': 'error',
    },
  },
  {
    files: ['src/features/cardio/**/*.{ts,tsx}'],
    plugins: {
      i18next: i18nextPlugin,
    },
    rules: {
      'i18next/no-literal-string': 'error',
    },
  },
  {
    files: ['src/features/workout/**/*.{ts,tsx}'],
    plugins: {
      i18next: i18nextPlugin,
    },
    rules: {
      'i18next/no-literal-string': 'error',
    },
  },
  {
    files: ['src/features/wearables/**/*.{ts,tsx}'],
    plugins: {
      i18next: i18nextPlugin,
    },
    rules: {
      'i18next/no-literal-string': 'error',
    },
  },
]);
