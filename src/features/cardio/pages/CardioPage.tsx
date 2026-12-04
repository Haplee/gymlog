import { useEffect, useCallback, useMemo, useState } from 'react';
import { useNavigate } from 'react-router';
import { useTranslation } from 'react-i18next';
import { m } from 'framer-motion';
import { useAuthStore } from '@features/auth/stores/authStore';
import { Layout } from '@app/components/Layout';
import {
  useCardioStore,
  CARDIO_LABELS,
  CARDIO_SHORT_LABELS,
  type CardioType,
} from '@features/cardio/stores/cardioStore';
import { CardioTypeIcon } from '@shared/components/CardioIcons';
import { impact, ImpactStyle } from '@shared/lib/haptics';
import { SectionHeader } from '@shared/components/ui';
import { ActiveSessionCard } from '@features/cardio/components/ActiveSessionCard';
import { SessionHistoryItem } from '@features/cardio/components/SessionHistoryItem';

const MAIN_CARDIO_TYPES: CardioType[] = ['running', 'cycling', 'swimming', 'other', 'jump_rope'];

export function CardioPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const isActive = useCardioStore((s) => s.isActive);
  const activeType = useCardioStore((s) => s.activeType);
  const startedAt = useCardioStore((s) => s.startedAt);
  const sessions = useCardioStore((s) => s.sessions);
  const startSession = useCardioStore((s) => s.startSession);
  const deleteSession = useCardioStore((s) => s.deleteSession);
  const syncFromRemote = useCardioStore((s) => s.syncFromRemote);

  useEffect(() => {
    if (!user) navigate('/login');
    else void syncFromRemote(user.id);
  }, [user, navigate, syncFromRemote]);

  const handleStart = useCallback(
    (type: CardioType) => {
      if (isActive) return;
      startSession(type);
      void impact(ImpactStyle.Medium);
    },
    [isActive, startSession],
  );

  // KPI time: use useState + useEffect with interval to avoid impure Date.now() in render
  const [currentTime, setCurrentTime] = useState(() => {
    if (!isActive || !startedAt) return 0;
    return Date.now() - new Date(startedAt).getTime();
  });

  useEffect(() => {
    if (!isActive || !startedAt) {
      return;
    }
    const start = new Date(startedAt).getTime();
    const update = () => setCurrentTime(Date.now() - start);
    const id = setInterval(update, 1000);
    update(); // initial sync
    return () => clearInterval(id);
  }, [isActive, startedAt]);

  const currentTimeFormatted = useMemo(() => {
    if (currentTime === 0) return '0:00';
    const total = currentTime;
    const mins = Math.floor(total / 60000);
    const secs = Math.floor((total % 60000) / 1000);
    return `${mins}:${secs.toString().padStart(2, '0')}`;
  }, [currentTime]);

  return (
    <Layout>
      {/* Fila KPI: SESIONES / TIEMPO / DISTANCIA sin tarjeta */}
      <div className="mb-4 grid grid-cols-3 gap-2 text-center">
        <div className="flex flex-col items-center gap-1 px-2 py-2 rounded-md bg-surface border border-line">
          <span className="label-caps text-[10px] text-fg-subtle">{t('cardio.kpi_sessions')}</span>
          <span className="font-display font-bold text-lg text-fg tabular-nums">
            {sessions.length}
          </span>
        </div>
        <div className="flex flex-col items-center gap-1 px-2 py-2 rounded-md bg-surface border border-line">
          <span className="label-caps text-[10px] text-fg-subtle">{t('cardio.kpi_time')}</span>
          <span className="font-display font-bold text-lg text-fg tabular-nums">
            {isActive ? currentTimeFormatted : sessions.reduce((sum, s) => sum + s.duration, 0)}
          </span>
        </div>
        <div className="flex flex-col items-center gap-1 px-2 py-2 rounded-md bg-surface border border-line">
          <span className="label-caps text-[10px] text-fg-subtle">{t('cardio.kpi_distance')}</span>
          <span className="font-display font-bold text-lg text-fg tabular-nums">
            {sessions.reduce((sum, s) => sum + (s.distance ?? 0), 0).toFixed(1)}
          </span>
        </div>
      </div>

      {/* 5 tipos principales en fila (mockup): CORRER·BICI·NADAR·MONTAÑA·HIIT */}
      <m.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="mb-6">
        <SectionHeader
          title={isActive ? t('cardio.recording') : t('cardio.pick_activity')}
          subtitle={
            isActive && activeType ? CARDIO_LABELS[activeType] : t('cardio.pick_activity_help')
          }
        />
        <div className="grid grid-cols-5 gap-x-2 gap-y-4">
          {MAIN_CARDIO_TYPES.map((type) => {
            const selected = isActive && activeType === type;
            return (
              <button
                type="button"
                key={type}
                onClick={() => handleStart(type)}
                disabled={isActive && !selected}
                aria-label={t('cardio.start_type', { type: CARDIO_LABELS[type] })}
                aria-pressed={selected}
                className="flex min-w-0 flex-col items-center gap-2 disabled:opacity-40 transition-transform active:scale-95"
              >
                <span
                  className={`flex h-14 w-14 items-center justify-center rounded-md border transition-colors ${
                    selected
                      ? 'border-accent bg-transparent text-accent'
                      : 'border-transparent bg-surface-2 text-fg-muted'
                  }`}
                >
                  <CardioTypeIcon type={type} className="w-7 h-7" />
                </span>
                <span
                  className={`label-caps w-full text-center leading-tight ${
                    selected ? 'text-accent' : 'text-fg-subtle'
                  }`}
                >
                  {CARDIO_SHORT_LABELS[type]}
                </span>
              </button>
            );
          })}
        </div>
      </m.div>

      <ActiveSessionCard userId={user?.id ?? null} />

      {sessions.length > 0 && (
        <m.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }}>
          <SectionHeader title={t('cardio.recent_activity')} />
          <div>
            {sessions.slice(0, 20).map((session) => (
              <SessionHistoryItem
                key={session.id}
                session={session}
                onDelete={() => void deleteSession(session.id, user?.id ?? null)}
              />
            ))}
          </div>
        </m.div>
      )}

      {sessions.length === 0 && !isActive && (
        <div className="text-center py-12 text-sm text-fg-subtle">{t('cardio.first_session')}</div>
      )}
    </Layout>
  );
}
