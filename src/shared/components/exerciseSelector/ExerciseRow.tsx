import { useTranslation } from 'react-i18next';
import { MuscleGroupPills } from './MuscleGroupPills';
import { Check, Edit, Loader, Trash2 } from '@shared/components/icons';

export interface ExerciseOption {
  id: string;
  name: string;
  muscle_group: string;
  user_id: string | null;
}

interface ExerciseRowProps {
  exercise: ExerciseOption;
  userId: string;
  isActive: boolean;
  isEditing: boolean;
  editingValue: string;
  deletePending: boolean;
  updatePending: boolean;
  onSelect: () => void;
  onToggleEdit: () => void;
  onSetEditingValue: (value: string) => void;
  onDelete: (e: React.MouseEvent) => void;
  onSave: () => void;
}

export function ExerciseRow({
  exercise,
  userId,
  isActive,
  isEditing,
  editingValue,
  deletePending,
  updatePending,
  onSelect,
  onToggleEdit,
  onSetEditingValue,
  onDelete,
  onSave,
}: ExerciseRowProps) {
  const { t } = useTranslation();
  const isOwn = exercise.user_id === userId;
  return (
    <div className="flex flex-col">
      <div className="flex items-center">
        <button
          type="button"
          onClick={onSelect}
          className="flex-1 min-h-[48px] px-3 py-3 text-left flex items-center justify-between transition-colors text-fg bg-surface hover:bg-surface-2 active:bg-surface-3 relative z-10"
          role="option"
          aria-selected={isActive}
        >
          <span className="text-base font-medium text-fg">
            {exercise.name && exercise.name.trim() ? exercise.name : t('workout.exercise_fallback')}
          </span>
          {isOwn && (
            <span className="text-2xs px-1.5 py-0.5 rounded-sm font-medium ml-2 flex-shrink-0 bg-accent/10 text-accent">
              {t('workout.custom_badge')}
            </span>
          )}
        </button>
        {/* Editar grupo muscular (solo ejercicios propios) */}
        {isOwn && (
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              onToggleEdit();
            }}
            className="px-2 py-2 transition-colors relative z-10 text-fg-subtle"
            style={{ color: isEditing ? 'var(--interactive-primary)' : '' }}
            aria-label={t('library.edit_muscle_group', {
              name: exercise.name || t('workout.exercise_fallback'),
            })}
            title={t('library.edit_muscle_group', {
              name: exercise.name || t('workout.exercise_fallback'),
            })}
          >
            <Edit className="w-3.5 h-3.5" />
          </button>
        )}
        {isOwn && (
          <button
            type="button"
            onClick={onDelete}
            disabled={deletePending}
            className="px-2 py-2 transition-colors text-fg-subtle relative z-10"
            aria-label={t('library.delete_exercise', {
              name: exercise.name || t('workout.exercise_fallback'),
            })}
            title={t('library.delete_exercise', {
              name: exercise.name || t('workout.exercise_fallback'),
            })}
          >
            <Trash2 className="w-3.5 h-3.5" />
          </button>
        )}
      </div>
      {/* Inline muscle group editor */}
      {isEditing && (
        <div
          className="px-3 pb-3 pt-1"
          onMouseDown={(e) => e.preventDefault()}
          onTouchStart={(e) => e.stopPropagation()}
        >
          <MuscleGroupPills active={editingValue} onSelect={onSetEditingValue} className="mb-2" />
          <button
            type="button"
            onClick={onSave}
            disabled={updatePending}
            className="w-full flex items-center justify-center py-2 rounded-md text-sm font-semibold transition-transform active:scale-[0.98] bg-accent text-accent-on"
          >
            {updatePending ? (
              <Loader className="w-4 h-4 animate-spin" />
            ) : (
              <>
                <Check className="w-4 h-4 mr-2" />
                Guardar grupo muscular
              </>
            )}
          </button>
        </div>
      )}
    </div>
  );
}
