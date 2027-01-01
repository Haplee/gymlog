import { describe, it, expect } from 'vitest';
import { calcular1RM } from '@shared/lib/brzycki';
import { estimateRepsForWeight } from '../repEstimator';

describe('estimateRepsForWeight', () => {
  it('invierve Epley para el peso seleccionado', () => {
    const reference = calcular1RM(100, 8); // 126,7 kg
    expect(estimateRepsForWeight(100, reference)).toEqual({ status: 'ok', reps: 8 });
    expect(estimateRepsForWeight(110, reference)).toEqual({ status: 'ok', reps: 5 });
    expect(estimateRepsForWeight(90, reference)).toEqual({ status: 'ok', reps: 12 });
  });

  it('recupera las reps al subir y bajar peso manualmente', () => {
    const reference = calcular1RM(80, 10); // 106,7 kg
    expect(estimateRepsForWeight(90, reference)).toEqual({ status: 'ok', reps: 6 });
    expect(estimateRepsForWeight(80, reference)).toEqual({ status: 'ok', reps: 10 });
    expect(estimateRepsForWeight(85, reference)).toEqual({ status: 'ok', reps: 8 });
  });

  it('no inventa número sin referencia fiable', () => {
    expect(estimateRepsForWeight(100, null)).toEqual({ status: 'insufficient_data' });
    expect(estimateRepsForWeight(0, 120)).toEqual({ status: 'insufficient_data' });
    expect(estimateRepsForWeight(100, 0)).toEqual({ status: 'insufficient_data' });
  });

  it('avisa cuando el peso queda fuera del rango submáximo fiable', () => {
    expect(estimateRepsForWeight(140, 120)).toEqual({ status: 'out_of_range' });
    expect(estimateRepsForWeight(60, 120)).toEqual({ status: 'out_of_range' });
  });
});
