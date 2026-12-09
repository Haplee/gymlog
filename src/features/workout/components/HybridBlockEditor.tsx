import { useId, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import {
  HybridConfigError,
  type HybridBlockConfig,
  type HybridEngineType,
} from '../lib/hybridBlocks';
import { Plus, Trash2 } from '@shared/components/icons';

interface StationRow {
  key: string;
  name: string;
  seconds: string;
}

interface IntervalRow {
  key: string;
  seconds: string;
  distance: string;
}

interface Props {
  onStart: (config: HybridBlockConfig) => void;
}

let rowSeq = 0;
const nextKey = () => `row-${rowSeq++}`;

function toNumber(value: string): number {
  const n = Number(value.trim());
  return Number.isFinite(n) && n > 0 ? n : 0;
}

const TYPES: HybridEngineType[] = ['amrap', 'circuit', 'interval_run', 'timed_test'];

/**
 * Editor mínimo de bloques híbridos. No pretende ser un constructor de rutinas:
 * cubre lo justo para arrancar un bloque y validar la configuración con la
 * misma `buildTimeline` que usará el motor.
 */
export function HybridBlockEditor({ onStart }: Props) {
  const { t } = useTranslation();
  const id = useId();
  const [type, setType] = useState<HybridEngineType>('amrap');
  const [capSeconds, setCapSeconds] = useState('600');
  const [prepareSeconds, setPrepareSeconds] = useState('0');
  const [restSeconds, setRestSeconds] = useState('30');
  const [rounds, setRounds] = useState('3');
  const [openEnded, setOpenEnded] = useState(false);
  const [stations, setStations] = useState<StationRow[]>([
    { key: nextKey(), name: '', seconds: '30' },
  ]);
  const [intervals, setIntervals] = useState<IntervalRow[]>([
    { key: nextKey(), seconds: '60', distance: '' },
  ]);
  const [error, setError] = useState<string | null>(null);

  const buildConfig = (): HybridBlockConfig => {
    switch (type) {
      case 'amrap':
        return {
          type,
          workSeconds: toNumber(capSeconds),
          restSeconds: toNumber(restSeconds),
          prepareSeconds: toNumber(prepareSeconds),
        };
      case 'timed_test':
        return {
          type,
          openEnded,
          workSeconds: openEnded ? undefined : toNumber(capSeconds),
          prepareSeconds: toNumber(prepareSeconds),
        };
      case 'circuit':
        return {
          type,
          rounds: toNumber(rounds),
          restSeconds: toNumber(restSeconds),
          prepareSeconds: toNumber(prepareSeconds),
          stations: stations.map((station) => ({
            name: station.name,
            durationSeconds: toNumber(station.seconds),
          })),
        };
      case 'interval_run':
        return {
          type,
          restSeconds: toNumber(restSeconds),
          prepareSeconds: toNumber(prepareSeconds),
          intervals: intervals.map((interval) => ({
            durationSeconds: toNumber(interval.seconds) || null,
            distanceMeters: toNumber(interval.distance) || null,
          })),
        };
      default: {
        // Exhaustiveness check: if type is not one of the known HybridEngineType values,
        // TypeScript will error here if a new type is added to HybridEngineType but not handled here.
        const _exhaustive: never = type;
        throw new Error(`Unknown hybrid block type: ${_exhaustive}`);
      }
    }
  };

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    try {
      onStart(buildConfig());
      setError(null);
    } catch (caught) {
      // La causa real importa poco aquí: el usuario necesita saber que la
      // configuración no puede ejecutarse y corregirla.
      if (caught instanceof HybridConfigError) setError(t('workout.hybrid.invalid_config'));
      else throw caught;
    }
  };

  const updateStation = (key: string, patch: Partial<StationRow>) =>
    setStations((rows) => rows.map((row) => (row.key === key ? { ...row, ...patch } : row)));

  const updateInterval = (key: string, patch: Partial<IntervalRow>) =>
    setIntervals((rows) => rows.map((row) => (row.key === key ? { ...row, ...patch } : row)));

  const fieldClass =
    'min-h-11 w-full rounded-sm bg-surface-3 px-3 text-sm text-fg placeholder:text-fg-subtle focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent';

  return (
    <form onSubmit={handleSubmit} className="space-y-3 rounded-card bg-surface-2 p-4">
      <div>
        <label htmlFor={`${id}-type`} className="label-caps text-fg-subtle">
          {t('workout.hybrid.type_label')}
        </label>
        <select
          id={`${id}-type`}
          value={type}
          onChange={(event) => setType(event.target.value as HybridEngineType)}
          className={`${fieldClass} mt-1`}
        >
          {TYPES.map((option) => (
            <option key={option} value={option}>
              {t(`workout.hybrid.type_${option}`)}
            </option>
          ))}
        </select>
      </div>

      {type !== 'circuit' && type !== 'interval_run' && (
        <div className="grid grid-cols-2 gap-2">
          {type === 'timed_test' && (
            <label className="col-span-2 flex min-h-11 items-center gap-2 text-sm text-fg">
              <input
                type="checkbox"
                checked={openEnded}
                onChange={(event) => setOpenEnded(event.target.checked)}
                className="h-4 w-4 accent-accent"
              />
              {t('workout.hybrid.open_ended')}
            </label>
          )}
          {!(type === 'timed_test' && openEnded) && (
            <div>
              <label htmlFor={`${id}-cap`} className="label-caps text-fg-subtle">
                {t('workout.hybrid.cap_seconds')}
              </label>
              <input
                id={`${id}-cap`}
                inputMode="numeric"
                value={capSeconds}
                onChange={(event) => setCapSeconds(event.target.value)}
                className={`${fieldClass} mt-1`}
              />
            </div>
          )}
        </div>
      )}

      {type === 'circuit' && (
        <div>
          <div className="grid grid-cols-2 gap-2">
            <div>
              <label htmlFor={`${id}-rounds`} className="label-caps text-fg-subtle">
                {t('workout.hybrid.rounds')}
              </label>
              <input
                id={`${id}-rounds`}
                inputMode="numeric"
                value={rounds}
                onChange={(event) => setRounds(event.target.value)}
                className={`${fieldClass} mt-1`}
              />
            </div>
          </div>
          <p className="label-caps mt-3 text-fg-subtle">{t('workout.hybrid.stations')}</p>
          <ul className="mt-1 space-y-2">
            {stations.map((station) => (
              <li key={station.key} className="flex items-end gap-2">
                <div className="min-w-0 flex-1">
                  <label htmlFor={`${station.key}-name`} className="sr-only">
                    {t('workout.hybrid.station_name')}
                  </label>
                  <input
                    id={`${station.key}-name`}
                    value={station.name}
                    onChange={(event) => updateStation(station.key, { name: event.target.value })}
                    placeholder={t('workout.hybrid.station_name')}
                    className={fieldClass}
                  />
                </div>
                <div className="w-24">
                  <label htmlFor={`${station.key}-seconds`} className="sr-only">
                    {t('workout.hybrid.station_seconds')}
                  </label>
                  <input
                    id={`${station.key}-seconds`}
                    inputMode="numeric"
                    value={station.seconds}
                    onChange={(event) =>
                      updateStation(station.key, { seconds: event.target.value })
                    }
                    placeholder={t('workout.hybrid.station_seconds')}
                    className={fieldClass}
                  />
                </div>
                <button
                  type="button"
                  onClick={() =>
                    setStations((rows) =>
                      rows.length > 1 ? rows.filter((r) => r.key !== station.key) : rows,
                    )
                  }
                  aria-label={t('workout.hybrid.remove_station')}
                  className="flex h-11 w-11 flex-shrink-0 items-center justify-center rounded-sm text-fg-subtle active:bg-hover"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </li>
            ))}
          </ul>
          <button
            type="button"
            onClick={() =>
              setStations((rows) => [...rows, { key: nextKey(), name: '', seconds: '30' }])
            }
            className="mt-2 flex min-h-11 items-center gap-2 rounded-pill bg-surface-3 px-4 text-sm font-semibold text-fg-muted active:scale-95"
          >
            <Plus className="h-4 w-4" />
            {t('workout.hybrid.add_station')}
          </button>
        </div>
      )}

      {type === 'interval_run' && (
        <div>
          <p className="label-caps text-fg-subtle">{t('workout.hybrid.intervals')}</p>
          <ul className="mt-1 space-y-2">
            {intervals.map((interval) => (
              <li key={interval.key} className="flex items-end gap-2">
                <div className="min-w-0 flex-1">
                  <label htmlFor={`${interval.key}-seconds`} className="sr-only">
                    {t('workout.hybrid.interval_seconds')}
                  </label>
                  <input
                    id={`${interval.key}-seconds`}
                    inputMode="numeric"
                    value={interval.seconds}
                    onChange={(event) =>
                      updateInterval(interval.key, { seconds: event.target.value })
                    }
                    placeholder={t('workout.hybrid.interval_seconds')}
                    className={fieldClass}
                  />
                </div>
                <div className="min-w-0 flex-1">
                  <label htmlFor={`${interval.key}-distance`} className="sr-only">
                    {t('workout.hybrid.interval_distance')}
                  </label>
                  <input
                    id={`${interval.key}-distance`}
                    inputMode="numeric"
                    value={interval.distance}
                    onChange={(event) =>
                      updateInterval(interval.key, { distance: event.target.value })
                    }
                    placeholder={t('workout.hybrid.interval_distance')}
                    className={fieldClass}
                  />
                </div>
                <button
                  type="button"
                  onClick={() =>
                    setIntervals((rows) =>
                      rows.length > 1 ? rows.filter((r) => r.key !== interval.key) : rows,
                    )
                  }
                  aria-label={t('workout.hybrid.remove_interval')}
                  className="flex h-11 w-11 flex-shrink-0 items-center justify-center rounded-sm text-fg-subtle active:bg-hover"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </li>
            ))}
          </ul>
          <button
            type="button"
            onClick={() =>
              setIntervals((rows) => [...rows, { key: nextKey(), seconds: '60', distance: '' }])
            }
            className="mt-2 flex min-h-11 items-center gap-2 rounded-pill bg-surface-3 px-4 text-sm font-semibold text-fg-muted active:scale-95"
          >
            <Plus className="h-4 w-4" />
            {t('workout.hybrid.add_interval')}
          </button>
        </div>
      )}

      <div className="grid grid-cols-2 gap-2">
        <div>
          <label htmlFor={`${id}-rest`} className="label-caps text-fg-subtle">
            {t('workout.hybrid.rest_seconds')}
          </label>
          <input
            id={`${id}-rest`}
            inputMode="numeric"
            value={restSeconds}
            onChange={(event) => setRestSeconds(event.target.value)}
            className={`${fieldClass} mt-1`}
          />
        </div>
        <div>
          <label htmlFor={`${id}-prepare`} className="label-caps text-fg-subtle">
            {t('workout.hybrid.prepare_seconds')}
          </label>
          <input
            id={`${id}-prepare`}
            inputMode="numeric"
            value={prepareSeconds}
            onChange={(event) => setPrepareSeconds(event.target.value)}
            className={`${fieldClass} mt-1`}
          />
        </div>
      </div>

      {error && (
        <p role="alert" className="text-sm text-error">
          {error}
        </p>
      )}

      <button
        type="submit"
        className="min-h-11 w-full rounded-pill bg-accent px-4 text-sm font-bold text-accent-fg active:scale-95"
      >
        {t('workout.hybrid.start')}
      </button>
    </form>
  );
}
