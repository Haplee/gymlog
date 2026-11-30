export interface GymLogSet {
  exercise: string;
  set_num: number;
  reps: number;
  weight: number;
  is_warmup: boolean;
  rpe: number | null;
  notes: string | null;
}

export interface GymLogWorkout {
  started_at: string;
  finished_at: string;
  sets: GymLogSet[];
}

export interface GymLogExport {
  app: string;
  version: number;
  exported_at: string;
  workouts: GymLogWorkout[];
}

export interface DailyHybridLoad {
  date: string; // YYYY-MM-DD
  rawNeuromuscularScore: number;
  equivalentCardioLoad: number;
  fitbitCardioLoad: number;
  hybridTotalLoad: number;
  effectiveSets: number;
  hybridAcwr?: number;
}

const COMPOUND_KEYWORDS = [
  'sentadilla',
  'press banca',
  'remo con barra',
  'jalón',
  'salto',
  'peso muerto',
  'cargada',
];
const ISOLATION_KEYWORDS = ['bíceps', 'tríceps', 'crunch', 'pallof', 'extensión'];

function getExerciseMultiplier(exerciseName: string): number {
  const name = exerciseName.toLowerCase().trim();
  if (COMPOUND_KEYWORDS.some((kw) => name.includes(kw))) return 1.35;
  if (ISOLATION_KEYWORDS.some((kw) => name.includes(kw))) return 0.7;
  return 1.0;
}

function getEffectiveWeight(exerciseName: string, weight: number, bodyWeightKg: number): number {
  if (weight > 0) return weight;
  const name = exerciseName.toLowerCase();
  if (name.includes('flexiones')) return bodyWeightKg * 0.65;
  if (name.includes('salto')) return bodyWeightKg * 1.0;
  return bodyWeightKg * 0.5;
}

function getRpeFactor(rpe: number | null): number {
  const safeRpe = rpe ?? 8.0;
  return 0.5 + 0.5 * Math.exp(0.35 * (safeRpe - 6));
}

export function calculateDailyHybridLoad(
  gymlogData: GymLogExport,
  fitbitDailyCardioLoad: Record<string, number>,
  bodyWeightKg = 104,
): DailyHybridLoad[] {
  const dailyMap = new Map<string, { rawScore: number; sets: number }>();

  for (const workout of gymlogData.workouts) {
    if (!workout.sets || workout.sets.length === 0) continue;

    const localDate = new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Europe/Madrid',
    }).format(new Date(workout.started_at));

    const current = dailyMap.get(localDate) ?? { rawScore: 0, sets: 0 };

    for (const set of workout.sets) {
      if (set.is_warmup || set.reps <= 0) continue;

      const exerciseLabel = set.exercise.trim() || 'accesorio_sin_nombre';
      const effectiveWeight = getEffectiveWeight(exerciseLabel, set.weight, bodyWeightKg);
      const rpeFactor = getRpeFactor(set.rpe);
      const typeMultiplier = getExerciseMultiplier(exerciseLabel);

      const setLoad = (effectiveWeight / bodyWeightKg) * set.reps * rpeFactor * typeMultiplier;

      current.rawScore += setLoad;
      current.sets += 1;
    }

    dailyMap.set(localDate, current);
  }

  const allDates = new Set([...dailyMap.keys(), ...Object.keys(fitbitDailyCardioLoad)]);

  const sortedDaily = Array.from(allDates)
    .sort()
    .map((date) => {
      const gym = dailyMap.get(date) ?? { rawScore: 0, sets: 0 };
      const fitbitLoad = fitbitDailyCardioLoad[date] ?? 0;

      const equivalentCardioLoad = gym.rawScore > 0 ? 6.5 * Math.log(1 + gym.rawScore / 12) : 0;
      const hybridTotalLoad = fitbitLoad + 0.85 * equivalentCardioLoad;

      return {
        date,
        rawNeuromuscularScore: Number(gym.rawScore.toFixed(2)),
        equivalentCardioLoad: Number(equivalentCardioLoad.toFixed(2)),
        fitbitCardioLoad: Number(fitbitLoad.toFixed(2)),
        hybridTotalLoad: Number(hybridTotalLoad.toFixed(2)),
        effectiveSets: gym.sets,
      };
    });

  // Cálculo de ACWR Híbrido (media móvil aguda 7d / media móvil crónica 28d)
  return sortedDaily.map((day, idx, arr) => {
    const acuteSlice = arr.slice(Math.max(0, idx - 6), idx + 1);
    const chronicSlice = arr.slice(Math.max(0, idx - 27), idx + 1);

    const acuteMean = acuteSlice.reduce((sum, d) => sum + d.hybridTotalLoad, 0) / acuteSlice.length;
    const chronicMean =
      chronicSlice.reduce((sum, d) => sum + d.hybridTotalLoad, 0) / chronicSlice.length;

    const hybridAcwr = chronicMean > 0 ? Number((acuteMean / chronicMean).toFixed(2)) : 1.0;

    return {
      ...day,
      hybridAcwr,
    };
  });
}
