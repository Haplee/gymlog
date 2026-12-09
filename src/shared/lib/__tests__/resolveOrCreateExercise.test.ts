import { beforeEach, describe, it, expect, vi } from 'vitest';

vi.mock('../supabase', () => ({ supabase: { from: vi.fn() } }));

import { supabase } from '../supabase';
import { resolveOrCreateExercise } from '../resolveOrCreateExercise';

const mockFrom = vi.mocked(supabase.from);

type ExerciseRow = { id: string };

interface ChainOptions {
  /** Resultado del primer select (búsqueda previa del usuario). */
  found?: ExerciseRow | ExerciseRow[] | null;
  /** Resultado del select de búsqueda pública. */
  publicFound?: ExerciseRow | ExerciseRow[] | null;
  /** Resultado del upsert. */
  upsertResult?: { data: { id: string } | null; error: { code?: string; message: string } | null };
  /** Resultado del select de reintento tras un 23505. */
  raced?: ExerciseRow | ExerciseRow[] | null;
}

function toRows(value: ExerciseRow | ExerciseRow[] | null | undefined): ExerciseRow[] {
  if (!value) return [];
  return Array.isArray(value) ? value : [value];
}

function mockExerciseChain({
  found = null,
  upsertResult,
  raced = null,
  publicFound = null,
}: ChainOptions) {
  // Cada `.limit(1)` devuelve un array, como PostgREST con `limit`.
  const responses = [
    { data: toRows(found), error: null },
    { data: toRows(publicFound), error: null },
    { data: toRows(raced), error: null },
  ];
  let call = 0;
  const limit = vi.fn(() => Promise.resolve(responses[Math.min(call++, responses.length - 1)]));
  const ilike = vi.fn(() => ({ limit }));
  const eq = vi.fn(() => ({ ilike }));
  const is = vi.fn(() => ({ ilike }));
  const select = vi.fn(() => ({ eq, is }));

  const single = vi.fn().mockResolvedValue(upsertResult ?? { data: { id: 'new-id' }, error: null });
  const upsertSelect = vi.fn(() => ({ single }));
  const upsert = vi.fn(() => ({ select: upsertSelect }));

  mockFrom.mockImplementation(
    () => ({ select, upsert }) as unknown as ReturnType<typeof supabase.from>,
  );
  return { upsert, ilike, limit, is, eq };
}

describe('resolveOrCreateExercise', () => {
  beforeEach(() => {
    mockFrom.mockReset();
  });

  it('devuelve el id existente sin upsert (case-insensitive)', async () => {
    const { upsert } = mockExerciseChain({ found: { id: 'existing-id' } });
    const id = await resolveOrCreateExercise('user-1', '  Press Banca ', 'Pecho');
    expect(id).toBe('existing-id');
    expect(upsert).not.toHaveBeenCalled();
  });

  it('crea el ejercicio si no existe y devuelve el id nuevo', async () => {
    const { upsert } = mockExerciseChain({
      upsertResult: { data: { id: 'created-id' }, error: null },
    });
    const id = await resolveOrCreateExercise('user-1', ' Remo Gironda ', 'Espalda');
    expect(id).toBe('created-id');
    expect(upsert).toHaveBeenCalledWith(
      { name: 'Remo Gironda', user_id: 'user-1', muscle_group: 'Espalda' },
      { onConflict: 'user_id,name' },
    );
  });

  it('reutiliza ejercicio público si existe y no hay del usuario', async () => {
    const { upsert } = mockExerciseChain({
      found: null,
      publicFound: { id: 'public-id' },
    });
    const id = await resolveOrCreateExercise('user-1', 'Press Banca', 'Pecho');
    expect(id).toBe('public-id');
    expect(upsert).not.toHaveBeenCalled();
  });

  it('resuelve la carrera 23505 re-seleccionando el existente (usuario o público)', async () => {
    // Escenario del bug §4.2: el INSERT previo tuvo éxito pero la respuesta se
    // perdió (o dos flush concurrentes) → el reintento choca con el índice único.
    const { limit } = mockExerciseChain({
      found: null,
      publicFound: null,
      upsertResult: { data: null, error: { code: '23505', message: 'duplicate key value' } },
      raced: { id: 'raced-id' },
    });
    const id = await resolveOrCreateExercise('user-1', 'Press banca', 'Pecho');
    expect(id).toBe('raced-id');
    expect(limit).toHaveBeenCalledTimes(3); // user + public + retry
  });

  it('en la carrera 23505 reutiliza un ejercicio público recién creado', async () => {
    const { upsert } = mockExerciseChain({
      found: null,
      publicFound: null,
      upsertResult: { data: null, error: { code: '23505', message: 'duplicate key value' } },
      raced: [{ id: 'public-raced' }],
    });
    const id = await resolveOrCreateExercise('user-1', 'Sentadilla', 'Pierna');
    expect(id).toBe('public-raced');
    expect(upsert).toHaveBeenCalledTimes(1);
  });

  it('con varias coincidencias públicas reutiliza la primera sin error', async () => {
    // Datos históricos con duplicados: `maybeSingle()` devolvía PGRST116 y
    // rompía el flush. Con `limit(1)` se toma una fila y se sigue.
    const { upsert, limit } = mockExerciseChain({
      found: null,
      publicFound: [{ id: 'public-1' }, { id: 'public-2' }],
    });
    const id = await resolveOrCreateExercise('user-1', 'Press Banca', 'Pecho');
    expect(id).toBe('public-1');
    expect(limit).toHaveBeenCalledTimes(2);
    expect(upsert).not.toHaveBeenCalled();
  });

  it('prioriza el ejercicio del usuario sobre uno público con el mismo nombre', async () => {
    const { upsert, limit } = mockExerciseChain({
      found: { id: 'user-ex' },
      publicFound: { id: 'public-ex' },
    });
    const id = await resolveOrCreateExercise('user-1', 'Press Banca', 'Pecho');
    expect(id).toBe('user-ex');
    expect(limit).toHaveBeenCalledTimes(1); // no llega a consultar el catálogo público
    expect(upsert).not.toHaveBeenCalled();
  });

  it('propaga errores de upsert que no son unique violation', async () => {
    mockExerciseChain({
      found: null,
      publicFound: null,
      upsertResult: { data: null, error: { code: '23514', message: 'check constraint' } },
    });
    await expect(resolveOrCreateExercise('user-1', 'Press banca', 'Pecho')).rejects.toMatchObject({
      code: '23514',
    });
  });

  it('escapa comodines de ILIKE en el nombre', async () => {
    const { ilike } = mockExerciseChain({ found: { id: 'x' } });
    await resolveOrCreateExercise('user-1', 'Press 100%_raro\\ruta', 'Pecho');
    expect(ilike).toHaveBeenCalledWith('name', 'Press 100\\%\\_raro\\\\ruta');
  });
});
