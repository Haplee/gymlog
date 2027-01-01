import { useTranslation } from 'react-i18next';
import { useState, useCallback, useEffect, useRef, useMemo } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { AnimatePresence } from 'framer-motion';
import { useExerciseSearch, trackRecentExercise } from '@shared/hooks/useExerciseSearch';
import {
  createCustomExercise,
  type CreateCustomExerciseInput,
} from '@shared/api/exerciseMutations';
import { MuscleGroupIcon } from '@shared/components/CardioIcons';
import { ConfirmDialog } from '@shared/components/ui';
import { supabase } from '@shared/lib/supabase';
import { DEFAULT_MUSCLE_GROUP } from '@shared/constants/muscleGroups';
import type { Exercise } from '@shared/lib/types';
import type { LoadType } from '@shared/lib/loadType';
import { toast } from 'sonner';
import { ExerciseRow, type ExerciseOption } from './exerciseSelector/ExerciseRow';
import { CreateExerciseForm } from './exerciseSelector/CreateExerciseForm';
import { Clock, Loader, Plus, Search, X } from '@shared/components/icons';
import { muscleGroupLabel } from '@shared/lib/muscleGroupLabel';
import { canonicalMuscleGroup } from '@shared/lib/muscleGroup';

/**
 * Montón de "lo último usado", no un grupo del catálogo.
 *
 * Va como centinela y no traducido: el desplegable compara este valor por
 * igualdad para decidir si pinta el reloj o el icono del músculo, y si aquí
 * hubiera un texto traducido esa comparación fallaría al cambiar de idioma.
 */
const GRUPO_RECIENTES = 'Recientes';

interface ExerciseSelectorProps {
  userId: string;
  onSelect: (exerciseId: string, isCustom: boolean) => void;
  activeExerciseId?: string | null;
  excludeIds?: string[];
  /**
   * Cómo se pinta el selector.
   *
   * - `inline`: el buscador queda siempre visible y la lista baja al enfocarlo.
   *   Es lo que usan la pantalla de entrenamiento y el picker de ejercicios.
   * - `modal`: la lista queda desplegada desde el principio, dentro del
   *   `BottomSheet` que la envuelve. Es lo que usa el editor de rutinas, donde
   *   la hoja ya es la capa modal y abrir otra por encima tapaba la primera.
   */
  variant?: 'inline' | 'modal';
  /** Callback al cerrar (solo tiene sentido dentro de una hoja modal). */
  onClose?: () => void;
  /** Filtro opcional para limitar los ejercicios mostrados (ej. solo press banca para Bilbo). */
  filter?: (exercise: ExerciseOption) => boolean;
  /** Título personalizado para el buscador cuando se usa un filtro. */
  filterTitle?: string;
}

/**
 * Alto del desplegable en línea.
 *
 * Se calcula contra la pantalla y no con un número fijo: `100dvh` encoge con
 * el teclado de Android, `env(safe-area-inset-bottom)` deja sitio a la franja
 * de gestos y `--bottom-nav-height` a la barra fija, que si no se descuenta
 * deja la última fila (crear ejercicio propio) tapada.
 */
const DROPDOWN_MAX_HEIGHT =
  'calc(100dvh - var(--bottom-nav-height) - var(--inset-bottom, env(safe-area-inset-bottom)) - 6rem)';

export function ExerciseSelector({
  userId,
  onSelect,
  activeExerciseId,
  excludeIds,
  variant = 'inline',
  onClose,
  filter,
  filterTitle,
}: ExerciseSelectorProps) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [isCreating, setIsCreating] = useState(false);
  const [newExerciseName, setNewExerciseName] = useState('');
  const [newExerciseMuscle, setNewExerciseMuscle] = useState(DEFAULT_MUSCLE_GROUP);
  const [newSecondaries, setNewSecondaries] = useState<Record<string, number>>({});
  const [newLoadType, setNewLoadType] = useState<LoadType>('external');
  const [newEquipment, setNewEquipment] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [editingMuscleId, setEditingMuscleId] = useState<string | null>(null);
  const [editingMuscleValue, setEditingMuscleValue] = useState('');
  /** Ejercicio pendiente de confirmar su borrado; null = nada que borrar. */
  const [exerciseToDelete, setExerciseToDelete] = useState<string | null>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  const {
    query,
    setQuery,
    exercises: searchExercises,
    recentIds,
    isLoading,
    isFocused,
    onFocus,
    onBlur,
  } = useExerciseSearch({ debounceMs: 250, userId });

  const isModal = variant === 'modal';

  const excludeSet = useMemo(() => new Set(excludeIds ?? []), [excludeIds]);
  const exercises = useMemo(() => {
    let filtered =
      excludeSet.size === 0
        ? searchExercises
        : searchExercises.filter((ex) => !excludeSet.has(ex.id));
    // Aplicar filtro personalizado si se proporciona (ej. solo press banca para Bilbo)
    if (filter) {
      filtered = filtered.filter(filter);
    }
    return filtered;
  }, [searchExercises, excludeSet, filter]);

  const createMutation = useMutation({
    mutationFn: (data: CreateCustomExerciseInput) => createCustomExercise(userId, data),
    onSuccess: (newExercise) => {
      // Se escribe en caché **antes** de avisar: quien recibe el `onSelect`
      // suele leer la lista desde el caché (`getQueryData`) y, si el refetch
      // todavía no ha llegado, el ejercicio recién creado no se encontraba y no
      // se añadía a la rutina. Con esto se usa al instante y el refetch solo
      // confirma lo que ya se tiene.
      queryClient.setQueryData<Exercise[]>(['exercises', userId], (prev) => {
        const actual = prev ?? [];
        if (actual.some((e) => e.id === newExercise.id)) return actual;
        return [
          {
            ...newExercise,
            user_id: userId,
            is_public: false,
          } as Exercise,
          ...actual,
        ];
      });
      queryClient.invalidateQueries({ queryKey: ['exercises'] });
      queryClient.invalidateQueries({ queryKey: ['exerciseLibrary'] });
      onSelect(newExercise.id, true);
      setIsCreating(false);
      setNewExerciseName('');
      setNewExerciseMuscle(DEFAULT_MUSCLE_GROUP);
      setNewSecondaries({});
      setNewLoadType('external');
      setNewEquipment('');
    },
    onError: (err) => {
      setError(err instanceof Error ? err.message : 'Error creando ejercicio');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: async (exerciseId: string) => {
      const { error } = await supabase.from('exercises').delete().eq('id', exerciseId);
      if (error) throw error;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['exercises'] });
      queryClient.invalidateQueries({ queryKey: ['exerciseLibrary'] });
      toast.success('Ejercicio eliminado');
    },
    onError: () => {
      toast.error('Error al eliminar ejercicio');
    },
  });

  const updateMuscleMutation = useMutation({
    mutationFn: async ({ id, muscle_group }: { id: string; muscle_group: string }) => {
      const { error } = await supabase.from('exercises').update({ muscle_group }).eq('id', id);
      if (error) throw error;
      // Mantener coherente el primario ponderado en exercise_muscles.
      const { data: existing } = await supabase
        .from('exercise_muscles')
        .select('muscle_group')
        .eq('exercise_id', id)
        .eq('role', 'primary')
        .maybeSingle();
      await supabase.from('exercise_muscles').delete().eq('exercise_id', id).eq('role', 'primary');
      await supabase
        .from('exercise_muscles')
        .upsert(
          { exercise_id: id, muscle_group, role: 'primary', weight: 100 },
          { onConflict: 'exercise_id,muscle_group' },
        );
      void existing;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['exercises'] });
      queryClient.invalidateQueries({ queryKey: ['exerciseLibrary'] });
      setEditingMuscleId(null);
      toast.success('Grupo muscular actualizado');
    },
    onError: () => {
      toast.error('Error al actualizar grupo muscular');
    },
  });

  const handleDeleteExercise = useCallback((e: React.MouseEvent, exerciseId: string) => {
    e.stopPropagation();
    setExerciseToDelete(exerciseId);
  }, []);

  const handleSelect = useCallback(
    (ex: ExerciseOption) => {
      trackRecentExercise(ex.id);
      onSelect(ex.id, ex.user_id === userId);
      setQuery('');
      if (onClose) onClose();
    },
    [onSelect, setQuery, userId, onClose],
  );

  const handleCreate = useCallback(() => {
    if (!newExerciseName.trim()) {
      setError(t('workout.name_required'));
      return;
    }
    setError(null);
    const secondaries = Object.entries(newSecondaries)
      .filter(([mg]) => mg !== newExerciseMuscle)
      .map(([muscle_group, weight]) => ({ muscle_group, weight }));
    createMutation.mutate({
      name: newExerciseName.trim(),
      muscle_group: newExerciseMuscle,
      secondaries,
      equipment: newEquipment || undefined,
      load_type: newLoadType,
      is_bodyweight: newLoadType !== 'external',
    });
  }, [
    newExerciseName,
    newExerciseMuscle,
    newSecondaries,
    newEquipment,
    newLoadType,
    createMutation,
    t,
  ]);

  const toggleSecondary = useCallback((mg: string) => {
    setNewSecondaries((prev) => {
      const next = { ...prev };
      if (mg in next) delete next[mg];
      else next[mg] = 30;
      return next;
    });
  }, []);

  const adjustSecondary = useCallback((mg: string, delta: number) => {
    setNewSecondaries((prev) => {
      const current = prev[mg] ?? 30;
      const value = Math.max(5, Math.min(100, current + delta));
      return { ...prev, [mg]: value };
    });
  }, []);

  const handleCancelCreate = useCallback(() => {
    setIsCreating(false);
    setNewExerciseName('');
    setError(null);
  }, []);

  const recentSet = useMemo(() => new Set(recentIds), [recentIds]);

  // Active exercise muscle group — used to surface same-group exercises first.
  // Se compara por grupo canónico: `muscle_group` puede traer compuestos
  // («Espalda / Potencia tracción») que si no parten la agrupación en cabeceras
  // falsas que parecen categorías nuevas.
  const activeMuscleGroup = useMemo(() => {
    if (!activeExerciseId) return null;
    const exercise = exercises.find((ex) => ex.id === activeExerciseId);
    return exercise ? canonicalMuscleGroup(exercise.muscle_group) : null;
  }, [activeExerciseId, exercises]);

  const groupedExercises = useMemo((): [string, ExerciseOption[]][] => {
    const recentExercises = exercises.filter((ex) => recentSet.has(ex.id));
    const rest = exercises.filter((ex) => !recentSet.has(ex.id));

    const result: [string, ExerciseOption[]][] = [];

    // Same muscle group first (if active exercise exists)
    if (activeMuscleGroup) {
      const sameGroup = rest.filter(
        (ex) => canonicalMuscleGroup(ex.muscle_group) === activeMuscleGroup,
      );
      if (sameGroup.length > 0) result.push([activeMuscleGroup, sameGroup]);
    }

    // Recientes
    if (recentExercises.length > 0) result.push([GRUPO_RECIENTES, recentExercises]);

    // Rest of groups
    const otherMap: Record<string, ExerciseOption[]> = {};
    rest.forEach((ex) => {
      const group = canonicalMuscleGroup(ex.muscle_group);
      if (group === activeMuscleGroup) return;
      if (!otherMap[group]) otherMap[group] = [];
      otherMap[group].push(ex);
    });
    Object.entries(otherMap).forEach(([group, exs]) => result.push([group, exs]));

    return result;
  }, [exercises, recentSet, activeMuscleGroup]);

  // En línea la lista cuelga del buscador; en modal está siempre desplegada.
  const isListOpen = isModal || isFocused || editingMuscleId !== null || isCreating;

  const closeList = useCallback(() => {
    inputRef.current?.blur();
    setEditingMuscleId(null);
    setIsCreating(false);
  }, []);

  // Escape cierra lo que haya abierto: el desplegable en línea, la hoja en modal.
  useEffect(() => {
    if (!isListOpen) return;
    const handler = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return;
      if (isCreating) {
        handleCancelCreate();
        return;
      }
      if (isModal) {
        onClose?.();
        return;
      }
      closeList();
    };
    document.addEventListener('keydown', handler);
    return () => document.removeEventListener('keydown', handler);
  }, [isListOpen, isCreating, isModal, onClose, handleCancelCreate, closeList]);

  const groupHeaderStyle: React.CSSProperties = {
    backgroundColor: 'var(--bg-surface-2)',
    color: 'var(--text-tertiary)',
    position: 'sticky',
    top: 0,
    zIndex: 5,
  };

  const renderGroupedExercises = () =>
    groupedExercises.map(([group, exs]) => (
      <div key={group}>
        {/* Group header */}
        <div
          className={`px-3 py-2 flex items-center gap-1.5 ${isModal ? 'px-1 py-3 gap-2' : ''}`}
          style={groupHeaderStyle}
        >
          {group === GRUPO_RECIENTES ? (
            <Clock className={`w-3 h-3 flex-shrink-0 text-fg-subtle ${isModal ? 'w-4 h-4' : ''}`} />
          ) : (
            <span
              className="flex-shrink-0"
              style={{
                color:
                  group === activeMuscleGroup
                    ? 'var(--interactive-primary)'
                    : 'var(--text-tertiary)',
              }}
            >
              <MuscleGroupIcon name={group} className={isModal ? 'w-4.5 h-4.5' : 'w-3.5 h-3.5'} />
            </span>
          )}
          <span
            className={
              isModal
                ? 'text-xs font-bold uppercase tracking-[0.12em] text-fg-muted'
                : 'text-2xs font-bold uppercase tracking-[0.12em] text-fg-subtle'
            }
          >
            {group === GRUPO_RECIENTES
              ? t('workout.group_recent')
              : group === activeMuscleGroup
                ? t('workout.group_suggested', {
                    group: muscleGroupLabel(group, t),
                  })
                : muscleGroupLabel(group, t)}
          </span>
        </div>

        {/* Exercise rows */}
        {exs.map((ex) => (
          <ExerciseRow
            key={ex.id}
            exercise={ex}
            userId={userId}
            isActive={activeExerciseId === ex.id}
            isEditing={editingMuscleId === ex.id}
            editingValue={editingMuscleValue}
            deletePending={deleteMutation.isPending}
            updatePending={updateMuscleMutation.isPending}
            onSelect={() => handleSelect(ex)}
            onToggleEdit={() => {
              if (editingMuscleId === ex.id) {
                setEditingMuscleId(null);
                requestAnimationFrame(() => inputRef.current?.focus());
              } else {
                setEditingMuscleId(ex.id);
                setEditingMuscleValue(ex.muscle_group);
              }
            }}
            onSetEditingValue={setEditingMuscleValue}
            onDelete={(e) => handleDeleteExercise(e, ex.id)}
            onSave={() =>
              updateMuscleMutation.mutate({
                id: ex.id,
                muscle_group: editingMuscleValue,
              })
            }
          />
        ))}
      </div>
    ));

  const listId = isModal ? 'exercise-list-modal' : 'exercise-list';

  const searchInput = (
    <div className="relative">
      <Search
        className={`absolute left-3 top-1/2 -translate-y-1/2 text-fg-subtle ${
          isModal ? 'left-4 w-5 h-5' : 'w-4 h-4'
        }`}
        aria-hidden="true"
      />
      <input
        ref={inputRef}
        type="text"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        onFocus={onFocus}
        onBlur={onBlur}
        placeholder={filterTitle ? t(filterTitle) : t('search.placeholder')}
        aria-label={filterTitle ? t(filterTitle) : t('search.placeholder')}
        aria-expanded={isListOpen}
        aria-controls={listId}
        className={`w-full rounded-card outline-none transition-colors bg-surface-2 border border-line-strong text-fg ${
          isModal
            ? 'pl-12 pr-12 py-3.5 text-base placeholder:text-fg-muted'
            : 'pl-10 pr-10 py-2.5 text-sm'
        }`}
      />
      {query && (
        <button
          type="button"
          onClick={() => setQuery('')}
          className={`absolute right-1 top-1/2 flex h-11 w-11 -translate-y-1/2 items-center justify-center rounded-full ${
            isModal ? 'right-3' : ''
          }`}
          aria-label={t('search.clear')}
        >
          <X className="w-4 h-4 text-fg-subtle" />
        </button>
      )}
    </div>
  );

  // Botón "Crear ejercicio" movido arriba del todo (antes de los grupos)
  const createExerciseButton = !isLoading && !isCreating && (
    <button
      type="button"
      onClick={() => {
        setIsCreating(true);
        setQuery('');
      }}
      className={`w-full text-left transition-colors text-accent border-b border-line hover:bg-hover active:bg-hover ${
        isModal
          ? 'px-4 py-3.5 text-base flex items-center gap-3'
          : 'px-3 py-2.5 text-sm flex items-center gap-2'
      }`}
    >
      <Plus className={isModal ? 'w-5 h-5 flex-shrink-0' : 'w-4 h-4'} />
      <span className={isModal ? 'font-medium' : ''}>{t('workout.create_custom_exercise')}</span>
    </button>
  );

  const listBody = (
    <>
      {isLoading && (
        <div className="flex items-center justify-center p-4">
          <Loader className="w-5 h-5 animate-spin text-fg-subtle" />
        </div>
      )}

      {!isLoading && exercises.length === 0 && query && (
        <div className="p-4 text-center text-sm text-fg-subtle">
          {t('search.no_results', { query })}
        </div>
      )}

      {createExerciseButton}

      {!isLoading && exercises.length > 0 && <div className="py-1">{renderGroupedExercises()}</div>}

      {isCreating && (
        <CreateExerciseForm
          name={newExerciseName}
          onNameChange={setNewExerciseName}
          muscle={newExerciseMuscle}
          onMuscleChange={setNewExerciseMuscle}
          secondaries={newSecondaries}
          onToggleSecondary={toggleSecondary}
          onAdjustSecondary={adjustSecondary}
          equipment={newEquipment}
          onEquipmentChange={setNewEquipment}
          loadType={newLoadType}
          onLoadTypeChange={setNewLoadType}
          error={error}
          isPending={createMutation.isPending}
          onCancel={handleCancelCreate}
          onCreate={handleCreate}
        />
      )}

      {/* Espacio extra al final para que el último elemento no quede pillado contra la barra de navegación inferior */}
      <div className="h-24" aria-hidden="true" />
    </>
  );

  return (
    <div className={isModal ? 'flex min-h-0 flex-col' : 'relative'}>
      {searchInput}

      {/* Borrar un ejercicio propio se pregunta con el diálogo de la app, no con
          el del sistema: es destructivo y arrastra su historial. */}
      <ConfirmDialog
        open={exerciseToDelete !== null}
        title={t('workout.confirm_delete_exercise')}
        confirmLabel={t('common.delete')}
        variant="danger"
        onConfirm={() => {
          if (exerciseToDelete) deleteMutation.mutate(exerciseToDelete);
          setExerciseToDelete(null);
        }}
        onCancel={() => setExerciseToDelete(null)}
      />

      {isModal ? (
        <div
          id={listId}
          role="listbox"
          tabIndex={0}
          aria-label={t('workout.select_exercise')}
          className="mt-2 min-h-0 flex-1 overflow-y-auto overscroll-contain bg-surface rounded-card pb-[calc(var(--bottom-nav-height,52px)+var(--inset-bottom,env(safe-area-inset-bottom))+1rem)]"
        >
          {listBody}
        </div>
      ) : (
        <>
          <AnimatePresence>
            {isListOpen && (
              <div
                id={listId}
                role="listbox"
                tabIndex={0}
                aria-label={t('workout.select_exercise')}
                className="relative z-50 mt-1.5 overflow-y-auto rounded-card bg-surface min-h-0 pb-[calc(var(--bottom-nav-height,52px)+var(--inset-bottom,env(safe-area-inset-bottom))+1rem)]"
                style={{ maxHeight: DROPDOWN_MAX_HEIGHT }}
                onMouseDown={(e) => {
                  const target = e.target as HTMLElement;
                  if (target.closest('input, select, textarea')) return;
                  e.preventDefault();
                }}
              >
                {listBody}
              </div>
            )}
          </AnimatePresence>

          {/* Fondo para cerrar el desplegable al pulsar fuera. */}
          {isListOpen && (
            <div className="fixed inset-0 z-40" aria-hidden="true" onClick={closeList} />
          )}
        </>
      )}
    </div>
  );
}
