import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router';
import { useTranslation } from 'react-i18next';
import { Capacitor } from '@capacitor/core';
import { toast } from 'sonner';
import { Layout } from '@app/components/Layout';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useSettingsStore } from '@shared/stores/settingsStore';
import { ConnectionCard } from '../components/ConnectionCard';
import { HealthMetricsCard } from '../components/HealthMetricsCard';
import { RecoveryCard } from '../components/RecoveryCard';
import { HealthConnectAuditCard } from '../components/HealthConnectAuditCard';
import { pickDaily, pickSleepFor } from '../utils/pickDaily';
import { useWearableDaily, useWearableSleep } from '../hooks/useWearableConnections';
import { useWearableSync } from '../hooks/useWearableSync';
import { useWearableStore } from '../stores/wearableStore';
import { PageHeader, Skeleton } from '@shared/components/ui';
import {
  aggregatorHasPermission,
  isAggregatorAvailable,
  requestAggregatorPermission,
} from '../api/healthAggregator';
import { Dumbbell, HeartPulse } from '@shared/components/icons';
import { useHealthConsentGate } from '@features/privacy/hooks/useHealthConsentGate';
import { HealthConsentDialog } from '@features/privacy/components/HealthConsentDialog';

export function WearablesPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const syncOnOpen = useSettingsStore((s) => s.wearablesSyncOnOpen);
  const setSyncOnOpen = useSettingsStore((s) => s.setWearablesSyncOnOpen);

  const {
    data: dailyList,
    isLoading: dailyLoading,
    isError: dailyError,
    refetch: refetchDaily,
  } = useWearableDaily();
  const {
    data: sleepList,
    isLoading: sleepLoading,
    isError: sleepError,
    refetch: refetchSleep,
  } = useWearableSleep();
  // De madrugada el día en curso aún no tiene pulsaciones: se muestra el último
  // con datos reales, con su fecha (ver pickDaily).
  const shownDay = pickDaily(dailyList);
  const { runSync, isSyncing } = useWearableSync();
  const strength = useWearableStore((s) => s.strength);
  const [aggregatorAvailable, setAggregatorAvailable] = useState(false);
  const [aggregatorGranted, setAggregatorGranted] = useState(false);
  // Permiso del sistema y consentimiento del RGPD son cosas distintas: el
  // primero lo da Health Connect/Salud para leer, el segundo lo da el usuario
  // para que GymLog trate esos datos. Se pide el segundo antes de abrir el
  // diálogo del primero, no después.
  const healthConsent = useHealthConsentGate(user?.id);

  useEffect(() => {
    if (!user) navigate('/login');
  }, [user, navigate]);

  useEffect(() => {
    void isAggregatorAvailable()
      .then(setAggregatorAvailable)
      .catch(() => setAggregatorAvailable(false));
    void aggregatorHasPermission()
      .then(setAggregatorGranted)
      .catch(() => setAggregatorGranted(false));
  }, []);

  const dataLoading = dailyLoading || sleepLoading;
  const dataError = dailyError || sleepError;
  const retryData = () => {
    void refetchDaily();
    void refetchSleep();
  };

  const isNative = Capacitor.isNativePlatform();
  const aggregatorTarget =
    Capacitor.getPlatform() === 'ios' ? t('wearables.health_aggregator') : 'Health Connect';

  const handleGrantAggregator = () => {
    healthConsent.requireConsent(() => {
      void (async () => {
        const granted = await requestAggregatorPermission();
        setAggregatorGranted(granted);
        if (granted) {
          await runSync();
        } else {
          toast.error(t('wearables.permission_needed'));
        }
      })();
    });
  };

  return (
    <Layout>
      <div className="space-y-3 pb-20">
        <PageHeader title={t('wearables.title')} className="mb-0" />

        {/* Agregador nativo (Health Connect / HealthKit) — solo en app */}
        {isNative ? (
          <ConnectionCard
            title={t('wearables.health_aggregator')}
            description={
              Capacitor.getPlatform() === 'ios'
                ? t('wearables.health_aggregator_desc_ios')
                : t('wearables.health_aggregator_desc_android')
            }
            connected={aggregatorAvailable && aggregatorGranted}
            statusLabel={
              aggregatorAvailable && aggregatorGranted
                ? t('wearables.connected')
                : t('wearables.disconnected')
            }
            icon={<HeartPulse size={22} />}
            hint={t('wearables.amazfit_hint', { target: aggregatorTarget })}
            primaryLabel={t('wearables.grant_permission')}
            onPrimary={handleGrantAggregator}
            secondaryLabel={t('wearables.sync_now')}
            onSecondary={() => void runSync()}
            busy={isSyncing}
          />
        ) : (
          <div className="rounded-card p-4 bg-surface border border-line-strong text-xs text-fg-subtle">
            {t('wearables.health_aggregator')}: {t('wearables.not_available_web')}
          </div>
        )}

        {/* Sesiones de gimnasio importadas del agregador */}
        {strength > 0 ? (
          <div className="rounded-card p-4 bg-surface border border-line-strong flex gap-3">
            <Dumbbell size={20} className="shrink-0 text-fg-subtle mt-0.5" />
            <div>
              <div className="text-sm text-fg">{t('wearables.strength_imported_title')}</div>
              <div className="text-xs text-fg-subtle mt-1">
                {t('wearables.strength_imported_desc', { count: strength })}
              </div>
            </div>
          </div>
        ) : null}

        {/* Resumen de datos */}
        {dataLoading ? (
          <div
            className="rounded-card p-4 bg-surface border border-line-strong"
            aria-busy="true"
            aria-label={t('common.loading')}
          >
            <Skeleton lines={3} />
          </div>
        ) : dataError ? (
          <div className="rounded-card p-4 bg-surface border border-line-strong text-center space-y-2">
            <p className="text-xs text-fg-subtle">{t('wearables.load_error')}</p>
            <button
              type="button"
              onClick={retryData}
              className="text-sm text-accent underline-offset-2 hover:underline"
            >
              {t('common.reload')}
            </button>
          </div>
        ) : dailyList?.length || sleepList?.length ? (
          <>
            <HealthMetricsCard daily={shownDay} sleep={pickSleepFor(shownDay, sleepList)} />
            <RecoveryCard daily={dailyList} sleep={sleepList} />
          </>
        ) : (
          <div className="rounded-card p-4 bg-surface border border-line-strong text-xs text-fg-subtle text-center">
            {t('wearables.no_data')}
          </div>
        )}

        {/* Sincronizar al abrir */}
        <div className="rounded-card p-4 scale-in bg-surface border border-line-strong shadow-card">
          <div className="flex items-center justify-between">
            <div>
              <div className="text-base text-fg">{t('wearables.sync_on_open')}</div>
              <div className="text-xs text-fg-subtle">{t('wearables.sync_on_open_desc')}</div>
            </div>
            <button
              type="button"
              onClick={() => setSyncOnOpen(!syncOnOpen)}
              className={`w-12 h-6 rounded-full transition-all relative ${syncOnOpen ? 'bg-accent toggle-on' : 'bg-surface-3'}`}
              aria-pressed={syncOnOpen}
              aria-label={t('wearables.sync_on_open')}
            >
              <div
                className={`absolute top-1 w-4 h-4 rounded-full bg-fg shadow-sm transition-all ${syncOnOpen ? 'left-7' : 'left-1'}`}
              />
            </button>
          </div>
        </div>

        {/* Historial de sincronización Health Connect */}
        <HealthConnectAuditCard />
      </div>

      <HealthConsentDialog
        open={healthConsent.isDialogOpen}
        onAccept={healthConsent.accept}
        onCancel={healthConsent.cancel}
      />
    </Layout>
  );
}
