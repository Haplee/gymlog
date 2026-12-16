import { useTranslation } from 'react-i18next';
import { formatDistanceToNow, parseISO } from 'date-fns';
import { useDateLocale } from '@shared/hooks/useDateLocale';
import { CARDIO_LABELS, type CardioSession } from '@features/cardio/stores/cardioStore';
import { CardioTypeIcon } from '@shared/components/CardioIcons';
import { Trash2 } from '@shared/components/icons';
import { SwipeToDelete } from '@shared/components/SwipeToDelete';
import { formatDuration } from '@shared/lib/duration';

interface HistoryCardioViewProps {
  sessions: CardioSession[];
  onDelete: (id: string) => void;
  sentinelRef: (node: HTMLDivElement | null) => void;
}

/** Vista «Cardio»: sesiones sueltas del store local, con deslizamiento para borrar. */
export function HistoryCardioView({ sessions, onDelete, sentinelRef }: HistoryCardioViewProps) {
  const { t } = useTranslation();
  const dateLocale = useDateLocale();

  return (
    <>
      <div className="space-y-2">
        {sessions.length === 0 ? (
          <div className="text-center py-12 text-sm text-fg-subtle">
            {t('history.cardio_empty')}
          </div>
        ) : (
          sessions.map((session) => (
            <SwipeToDelete key={session.id} onDelete={() => onDelete(session.id)}>
              <div className="p-4 flex items-center justify-between glass-2 rounded-card">
                <div className="flex items-center gap-3">
                  <div className="w-9 h-9 rounded-md flex items-center justify-center flex-shrink-0 bg-surface-2">
                    <span className="text-accent">
                      <CardioTypeIcon type={session.type} className="w-4.5 h-4.5" />
                    </span>
                  </div>
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-medium text-fg">
                        {CARDIO_LABELS[session.type]}
                      </span>
                      <span className="font-mono text-sm font-semibold text-accent">
                        {formatDuration(session.duration)}
                      </span>
                    </div>
                    <div className="text-xs flex items-center gap-2 text-fg-subtle">
                      <span>
                        {formatDistanceToNow(parseISO(session.startedAt), {
                          addSuffix: true,
                          locale: dateLocale,
                        })}
                      </span>
                      {session.distance && (
                        <span>· {t('stats.km_suffix', { value: session.distance })}</span>
                      )}
                      {session.calories && (
                        <span>· {t('stats.kcal_suffix', { value: session.calories })}</span>
                      )}
                    </div>
                    {session.notes && (
                      <div className="text-xs italic mt-0.5 text-fg-subtle">{session.notes}</div>
                    )}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => onDelete(session.id)}
                  className="p-2 rounded-card ml-2 flex-shrink-0 text-fg-subtle"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            </SwipeToDelete>
          ))
        )}
      </div>
      <div ref={sentinelRef} data-history-sentinel="true" className="h-1" aria-hidden="true" />
    </>
  );
}
