import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { useAuthStore } from '@features/auth/stores/authStore';
import {
  fetchBodyMeasurements,
  upsertTodayWeight,
  type BodyMeasurement,
} from '@shared/api/queries';
import { toLocalDateKey } from '@shared/lib/dateKeys';
import { isMonday } from '@features/workout/utils/bodyweight';
import { Scale, X } from '@shared/components/icons';
import { useHealthConsentGate } from '@features/privacy/hooks/useHealthConsentGate';
import { HealthConsentDialog } from '@features/privacy/components/HealthConsentDialog';

const MAX_WEIGHT_KG = 500;

/** Clave de semana ISO (yyyy-Www) para no repetir el prompt dentro de la semana. */
function currentWeekKey(): string {
  const d = new Date();
  const onejan = new Date(d.getFullYear(), 0, 1);
  const week = Math.ceil(((d.getTime() - onejan.getTime()) / 86_400_000 + onejan.getDay() + 1) / 7);
  return `${d.getFullYear()}-W${week}`;
}

function getWeekStart(dateStr: string): string {
  const date = new Date(`${dateStr}T12:00:00`);
  const day = date.getDay();
  const diff = date.getDate() - day + (day === 0 ? -6 : 1); // lunes
  const monday = new Date(date.setDate(diff));
  return toLocalDateKey(monday);
}

function getWeekEnd(dateStr: string): string {
  const date = new Date(`${dateStr}T12:00:00`);
  const day = date.getDay();
  const diff = date.getDate() - day + (day === 0 ? 0 : 7); // domingo
  const sunday = new Date(date.setDate(diff));
  return toLocalDateKey(sunday);
}

/**
 * Pide el peso corporal una vez por semana, **solo los lunes**, y lo guarda en
 * body_measurements. Descartable; no reaparece hasta el lunes siguiente.
 *
 * El "solo los lunes" es el requisito, no un detalle: la regla vive en
 * `isWeightPromptDue`, que explica por qué el día fijo importa.
 */
export function WeeklyWeightPrompt() {
  const { t } = useTranslation();
  const user = useAuthStore((s) => s.user);
  const queryClient = useQueryClient();
  // El peso es un dato de salud: este atajo escribe en la misma tabla que
  // Medidas y pasa por la misma puerta de consentimiento.
  const healthConsent = useHealthConsentGate(user?.id);
  const [value, setValue] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [dismissedThisWeek, setDismissedThisWeek] = useState(
    () => localStorage.getItem('gymlog-weight-prompt-dismissed-week') === currentWeekKey(),
  );

  const { data: measurements = [] } = useQuery({
    queryKey: ['bodyMeasurements', user?.id],
    queryFn: () => fetchBodyMeasurements(user?.id ?? ''),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 30,
  });

  // Calcular si hay peso esta semana — derivado, no en effect
  const today = toLocalDateKey(new Date());
  const currentWeekStart = getWeekStart(today);
  const currentWeekEnd = getWeekEnd(today);

  const hasWeightThisWeek = measurements.some((m) => {
    if (m.weight_kg == null) return false;
    return m.date >= currentWeekStart && m.date <= currentWeekEnd;
  });

  const saveMutation = useMutation({
    mutationFn: (kg: number) => upsertTodayWeight(user?.id ?? '', kg),
    onSuccess: (_data, kg) => {
      // Actualización inmediata de la caché para que isWeightPromptDue
      // devuelva false al instante y el banner desaparezca sin esperar
      // a la invalidación de React Query.
      queryClient.setQueryData<BodyMeasurement[]>(['bodyMeasurements', user?.id], (old) => {
        const today = toLocalDateKey(new Date());
        const existing = old?.find((m) => m.date === today);
        const newEntry: BodyMeasurement = {
          id: existing?.id ?? crypto.randomUUID(),
          user_id: user?.id ?? '',
          date: today,
          weight_kg: kg,
          body_fat_pct: existing?.body_fat_pct ?? null,
          muscle_mass_kg: existing?.muscle_mass_kg ?? null,
          notes: existing?.notes ?? null,
          created_at: existing?.created_at ?? new Date().toISOString(),
        };
        if (existing) {
          return old?.map((m) => (m.date === today ? newEntry : m)) ?? [newEntry];
        }
        return [...(old ?? []), newEntry].sort((a, b) => a.date.localeCompare(b.date));
      });
      queryClient.invalidateQueries({ queryKey: ['bodyMeasurements', user?.id] });
      setValue('');
      setError(null);
    },
    onError: (err: unknown) => {
      const msg =
        err instanceof Error ? err.message : t('common.error', 'No se pudo guardar el peso');
      setError(msg);
    },
  });

  const due = isMonday(today) && !hasWeightThisWeek && !dismissedThisWeek;

  if (!user?.id || !due) return null;

  const dismiss = () => {
    localStorage.setItem('gymlog-weight-prompt-dismissed-week', currentWeekKey());
    setDismissedThisWeek(true);
  };

  const submit = () => {
    const kg = parseFloat(value.replace(',', '.'));
    // Sin mensaje, un valor inválido hacía que "Guardar" no hiciera nada y el
    // usuario no tenía forma de saber por qué.
    if (!Number.isFinite(kg) || kg <= 0 || kg >= MAX_WEIGHT_KG) {
      setError(t('weight_prompt.invalid', { max: MAX_WEIGHT_KG }));
      return;
    }
    setError(null);
    healthConsent.requireConsent(() => saveMutation.mutate(kg));
  };

  return (
    <>
      <div className="flex items-start gap-3">
        <div className="w-9 h-9 rounded-full bg-accent/12 flex items-center justify-center flex-shrink-0">
          <Scale className="w-4 h-4 text-accent" />
        </div>
        <div className="min-w-0 flex-1">
          <div className="text-sm font-medium text-fg">{t('weight_prompt.title')}</div>
          <p className="text-xs text-fg-muted mt-0.5">{t('weight_prompt.subtitle')}</p>
          <div className="flex items-center gap-2 mt-2">
            <input
              type="number"
              inputMode="decimal"
              min={0}
              max={MAX_WEIGHT_KG}
              value={value}
              onChange={(e) => {
                setValue(e.target.value);
                if (error) setError(null);
              }}
              onKeyDown={(e) => e.key === 'Enter' && submit()}
              placeholder={t('weight_prompt.placeholder')}
              aria-label={t('weight_prompt.placeholder')}
              aria-invalid={!!error}
              aria-describedby={error ? 'weight-prompt-error' : undefined}
              className={`w-24 bg-surface-2 border rounded-md px-3 min-h-11 text-base text-fg outline-none ${
                error ? 'border-error' : 'border-line-strong focus:border-accent'
              }`}
            />
            <button
              type="button"
              onClick={submit}
              disabled={saveMutation.isPending || !value}
              className="min-h-11 px-4 rounded-md bg-accent text-accent-fg text-sm font-medium transition-transform active:scale-95 disabled:opacity-50 disabled:active:scale-100"
            >
              {t('weight_prompt.save')}
            </button>
          </div>
          {error && (
            <p id="weight-prompt-error" role="alert" className="text-xs text-error mt-1.5">
              {error}
            </p>
          )}
        </div>
        <button
          type="button"
          onClick={dismiss}
          aria-label={t('common.close')}
          className="h-11 w-11 rounded-full flex items-center justify-center text-fg-subtle hover:text-fg-muted active:opacity-60 flex-shrink-0"
        >
          <X className="w-4 w-4" />
        </button>
      </div>
      <HealthConsentDialog
        open={healthConsent.isDialogOpen}
        onAccept={healthConsent.accept}
        onCancel={healthConsent.cancel}
      />
    </>
  );
}
