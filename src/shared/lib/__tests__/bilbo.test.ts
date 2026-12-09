import { describe, it, expect } from 'vitest';
import {
  calculateInitialWeight,
  estimate1RM,
  isBilboRecord,
  evaluateCycleProgression,
  createInitialCycleState,
  validateIncrement,
  getNextIncrement,
  roundToIncrement,
  BILBO_DEFAULTS,
} from '../bilbo';
import type { BilboRecord } from '../types';

describe('bilbo - roundToIncrement', () => {
  it('redondea al múltiplo más cercano del incremento', () => {
    expect(roundToIncrement(62.3, 2.5)).toBe(62.5);
    expect(roundToIncrement(61.2, 2.5)).toBe(60);
    // 40.6 / 1.25 = 32.48 → round(32.48) = 32 → 32 * 1.25 = 40
    expect(roundToIncrement(40.6, 1.25)).toBe(40);
    // 40.9 / 1.25 = 32.72 → round(32.72) = 33 → 33 * 1.25 = 41.25
    expect(roundToIncrement(40.9, 1.25)).toBeCloseTo(41.25, 3);
  });

  it('devuelve el peso si incremento <= 0', () => {
    expect(roundToIncrement(50, 0)).toBe(50);
    expect(roundToIncrement(50, -1)).toBe(50);
  });
});

describe('bilbo - calculateInitialWeight', () => {
  it('calcula ~47.5% del 1RM redondeado al incremento', () => {
    // 1RM 100 kg, incremento 2.5 → 47.5 → 47.5
    expect(calculateInitialWeight(100, 2.5)).toBe(47.5);

    // 1RM 120 kg, incremento 2.5 → 57 → 57.5
    expect(calculateInitialWeight(120, 2.5)).toBe(57.5);

    // 1RM 80 kg, incremento 1.25 → 38 → round(38/1.25)*1.25 = round(30.4)*1.25 = 30*1.25 = 37.5
    expect(calculateInitialWeight(80, 1.25)).toBe(37.5);
  });

  it('usa porcentaje personalizado', () => {
    // 50% en vez de 47.5%
    expect(calculateInitialWeight(100, 2.5, 0.5)).toBe(50);
  });

  it('mínimo peso sugerido si 1RM inválido', () => {
    expect(calculateInitialWeight(0, 2.5)).toBe(BILBO_DEFAULTS.MIN_START_WEIGHT);
    expect(calculateInitialWeight(-10, 2.5)).toBe(BILBO_DEFAULTS.MIN_START_WEIGHT);
  });
});

describe('bilbo - estimate1RM (Epley)', () => {
  it('calcula 1RM correctamente', () => {
    // weight=60, reps=10 → 60 * (1 + 10/30) = 80
    expect(estimate1RM(60, 10)).toBe(80);

    // weight=100, reps=5 → 100 * (1 + 5/30) = 116.7
    expect(estimate1RM(100, 5)).toBe(116.7);

    // reps=1 → peso directo
    expect(estimate1RM(120, 1)).toBe(120);

    // reps=0 → peso directo
    expect(estimate1RM(100, 0)).toBe(100);
  });
});

describe('bilbo - isBilboRecord', () => {
  const history: BilboRecord[] = [
    { weight: 60, reps: 15, estimated_1rm: 90, achieved_at: '2026-01-01' },
    { weight: 62.5, reps: 14, estimated_1rm: 91.7, achieved_at: '2026-01-08' },
    { weight: 65, reps: 13, estimated_1rm: 93.2, achieved_at: '2026-01-15' },
  ];

  it('primer registro siempre es récord', () => {
    const result = isBilboRecord(60, 10, 80, []);
    expect(result.isRecord).toBe(true);
    expect(result.reason).toBe('both');
  });

  it('detecta récord por reps al mismo peso (y 1RM si supera)', () => {
    // 60kg, 18 reps → 1RM = 96, que supera el máx 93.2 → 'both'
    const result = isBilboRecord(60, 18, 96, history);
    expect(result.isRecord).toBe(true);
    expect(result.reason).toBe('both');
  });

  it('detecta récord por 1RM estimado (peso nuevo, reps no récord)', () => {
    // 70kg, 10 reps → 1RM = 93.3, supera 93.2 pero reps (10) no supera máx de 70kg (no hay)
    // Como no hay registros a 70kg, maxRepsAtWeight = 0, así que 10 > 0 → 'both'
    // Para probar solo '1rm', necesitamos un peso donde reps no sea récord
    const historyWith70: BilboRecord[] = [
      ...history,
      { weight: 70, reps: 12, estimated_1rm: 92, achieved_at: '2026-01-22' },
    ];
    const result = isBilboRecord(70, 10, 93.3, historyWith70);
    expect(result.isRecord).toBe(true);
    expect(result.reason).toBe('1rm');
  });

  it('detecta récord por ambos', () => {
    const result = isBilboRecord(65, 16, 99.7, history);
    expect(result.isRecord).toBe(true);
    expect(result.reason).toBe('both');
  });

  it('no es récord si no supera nada', () => {
    const result = isBilboRecord(60, 12, 84, history);
    expect(result.isRecord).toBe(false);
    expect(result.reason).toBe('none');
  });
});

describe('bilbo - evaluateCycleProgression', () => {
  const baseCycle = {
    current_weight: 60,
    increment_kg: 2.5,
    cycle_reps_max: 14,
    records_history: [],
    suggested_start_weight: 60,
    is_new_cycle: false,
    status: 'active' as const,
  };

  it('avanza si reps > 15', () => {
    const result = evaluateCycleProgression(baseCycle, 18, 60);
    expect(result.should_advance).toBe(true);
    expect(result.cycle_finished).toBe(false);
    expect(result.next_weight).toBe(62.5);
    expect(result.message).toContain('Avance');
  });

  it('termina ciclo si reps = 15 (umbral)', () => {
    const result = evaluateCycleProgression(baseCycle, 15, 60);
    expect(result.should_advance).toBe(false);
    expect(result.cycle_finished).toBe(true);
    expect(result.next_weight).toBe(0);
    expect(result.message).toContain('completado');
  });

  it('termina ciclo si reps < 15', () => {
    const result = evaluateCycleProgression(baseCycle, 12, 60);
    expect(result.cycle_finished).toBe(true);
    expect(result.should_advance).toBe(false);
  });

  it('termina ciclo por estancamiento (no supera máx del ciclo)', () => {
    const cycleWithMax = { ...baseCycle, cycle_reps_max: 16 };
    const result = evaluateCycleProgression(cycleWithMax, 14, 60);
    expect(result.cycle_finished).toBe(true);
    expect(result.message).toContain('Estancamiento');
  });
});

describe('bilbo - createInitialCycleState', () => {
  it('crea estado inicial con 1RM conocido', () => {
    const state = createInitialCycleState(100, 2.5);
    expect(state.current_weight).toBe(47.5);
    expect(state.increment_kg).toBe(2.5);
    expect(state.cycle_reps_max).toBe(0);
    expect(state.records_history).toEqual([]);
    expect(state.is_new_cycle).toBe(true);
  });

  it('usa fallback si 1RM no conocido', () => {
    const state = createInitialCycleState(null, 2.5);
    expect(state.current_weight).toBeGreaterThan(0);
    expect(state.is_new_cycle).toBe(true);
  });
});

describe('bilbo - validateIncrement / getNextIncrement', () => {
  it('valida incrementos permitidos', () => {
    expect(validateIncrement(1.25)).toBe(true);
    expect(validateIncrement(2.0)).toBe(true);
    expect(validateIncrement(2.5)).toBe(true);
    expect(validateIncrement(3.0)).toBe(false);
    expect(validateIncrement(1.0)).toBe(false);
  });

  it('obtiene siguiente incremento', () => {
    expect(getNextIncrement(1.25)).toBe(2.0);
    expect(getNextIncrement(2.0)).toBe(2.5);
    expect(getNextIncrement(2.5)).toBe(2.5); // tope
    expect(getNextIncrement(999)).toBe(2.5); // inválido → default
  });
});

describe('bilbo - BILBO_DEFAULTS', () => {
  it('tiene valores esperados', () => {
    expect(BILBO_DEFAULTS.INITIAL_PERCENTAGE).toBe(0.475);
    expect(BILBO_DEFAULTS.ADVANCE_THRESHOLD_REPS).toBe(15);
    expect(BILBO_DEFAULTS.ALLOWED_INCREMENTS).toEqual([1.25, 2.0, 2.5]);
    expect(BILBO_DEFAULTS.DEFAULT_INCREMENT).toBe(2.5);
  });
});
