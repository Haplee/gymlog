import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { m } from 'framer-motion';
import { Check } from '@shared/components/icons';
import { useRestTimerStore } from '@features/workout/stores/restTimerStore';
import { useSettingsStore } from '@shared/stores/settingsStore';

export interface SupersetMember {
  /** Índice del ejercicio dentro de la sesión (dirección de las acciones del store). */
  exerciseIndex: number;
  name: string;
  /** Series que el plan tiene previstas para este ejercicio. */
  targetSets?: number;
}

interface Props {
  members: SupersetMember[];
  /** Se avisa al cerrar la ronda: es cuando toca el descanso, no antes. */
  onRoundComplete?: (ronda: number) => void;
}

/**
 * Control de ronda de una superserie.
 *
 * Una superserie no es «dos ejercicios seguidos»: es serie 1 de A, serie 1 de B,
 * descanso, y así hasta cerrar el número de vueltas del plan. Este control marca
 * cada serie en el orden en que se hacen —al confirmar la de A se señaliza B— y
 * **el descanso arranca al cerrar la ronda**, no entre los dos ejercicios.
 *
 * Vive en la sesión y no en el store porque es estado de pantalla: si alguien
 * recarga a mitad de ronda, volver a la primera serie de la ronda es lo menos
 * sorpresivo.
 */
export function SupersetRoundControl({ members, onRoundComplete }: Props) {
  const { t } = useTranslation();
  /** Índices marcados en la ronda en curso. */
  const [hechos, setHechos] = useState<number[]>([]);
  const [ronda, setRonda] = useState(1);

  if (members.length < 2) return null;

  /** Vueltas previstas: las manda el ejercicio con más series del grupo. */
  const vueltas = Math.max(1, ...members.map((mbr) => mbr.targetSets ?? 1));
  const todosHechos = members.every((mbr) => hechos.includes(mbr.exerciseIndex));

  const marcar = (exerciseIndex: number) => {
    if (hechos.includes(exerciseIndex)) return;
    const siguientes = [...hechos, exerciseIndex];
    setHechos(siguientes);

    // La ronda se cierra cuando todos han marcado su serie: ahí empieza el
    // descanso, y la siguiente ronda vuelve a empezar en el primero.
    if (members.every((mbr) => siguientes.includes(mbr.exerciseIndex))) {
      const segundos = useSettingsStore.getState().restDuration;
      if (segundos > 0) useRestTimerStore.getState().start(segundos);
      onRoundComplete?.(ronda);
      if (ronda < vueltas) {
        setRonda(ronda + 1);
        setHechos([]);
      }
    }
  };

  return (
    <div className="mt-2 rounded-md border border-line bg-surface-2 p-2">
      <div className="flex items-center justify-between gap-2">
        <span className="label-caps text-accent">
          {t('routine.superset_round', { n: ronda, total: vueltas })}
        </span>
        {todosHechos && ronda >= vueltas && (
          <span className="label-caps text-success">{t('routine.superset_all_done')}</span>
        )}
      </div>

      <ul className="mt-1.5 space-y-1.5">
        {members.map((mbr) => {
          const hecho = hechos.includes(mbr.exerciseIndex);
          // La serie que toca dentro de la ronda: la primera sin marcar.
          const siguiente = !hecho && !todosHechos;
          return (
            <li key={mbr.exerciseIndex}>
              <m.button
                type="button"
                onClick={() => marcar(mbr.exerciseIndex)}
                disabled={hecho}
                whileTap={{ scale: 0.97 }}
                aria-pressed={hecho}
                aria-label={t('routine.superset_mark_set', {
                  exercise: mbr.name,
                  n: ronda,
                })}
                className={`flex min-h-11 w-full items-center gap-2 rounded-sm border px-2.5 text-left text-sm transition-colors ${
                  hecho
                    ? 'border-success/40 bg-success/10 text-success'
                    : siguiente
                      ? 'border-accent bg-accent/10 text-fg'
                      : 'border-line bg-surface text-fg-muted'
                }`}
              >
                <Check
                  className={`h-4 w-4 flex-shrink-0 ${hecho ? 'opacity-100' : 'opacity-30'}`}
                  strokeWidth={3}
                  aria-hidden="true"
                />
                <span className="min-w-0 flex-1 truncate">{mbr.name}</span>
                <span className="label-caps flex-shrink-0 tabular">
                  {hecho ? t('routine.superset_set_done') : `${ronda}/${vueltas}`}
                </span>
              </m.button>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
