import { describe, it, expect } from 'vitest';
import { resources } from '../i18n';

type Tree = { [key: string]: string | string[] | Tree };

const workout = (lng: 'es' | 'en') => (resources[lng].translation as Tree).workout as Tree;

// Las listas (t(..., { returnObjects: true })) son hojas: comparamos la clave y
// su longitud, no cada índice, para que el fallo señale la lista y no 4 índices.
function collectKeys(obj: Tree, prefix = ''): string[] {
  return Object.entries(obj).flatMap(([k, v]) => {
    const path = prefix ? `${prefix}.${k}` : k;
    if (Array.isArray(v)) return [`${path}[${v.length}]`];
    return typeof v === 'object' && v !== null ? collectKeys(v, path) : [path];
  });
}

describe('paridad de claves i18n es/en', () => {
  it('es y en tienen exactamente las mismas claves', () => {
    const esKeys = collectKeys(resources.es.translation as Tree).sort();
    const enKeys = collectKeys(resources.en.translation as Tree).sort();

    const missingInEn = esKeys.filter((k) => !enKeys.includes(k));
    const missingInEs = enKeys.filter((k) => !esKeys.includes(k));

    expect(missingInEn, `Claves sin traducir a en: ${missingInEn.join(', ')}`).toEqual([]);
    expect(missingInEs, `Claves sin traducir a es: ${missingInEs.join(', ')}`).toEqual([]);
  });
});

describe('claves de workout usadas por WorkoutSetList', () => {
  it.each([
    ['session_remove_set', 'es', 'Quitar la serie {{n}}'],
    ['session_remove_set', 'en', 'Remove set {{n}}'],
    ['set_completed', 'es', 'Serie completada'],
    ['set_completed', 'en', 'Set completed'],
    ['rir_label', 'es', 'Repeticiones en reserva (RIR)'],
    ['rir_label', 'en', 'Reps in reserve (RIR)'],
    ['rir_option', 'es', 'RIR {{value}}'],
    ['rir_option', 'en', 'RIR {{value}}'],
  ] as const)('workout.%s existe en %s con el texto esperado', (key, lng, expected) => {
    expect(workout(lng)[key]).toBe(expected);
  });
});

describe('claves de workout usadas por EmptyWorkoutState', () => {
  it.each([
    [
      'home_no_routine_hint',
      'es',
      'Elige un entrenamiento libre o asigna una rutina para empezar.',
    ],
    ['home_no_routine_hint', 'en', 'Start a free workout or assign a routine to begin.'],
  ] as const)('workout.%s existe en %s con el texto esperado', (key, lng, expected) => {
    expect(workout(lng)[key]).toBe(expected);
  });
});
