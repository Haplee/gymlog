import { describe, it, expect } from 'vitest';
import { calcular1RM } from '../brzycki';

describe('calcular1RM (Fórmula de Epley)', () => {
  it('debería retornar 0 si el peso o las reps son 0 o inválidos', () => {
    expect(calcular1RM(0, 5)).toBe(0);
    expect(calcular1RM(100, 0)).toBe(0);
    expect(calcular1RM(-50, 5)).toBe(0);
    expect(calcular1RM(100, -2)).toBe(0);
  });

  it('debería retornar el mismo peso si las reps son 1', () => {
    expect(calcular1RM(100, 1)).toBe(100);
    expect(calcular1RM(225, 1)).toBe(225);
  });

  it('debería calcular correctamente el 1RM para valores normales (Epley)', () => {
    // 100 kg x 5 reps -> 100 * (1 + 5/30) = 116.7
    expect(calcular1RM(100, 5)).toBeCloseTo(116.7, 1);

    // 80 kg x 10 reps -> 80 * (1 + 10/30) = 106.7
    expect(calcular1RM(80, 10)).toBeCloseTo(106.7, 1);
  });

  it('debería manejar decimales en el peso', () => {
    // 52.5 kg x 6 reps -> 52.5 * (1 + 6/30) = 63.0
    expect(calcular1RM(52.5, 6)).toBeCloseTo(63.0, 1);
  });

  it('debería ser estable para reps altas (no diverger como Brzycki)', () => {
    // 120 kg x 80 reps -> Epley: 120 * (1 + 80/30) = 120 * 3.667 = 440
    // Brzycki anterior daba 4444 (denominador → 0)
    expect(calcular1RM(120, 80)).toBe(440);
  });
});
