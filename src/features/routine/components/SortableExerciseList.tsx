import { useTranslation } from 'react-i18next';
import { Edit, X, ChevronUp, ChevronDown } from '@shared/components/icons';
import {
  DndContext,
  closestCenter,
  KeyboardSensor,
  PointerSensor,
  useSensor,
  useSensors,
  type DragEndEvent,
} from '@dnd-kit/core';
import {
  SortableContext,
  sortableKeyboardCoordinates,
  useSortable,
  verticalListSortingStrategy,
  arrayMove,
} from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import type { RoutineExercise } from '@features/routine/stores/routineStore';
import { formatSegundos, planDurationOf, planModeOf } from '@features/routine/utils/planTarget';
import { Menu } from '@shared/components/icons';
import { LoadTypeBadge } from '@shared/components/LoadTypeBadge';

interface SortableExerciseListProps {
  exercises: RoutineExercise[];
  onReorder: (next: RoutineExercise[]) => void;
  onRemove: (index: number) => void;
  /** Sin esto no se pinta el lápiz: en una plantilla no hay nada que editar. */
  onEdit?: (index: number) => void;
}

/**
 * El objetivo del ejercicio, en una línea.
 *
 * Una serie por tiempo se lee «3 × 45 s»: pintar «3 series × 45» reutilizando el
 * campo de reps diría que hay que hacer 45 repeticiones de plancha.
 */
function subtitulo(ex: RoutineExercise, porLado: string): string {
  const sufijo = ex.perSide ? ` ${porLado}` : '';

  if (planModeOf(ex) === 'time') {
    const segundos = planDurationOf(ex);
    const cuanto = segundos != null ? formatSegundos(segundos) : '—';
    return `${ex.sets ?? '?'} × ${cuanto}${sufijo}`;
  }

  if (ex.sets == null && !ex.reps) return sufijo.trim();
  return `${ex.sets ?? '?'} series × ${ex.reps ?? '?'}${sufijo}`;
}

function SortableRow({
  exercise,
  encadenado,
  onRemove,
  onEdit,
  index,
  totalLength,
  onMoveUp,
  onMoveDown,
}: {
  exercise: RoutineExercise;
  /** Comparte superserie con la fila de arriba. */
  encadenado: boolean;
  onRemove: () => void;
  onEdit?: () => void;
  /** Posición actual en la lista (0-based). */
  index: number;
  /** Longitud total de la lista. */
  totalLength: number;
  /** Mover el ejercicio una posición hacia arriba. */
  onMoveUp?: () => void;
  /** Mover el ejercicio una posición hacia abajo. */
  onMoveDown?: () => void;
}) {
  const { t } = useTranslation();
  // El nombre es único por día (el selector de añadir filtra los ya presentes).
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: exercise.name,
  });

  const mode = planModeOf(exercise);
  const hasDuration =
    mode === 'time' && exercise.durationSeconds != null && exercise.durationSeconds > 0;
  const hasTargetWeight = exercise.targetWeight != null && exercise.targetWeight > 0;

  return (
    <div
      ref={setNodeRef}
      style={{ transform: CSS.Transform.toString(transform), transition }}
      className={`flex items-center justify-between px-3 py-3 rounded-md bg-surface-2 border border-line pr-4 ${
        isDragging ? 'opacity-60' : ''
      }`}
    >
      <div className="flex items-center gap-2 min-w-0">
        <button
          type="button"
          {...attributes}
          {...listeners}
          aria-label={t('library.reorder', { name: exercise.name })}
          className="h-11 w-11 -ml-1 flex items-center justify-center rounded-card text-fg-subtle touch-none cursor-grab active:cursor-grabbing"
        >
          <Menu className="w-4 h-4" />
        </button>
        <div className="min-w-0">
          <div className="flex items-center gap-1.5 min-w-0 flex-wrap">
            <div className="text-base font-medium text-fg truncate min-w-0">{exercise.name}</div>
            {/* Badge de modalidad de carga (v5.2) */}
            {exercise.load_type && exercise.load_type !== 'external' && (
              <LoadTypeBadge loadType={exercise.load_type} />
            )}
            {encadenado && (
              <span className="label-caps flex-shrink-0 rounded-pill bg-accent/15 px-1.5 py-0.5 text-accent">
                {t('routine.superset_label')}
              </span>
            )}
          </div>
          {subtitulo(exercise, t('routine.target_per_side')) && (
            <div className="text-xs mt-0.5 text-fg-subtle flex items-center gap-1.5 flex-wrap">
              {subtitulo(exercise, t('routine.target_per_side'))}
              {hasDuration && (
                <span className="label-caps px-1.5 py-0.5 rounded-sm bg-surface-3 text-fg-muted">
                  {t('routine.mode_time')}
                </span>
              )}
              {hasTargetWeight && (
                <span className="label-caps px-1.5 py-0.5 rounded-sm bg-surface-3 text-fg-muted">
                  {exercise.load_type === 'bodyweight_loaded'
                    ? `${t('routine.target_weight_lastre')}: ${exercise.targetWeight} kg`
                    : exercise.load_type === 'band_resistance'
                      ? `${t('routine.target_weight_band')}: ${exercise.targetWeight} kg`
                      : `${t('routine.target_weight_bodyweight')}: ${exercise.targetWeight} kg`}
                </span>
              )}
            </div>
          )}
        </div>
      </div>
      <div className="flex items-center shrink-0 gap-0.5">
        {onMoveUp && (
          <button
            type="button"
            onClick={onMoveUp}
            disabled={index === 0}
            aria-label={t('routine.move_up', { name: exercise.name })}
            className="h-10 w-10 flex items-center justify-center rounded-card text-fg-subtle disabled:opacity-30 disabled:cursor-not-allowed active:scale-[0.98] transition-transform p-1.5"
          >
            <ChevronUp className="h-4 w-4" />
          </button>
        )}
        {onMoveDown && (
          <button
            type="button"
            onClick={onMoveDown}
            disabled={index === totalLength - 1}
            aria-label={t('routine.move_down', { name: exercise.name })}
            className="h-10 w-10 flex items-center justify-center rounded-card text-fg-subtle disabled:opacity-30 disabled:cursor-not-allowed active:scale-[0.98] transition-transform p-1.5"
          >
            <ChevronDown className="h-4 w-4" />
          </button>
        )}
        {onEdit && (
          <button
            type="button"
            onClick={onEdit}
            aria-label={t('routine.edit_exercise', { name: exercise.name })}
            className="h-10 w-10 flex items-center justify-center rounded-card text-fg-subtle p-1.5"
          >
            <Edit className="h-4 w-4" />
          </button>
        )}
        <button
          type="button"
          onClick={onRemove}
          aria-label={t('library.remove_exercise', { name: exercise.name })}
          className="h-10 w-10 flex items-center justify-center rounded-card text-fg-subtle p-1.5"
        >
          <X className="h-4 w-4" />
        </button>
      </div>
    </div>
  );
}

export function SortableExerciseList({
  exercises,
  onReorder,
  onRemove,
  onEdit,
}: SortableExerciseListProps) {
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 6 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  );

  const handleDragEnd = (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over || active.id === over.id) return;
    const oldIndex = exercises.findIndex((e) => e.name === active.id);
    const newIndex = exercises.findIndex((e) => e.name === over.id);
    if (oldIndex < 0 || newIndex < 0) return;
    onReorder(arrayMove(exercises, oldIndex, newIndex));
  };

  return (
    <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={handleDragEnd}>
      <SortableContext items={exercises.map((e) => e.name)} strategy={verticalListSortingStrategy}>
        <div className="space-y-1.5">
          {exercises.map((ex, i) => (
            <SortableRow
              key={ex.name}
              exercise={ex}
              index={i}
              totalLength={exercises.length}
              // Solo la segunda fila del grupo en adelante lleva la etiqueta:
              // marcarla también en la primera repetiría la misma información
              // dos veces seguidas sin decir nada nuevo.
              encadenado={i > 0 && !!ex.supersetId && ex.supersetId === exercises[i - 1].supersetId}
              onRemove={() => onRemove(i)}
              onEdit={onEdit ? () => onEdit(i) : undefined}
              onMoveUp={() => onReorder(arrayMove(exercises, i, i - 1))}
              onMoveDown={() => onReorder(arrayMove(exercises, i, i + 1))}
            />
          ))}
        </div>
      </SortableContext>
    </DndContext>
  );
}
