import { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Modal, Button } from '@shared/components/ui';
import {
  Calendar,
  ChevronLeft,
  ChevronRight,
  IconFemale,
  IconMale,
  IconRuler,
  IconUser,
  Target,
} from '@shared/components/icons';
import { supabase } from '@shared/lib/supabase';
import type { Profile } from '@shared/lib/types';
import { RulerPicker } from './RulerPicker';
import { grantHealthConsent, hasHealthConsent } from '@features/privacy/consent/healthConsent';

const ONBOARDING_COMPLETED_KEY = 'gymlog-onboarding-v2-completed';

const TOTAL_STEPS = 4;

/** Valores de `profiles.sex`; 'other' cubre a quien prefiere no decirlo. */
const SEXES = [
  { value: 'male', Icon: IconMale },
  { value: 'female', Icon: IconFemale },
  { value: 'other', Icon: IconUser },
] as const;

interface OnboardingModalProps {
  user: { id: string };
  onComplete: () => void;
}

export function OnboardingModal({ user, onComplete }: OnboardingModalProps) {
  const { t } = useTranslation();
  const [step, setStep] = useState(1);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  // El peso es dato de salud (art. 9 RGPD). No se guarda por defecto: el
  // formulario viene con 70 kg y sin esta casilla se habría registrado un dato
  // de salud sin que el usuario lo hubiera decidido.
  const [healthAccepted, setHealthAccepted] = useState(() => hasHealthConsent(user.id));
  // Declaración de edad y aceptación de las condiciones. El registro por correo
  // ya la pide; el alta con Google llega directamente aquí, así que esta es la
  // puerta que cubre ese camino.
  const [ageAccepted, setAgeAccepted] = useState(false);

  // Check if onboarding was already completed for this user
  useEffect(() => {
    try {
      const completed = localStorage.getItem(ONBOARDING_COMPLETED_KEY);
      if (completed === 'true') {
        onComplete();
      }
    } catch {
      // localStorage unavailable, continue
    }
  }, [user.id, onComplete]);

  const [data, setData] = useState<Partial<Profile>>({
    goal: 'volume',
    days_per_week: 3,
    sex: 'other',
    height_cm: 170,
    weight_kg: 70,
  });

  const handleFinish = async () => {
    if (!ageAccepted) {
      setError(t('onboarding.age_required'));
      return;
    }
    setError('');
    setSaving(true);
    const payload: Partial<Profile> = { ...data };
    if (!healthAccepted) delete payload.weight_kg;
    const { error } = await supabase.from('profiles').update(payload).eq('id', user.id);
    setSaving(false);
    if (error) {
      setError(t('onboarding.save_error'));
      return;
    }
    // Solo se registra el consentimiento si el dato llegó a guardarse. Un
    // consentimiento sin dato, o un dato sin consentimiento, serían ambos
    // peores que no tener ninguno de los dos.
    if (healthAccepted && payload.weight_kg !== undefined) {
      grantHealthConsent(user.id);
    }
    // Persist onboarding completion
    try {
      localStorage.setItem(ONBOARDING_COMPLETED_KEY, 'true');
    } catch {
      // Ignore localStorage errors
    }
    onComplete();
  };

  const goals: Profile['goal'][] = ['volume', 'strength', 'endurance', 'fat_loss'];

  return (
    <Modal
      open={true}
      title={t('onboarding.title')}
      onClose={() => {}}
      showCloseButton={false}
      icon={<Target className="w-5 h-5 text-accent" />}
    >
      <div className="space-y-6">
        {step === 1 && (
          <div className="space-y-4">
            <p className="text-fg-muted text-sm">{t('onboarding.subtitle')}</p>
            <label className="block text-sm font-medium mb-2">{t('onboarding.goal')}</label>
            <div className="grid grid-cols-2 gap-2">
              {goals.map((g) => (
                <button
                  type="button"
                  key={g}
                  onClick={() => setData({ ...data, goal: g })}
                  className={`p-3 rounded-md border text-sm transition-all ${
                    data.goal === g
                      ? 'border-accent text-accent'
                      : 'bg-surface-2 border-line text-fg-muted'
                  }`}
                  style={data.goal === g ? { backgroundColor: 'rgba(200,255,0,0.1)' } : {}}
                >
                  {t(`onboarding.goal_${g}`)}
                </button>
              ))}
            </div>
          </div>
        )}

        {step === 2 && (
          <div className="space-y-4">
            <div className="flex items-center gap-2">
              <Calendar className="w-4 h-4 text-accent" />
              <label className="block text-sm font-medium">{t('onboarding.days')}</label>
            </div>
            <div className="flex justify-between gap-2">
              {[1, 2, 3, 4, 5, 6, 7].map((d) => (
                <button
                  type="button"
                  key={d}
                  onClick={() => setData({ ...data, days_per_week: d })}
                  className={`flex-1 aspect-square rounded-full border flex items-center justify-center transition-all text-sm font-medium ${
                    data.days_per_week === d ? 'border-accent' : 'border-line'
                  }`}
                  style={
                    data.days_per_week === d
                      ? {
                          backgroundColor: 'var(--interactive-primary)',
                          color: 'var(--interactive-primary-fg)',
                        }
                      : {}
                  }
                >
                  {d}
                </button>
              ))}
            </div>
          </div>
        )}

        {step === 3 && (
          <div className="space-y-4">
            <div className="flex items-center gap-2">
              <IconUser className="w-4 h-4 text-accent" />
              <span className="block text-sm font-medium">{t('onboarding.sex')}</span>
            </div>
            <div
              role="radiogroup"
              aria-label={t('onboarding.sex')}
              className="grid grid-cols-3 gap-2"
            >
              {SEXES.map(({ value, Icon }) => {
                const isActive = data.sex === value;
                return (
                  <button
                    type="button"
                    key={value}
                    role="radio"
                    aria-checked={isActive}
                    onClick={() => setData({ ...data, sex: value })}
                    className={`flex flex-col items-center gap-2 rounded-card p-3 transition-colors ${
                      isActive ? 'bg-accent text-accent-fg' : 'bg-surface-2 text-fg-muted'
                    }`}
                  >
                    <Icon className="h-7 w-7" />
                    <span className="text-xs font-medium">{t(`onboarding.sex_${value}`)}</span>
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {step === 4 && (
          <div className="space-y-4">
            <div className="flex items-center gap-2">
              <IconRuler className="w-4 h-4 text-accent" />
              <span className="block text-sm font-medium">{t('onboarding.body')}</span>
            </div>
            <RulerPicker
              label={t('onboarding.height')}
              unit="cm"
              min={130}
              max={220}
              value={data.height_cm ?? 170}
              onChange={(height_cm) => setData({ ...data, height_cm })}
            />
            <RulerPicker
              label={t('onboarding.weight')}
              unit="kg"
              min={35}
              max={180}
              value={data.weight_kg ?? 70}
              onChange={(weight_kg) => setData({ ...data, weight_kg })}
            />
            <p className="text-xs text-fg-subtle">{t('onboarding.body_hint')}</p>
            <label className="flex items-start gap-3 text-sm leading-relaxed text-fg cursor-pointer select-none">
              <input
                type="checkbox"
                checked={healthAccepted}
                onChange={(event) => setHealthAccepted(event.target.checked)}
                className="mt-0.5 h-5 w-5 shrink-0 rounded border-2 border-line-strong bg-surface-2 accent-yellow-400 checked:border-yellow-400 checked:bg-yellow-400 focus-visible:ring-2 focus-visible:ring-yellow-400/50"
              />
              <span className="leading-relaxed">{t('onboarding.health_consent')}</span>
            </label>
            <label className="flex items-start gap-3 text-sm leading-relaxed text-fg cursor-pointer select-none">
              <input
                type="checkbox"
                checked={ageAccepted}
                onChange={(event) => setAgeAccepted(event.target.checked)}
                aria-describedby="onboarding-age-desc"
                className="mt-0.5 h-5 w-5 shrink-0 rounded border-2 border-line-strong bg-surface-2 accent-yellow-400 checked:border-yellow-400 checked:bg-yellow-400 focus-visible:ring-2 focus-visible:ring-yellow-400/50"
              />
              <span id="onboarding-age-desc" className="leading-relaxed">
                {t('onboarding.age_confirm')}{' '}
                <a
                  href="/legal/privacy"
                  target="_blank"
                  rel="noopener"
                  className="text-accent underline underline-offset-2"
                >
                  {t('auth.privacy_link')}
                </a>{' '}
                {t('auth.and')}{' '}
                <a
                  href="/legal/terms"
                  target="_blank"
                  rel="noopener"
                  className="text-accent underline underline-offset-2"
                >
                  {t('auth.terms_link')}
                </a>
                .
              </span>
            </label>
            {error && (
              <p role="alert" className="text-xs text-error">
                {error}
              </p>
            )}
          </div>
        )}

        <div className="flex gap-3 pt-4 border-t border-line">
          {step > 1 ? (
            <Button
              variant="secondary"
              onClick={() => setStep(step - 1)}
              className="flex-1 text-fg font-medium"
            >
              <ChevronLeft className="w-4 h-4 mr-1" />
              {t('common.back')}
            </Button>
          ) : (
            <div className="flex-1" />
          )}
          {step < TOTAL_STEPS ? (
            <Button variant="primary" onClick={() => setStep(step + 1)} className="flex-1">
              {t('common.next')}
              <ChevronRight className="w-4 h-4 ml-1" />
            </Button>
          ) : (
            <Button variant="primary" onClick={handleFinish} loading={saving} className="flex-1">
              {t('onboarding.finish')}
            </Button>
          )}
        </div>
      </div>
    </Modal>
  );
}
