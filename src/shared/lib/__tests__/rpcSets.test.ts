import { describe, it, expect } from 'vitest';
import { isUuid, toRpcSets, transformSetForRpc, transformSetsForRpc } from '../rpcSets';

/** La carga real que manda la app: `rpe` vacío en toda serie de repeticiones. */
const SERIE_REPS = {
  set_num: 1,
  reps: 15,
  weight: 0,
  is_warmup: false,
  notes: '',
  rpe: '',
  set_type: 'normal',
};

const UUID_A = '123e4567-e89b-42d3-a456-426614174000';
const UUID_B = '123e4567-e89b-42d3-b456-426614174001';

describe('toRpcSets', () => {
  // Avería real: el servidor castea `rpe` a numeric al calcular la huella de
  // idempotencia, y `''::numeric` aborta el guardado entero. El campo vacío no
  // puede salir de aquí.
  it('quita el rpe vacío', () => {
    const [serie] = toRpcSets([SERIE_REPS]);

    expect('rpe' in serie).toBe(false);
    expect(serie).toEqual({
      set_num: 1,
      reps: 15,
      weight: 0,
      is_warmup: false,
      notes: '',
      set_type: 'normal',
    });
  });

  it('quita también un rpe que no es un número', () => {
    const [serie] = toRpcSets([{ ...SERIE_REPS, rpe: 'mucho' } as typeof SERIE_REPS]);

    expect('rpe' in serie).toBe(false);
  });

  it('conserva el rpe numérico y el resto de la serie', () => {
    const conRpe = { ...SERIE_REPS, rpe: '8', duration_seconds: 45 };

    expect(toRpcSets([conRpe])).toEqual([conRpe]);
  });

  it('no toca las series que no llevan rpe', () => {
    const serie = { set_num: 1, reps: 5, weight: 80 };
    const sets = [serie];

    // Mismo array: no se crean objetos de más en cada guardado.
    expect(toRpcSets(sets)).toBe(sets);
  });

  it('limpia solo las series que lo necesitan', () => {
    const limpia = { ...SERIE_REPS, rpe: '9' };

    const [primera, segunda] = toRpcSets([SERIE_REPS, limpia]);

    expect('rpe' in primera).toBe(false);
    expect(segunda).toBe(limpia);
  });
});

describe('transformSetForRpc — bloques híbridos', () => {
  it('conserva una serie híbrida completa y espeja rpe_smallint en rpe', () => {
    const serie = {
      set_num: 1,
      reps: null,
      weight: 0,
      is_warmup: false,
      notes: '',
      rpe: '',
      set_type: 'normal',
      block_type: 'circuit',
      block_index: 0,
      round_index: 1,
      target_duration_seconds: 60,
      target_distance_meters: 400,
      rest_after_seconds: 30,
      station_order: 2,
      rpe_smallint: 7,
      exercise_id: UUID_A,
    };

    expect(transformSetForRpc(serie)).toEqual({ ...serie, rpe: '7' });
  });

  it('normaliza block_type a minúsculas y sin espacios', () => {
    expect(transformSetForRpc({ block_type: ' AMRAP ' })).toEqual({ block_type: 'amrap' });
    expect(transformSetForRpc({ block_type: 'Strength' })).toEqual({ block_type: 'strength' });
    for (const type of ['strength', 'amrap', 'circuit', 'interval_run', 'timed_test']) {
      expect(transformSetForRpc({ block_type: type })).toEqual({ block_type: type });
    }
  });

  it('borra un block_type inválido y sus metadatos híbridos', () => {
    const sucia = {
      set_num: 1,
      reps: 5,
      weight: 80,
      block_type: 'hyrox',
      block_index: 0,
      round_index: 1,
      target_duration_seconds: 60,
      target_distance_meters: 400,
      rest_after_seconds: 30,
      station_order: 2,
      rpe_smallint: 7,
    };

    // El espejo de `rpe_smallint` en `rpe` ocurre antes (orden del contrato); al
    // borrar el bloque, `rpe` sigue siendo un dato legacy válido.
    expect(transformSetForRpc(sucia)).toEqual({
      set_num: 1,
      reps: 5,
      weight: 80,
      rpe: '7',
    });
  });

  it('borra block_type vacío o no textual y sus metadatos', () => {
    expect(transformSetForRpc({ block_type: '   ', block_index: 0 })).toEqual({});
    expect(transformSetForRpc({ block_type: 42, round_index: 1 })).toEqual({});
  });
});

describe('transformSetForRpc — alias', () => {
  it('promociona round_number a round_index cuando falta el canónico', () => {
    expect(transformSetForRpc({ round_number: 2 })).toEqual({ round_index: 2 });
  });

  it('el canónico gana sobre el alias, incluido 0', () => {
    expect(transformSetForRpc({ round_index: 0, round_number: 3 })).toEqual({ round_index: 0 });
    expect(transformSetForRpc({ round_index: 1, round_number: 3 })).toEqual({ round_index: 1 });
  });

  it('promociona un canónico vacío', () => {
    expect(transformSetForRpc({ round_index: '', round_number: 2 })).toEqual({ round_index: 2 });
  });

  it('renombra station_index a station_order sin sumar 1', () => {
    expect(transformSetForRpc({ station_index: 0 })).toEqual({ station_order: 0 });
    expect(transformSetForRpc({ station_index: 2, station_order: 1 })).toEqual({
      station_order: 1,
    });
  });

  it('promociona measured_duration_seconds a duration_seconds', () => {
    expect(transformSetForRpc({ measured_duration_seconds: 47 })).toEqual({
      duration_seconds: 47,
    });
    expect(transformSetForRpc({ duration_seconds: 45, measured_duration_seconds: 47 })).toEqual({
      duration_seconds: 45,
    });
  });
});

describe('transformSetForRpc — reps', () => {
  it('conserva reps positivo', () => {
    expect(transformSetForRpc({ reps: 5 })).toEqual({ reps: 5 });
    expect(transformSetForRpc({ reps: '8' })).toEqual({ reps: '8' });
    expect(transformSetForRpc({ reps: 1 })).toEqual({ reps: 1 });
  });

  it('elimina reps = 0 (se guarda como NULL = serie por tiempo)', () => {
    expect(transformSetForRpc({ reps: 0 })).toEqual({});
    expect(transformSetForRpc({ reps: '0' })).toEqual({});
    expect(transformSetForRpc({ reps: -5 })).toEqual({});
    expect(transformSetForRpc({ reps: '-3' })).toEqual({});
  });

  it('permite null/undefined/string vacío (serie por tiempo)', () => {
    expect(transformSetForRpc({ reps: null })).toEqual({ reps: null });
    expect(transformSetForRpc({ reps: undefined })).toEqual({});
    expect(transformSetForRpc({ reps: '' })).toEqual({ reps: '' });
  });

  it('rechaza decimales y no numéricos', () => {
    expect(transformSetForRpc({ reps: 5.5 })).toEqual({});
    expect(transformSetForRpc({ reps: '5.5' })).toEqual({});
    expect(transformSetForRpc({ reps: 'ocho' })).toEqual({});
  });
});

describe('transformSetForRpc — validación numérica', () => {
  it('conserva 0 donde es un valor válido', () => {
    const serie = {
      block_index: 0,
      round_index: 0,
      station_order: 0,
      rest_after_seconds: 0,
    };

    // Sin cambios: misma referencia.
    expect(transformSetForRpc(serie)).toBe(serie);
  });

  it('descarta decimales, negativos, vacíos y no numéricos', () => {
    expect(
      transformSetForRpc({
        block_index: 1.5,
        round_index: '1.5',
        station_order: -1,
        rest_after_seconds: '-1',
        target_duration_seconds: 0,
        target_distance_meters: 0,
      }),
    ).toEqual({});
    expect(
      transformSetForRpc({
        block_index: '',
        round_index: null,
        station_order: 'abc',
        rest_after_seconds: Number.NaN,
        target_duration_seconds: 'x',
        target_distance_meters: -400,
      }),
    ).toEqual({});
  });

  it('acepta strings enteros y objetivos ≥ 1', () => {
    expect(
      transformSetForRpc({
        block_index: '0',
        round_index: '2',
        station_order: '3',
        rest_after_seconds: '30',
        target_duration_seconds: '60',
        target_distance_meters: '400',
      }),
    ).toEqual({
      block_index: '0',
      round_index: '2',
      station_order: '3',
      rest_after_seconds: '30',
      target_duration_seconds: '60',
      target_distance_meters: '400',
    });
  });

  it('rpe_smallint solo viaja entre 5 y 10', () => {
    expect(transformSetForRpc({ rpe_smallint: 5, rpe: '9' })).toEqual({
      rpe_smallint: 5,
      rpe: '9',
    });
    expect(transformSetForRpc({ rpe_smallint: 10 })).toEqual({ rpe_smallint: 10, rpe: '10' });
    expect(transformSetForRpc({ rpe_smallint: 4 })).toEqual({});
    expect(transformSetForRpc({ rpe_smallint: 11 })).toEqual({});
    expect(transformSetForRpc({ rpe_smallint: '7.5' })).toEqual({});
    expect(transformSetForRpc({ rpe_smallint: null })).toEqual({});
  });

  it('espeja rpe_smallint solo si rpe no es un número', () => {
    expect(transformSetForRpc({ rpe_smallint: 7, rpe: '' })).toEqual({
      rpe_smallint: 7,
      rpe: '7',
    });
    expect(transformSetForRpc({ rpe_smallint: 7, rpe: 'mucho' })).toEqual({
      rpe_smallint: 7,
      rpe: '7',
    });
    expect(transformSetForRpc({ rpe_smallint: 7, rpe: '8' })).toEqual({
      rpe_smallint: 7,
      rpe: '8',
    });
    expect(transformSetForRpc({ rpe_smallint: 4, rpe: '' })).toEqual({});
  });

  it('mantiene los campos legacy con 0 y strings numéricos', () => {
    const valida = { rpe: 0, rir: '0', duration_seconds: '45.5' };
    expect(transformSetForRpc(valida)).toEqual(valida);
    expect(transformSetForRpc({ rpe: '', rir: 'x', duration_seconds: null })).toEqual({});
  });
});

describe('transformSetForRpc — exercise_id', () => {
  it('conserva un UUID válido', () => {
    const serie = { set_num: 1, reps: 5, weight: 80, exercise_id: UUID_A };
    expect(transformSetForRpc(serie)).toBe(serie);
    expect(isUuid(UUID_A)).toBe(true);
    expect(isUuid(UUID_A.toUpperCase())).toBe(true);
  });

  it('descarta vacío, null y cualquier cosa que no sea UUID', () => {
    expect(transformSetForRpc({ exercise_id: '' })).toEqual({});
    expect(transformSetForRpc({ exercise_id: null })).toEqual({});
    expect(transformSetForRpc({ exercise_id: 'EX-123' })).toEqual({});
    expect(transformSetForRpc({ exercise_id: 42 })).toEqual({});
    expect(isUuid('EX-123')).toBe(false);
    expect(isUuid('')).toBe(false);
  });

  it('recorta espacios de un UUID válido', () => {
    expect(transformSetForRpc({ exercise_id: ` ${UUID_A} ` })).toEqual({
      exercise_id: UUID_A,
    });
  });
});

describe('transformSetForRpc — pureza e identidad', () => {
  it('no muta la entrada, aunque esté congelada', () => {
    const original = Object.freeze({
      set_num: 1,
      reps: 5,
      weight: 80,
      rpe: '',
      block_type: 'amrap',
      round_number: 2,
      exercise_id: 'nope',
    });
    const antes = { ...original };

    const resultado = transformSetForRpc(original);

    expect(original).toEqual(antes);
    expect(resultado).not.toBe(original);
    expect(resultado).toEqual({
      set_num: 1,
      reps: 5,
      weight: 80,
      block_type: 'amrap',
      round_index: 2,
    });
  });

  it('devuelve el mismo objeto si ya está limpio', () => {
    const limpia = { set_num: 1, reps: 5, weight: 80, rpe: '8', block_type: 'strength' as const };
    const sets = [limpia];

    expect(transformSetForRpc(limpia)).toBe(limpia);
    // Misma identidad del array, no solo del contenido.
    expect(transformSetsForRpc(sets)).toBe(sets);
  });

  it('determinista: dos llamadas producen el mismo resultado', () => {
    const sucia = { round_number: 2, measured_duration_seconds: 47, rpe: '' };
    expect(transformSetForRpc(sucia)).toEqual(transformSetForRpc(sucia));
  });
});

describe('transformSetsForRpc', () => {
  it('devuelve el mismo array y conserva los elementos limpios', () => {
    const sucia = { set_num: 1, reps: 5, weight: 80, rpe: '' };
    const limpiaA = { set_num: 2, reps: 5, weight: 80, rpe: '8' };
    const limpiaB = { set_num: 3, reps: 5, weight: 80 };
    const sets = [sucia, limpiaA, limpiaB];

    const salida = transformSetsForRpc(sets);

    expect(salida).not.toBe(sets);
    expect(salida[0]).not.toBe(sucia);
    expect(salida[1]).toBe(limpiaA);
    expect(salida[2]).toBe(limpiaB);
  });

  it('no reconstruye nada cuando todas las series están limpias', () => {
    const sets = [{ set_num: 1, reps: 5, weight: 80, rpe: '8' }];
    expect(transformSetsForRpc(sets)).toBe(sets);
  });

  it('preserva multi-ejercicio con UUID por serie', () => {
    const serieA = { set_num: 1, reps: 5, weight: 80, exercise_id: UUID_A };
    const serieB = { set_num: 2, reps: 8, weight: 60, exercise_id: UUID_B };
    const sets = [serieA, serieB];

    expect(transformSetsForRpc(sets)).toBe(sets);
    expect(transformSetsForRpc(sets)).toEqual([serieA, serieB]);
  });
});
