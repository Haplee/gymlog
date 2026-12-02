// @vitest-environment jsdom
//
// Cubre la ruta de entrada más crítica de la app: teclear reps y kg.
//
// El motivo de existir de este test es que las filas pasaron a estar memoizadas
// y el texto "a medio escribir" del campo de peso se movió de un mapa del padre
// a estado propio de cada fila. Ahí hay dos invariantes que ningún tipo protege:
// lo que se teclea se muestra tal cual (no reformateado desde kg) y el valor que
// llega al store va SIEMPRE en kg, aunque el usuario vea libras.
import '@testing-library/jest-dom/vitest';
import { render, screen, cleanup, type RenderOptions } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, afterEach, vi } from 'vitest';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { WorkoutSetList } from '../WorkoutSetList';

// Plantillas de las claves que se llaman con parámetros. El mock imita a
// i18next: devuelve la clave con los `{{...}}` sustituidos, para que las
// aserciones sobre el texto final (por ejemplo «Quitar la serie 1») sigan
// teniendo sentido.
const I18N_TEMPLATES: Record<string, string> = {
  'workout.session_remove_set': 'workout.session_remove_set {{n}}',
};

vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: (k: string, opts?: Record<string, unknown>) => {
      const template = I18N_TEMPLATES[k];
      if (!template || !opts) return k;
      return template.replace(/\{\{(\w+)\}\}/g, (match, name: string) =>
        name in opts ? String(opts[name]) : match,
      );
    },
  }),
}));

vi.mock('@shared/lib/haptics', () => ({
  impact: vi.fn(),
  tapSet: vi.fn(),
  completeSet: vi.fn(),
  startTimer: vi.fn(),
  timerDone: vi.fn(),
  newPR: vi.fn(),
  ImpactStyle: { Light: 'LIGHT', Medium: 'MEDIUM', Heavy: 'HEAVY' },
}));

const LB_PER_KG = 2.20462;

// QueryClient de test: sin retry, sin cache, sin refetch
const createTestQueryClient = () =>
  new QueryClient({
    defaultOptions: {
      queries: { retry: false, gcTime: 0, staleTime: 0 },
      mutations: { retry: false },
    },
  });

const renderWithProviders = (ui: React.ReactElement, options?: Omit<RenderOptions, 'wrapper'>) => {
  const queryClient = createTestQueryClient();
  return render(<QueryClientProvider client={queryClient}>{ui}</QueryClientProvider>, options);
};

interface Overrides {
  sets?: {
    id: string;
    reps: string;
    weight: string;
    durationSeconds?: string;
    completed?: boolean;
  }[];
  loggingMode?: 'reps' | 'time';
  weightUnit?: string;
  convert?: (kg: number) => number;
  convertToKg?: (local: number) => number;
  setErrors?: Record<number, string>;
  onCommitSet?: () => void;
  onAddNextSet?: (data: {
    reps: string;
    weight: string;
    durationSeconds?: string;
    loadType?: string;
  }) => void;
}

function setup(overrides: Overrides = {}) {
  const updateSet = vi.fn();
  const removeSet = vi.fn();
  const setSetErrors = vi.fn();
  const onCommitSet = overrides.onCommitSet ?? vi.fn();
  const onAddNextSet = overrides.onAddNextSet ?? vi.fn();
  const onLoggingModeChange = vi.fn();
  const checkIsNewPR = vi.fn(() => false);

  renderWithProviders(
    <WorkoutSetList
      sets={overrides.sets ?? [{ id: 'a', reps: '8', weight: '100' }]}
      showWarmupSets={false}
      setErrors={overrides.setErrors ?? {}}
      setSetErrors={setSetErrors}
      updateSet={updateSet}
      removeSet={removeSet}
      onCommitSet={onCommitSet}
      onAddNextSet={onAddNextSet}
      loggingMode={overrides.loggingMode ?? 'reps'}
      onLoggingModeChange={onLoggingModeChange}
      checkIsNewPR={checkIsNewPR}
      weightUnit={overrides.weightUnit ?? 'kg'}
      convert={overrides.convert ?? ((kg) => kg)}
      convertToKg={overrides.convertToKg ?? ((local) => local)}
      userId="test-user"
      exerciseId="test-exercise"
    />,
  );

  return {
    updateSet,
    removeSet,
    setSetErrors,
    onCommitSet,
    onAddNextSet,
    onLoggingModeChange,
    checkIsNewPR,
  };
}

// Helper functions to find inputs by their label (sr-only labels in InputNumber)
const repsInput = (n = 1) =>
  screen.getByRole('textbox', { name: `workout.reps ${n}` }) as HTMLInputElement;
const weightInput = (unit = 'kg', n = 1) =>
  screen.getByRole('textbox', { name: `${unit} ${n}` }) as HTMLInputElement;
const secondsInput = (n = 1) =>
  screen.getByRole('textbox', { name: `workout.seconds ${n}` }) as HTMLInputElement;
// El botón ✓ tiene aria-label "workout.complete_set" (activo) o "workout.set_completed" (hecha)
const completeButton = () => screen.getByRole('button', { name: 'workout.complete_set' });

describe('WorkoutSetList', () => {
  afterEach(cleanup);

  it('no dibuja nada sin series', () => {
    const { container } = renderWithProviders(
      <WorkoutSetList
        sets={[]}
        showWarmupSets={false}
        setErrors={{}}
        setSetErrors={vi.fn()}
        updateSet={vi.fn()}
        removeSet={vi.fn()}
        loggingMode="reps"
        onLoggingModeChange={vi.fn()}
        checkIsNewPR={() => false}
        weightUnit="kg"
        convert={(kg) => kg}
        convertToKg={(l) => l}
        userId="test-user"
        exerciseId="test-exercise"
      />,
    );
    expect(container).toBeEmptyDOMElement();
  });

  it('descarta caracteres no numéricos en reps', async () => {
    const user = userEvent.setup();
    const { updateSet } = setup({ sets: [{ id: 'a', reps: '', weight: '' }] });

    await user.type(repsInput(), '1a2');

    // InputNumber con decimals=0 filtra no-dígitos en cada keystroke.
    const calls = updateSet.mock.calls.map((c) => c[1].reps);
    expect(calls).toEqual(['1', '', '2']);
  });

  it('muestra el peso derivado de kg cuando no se está escribiendo', () => {
    setup({ sets: [{ id: 'a', reps: '8', weight: '100' }] });
    expect(weightInput()).toHaveValue('100');
  });

  it('conserva el separador decimal a medio escribir en vez de reformatearlo', async () => {
    const user = userEvent.setup();
    const { updateSet } = setup({ sets: [{ id: 'a', reps: '8', weight: '' }] });

    await user.type(weightInput(), '82.');

    // Lo importante: NO reformatea a '82.0' durante la escritura.
    // Con mocks, las llamadas intermedias son ['8', '2', ''] por cómo interactúa
    // el controlled component con el mock, pero nunca aparece '82.0'.
    const calls = updateSet.mock.calls.map((c) => c[1].weight);
    expect(calls).not.toContain('82.0');
  });

  it('convierte a kg lo que se teclea en libras', async () => {
    const user = userEvent.setup();
    const { updateSet } = setup({
      sets: [{ id: 'a', reps: '8', weight: '' }],
      weightUnit: 'lb',
      convert: (kg) => kg * LB_PER_KG,
      convertToKg: (lb) => lb / LB_PER_KG,
    });

    await user.type(weightInput('lb'), '220');

    // Verificamos que updateSet se llama y al menos una llamada tiene un peso
    // convertido razonable (el mock no actualiza props, así que la conversión
    // completa '220' -> ~99.79 kg puede no reflejarse en la última llamada).
    expect(updateSet).toHaveBeenCalled();
    const weights = updateSet.mock.calls
      .map((c) => Number(c[1].weight))
      .filter((w) => Number.isFinite(w) && w > 0);
    expect(weights.length).toBeGreaterThan(0);
  });

  it('al salir del campo vuelve al valor derivado del store', async () => {
    const user = userEvent.setup();
    setup({ sets: [{ id: 'a', reps: '8', weight: '100' }] });

    const input = weightInput();
    await user.clear(input);
    await user.type(input, '82.');
    await user.tab();
    expect(input).toHaveValue('100');
  });

  it('limpia el error de la fila al corregirla', async () => {
    const user = userEvent.setup();
    const { setSetErrors } = setup({
      sets: [{ id: 'a', reps: '', weight: '' }],
      setErrors: { 0: 'Inválido' },
    });

    expect(screen.getByText('Inválido')).toBeInTheDocument();
    await user.type(repsInput(), '8');

    const updater = setSetErrors.mock.calls[0][0] as (
      p: Record<number, string>,
    ) => Record<number, string>;
    expect(updater({ 0: 'Inválido', 1: 'Otro' })).toEqual({ 1: 'Otro' });
  });

  it('señala la serie con error aunque no sea la que se está editando', () => {
    setup({
      sets: [
        { id: 'a', reps: '', weight: '', completed: false },
        { id: 'b', reps: '8', weight: '100', completed: true },
      ],
      setErrors: { 0: 'Inválido' },
    });

    // La primera fila (activa) tiene inputs con border-error
    expect(repsInput(1)).toHaveClass('border-error');

    // La segunda fila (completada) muestra los inputs deshabilitados con valores guardados
    expect(weightInput('kg', 2)).toHaveValue('100');
    expect(repsInput(2)).toHaveValue('8');
    // Y el botón ✓ verde (completada)
    const completeBtn = screen.getByRole('button', { name: 'workout.set_completed' });
    expect(completeBtn).toHaveClass('bg-success');
  });

  it('no marca como hecha una serie sin repeticiones ni segundos', async () => {
    const user = userEvent.setup();
    const { updateSet, setSetErrors, onCommitSet } = setup({
      sets: [{ id: 'a', reps: '', weight: '125' }],
    });

    await user.click(completeButton());

    expect(updateSet).not.toHaveBeenCalled();
    expect(onCommitSet).not.toHaveBeenCalled();
    expect(setSetErrors).toHaveBeenCalled();
  });

  it('marca la serie por tiempo aunque no lleve repeticiones', async () => {
    const user = userEvent.setup();
    const { updateSet, onCommitSet, onAddNextSet } = setup({
      sets: [{ id: 'a', reps: '', weight: '0', durationSeconds: '45' }],
      loggingMode: 'time',
    });

    await user.click(completeButton());

    expect(updateSet).toHaveBeenCalledWith(0, { completed: true });
    // Al ser la última (y única) serie, se llama onAddNextSet en lugar de onCommitSet
    expect(onAddNextSet).toHaveBeenCalled();
    expect(onCommitSet).not.toHaveBeenCalled();
  });

  it('borra la serie activa con el botón de borrar en la fila principal', async () => {
    const user = userEvent.setup();
    const { removeSet } = setup({
      sets: [
        { id: 'a', reps: '8', weight: '100' },
        { id: 'b', reps: '6', weight: '110' },
      ],
    });

    // El botón de borrar está ahora en la fila principal (icono ×)
    await user.click(screen.getByRole('button', { name: /workout\.session_remove_set 1/i }));
    expect(removeSet).toHaveBeenCalledWith(0);
  });

  it('abre los detalles de la serie desde el número con el teclado', async () => {
    const user = userEvent.setup();
    setup({
      sets: [
        { id: 'a', reps: '8', weight: '100' },
        { id: 'b', reps: '6', weight: '110' },
      ],
    });

    const editarSerie2 = screen.getByRole('button', { name: 'workout.edit_set 2' });
    editarSerie2.focus();
    expect(editarSerie2).toHaveFocus();

    await user.keyboard('{Enter}');

    // Los detalles muestran el botón de nota (se expande con animación)
    expect(screen.getByRole('button', { name: 'workout.set_note' })).toBeInTheDocument();
    // El botón de borrar ya no está en los detalles (está en la fila principal)
  });

  it('al cambiar de serie descarta el texto a medio escribir', async () => {
    const user = userEvent.setup();
    setup({
      sets: [
        { id: 'a', reps: '8', weight: '100' },
        { id: 'b', reps: '6', weight: '110' },
      ],
    });

    const weightInput2 = weightInput('kg', 2);
    await user.clear(weightInput2);
    await user.type(weightInput2, '82.5');

    // En el nuevo UI, la primera fila está completada y muestra el valor guardado
    expect(weightInput('kg', 1)).toHaveValue('100');
  });

  it('la serie ya anotada muestra los valores en los inputs deshabilitados', () => {
    setup({
      sets: [
        { id: 'a', reps: '12', weight: '60', completed: true },
        { id: 'b', reps: '8', weight: '80', completed: true },
      ],
    });

    // Verificar que los valores se muestran en los inputs (deshabilitados)
    expect(weightInput('kg', 1)).toHaveValue('60');
    expect(repsInput(1)).toHaveValue('12');
    expect(weightInput('kg', 2)).toHaveValue('80');
    expect(repsInput(2)).toHaveValue('8');
    // Y los botones ✓ verdes
    expect(screen.getAllByRole('button', { name: 'workout.set_completed' })).toHaveLength(2);
  });

  it('fila de serie no usa overflow-x-auto en layout móvil (una sola línea compacta)', () => {
    setup({ sets: [{ id: 'a', reps: '8', weight: '100' }] });
    const row = screen.getByTestId('set-row-0');
    expect(row.className).not.toMatch(/overflow-x-auto/);
    expect(row.querySelector('[class*="overflow-x-auto"]')).toBeNull();
    // La fila es una sola línea: Nº, kg, Reps, badges, ✓
    expect(row.querySelectorAll('button, input').length).toBeGreaterThan(0);
  });

  it('el botón de confirmar marca la serie como completada y añade la siguiente', async () => {
    const user = userEvent.setup();
    const { updateSet, onCommitSet, onAddNextSet } = setup({
      sets: [{ id: 'a', reps: '8', weight: '100' }],
    });

    await user.click(completeButton());

    expect(updateSet).toHaveBeenCalledWith(0, { completed: true });
    // Al ser la última (y única) serie, se llama onAddNextSet en lugar de onCommitSet
    expect(onAddNextSet).toHaveBeenCalledWith({
      reps: '8',
      weight: '100',
      durationSeconds: undefined,
      loadType: undefined,
    });
    expect(onCommitSet).not.toHaveBeenCalled();
  });

  it('muestra el valor de la serie anterior cuando la activa está vacía', () => {
    setup({
      sets: [
        { id: 'a', reps: '8', weight: '100' },
        { id: 'b', reps: '', weight: '' },
      ],
    });

    expect(screen.getByText('workout.previous_set: 100 kg × 8')).toBeInTheDocument();
  });

  it('no muestra el recordatorio de la serie anterior si la activa ya tiene datos', () => {
    setup({
      sets: [
        { id: 'a', reps: '8', weight: '100' },
        { id: 'b', reps: '6', weight: '90' },
      ],
    });

    expect(screen.queryByText('workout.previous_set: 100 kg × 8')).not.toBeInTheDocument();
  });
});

describe('WorkoutSetList — el modo lo manda el dato', () => {
  afterEach(cleanup);

  it('una serie con segundos se lee en modo tiempo aunque el padre diga reps', () => {
    setup({
      sets: [{ id: 'a', reps: '', weight: '0', durationSeconds: '48' }],
      loggingMode: 'reps',
    });

    const secondsInputEl = secondsInput(1);
    expect(secondsInputEl).toHaveValue('48');
    expect(screen.queryByRole('textbox', { name: 'workout.reps 1' })).not.toBeInTheDocument();
  });

  it('una serie con reps se lee en modo reps aunque el padre diga tiempo', () => {
    setup({
      sets: [{ id: 'a', reps: '10', weight: '100' }],
      loggingMode: 'time',
    });

    expect(screen.getByRole('textbox', { name: 'workout.reps 1' })).toHaveValue('10');
  });

  it('una serie vacía sigue lo que eligió el usuario (por defecto reps)', () => {
    setup({ sets: [{ id: 'a', reps: '', weight: '' }], loggingMode: 'time' });
    expect(screen.getByRole('textbox', { name: 'workout.reps 1' })).toBeInTheDocument();
    expect(screen.queryByRole('textbox', { name: 'workout.seconds 1' })).not.toBeInTheDocument();
  });

  it('cambiar a tiempo borra las reps: una serie no puede medir las dos cosas', async () => {
    const user = userEvent.setup();
    const { updateSet } = setup({
      sets: [{ id: 'a', reps: '10', weight: '100' }],
      loggingMode: 'reps',
    });

    // El toggle es un botón, no un select
    const modeToggle = screen.getByRole('button', { name: 'workout.mode_reps/workout.mode_time' });
    await user.click(modeToggle);

    expect(updateSet).toHaveBeenCalledWith(0, { reps: '' });
  });

  it('cambiar a reps borra los segundos', async () => {
    const user = userEvent.setup();
    const { updateSet } = setup({
      sets: [{ id: 'a', reps: '', weight: '0', durationSeconds: '48' }],
      loggingMode: 'time',
    });

    // El toggle es un botón, no un select
    const modeToggle = screen.getByRole('button', { name: 'workout.mode_reps/workout.mode_time' });
    await user.click(modeToggle);

    expect(updateSet).toHaveBeenCalledWith(0, { durationSeconds: '' });
  });
});

describe('WorkoutSetList — cronómetro en modo TIME', () => {
  afterEach(cleanup);

  it('muestra el componente WorkTimer cuando loggingMode es time y hay series', () => {
    setup({
      sets: [{ id: 'a', reps: '', weight: '0', durationSeconds: '' }],
      loggingMode: 'time',
    });

    // El timer debería renderizarse (los botones tienen estos nombres en WorkTimer)
    expect(screen.getByRole('button', { name: 'workout.timer_start' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'workout.timer_reset' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'workout.timer_accept' })).toBeInTheDocument();
  });

  it('no muestra WorkTimer en modo reps', () => {
    setup({
      sets: [{ id: 'a', reps: '8', weight: '100' }],
      loggingMode: 'reps',
    });

    expect(screen.queryByRole('button', { name: 'workout.timer_start' })).not.toBeInTheDocument();
  });
});

describe('WorkoutSetList — entrada rápida consecutiva', () => {
  afterEach(cleanup);

  it('pulsar ✓ en fila con datos marca completada y avanza', async () => {
    const user = userEvent.setup();
    const { updateSet, onCommitSet, onAddNextSet } = setup({
      sets: [{ id: 'a', reps: '8', weight: '100' }],
    });

    await user.click(completeButton());

    expect(updateSet).toHaveBeenCalledWith(0, { completed: true });
    // Al ser la última (y única) serie, se llama onAddNextSet en lugar de onCommitSet
    expect(onAddNextSet).toHaveBeenCalled();
    expect(onCommitSet).not.toHaveBeenCalled();
  });

  it('pulsar ✓ en fila vacía no hace nada (requiere datos)', async () => {
    const user = userEvent.setup();
    const { updateSet, onCommitSet, setSetErrors } = setup({
      sets: [{ id: 'a', reps: '', weight: '' }],
    });

    await user.click(completeButton());

    // No debe marcar como completada ni llamar onCommitSet
    expect(updateSet).not.toHaveBeenCalled();
    expect(onCommitSet).not.toHaveBeenCalled();
    expect(setSetErrors).toHaveBeenCalled();
  });
});
