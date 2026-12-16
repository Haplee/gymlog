import { describe, expect, it } from 'vitest';
import { MUSCLE_GROUPS } from '@shared/constants/muscleGroups';
import { canonicalMuscleGroup } from '../muscleGroup';

describe('canonicalMuscleGroup', () => {
  it('deja intactos los grupos del catálogo (comparando sin acentos ni mayúsculas)', () => {
    for (const group of MUSCLE_GROUPS) {
      expect(canonicalMuscleGroup(group)).toBe(group);
    }
    expect(canonicalMuscleGroup('gluteo')).toBe('Glúteo');
    expect(canonicalMuscleGroup('BÍCEPS')).toBe('Bíceps');
    expect(canonicalMuscleGroup('  Pecho  ')).toBe('Pecho');
  });

  it('reduce compuestos que empiezan por un grupo conocido', () => {
    expect(canonicalMuscleGroup('Espalda / Potencia tracción')).toBe('Espalda');
    expect(canonicalMuscleGroup('Espalda (Dorsal / Romboides)')).toBe('Espalda');
    expect(canonicalMuscleGroup('Pierna / Cuádriceps')).toBe('Pierna');
    expect(canonicalMuscleGroup('Pecho (Pectoral mayor)')).toBe('Pecho');
    expect(canonicalMuscleGroup('Glúteo / Isquios')).toBe('Glúteo');
    expect(canonicalMuscleGroup('Bíceps / Antebrazo')).toBe('Bíceps');
  });

  it('reconoce alias anatómicos como primer término', () => {
    expect(canonicalMuscleGroup('Dorsal / Romboides')).toBe('Espalda');
    expect(canonicalMuscleGroup('Lats')).toBe('Espalda');
    expect(canonicalMuscleGroup('Cuádriceps')).toBe('Pierna');
    expect(canonicalMuscleGroup('Isquiotibiales')).toBe('Pierna');
    expect(canonicalMuscleGroup('Deltoides')).toBe('Hombro');
    expect(canonicalMuscleGroup('Antebrazos')).toBe('Antebrazo');
    expect(canonicalMuscleGroup('Abdominales')).toBe('Core');
    expect(canonicalMuscleGroup('HIIT')).toBe('Cardio');
  });

  it('encuentra el alias aunque no sea el primer término', () => {
    expect(canonicalMuscleGroup('Torso / Pecho')).toBe('Pecho');
    expect(canonicalMuscleGroup('Tren inferior (Glúteo)')).toBe('Glúteo');
  });

  it('conserva «Brazos» como grupo propio, no como alias de bíceps', () => {
    expect(canonicalMuscleGroup('Brazos')).toBe('Brazos');
    expect(canonicalMuscleGroup('brazos')).toBe('Brazos');
    expect(canonicalMuscleGroup('Brazo')).toBe('Brazos');
    expect(canonicalMuscleGroup('Torso / Brazos')).toBe('Brazos');
  });

  it('cae al grupo neutro ante un valor ambiguo o desconocido', () => {
    expect(canonicalMuscleGroup('Potencia tracción')).toBe('Otro');
    expect(canonicalMuscleGroup('mi grupo raro')).toBe('Otro');
  });

  it('sin valor devuelve el grupo neutro', () => {
    expect(canonicalMuscleGroup(null)).toBe('Otro');
    expect(canonicalMuscleGroup(undefined)).toBe('Otro');
    expect(canonicalMuscleGroup('')).toBe('Otro');
    expect(canonicalMuscleGroup('   ')).toBe('Otro');
  });
});
