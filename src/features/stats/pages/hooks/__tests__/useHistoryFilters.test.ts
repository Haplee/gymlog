// @vitest-environment jsdom
import type { ReactNode } from 'react';
import { createElement } from 'react';
import { act, renderHook, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { WorkoutSetWithDetails } from '@shared/lib/types';
import { useHistoryFilters } from '../useHistoryFilters';

const api = vi.hoisted(() => ({ fetchRecentSets: vi.fn() }));
vi.mock('@shared/api/queries', () => ({ fetchRecentSets: api.fetchRecentSets }));

const row = (
  id: string,
  exercise: string,
  startedAt: string,
  notes: string | null = null,
): WorkoutSetWithDetails =>
  ({
    id,
    exercise: { name: exercise },
    workout: { started_at: startedAt },
    notes,
  }) as unknown as WorkoutSetWithDetails;

const rows = [
  row('1', 'Press banca', '2026-01-05T10:00:00', 'nota de banca'),
  row('2', 'Sentadilla', '2026-01-04T10:00:00'),
  row('3', 'Press banca', '2026-01-03T10:00:00'),
];

function setup() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  const wrapper = ({ children }: { children: ReactNode }) =>
    createElement(QueryClientProvider, { client }, children);
  return renderHook(() => useHistoryFilters('u1'), { wrapper });
}

describe('useHistoryFilters', () => {
  beforeEach(() => {
    api.fetchRecentSets.mockReset();
    api.fetchRecentSets.mockResolvedValue(rows);
  });

  it('no pide las series hasta que se abre la vista «Series»', async () => {
    const { result } = setup();

    expect(result.current.view).toBe('all');
    expect(api.fetchRecentSets).not.toHaveBeenCalled();

    act(() => result.current.setView('sets'));

    await waitFor(() => expect(result.current.filteredSets).toHaveLength(3));
    expect(api.fetchRecentSets).toHaveBeenCalledWith('u1');
    expect(result.current.exercises).toEqual(['Press banca', 'Sentadilla']);
  });

  it('ordena por fecha descendente y filtra por ejercicio y texto', async () => {
    const { result } = setup();
    act(() => result.current.setView('sets'));
    await waitFor(() => expect(result.current.filteredSets).toHaveLength(3));

    expect(result.current.filteredSets.map((s) => s.id)).toEqual(['1', '2', '3']);

    act(() => result.current.setFilterExercise('Sentadilla'));
    expect(result.current.filteredSets.map((s) => s.id)).toEqual(['2']);

    act(() => result.current.setFilterExercise(''));
    act(() => result.current.setSearchText('  BANCA '));
    expect(result.current.filteredSets.map((s) => s.id)).toEqual(['1', '3']);

    act(() => result.current.setSearchText('banca'));
    act(() => result.current.setSearchText('nota'));
    expect(result.current.filteredSets.map((s) => s.id)).toEqual(['1']);
  });
});
