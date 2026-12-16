import { describe, expect, it } from 'vitest';
import type { PersonalRecord } from '@shared/lib/types';
import { getPRDisplayLabel, getPRDisplayReps, getPRDisplayWeight } from '../prDisplay';

function pr(partial: Partial<PersonalRecord>): PersonalRecord {
  return {
    id: 'pr-1',
    user_id: 'u1',
    exercise_id: 'e1',
    workout_set_id: null,
    achieved_at: null,
    ...partial,
  };
}

const kg = { convertWeight: (value: number) => value, weightUnit: 'kg' };

describe('getPRDisplayReps', () => {
  it('esquema nuevo sin reps devuelve null (nada de × 0)', () => {
    const record = pr({ record_type: 'max_weight', value_num: 105 });

    expect(getPRDisplayReps(record)).toBeNull();
  });

  it('reps legacy reales se mantienen', () => {
    expect(getPRDisplayReps(pr({ weight: 100, reps: 5 }))).toBe(5);
  });

  it('esquema nuevo con reps las usa si vinieran', () => {
    expect(getPRDisplayReps(pr({ record_type: 'max_weight', value_num: 105, reps: 3 }))).toBe(3);
  });

  it('un 0 guardado no es una rep válida', () => {
    expect(getPRDisplayReps(pr({ record_type: 'max_weight', value_num: 105, reps: 0 }))).toBeNull();
  });
});

describe('getPRDisplayWeight', () => {
  it('usa value_num en el esquema nuevo', () => {
    expect(getPRDisplayWeight(pr({ record_type: 'max_weight', value_num: 105 }))).toBe(105);
  });

  it('cae a weight en el legacy', () => {
    expect(getPRDisplayWeight(pr({ weight: 90, reps: 5 }))).toBe(90);
  });
});

describe('getPRDisplayLabel', () => {
  it('esquema nuevo sin reps: solo peso, sin maxr ni ×', () => {
    const label = getPRDisplayLabel(pr({ record_type: 'max_weight', value_num: 105 }), kg);

    expect(label).toBe('105.0 kg');
    expect(label).not.toContain('maxr');
    expect(label).not.toContain('×');
  });

  it('legacy con reps incluye las reps', () => {
    const label = getPRDisplayLabel(pr({ weight: 100, reps: 5 }), kg);

    expect(label).toBe('× 5 · 100.0 kg');
  });

  it('legacy con banda usa la banda y respeta el 15+', () => {
    expect(getPRDisplayLabel(pr({ weight: 100, reps: 5, rep_band: 8 }), kg)).toBe('8r · 100.0 kg');
    expect(getPRDisplayLabel(pr({ weight: 60, reps: 15, rep_band: 15 }), kg)).toBe(
      '15+r · 60.0 kg',
    );
  });

  it('esquema nuevo con reps incluye las reps', () => {
    expect(getPRDisplayLabel(pr({ record_type: 'max_weight', value_num: 105, reps: 3 }), kg)).toBe(
      '× 3 · 105.0 kg',
    );
  });

  it('convierte el peso a la unidad del usuario', () => {
    const label = getPRDisplayLabel(pr({ record_type: 'max_weight', value_num: 100 }), {
      convertWeight: (value) => value * 2.20462,
      weightUnit: 'lb',
    });

    expect(label).toBe('220.5 lb');
  });
});
