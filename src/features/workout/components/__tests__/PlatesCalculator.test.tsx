// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { PlatesCalculator } from '../PlatesCalculator';
import { resources } from '@shared/lib/i18n/resources';

const ES = resources.es.translation as unknown as Record<string, unknown>;

function t(k: string, params?: Record<string, string | number>): string {
  const valor = k
    .split('.')
    .reduce<unknown>((nodo, parte) => (nodo as Record<string, unknown> | undefined)?.[parte], ES);
  const texto = typeof valor === 'string' ? valor : k;
  return Object.entries(params ?? {}).reduce(
    (t2, [clave, valor2]) => t2.replaceAll(`{{${clave}}}`, String(valor2)),
    texto,
  );
}

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (k: string, p?: Record<string, string | number>) => t(k, p) }),
}));

const { availablePlatesKgRef } = vi.hoisted(() => ({
  availablePlatesKgRef: { current: [] as number[] },
}));

vi.mock('@shared/stores/settingsStore', () => ({
  useSettingsStore: (selector: (s: { availablePlatesKg: number[] }) => unknown) =>
    selector({ availablePlatesKg: availablePlatesKgRef.current }),
}));

function setup(initialTargetKg: number) {
  return render(
    <PlatesCalculator
      open
      initialTargetKg={initialTargetKg}
      exerciseId="ex-1"
      loadType="external"
      equipment="Barra"
      onClose={vi.fn()}
    />,
  );
}

describe('PlatesCalculator', () => {
  beforeEach(() => {
    availablePlatesKgRef.current = [];
  });

  afterEach(cleanup);

  it('usa discos olímpicos y lo avisa cuando el gimnasio no tiene discos configurados', () => {
    setup(100);

    expect(
      screen.getByText('Sin discos configurados: se usan los olímpicos estándar.'),
    ).toBeInTheDocument();
    expect(screen.getByText('Por lado: 40 kg')).toBeInTheDocument();
    const result = screen
      .getByText('A cada lado de la barra')
      .closest<HTMLElement>('div.rounded-md');
    expect(result).not.toBeNull();
    const breakdown = within(result as HTMLElement);
    expect(breakdown.getByText('25')).toBeInTheDocument();
    expect(breakdown.getByText('15')).toBeInTheDocument();
  });

  it('avisa cuando los discos disponibles no pueden alcanzar el objetivo', () => {
    availablePlatesKgRef.current = [5];
    setup(21);

    expect(
      screen.getByText('No se puede cargar ese peso con los discos disponibles.'),
    ).toBeInTheDocument();
    expect(screen.getByText('No exacto: sobran 0.5 kg por lado')).toBeInTheDocument();
  });

  it('abre la hoja al 90% de altura y deja el contenido desplazable', () => {
    setup(100);

    expect(screen.getByRole('dialog')).toHaveStyle({ maxHeight: '90dvh' });
    expect(document.querySelector('.min-h-0.overflow-y-auto')).not.toBeNull();
  });
});
