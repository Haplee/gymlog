import type { CardioSession } from '@features/cardio/stores/cardioStore';
import type { HealthSession } from '@features/wearables/types';
import type { WorkoutWithSets } from '@shared/lib/types';

/** Vistas del historial. Vive aquí para que hooks y componentes no se importen entre sí. */
export type HistoryView = 'all' | 'workouts' | 'sets' | 'cardio';

/** Una entrada del timeline: entreno de fuerza, cardio o sesión del agregador de salud. */
export type TimelineItem =
  | { kind: 'workout'; data: WorkoutWithSets; date: Date }
  | { kind: 'cardio'; data: CardioSession; date: Date }
  | { kind: 'health'; data: HealthSession; date: Date };

/** Día del timeline con todas sus entradas. */
export interface TimelineGroup {
  date: string;
  items: TimelineItem[];
}

/** Entrenos de fuerza de un mismo día, con sus totales para la cabecera. */
export interface GroupedWorkout {
  date: string;
  workouts: WorkoutWithSets[];
  totalSets: number;
  totalVolume: number;
}
