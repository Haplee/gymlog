import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { format } from 'date-fns';
import { useDateLocale } from '@shared/hooks/useDateLocale';
import { supabase } from '@shared/lib/supabase';
import { useAuthStore } from '@features/auth/stores/authStore';
import {
  ChevronRight,
  CheckCircle,
  AlertCircle,
  Clock,
  Refresh,
  Fingerprint,
  EyeOff,
  WifiOff,
} from '@shared/components/icons';

interface HealthConnectAuditRow {
  id: string;
  user_id: string;
  event_type: string;
  record_types: string[];
  record_count: number;
  error_code: string | null;
  created_at: string;
}

function getEventConfig(eventType: string, _errorCode: string | null, t: (key: string) => string) {
  const configs: Record<
    string,
    {
      label: string;
      icon: React.ComponentType<{ size?: number; className?: string }>;
      color: string;
      bgColor: string;
    }
  > = {
    sync_complete: {
      label: t('wearables.audit_event_sync_complete'),
      icon: CheckCircle,
      color: 'text-green-400',
      bgColor: 'bg-green-500/10',
    },
    sync_error: {
      label: t('wearables.audit_event_sync_error'),
      icon: AlertCircle,
      color: 'text-red-400',
      bgColor: 'bg-red-500/10',
    },
    sync_start: {
      label: t('wearables.audit_event_sync_start'),
      icon: Refresh,
      color: 'text-blue-400',
      bgColor: 'bg-blue-500/10',
    },
    permission_granted: {
      label: t('wearables.audit_event_permission_granted'),
      icon: Fingerprint,
      color: 'text-green-400',
      bgColor: 'bg-green-500/10',
    },
    permission_revoked: {
      label: t('wearables.audit_event_permission_revoked'),
      icon: EyeOff,
      color: 'text-amber-400',
      bgColor: 'bg-amber-500/10',
    },
    disconnect: {
      label: t('wearables.audit_event_disconnect'),
      icon: WifiOff,
      color: 'text-fg-muted',
      bgColor: 'bg-surface-3',
    },
  };

  return (
    configs[eventType] || {
      label: eventType,
      icon: Clock,
      color: 'text-fg-muted',
      bgColor: 'bg-surface-3',
    }
  );
}

function getErrorMessage(errorCode: string | null, t: (key: string) => string): string {
  if (!errorCode) return t('wearables.audit_no_error');
  const errorMessages: Record<string, string> = {
    NOT_AVAILABLE: t('wearables.audit_error_not_available'),
    PROVIDER_UPDATE_REQUIRED: t('wearables.audit_error_provider_update'),
    PERMISSION_DENIED: t('wearables.audit_error_permission_denied'),
    FEATURE_UNAVAILABLE: t('wearables.audit_error_feature_unavailable'),
    INVALID_TIME_RANGE: t('wearables.audit_error_invalid_time_range'),
    SYNC_INTERRUPTED: t('wearables.audit_error_sync_interrupted'),
    READ_FAILED: t('wearables.audit_error_read_failed'),
    UNKNOWN_ERROR: t('wearables.audit_error_unknown'),
  };
  return errorMessages[errorCode] ?? errorCode;
}

function formatRecordTypes(types: string[], t: (key: string) => string): string {
  if (!types.length) return '—';
  const labels: Record<string, string> = {
    resting_heart_rate: t('wearables.audit_record_resting_heart_rate'),
    steps: t('wearables.audit_record_steps'),
    distance: t('wearables.audit_record_distance'),
    calories: t('wearables.audit_record_calories'),
    heart_rate: t('wearables.audit_record_heart_rate'),
    sleep: t('wearables.audit_record_sleep'),
    exercise: t('wearables.audit_record_exercise'),
    strength_session: t('wearables.audit_record_strength_session'),
  };
  return types.map((type) => labels[type] ?? type).join(', ');
}

export function HealthConnectAuditCard() {
  const { t } = useTranslation();
  const dateLocale = useDateLocale();
  const user = useAuthStore((s) => s.user);

  const { data: auditLogs = [], isLoading } = useQuery({
    queryKey: ['healthConnectAudit', user?.id],
    queryFn: async () => {
      if (!user?.id) return [];
      const { data, error } = await supabase
        .from('health_connect_audit')
        .select('*')
        .eq('user_id', user.id)
        .order('created_at', { ascending: false })
        .limit(10);
      if (error) throw error;
      return (data ?? []) as HealthConnectAuditRow[];
    },
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 2,
  });

  if (isLoading) {
    return (
      <div className="rounded-card p-4 bg-surface border border-line-strong">
        <div className="flex items-center gap-3">
          <div className="w-8 h-8 rounded-lg bg-surface-2 animate-pulse" aria-hidden="true" />
          <div className="flex-1">
            <div className="h-4 w-3/4 bg-surface-2 rounded animate-pulse" />
            <div className="h-3 w-1/2 bg-surface-2 rounded animate-pulse mt-1" />
          </div>
        </div>
      </div>
    );
  }

  if (auditLogs.length === 0) {
    return (
      <div className="rounded-card p-4 bg-surface border border-line-strong">
        <div className="flex items-center gap-3 text-center py-2">
          <div className="w-8 h-8 rounded-lg bg-surface-2 flex items-center justify-center mx-auto text-fg-subtle">
            <Clock size={20} aria-hidden="true" />
          </div>
          <div className="text-sm text-fg-subtle">{t('wearables.audit_empty')}</div>
        </div>
      </div>
    );
  }

  return (
    <div className="rounded-card bg-surface border border-line-strong overflow-hidden">
      <div className="px-4 py-3 border-b border-line flex items-center justify-between">
        <h3 className="font-display font-bold text-fg text-base">{t('wearables.audit_title')}</h3>
      </div>
      <div className="divide-y divide-line/50">
        {auditLogs.map((log) => {
          const config = getEventConfig(log.event_type, log.error_code, t);
          const Icon = config.icon;
          const eventDate = new Date(log.created_at);
          const isToday = eventDate.toDateString() === new Date().toDateString();
          const timeLabel = isToday
            ? `${t('common.today')} ${format(eventDate, 'HH:mm')}`
            : format(eventDate, 'dd/MM HH:mm', { locale: dateLocale });

          return (
            <div key={log.id} className="px-4 py-3 hover:bg-surface-2/50 transition-colors">
              <div className="flex items-start gap-3">
                <div
                  className={`w-8 h-8 rounded-lg flex items-center justify-center flex-shrink-0 ${config.bgColor}`}
                >
                  <Icon size={16} className={config.color} aria-hidden="true" />
                </div>
                <div className="flex-1 min-w-0">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-medium text-fg truncate">{config.label}</span>
                    <span className="text-xs text-fg-subtle font-mono shrink-0">{timeLabel}</span>
                  </div>
                  <div className="flex items-center gap-2 mt-1 flex-wrap text-xs text-fg-subtle">
                    {log.record_types.length > 0 && (
                      <span className="bg-surface px-2 py-0.5 rounded text-fg-muted">
                        {formatRecordTypes(log.record_types, t)}
                      </span>
                    )}
                    {log.record_count > 0 && (
                      <span className="font-mono tabular">
                        {t('wearables.audit_records_count', { count: log.record_count })}
                      </span>
                    )}
                    {log.error_code && (
                      <span className="bg-red-500/10 text-red-400 px-2 py-0.5 rounded flex items-center gap-1">
                        <AlertCircle size={10} aria-hidden="true" />
                        {getErrorMessage(log.error_code, t)}
                      </span>
                    )}
                  </div>
                </div>
                <ChevronRight size={16} className="text-fg-subtle shrink-0" aria-hidden="true" />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
