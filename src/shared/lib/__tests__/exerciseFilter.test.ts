import { describe, it, expect } from 'vitest';
import {
  exerciseMatchesQuery,
  filterExercisesByQuery,
  normalizeSearchText,
  scoreExerciseMatch,
} from '../exerciseFilter';

describe('normalizeSearchText', () => {
  it('quita mayúsculas, diacríticos y espacios repetidos', () => {
    expect(normalizeSearchText('  Press   BANCA ')).toBe('press banca');
    expect(normalizeSearchText('Miércoles')).toBe('miercoles');
  });
});

describe('exerciseMatchesQuery', () => {
  const pressBanca = {
    name: 'Press banca',
    muscle_group: 'Pecho',
    muscle_detail: 'Barra horizontal',
  };

  it('con texto vacío no filtra nada', () => {
    expect(exerciseMatchesQuery(pressBanca, '')).toBe(true);
    expect(exerciseMatchesQuery(pressBanca, '   ')).toBe(true);
  });

  it('encuentra por nombre', () => {
    expect(exerciseMatchesQuery(pressBanca, 'banca')).toBe(true);
  });

  it('encuentra por alias', () => {
    expect(exerciseMatchesQuery({ ...pressBanca, aliases: ['Press militar'] }, 'militar')).toBe(
      true,
    );
  });

  it('encuentra por grupo muscular', () => {
    expect(exerciseMatchesQuery(pressBanca, 'pecho')).toBe(true);
  });

  it('encuentra por detalle muscular', () => {
    expect(exerciseMatchesQuery(pressBanca, 'horizontal')).toBe(true);
  });

  it('ignora acentos y mayúsculas', () => {
    expect(exerciseMatchesQuery({ name: 'Curl bíceps' }, 'biceps')).toBe(true);
  });

  it('descarta lo que no coincide', () => {
    expect(exerciseMatchesQuery(pressBanca, 'sentadilla')).toBe(false);
  });
});

describe('filterExercisesByQuery', () => {
  const exercises = [
    { name: 'Press banca', muscle_group: 'Pecho' },
    { name: 'Sentadilla', muscle_group: 'Pierna' },
    { name: 'Zancada', muscle_group: 'Pierna', muscle_detail: 'Atrás' },
  ];

  it('devuelve una copia completa sin texto', () => {
    expect(filterExercisesByQuery(exercises, '')).toEqual(exercises);
  });

  it('filtra por nombre, grupo y detalle', () => {
    expect(filterExercisesByQuery(exercises, 'banca')).toHaveLength(1);
    expect(filterExercisesByQuery(exercises, 'pierna')).toHaveLength(2);
    expect(filterExercisesByQuery(exercises, 'atras')).toHaveLength(1);
  });
});

describe('scoreExerciseMatch', () => {
  const ejercicio = {
    name: 'Press banca',
    aliases: ['Press de pecho'],
    muscle_group: 'Pecho',
    muscle_detail: 'Barra horizontal',
  };

  it('el nombre exacto puntúa más que el grupo muscular', () => {
    const porNombre = scoreExerciseMatch(ejercicio, 'press banca');
    const porGrupo = scoreExerciseMatch(ejercicio, 'pecho');
    expect(porNombre).toBeGreaterThan(porGrupo);
  });

  it('prioriza el inicio de palabra sobre la coincidencia en medio', () => {
    const pressBanca = scoreExerciseMatch({ name: 'Press banca' }, 'press');
    const aperturas = scoreExerciseMatch({ name: 'Aperturas en press' }, 'press');

    expect(pressBanca).toBeGreaterThan(aperturas);
  });

  it('puntúa igual con y sin diacríticos', () => {
    const conAcento = scoreExerciseMatch({ name: 'Curl bíceps' }, 'biceps');
    const sinAcento = scoreExerciseMatch({ name: 'Curl biceps' }, 'biceps');

    expect(conAcento).toBe(sinAcento);
    expect(conAcento).toBeGreaterThan(0);
  });

  it('sin coincidencia puntúa 0', () => {
    expect(scoreExerciseMatch(ejercicio, 'sentadilla')).toBe(0);
  });

  it('texto vacío puntúa 1 (todo coincide)', () => {
    expect(scoreExerciseMatch(ejercicio, '')).toBe(1);
  });

  it('el alias también encuentra el ejercicio', () => {
    expect(scoreExerciseMatch(ejercicio, 'pecho')).toBeGreaterThan(0);
    expect(
      scoreExerciseMatch({ ...ejercicio, aliases: ['Press militar'] }, 'militar'),
    ).toBeGreaterThan(0);
  });
});
