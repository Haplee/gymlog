import { describe, it, expect } from 'vitest';
import {
  HYBRID_NOTIF_ID_MIN,
  HYBRID_NOTIF_ID_SPAN,
  HybridConfigError,
  advanceBlockRuntime,
  blockResultsToSets,
  buildTimeline,
  completeOpenPhase,
  createBlockRuntime,
  hybridNotificationId,
  notificationTargetsForBlock,
  pauseBlockRuntime,
  remainingMsForBlock,
  resumeBlockRuntime,
  type HybridBlockConfig,
  type HybridClock,
} from '../hybridBlocks';
import { selectSetsForSave } from '../../lib/setValidation';

const clock = (now: number, mono = now): HybridClock => ({ now, mono });

function runtime(config: HybridBlockConfig, now = 1_000) {
  const timeline = buildTimeline(config);
  return createBlockRuntime('block-1', config, timeline, clock(now, 0));
}

const circuit: HybridBlockConfig = {
  type: 'circuit',
  rounds: 2,
  restSeconds: 5,
  stations: [
    { name: 'Remo', durationSeconds: 10 },
    { name: 'Burpees', durationSeconds: 20 },
  ],
};

describe('buildTimeline', () => {
  it('AMRAP cerrado: preparación opcional + un único trabajo con tope', () => {
    const steps = buildTimeline({
      type: 'amrap',
      workSeconds: 600,
      prepareSeconds: 5,
    });

    expect(steps.map((s) => s.phase)).toEqual(['prepare', 'work']);
    expect(steps[0]?.durationMs).toBe(5_000);
    expect(steps[1]).toMatchObject({
      phase: 'work',
      durationMs: 600_000,
      round: 1,
      stationIndex: null,
    });
  });

  it('AMRAP sin tope es un error de configuración', () => {
    expect(() => buildTimeline({ type: 'amrap' })).toThrow(HybridConfigError);
    try {
      buildTimeline({ type: 'amrap', openEnded: true });
    } catch (error) {
      expect((error as HybridConfigError).code).toBe('missing_cap');
    }
  });

  it('circuito R×S: trabajo por estación y descansos entre pasos, nunca al final', () => {
    const steps = buildTimeline(circuit);

    expect(steps).toHaveLength(7);
    expect(steps.filter((s) => s.phase === 'work')).toHaveLength(4);
    expect(steps.filter((s) => s.phase === 'rest')).toHaveLength(3);
    expect(steps.at(-1)?.phase).toBe('work');
    expect(steps.at(-1)?.label).toBe('Burpees');
    expect(steps[0]).toMatchObject({ phase: 'work', round: 1, stationIndex: 0, label: 'Remo' });
    expect(steps[2]).toMatchObject({ phase: 'work', round: 1, stationIndex: 1 });
    // El descanso entre rondas lleva su propia etiqueta: no hay fase inventada.
    expect(steps[3]).toMatchObject({
      phase: 'rest',
      round: 2,
      stationIndex: 0,
      label: 'workout.hybrid.next_round',
    });
  });

  it('circuito sin estaciones o con estación sin duración es error', () => {
    expect(() => buildTimeline({ type: 'circuit', rounds: 2, stations: [] })).toThrow(
      HybridConfigError,
    );
    expect(() =>
      buildTimeline({
        type: 'circuit',
        rounds: 1,
        stations: [{ name: ' ', durationSeconds: 10 }],
      }),
    ).toThrow(HybridConfigError);
  });

  it('intervalos: sin descanso después del último', () => {
    const steps = buildTimeline({
      type: 'interval_run',
      restSeconds: 15,
      intervals: [{ durationSeconds: 30 }, { durationSeconds: 60, distanceMeters: 400 }],
    });

    expect(steps.map((s) => s.phase)).toEqual(['work', 'rest', 'work']);
    expect(steps.at(-1)).toMatchObject({
      phase: 'work',
      round: 2,
      targetDistanceMeters: 400,
      durationMs: 60_000,
    });
    expect(steps[1]).toMatchObject({
      phase: 'rest',
      round: 2,
      durationMs: 15_000,
      label: 'workout.hybrid.next_interval',
    });
  });

  it('intervalo por distancia sin duración es un paso abierto', () => {
    const steps = buildTimeline({
      type: 'interval_run',
      intervals: [{ distanceMeters: 400 }],
    });
    expect(steps[0]).toMatchObject({ phase: 'work', durationMs: null, targetDistanceMeters: 400 });
  });

  it('intervalo sin duración ni distancia es error', () => {
    expect(() =>
      buildTimeline({ type: 'interval_run', intervals: [{ durationSeconds: null }] }),
    ).toThrow(HybridConfigError);
  });

  it('timed_test cerrado y abierto', () => {
    expect(buildTimeline({ type: 'timed_test', workSeconds: 300 })[0]?.durationMs).toBe(300_000);
    expect(buildTimeline({ type: 'timed_test', openEnded: true })[0]?.durationMs).toBeNull();
  });
});

describe('avance y derivación por índice', () => {
  it('un salto grande dentro de un bloque cerrado cae en el paso correcto sin inventar resultados', () => {
    const block = runtime({
      type: 'circuit',
      rounds: 3,
      stations: [{ name: 'Estación', durationSeconds: 10 }],
    });

    // 25 s desde el inicio: 10 + 10 completos, el tercero en curso.
    const outcome = advanceBlockRuntime(block, clock(1_000 + 25_000, 25_000));

    expect(outcome.finished).toBe(false);
    expect(outcome.crossedSteps).toBe(2);
    expect(outcome.block.stepIndex).toBe(2);
    expect(outcome.block.results).toEqual([]);
  });

  it('si el salto cruza el final, termina sin resultados inventados', () => {
    const block = runtime({
      type: 'circuit',
      rounds: 3,
      stations: [{ name: 'Estación', durationSeconds: 10 }],
    });

    const outcome = advanceBlockRuntime(block, clock(1_000 + 90_000, 90_000));

    expect(outcome.finished).toBe(true);
    expect(outcome.block.status).toBe('finished');
    expect(outcome.block.stepIndex).toBe(3);
    expect(outcome.block.results).toEqual([]);
  });

  it('un único paso cerrado completado sí registra su resultado', () => {
    const block = runtime({
      type: 'circuit',
      rounds: 2,
      stations: [{ name: 'Estación', durationSeconds: 10 }],
    });

    const outcome = advanceBlockRuntime(block, clock(1_000 + 11_000, 11_000));

    expect(outcome.crossedSteps).toBe(1);
    expect(outcome.block.results).toHaveLength(1);
    expect(outcome.block.results[0]).toMatchObject({
      phase: 'work',
      round: 1,
      elapsedMs: 10_000,
    });
    expect(outcome.chimeKey).toBe('block-1:0');
  });

  it('un reloj que retrocede pausa y pide atención; el remanente nunca es negativo', () => {
    const block = runtime({ type: 'amrap', workSeconds: 60 });

    const outcome = advanceBlockRuntime(block, clock(500, 500));

    expect(outcome.block.status).toBe('paused');
    expect(outcome.block.needsAttention).toBe(true);
    expect(outcome.block.attentionReason).toBe('clock-backwards');
    expect(remainingMsForBlock(outcome.block, 500)).toBeGreaterThanOrEqual(0);
  });

  it('una divergencia pared/monótono mayor de 3 s también pausa', () => {
    const block = runtime({ type: 'amrap', workSeconds: 600 });

    const outcome = advanceBlockRuntime(block, clock(20_000, 30_000));

    expect(outcome.block.status).toBe('paused');
    expect(outcome.block.needsAttention).toBe(true);
    expect(outcome.block.attentionReason).toBe('clock-jump');
  });
});

describe('pausa y reanudación', () => {
  it('en un trabajo abierto excluye exactamente el tiempo pausado', () => {
    const block = runtime({ type: 'timed_test', openEnded: true }, 0);

    const paused = pauseBlockRuntime(block, clock(10_000, 10_000));
    expect(paused.status).toBe('paused');
    expect(paused.elapsedMs).toBe(10_000);

    // 15 s con la app parada no cuentan.
    const resumed = resumeBlockRuntime(paused, clock(25_000, 25_000));
    const { block: finished, result } = completeOpenPhase(resumed, clock(30_000, 30_000));

    expect(result?.elapsedMs).toBe(15_000);
    expect(finished.status).toBe('finished');
  });

  it('en un descanso preserva el remanente y recalcula el fin al reanudar', () => {
    const block = runtime({
      type: 'interval_run',
      restSeconds: 20,
      intervals: [{ durationSeconds: 10 }, { durationSeconds: 10 }],
    });

    // 1 s de margen: el primer trabajo (10 s) termina y entra el descanso.
    const inRest = advanceBlockRuntime(block, clock(11_000, 11_000)).block;
    expect(inRest.stepIndex).toBe(1);
    expect(inRest.timeline[1]?.phase).toBe('rest');

    const paused = pauseBlockRuntime(inRest, clock(16_000, 16_000));
    expect(paused.pausedRemainingMs).toBe(15_000);

    const resumed = resumeBlockRuntime(paused, clock(21_000, 21_000));
    expect(resumed.stepEndsAt).toBe(36_000);
    expect(remainingMsForBlock(resumed, 21_000)).toBe(15_000);
  });

  it('una fase abierta no tiene fin automático', () => {
    const block = runtime({ type: 'timed_test', openEnded: true });
    expect(block.stepEndsAt).toBeNull();
    expect(remainingMsForBlock(block, 5_000)).toBeNull();
  });
});

describe('blockResultsToSets', () => {
  it('usa la duración medida, con mínimo 1, y la fila pasa la validación de guardado', () => {
    const block = runtime({ type: 'timed_test', openEnded: true }, 0);
    const { block: done } = completeOpenPhase(block, clock(46_700, 46_700));

    const sets = blockResultsToSets(done);
    expect(sets).toHaveLength(1);
    expect(sets[0]?.durationSeconds).toBe('47');
    expect(sets[0]).toMatchObject({
      reps: '',
      weight: '',
      setType: 'normal',
      completed: true,
      autofilled: false,
      blockType: 'timed_test',
      blockIndex: 0,
      roundIndex: 1,
    });

    const { selected, errors } = selectSetsForSave(sets);
    expect(errors).toEqual({});
    expect(selected).toHaveLength(1);
    expect(selected[0]?.durationSeconds).toBe(47);
  });

  it('un resultado de menos de un segundo se guarda como 1 s, nunca como 0', () => {
    const block = runtime({ type: 'timed_test', openEnded: true }, 0);
    const { block: done } = completeOpenPhase(block, clock(200, 200));
    expect(blockResultsToSets(done)[0]?.durationSeconds).toBe('1');
  });

  it('usa el índice estable del bloque, no la posición que ocupe en la UI', () => {
    const block = runtime({ type: 'timed_test', openEnded: true, blockIndex: 7 }, 0);
    const { block: done } = completeOpenPhase(block, clock(5_000, 5_000));

    expect(blockResultsToSets(done)[0]?.blockIndex).toBe(7);
  });
});

describe('estado JSON-safe', () => {
  it('sobrevive a un round-trip de JSON sin Map, Set, Date ni reloj efímero', () => {
    const block = runtime({
      type: 'circuit',
      rounds: 1,
      restSeconds: 5,
      stations: circuit.stations!,
    });
    const advanced = advanceBlockRuntime(block, clock(11_000, 11_000)).block;
    const roundTrip = JSON.parse(JSON.stringify(advanced)) as typeof advanced;

    expect(roundTrip).toEqual(advanced);
    expect(roundTrip).not.toHaveProperty('now');
    expect(advanced.results[0]?.completedAt).toEqual(expect.any(Number));
    expect(JSON.stringify(advanced)).not.toMatch(/Map|Set\(|Date\(/);
  });
});

describe('notificaciones del motor', () => {
  it('programa todos los límites cerrados y respeta el tope de 60', () => {
    const intervals = Array.from({ length: 70 }, () => ({ durationSeconds: 30 }));
    const block = runtime({ type: 'interval_run', intervals }, 0);

    const targets = notificationTargetsForBlock(block, 0);
    expect(targets).toHaveLength(60);
    expect(targets[0]?.stepIndex).toBe(0);
    expect(targets[59]?.stepIndex).toBe(59);
    for (const target of targets) {
      expect(target.id).toBeGreaterThanOrEqual(HYBRID_NOTIF_ID_MIN);
      expect(target.id).toBeLessThan(HYBRID_NOTIF_ID_MIN + HYBRID_NOTIF_ID_SPAN);
    }
  });

  it('una fase abierta no programa nada', () => {
    const block = runtime({ type: 'timed_test', openEnded: true });
    expect(notificationTargetsForBlock(block, 0)).toEqual([]);
  });

  it('los IDs son estables y no invaden otros rangos reservados', () => {
    const ids = [0, 1, 2, 3, 4].map((step) => hybridNotificationId('block-1', step));
    expect(ids).toEqual([0, 1, 2, 3, 4].map((step) => hybridNotificationId('block-1', step)));
    expect(new Set(ids).size).toBe(ids.length);
    for (const id of ids) {
      expect(id).toBeGreaterThanOrEqual(HYBRID_NOTIF_ID_MIN);
      expect(id).toBeLessThanOrEqual(HYBRID_NOTIF_ID_MIN + HYBRID_NOTIF_ID_SPAN - 1);
      expect(id).toBeGreaterThan(992_999);
    }
  });
});
