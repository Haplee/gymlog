import { useTranslation } from 'react-i18next';
import type { HealthSession } from '@features/wearables/types';
import { formatDuration } from '@shared/lib/duration';
import { HeartPulse } from '@shared/components/icons';

/**
 * Sesión de gimnasio que llega del agregador de salud.
 *
 * El reloj graba una sesión por visita; los entrenos los registra el usuario
 * aparte, así que esta fila va en el timeline junto a ellos, no dentro.
 */
export function HistoryHealthItem({ session }: { session: HealthSession }) {
  const { t } = useTranslation();

  return (
    <div className="rounded-card p-3.5 flex items-center gap-3 bg-surface border border-line shadow-card">
      <div className="w-9 h-9 rounded-md flex items-center justify-center flex-shrink-0 bg-accent/10 text-accent">
        <HeartPulse className="w-4.5 h-4.5" />
      </div>
      <div className="min-w-0">
        <div className="flex items-center gap-2 flex-wrap">
          <span className="text-sm font-semibold text-fg">
            {session.title || t('history.gym_session')}
          </span>
          <span className="text-2xs px-1.5 py-0.5 rounded-sm font-bold bg-surface-2 text-fg-muted">
            {t('cardio.health_source')}
          </span>
        </div>
        <div className="text-xs flex items-center gap-2 mt-0.5 flex-wrap text-fg-muted">
          <span className="font-mono tabular-nums font-semibold">
            {formatDuration(session.duration)}
          </span>
          {session.calories ? (
            <span>· {t('stats.kcal_suffix', { value: session.calories })}</span>
          ) : null}
          {session.avg_hr ? (
            <span>
              · {session.avg_hr}
              {session.max_hr ? `/${session.max_hr}` : ''} {t('wearables.bpm')}
            </span>
          ) : null}
        </div>
      </div>
    </div>
  );
}
