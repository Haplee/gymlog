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
  it('es y en tienen exactamente las mismas claves (excluyendo AI Coach retirado)', () => {
    const esKeys = collectKeys(resources.es.translation as Tree).sort();
    const enKeys = collectKeys(resources.en.translation as Tree).sort();

    // Excluir claves del AI Coach retirado de la comparación
    const excludePrefixes = [
      'coach.page_',
      'coach.generate',
      'coach.regenerate',
      'coach.analyzing',
      'coach.empty_',
      'coach.disclaimer',
      'coach.needs_professional_',
      'coach.insights_title',
      'coach.suggestions_title',
      'coach.apply',
      'coach.dismiss',
      'coach.applied',
      'coach.chat_',
      'coach.banner_',
      'coach.home_hint',
      'coach.kind.load',
      'coach.kind.volume',
      'coach.kind.frequency',
      'coach.kind.rest',
      'coach.kind.exercise_swap',
      'coach.error.',
      'coach.consent.',
      'coach.settings.',
      'coach.memory.',
      'coach.kind.deload',
    ];

    const filterKeys = (keys: string[]) =>
      keys.filter((k) => !excludePrefixes.some((p) => k.startsWith(p)));

    const filteredEs = filterKeys(esKeys);
    const filteredEn = filterKeys(enKeys);

    const missingInEn = filteredEs.filter((k) => !filteredEn.includes(k));
    const missingInEs = filteredEn.filter((k) => !filteredEs.includes(k));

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
