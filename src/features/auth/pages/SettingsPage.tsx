import { useEffect, useState, useRef, type ChangeEvent, type ReactNode } from 'react';
import { useNavigate } from 'react-router';
import { useTranslation } from 'react-i18next';
import { useShallow } from 'zustand/react/shallow';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useSettingsStore } from '@shared/stores/settingsStore';
import { isWakeLockSupported } from '@shared/hooks/useWakeLock';
import { Layout } from '@app/components/Layout';
import {
  EquipmentStepsEditor,
  NavRow,
  PlatesPicker,
  SectionHeader,
  SettingRow,
  Toggle,
} from '@shared/components/ui';
import { PreferencesSection } from '@features/auth/components/PreferencesSection';
import { supabase } from '@shared/lib/supabase';
import { App as CapApp } from '@capacitor/app';
import { Camera as CapacitorCamera, CameraSource, CameraResultType } from '@capacitor/camera';
import {
  requestPermission,
  isNative,
  cancelAllScheduled,
  scheduleWeeklySummaryReminder,
  canScheduleExactAlarms,
  requestExactAlarms,
  hasOsNotificationPermission,
} from '@shared/lib/notifications';
import { applyReminderTimes, reconcileReminders } from '@shared/lib/reminderReconcile';
import { ReminderSettings } from '@features/auth/components/ReminderSettings';
import { getRoutineReminderDays } from '@features/routine/lib/routineReminders';
import { registerPushNotifications, unregisterPushToken } from '@shared/lib/push';
import { useUpdateProfileCache } from '@features/auth/hooks/useProfile';
import { toast } from 'sonner';
import BiometricPlugin from '@shared/lib/biometric';
import { devError } from '@shared/lib/devtools';
import {
  Camera,
  Check,
  ChevronRight,
  Download,
  Edit,
  IconBook,
  IconRuler,
  IconWatch,
  Loader,
  Logout,
  X,
} from '@shared/components/icons';
import { APK_DOWNLOAD_URL } from '@shared/constants/links';
import {
  readSaveScope,
  writeSaveScope,
  clearSaveScope,
  type SaveScope,
} from '@features/workout/lib/saveScopePreference';

const MAX_AVATAR_BYTES = 2 * 1024 * 1024;
const MAX_NAME_LENGTH = 40;

/**
 * Fila de menú del kit FitBody: icono dentro de un círculo de acento, etiqueta
 * y chevron. Es el patrón de su pantalla de perfil (Profile, Favorite, Help…).
 */
function MenuRow({
  icon,
  label,
  onClick,
}: {
  icon: ReactNode;
  label: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="w-full flex items-center justify-between gap-3 min-h-11 py-2 text-left active:opacity-70"
    >
      <span className="flex items-center gap-3 text-sm text-fg">
        <span className="flex h-9 w-9 flex-shrink-0 items-center justify-center rounded-full bg-accent text-accent-fg">
          {icon}
        </span>
        {label}
      </span>
      <ChevronRight className="w-4 h-4 text-fg-subtle" />
    </button>
  );
}

export function SettingsPage({
  coachSection,
  privacySection,
}: {
  coachSection?: ReactNode;
  privacySection?: ReactNode;
}) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const signOut = useAuthStore((s) => s.signOut);
  const {
    biometricEnabled,
    setBiometricEnabled,
    notificationsEnabled,
    setNotificationsEnabled,
    trainingReminders,
    setTrainingReminders,
    restAutoStart,
    setRestAutoStart,
    restDuration,
    setRestDuration,
    restByExercise,
    setRestByExercise,
    autoFillWeights,
    setAutoFillWeights,
    keepScreenAwake,
    setKeepScreenAwake,
    trainingPhase,
    setTrainingPhase,
  } = useSettingsStore(
    useShallow((s) => ({
      biometricEnabled: s.biometricEnabled,
      setBiometricEnabled: s.setBiometricEnabled,
      notificationsEnabled: s.notificationsEnabled,
      setNotificationsEnabled: s.setNotificationsEnabled,
      trainingReminders: s.trainingReminders,
      setTrainingReminders: s.setTrainingReminders,
      restAutoStart: s.restAutoStart,
      setRestAutoStart: s.setRestAutoStart,
      restDuration: s.restDuration,
      setRestDuration: s.setRestDuration,
      restByExercise: s.restByExercise,
      setRestByExercise: s.setRestByExercise,
      autoFillWeights: s.autoFillWeights,
      setAutoFillWeights: s.setAutoFillWeights,
      keepScreenAwake: s.keepScreenAwake,
      setKeepScreenAwake: s.setKeepScreenAwake,
      trainingPhase: s.trainingPhase,
      setTrainingPhase: s.setTrainingPhase,
    })),
  );

  // El soporte no cambia durante la sesión: se resuelve una vez al montar.
  const [wakeLockDisponible] = useState(isWakeLockSupported);

  const [biometricSupport, setBiometricSupport] = useState<{ available: boolean; message: string }>(
    { available: false, message: '' },
  );
  const [avatarUrl, setAvatarUrl] = useState<string | null>(null);
  const [fullName, setFullName] = useState('');
  const [isEditingName, setIsEditingName] = useState(false);
  const [nameDraft, setNameDraft] = useState('');
  const [isUploadingAvatar, setIsUploadingAvatar] = useState(false);
  /** `null` = aún sin comprobar; no pintar la fila hasta saberlo. */
  const [exactAlarmsGranted, setExactAlarmsGranted] = useState<boolean | null>(null);
  /** El sistema tiene el permiso denegado: nada de lo programado va a llegar. */
  const [osBlocked, setOsBlocked] = useState(false);
  // La preferencia de guardado vive en localStorage (igual que la modalidad de
  // carga), no en el store: aquí solo se refleja para poder cambiarla.
  const [saveScope, setSaveScopeState] = useState<SaveScope | null>(() => readSaveScope());
  const updateProfileCache = useUpdateProfileCache();
  const avatarInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!user) {
      navigate('/login');
      return;
    }

    const fetchConfig = async () => {
      const { data } = await supabase
        .from('profiles')
        .select('notifications_enabled, avatar_url, full_name, training_phase')
        .eq('id', user.id)
        .maybeSingle();
      if (data) {
        // La preferencia guardada no basta: si el SO tiene el permiso denegado
        // no puede llegar ninguna notificación, así que el toggle mentiría.
        const osGranted = await hasOsNotificationPermission();
        // setNotificationsEnabled espeja el flag en localStorage internamente
        setNotificationsEnabled(!!data.notifications_enabled && osGranted);
        setAvatarUrl(data.avatar_url);
        setFullName(data.full_name ?? '');
        // Sincronizar training_phase desde la base de datos
        if (data.training_phase) {
          setTrainingPhase(data.training_phase as 'overload' | 'maintenance' | 'deload');
        }
      }
    };

    const checkBio = async () => {
      if (isNative()) {
        try {
          const support = await BiometricPlugin.checkBiometry();
          setBiometricSupport({ available: support.available, message: support.message || '' });
          // Si el hardware dice que no está activado, pero el store dice que sí, sincronizamos
          if (!support.available && biometricEnabled) {
            setBiometricEnabled(false);
            await BiometricPlugin.setBiometricEnabled({ enabled: false });
          }
        } catch (e: unknown) {
          devError('Error checking biometric:', e);
          const errorMsg = e instanceof Error ? e.message : 'Error desconocido';
          setBiometricSupport({
            available: false,
            message: `Error de conexión nativa: ${errorMsg}. Asegúrate de haber compilado el APK con el nuevo código.`,
          });
        }
      }
    };

    fetchConfig();
    checkBio();
  }, [user, navigate, biometricEnabled, setBiometricEnabled, setNotificationsEnabled]);

  const handlePushToggle = async () => {
    const newValue = !notificationsEnabled;
    if (newValue) {
      // Habilita temporalmente para que requestPermission no se autobloquee
      setNotificationsEnabled(true);

      if (!isNative() && 'Notification' in window && Notification.permission === 'denied') {
        setNotificationsEnabled(false);
        toast.error(t('settings.notif_denied_browser'));
        return;
      }

      const granted = await requestPermission();
      if (granted) {
        if (user) {
          // upsert: crea la fila de perfil si no existe (un UPDATE sobre 0
          // filas "triunfa" sin guardar nada — así se perdían los ajustes).
          await supabase
            .from('profiles')
            .upsert({ id: user.id, notifications_enabled: true }, { onConflict: 'id' });
        }
        // Reprogramar todas las alarmas nativas con el permiso ya concedido
        if (user) await reconcileReminders(user.id, getRoutineReminderDays());
        await scheduleWeeklySummaryReminder();
        // Registrar token push remoto
        if (user) void registerPushNotifications(user.id);
        toast.success(t('settings.notif_on'));
      } else {
        setNotificationsEnabled(false);
        toast.error(t('settings.notif_denied'));
      }
    } else {
      setNotificationsEnabled(false);
      if (user) {
        await supabase
          .from('profiles')
          .upsert({ id: user.id, notifications_enabled: false }, { onConflict: 'id' });
      }
      // Sin notificaciones: limpiar todo lo programado en el sistema
      await cancelAllScheduled();
      // Y eliminar el token push remoto del dispositivo
      await unregisterPushToken();
    }
  };

  // El ajuste solo persiste una preferencia: sin reconciliar, las alarmas ya
  // programadas seguirían sonando (o no volverían) hasta el siguiente arranque.
  const handleTrainingRemindersToggle = async (enabled: boolean) => {
    setTrainingReminders(enabled);
    if (user) await reconcileReminders(user.id, getRoutineReminderDays());
  };

  // El permiso de alarmas exactas se concede fuera de la app (ajustes del
  // sistema), así que hay que re-comprobarlo al volver, no solo al montar.
  useEffect(() => {
    if (!isNative()) return;

    const refresh = () => {
      void canScheduleExactAlarms().then(setExactAlarmsGranted);
      // Se re-comprueba al volver a la app: el usuario puede haber revocado el
      // permiso desde los ajustes del sistema con la app abierta.
      void hasOsNotificationPermission().then((granted) => setOsBlocked(!granted));
    };
    refresh();

    const handle = CapApp.addListener('appStateChange', ({ isActive }) => {
      if (isActive) refresh();
    });
    return () => {
      void handle.then((h) => h.remove());
    };
  }, []);

  const handleExactAlarmsRequest = async () => {
    const granted = await requestExactAlarms();
    setExactAlarmsGranted(granted);
    if (granted) {
      // Las alarmas ya programadas se re-registran inexactas: reprogramar para
      // que pasen a exactas.
      if (user) await reconcileReminders(user.id, getRoutineReminderDays());
      toast.success(t('settings.exact_alarms_on'));
    }
  };

  // Cambiar la hora en el store no toca las alarmas ya inscritas en Android:
  // hay que cancelarlas y reprogramarlas, que es lo que hace applyReminderTimes.
  const handleReminderTimesChanged = () => {
    if (user) void applyReminderTimes(user.id, getRoutineReminderDays());
  };

  const handleBiometricToggle = async () => {
    if (!isNative()) return;

    if (!biometricSupport.available) {
      toast.error(t('settings.biometric_unavailable', { message: biometricSupport.message }));
      return;
    }

    if (!biometricEnabled) {
      const loadId = toast.loading(t('settings.biometric_verifying'));
      try {
        const result = await BiometricPlugin.authenticate();
        if (result.success) {
          setBiometricEnabled(true);
          await BiometricPlugin.setBiometricEnabled({ enabled: true });
          toast.success(t('settings.biometric_on'), { id: loadId });
        } else {
          toast.error(result.message || t('settings.biometric_failed'), { id: loadId });
        }
      } catch (e) {
        toast.error(t('settings.biometric_sensor_error'), { id: loadId });
        devError('Error biometric:', e);
      }
    } else {
      setBiometricEnabled(false);
      await BiometricPlugin.setBiometricEnabled({ enabled: false });
      toast.success(t('settings.biometric_off'));
    }
  };

  const handleAvatarChange = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !user) return;
    if (!file.type.startsWith('image/')) {
      toast.error(t('settings.photo_error'));
      return;
    }
    if (file.size > MAX_AVATAR_BYTES) {
      toast.error(t('settings.photo_too_large'));
      return;
    }

    setIsUploadingAvatar(true);
    try {
      const ext = file.name.split('.').pop()?.toLowerCase() || 'jpg';
      const path = `${user.id}/avatar-${Date.now()}.${ext}`;
      const { error: uploadError } = await supabase.storage
        .from('avatars')
        .upload(path, file, { upsert: true, contentType: file.type });
      if (uploadError) throw uploadError;

      const { data: publicData } = supabase.storage.from('avatars').getPublicUrl(path);
      // upsert: crea la fila de perfil si no existe (un UPDATE sobre 0 filas
      // "triunfa" sin guardar nada — así se perdía la foto al recargar).
      const { error: updateError } = await supabase
        .from('profiles')
        .upsert({ id: user.id, avatar_url: publicData.publicUrl }, { onConflict: 'id' });
      if (updateError) throw updateError;

      // Limpieza best-effort del avatar anterior (solo si vivía en nuestro bucket)
      const previousPath = avatarUrl?.split('/avatars/')[1];
      if (previousPath && previousPath !== path) {
        void supabase.storage.from('avatars').remove([decodeURIComponent(previousPath)]);
      }

      setAvatarUrl(publicData.publicUrl);
      updateProfileCache(user.id, { avatarUrl: publicData.publicUrl });
      toast.success(t('settings.photo_updated'));
    } catch (err) {
      devError('[Avatar] Error subiendo imagen:', err);
      toast.error(t('settings.photo_error'));
    } finally {
      setIsUploadingAvatar(false);
    }
  };

  const handleCameraAvatar = async () => {
    if (!user) return;
    try {
      setIsUploadingAvatar(true);
      const photo = await CapacitorCamera.getPhoto({
        source: CameraSource.Prompt,
        resultType: CameraResultType.DataUrl,
        quality: 85,
        allowEditing: true,
        width: 512,
        height: 512,
      });

      if (!photo.dataUrl) {
        toast.error(t('settings.photo_error'));
        return;
      }

      // Convert data URL to blob
      const response = await fetch(photo.dataUrl);
      const blob = await response.blob();
      const ext = photo.format || 'jpg';
      const path = `${user.id}/avatar-${Date.now()}.${ext}`;

      const { error: uploadError } = await supabase.storage
        .from('avatars')
        .upload(path, blob, { upsert: true, contentType: blob.type });
      if (uploadError) throw uploadError;

      const { data: publicData } = supabase.storage.from('avatars').getPublicUrl(path);
      const { error: updateError } = await supabase
        .from('profiles')
        .upsert({ id: user.id, avatar_url: publicData.publicUrl }, { onConflict: 'id' });
      if (updateError) throw updateError;

      const previousPath = avatarUrl?.split('/avatars/')[1];
      if (previousPath && previousPath !== path) {
        void supabase.storage.from('avatars').remove([decodeURIComponent(previousPath)]);
      }

      setAvatarUrl(publicData.publicUrl);
      updateProfileCache(user.id, { avatarUrl: publicData.publicUrl });
      toast.success(t('settings.photo_updated'));
    } catch (err) {
      devError('[Avatar] Error subiendo imagen desde cámara:', err);
      toast.error(t('settings.photo_error'));
    } finally {
      setIsUploadingAvatar(false);
    }
  };

  const handleNameSave = async () => {
    if (!user) return;
    const trimmed = nameDraft.trim().slice(0, MAX_NAME_LENGTH);
    if (!trimmed || trimmed === fullName) {
      setIsEditingName(false);
      return;
    }
    // Update both auth user metadata and profiles table
    const { error: authError } = await supabase.auth.updateUser({
      data: { full_name: trimmed },
    });
    if (authError) {
      devError('[Perfil] Error actualizando auth user:', authError);
      toast.error(t('settings.name_error'));
      return;
    }
    const { error } = await supabase
      .from('profiles')
      .upsert({ id: user.id, full_name: trimmed }, { onConflict: 'id' });
    if (error) {
      devError('[Perfil] Error guardando nombre:', error);
      toast.error(t('settings.name_error'));
      return;
    }
    setFullName(trimmed);
    updateProfileCache(user.id, { fullName: trimmed });
    setIsEditingName(false);
    toast.success(t('settings.name_updated'));
  };

  const emailName = user?.email?.split('@')[0] ?? '';
  const displayName = fullName || emailName;
  const isGoogle = user?.app_metadata?.provider === 'google';

  return (
    <Layout>
      <div className="space-y-6 pb-20">
        {/* Perfil */}
        {/* Cabecera de perfil del kit ("Progress Tracking"): banda rellena del
            acento con el avatar circular y el nombre en grande. */}
        <div className="card overflow-hidden">
          <div className="flex items-center gap-3 bg-accent p-4">
            <button
              type="button"
              onClick={handleCameraAvatar}
              disabled={isUploadingAvatar}
              aria-label={t('settings.change_photo')}
              className="relative w-14 h-14 flex-shrink-0 rounded-full active:scale-95 transition-transform disabled:opacity-60"
            >
              {avatarUrl ? (
                <img
                  src={avatarUrl}
                  alt=""
                  width={56}
                  height={56}
                  decoding="async"
                  className="w-14 h-14 rounded-full object-cover border-2 border-accent-fg/20"
                />
              ) : (
                <span className="w-14 h-14 rounded-full flex items-center justify-center bg-accent-fg text-accent font-display font-bold text-lg uppercase">
                  {displayName.slice(0, 1) || '?'}
                </span>
              )}
              <span className="absolute -bottom-0.5 -right-0.5 w-6 h-6 rounded-full flex items-center justify-center bg-canvas text-accent">
                {isUploadingAvatar ? (
                  <Loader className="w-3.5 h-3.5 animate-spin" />
                ) : (
                  <Camera className="w-3.5 h-3.5" />
                )}
              </span>
            </button>
            <input
              ref={avatarInputRef}
              type="file"
              accept="image/*"
              className="hidden"
              onChange={handleAvatarChange}
            />
            <div className="min-w-0 flex-1">
              {isEditingName ? (
                <div className="flex items-center gap-1">
                  <input
                    value={nameDraft}
                    onChange={(e) => setNameDraft(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') void handleNameSave();
                      if (e.key === 'Escape') setIsEditingName(false);
                    }}
                    maxLength={MAX_NAME_LENGTH}
                    placeholder={t('settings.name_placeholder')}
                    ref={(el) => el?.focus()}
                    aria-label={t('settings.edit_name')}
                    className="min-w-0 flex-1 bg-transparent border-0 border-b border-line-strong focus:border-accent outline-none text-data font-display font-bold text-fg py-0.5"
                  />
                  <button
                    type="button"
                    onClick={() => void handleNameSave()}
                    aria-label={t('common.save')}
                    className="w-10 h-10 flex-shrink-0 flex items-center justify-center text-accent hover:bg-accent/10 rounded-lg transition-colors"
                  >
                    <Check className="w-5 h-5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => setIsEditingName(false)}
                    aria-label={t('common.cancel')}
                    className="w-10 h-10 flex-shrink-0 flex items-center justify-center text-fg-subtle hover:bg-surface-2 rounded-lg transition-colors"
                  >
                    <X className="w-5 h-5" />
                  </button>
                </div>
              ) : (
                <div className="flex items-center min-w-0">
                  <div className="text-data font-display font-bold text-accent-fg truncate">
                    {displayName}
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      setNameDraft(fullName || emailName);
                      setIsEditingName(true);
                    }}
                    aria-label={t('settings.edit_name')}
                    className="w-11 h-11 -my-2 flex-shrink-0 flex items-center justify-center text-accent-fg/75 active:text-accent-fg"
                  >
                    <Edit className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <div className="text-xs text-accent-fg/85 truncate">{user?.email}</div>
            </div>
          </div>

          {/* Menú del kit: cada fila con su icono en un círculo de acento. */}
          <div className="p-4">
            {isGoogle && (
              <span className="label-caps inline-block mb-3 px-2.5 py-1 rounded-pill bg-surface-2 text-fg-muted">
                {t('settings.google_account')}
              </span>
            )}
            <MenuRow
              icon={<IconRuler className="w-4 h-4" />}
              label={t('settings.my_measurements')}
              onClick={() => navigate('/user-stats')}
            />
            <MenuRow
              icon={<IconBook className="w-4 h-4" />}
              label={t('guide.title')}
              onClick={() => navigate('/guide')}
            />
          </div>
        </div>

        {!isNative() && (
          <a
            href={APK_DOWNLOAD_URL}
            download
            className="flex items-center justify-center gap-2 rounded-sm p-3.5 border text-center bg-surface border-line-accent text-accent transition-transform active:scale-[0.99]"
          >
            <Download className="w-4 h-4" />
            <span className="label-caps">{t('settings.download_apk_title')}</span>
          </a>
        )}

        <PreferencesSection />

        {/* Entrenamiento */}
        <section>
          <SectionHeader title={t('settings.training')} />
          <div className="card">
            <SettingRow
              label={t('settings.training_reminders')}
              desc={t('settings.training_reminders_desc')}
              control={
                <Toggle
                  checked={trainingReminders}
                  onChange={handleTrainingRemindersToggle}
                  ariaLabel={t('settings.training_reminders')}
                />
              }
            />
            <SettingRow
              label={t('settings.rest_autostart')}
              desc={t('settings.rest_autostart_desc')}
              control={
                <Toggle
                  checked={restAutoStart}
                  onChange={setRestAutoStart}
                  ariaLabel={t('settings.rest_autostart')}
                />
              }
              divider={restAutoStart}
            />
            <SettingRow
              label={t('settings.auto_fill_weights')}
              desc={t('settings.auto_fill_weights_desc')}
              control={
                <Toggle
                  checked={autoFillWeights}
                  onChange={setAutoFillWeights}
                  ariaLabel={t('settings.auto_fill_weights')}
                />
              }
              divider={restAutoStart}
            />
            {/* La API de Wake Lock no existe en todos los WebView; sin soporte
                la fila prometería algo que no se cumple, así que no se pinta. */}
            {wakeLockDisponible && (
              <SettingRow
                label={t('settings.keep_screen_awake')}
                desc={t('settings.keep_screen_awake_desc')}
                control={
                  <Toggle
                    checked={keepScreenAwake}
                    onChange={setKeepScreenAwake}
                    ariaLabel={t('settings.keep_screen_awake')}
                  />
                }
                divider={restAutoStart}
              />
            )}

            {/* Qué hacer al guardar con series completadas y sin marcar a la
                vez. Se pregunta la primera vez y se recuerda; esta es la vía
                para cambiar de idea o volver a que pregunte. */}
            <div className="px-4 py-3.5">
              <div className="text-base text-fg">{t('settings.save_scope')}</div>
              <div className="text-xs mb-2.5 text-fg-subtle">{t('settings.save_scope_desc')}</div>
              <div className="flex gap-1.5" role="group" aria-label={t('settings.save_scope')}>
                {(
                  [
                    { value: null, label: t('settings.save_scope_ask') },
                    { value: 'all', label: t('settings.save_scope_all') },
                    { value: 'completed-only', label: t('settings.save_scope_completed') },
                  ] as const
                ).map(({ value, label }) => (
                  <button
                    type="button"
                    key={value ?? 'ask'}
                    onClick={() => {
                      if (value === null) clearSaveScope();
                      else writeSaveScope(value);
                      setSaveScopeState(value);
                    }}
                    aria-pressed={saveScope === value}
                    className={`flex-1 min-h-11 rounded-sm px-2 text-2xs font-medium leading-tight cursor-pointer border transition-colors ${
                      saveScope === value
                        ? 'bg-accent text-accent-fg border-accent'
                        : 'bg-surface-2 text-fg-muted border-line'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>

            {/* Fase de entrenamiento (mesociclo). Determina cómo el motor de
                recomendación calcula el peso estipulado: Superación sube carga,
                Mantenimiento la fija, Descarga la reduce. */}
            <div className="px-4 py-3.5">
              <div className="text-base text-fg">{t('settings.training_phase')}</div>
              <div className="text-xs mb-2.5 text-fg-subtle">
                {t('settings.training_phase_desc')}
              </div>
              <div className="flex gap-1.5" role="group" aria-label={t('settings.training_phase')}>
                {(
                  [
                    { value: 'overload', label: t('settings.phase_overload') },
                    { value: 'maintenance', label: t('settings.phase_maintenance') },
                    { value: 'deload', label: t('settings.phase_deload') },
                  ] as const
                ).map(({ value, label }) => (
                  <button
                    type="button"
                    key={value}
                    onClick={async () => {
                      setTrainingPhase(value as 'overload' | 'maintenance' | 'deload');
                      if (user) {
                        await supabase
                          .from('profiles')
                          .upsert({ id: user.id, training_phase: value }, { onConflict: 'id' });
                      }
                    }}
                    aria-pressed={trainingPhase === value}
                    className={`flex-1 min-h-11 rounded-sm px-2 text-2xs font-medium leading-tight cursor-pointer border transition-colors ${
                      trainingPhase === value
                        ? 'bg-accent text-accent-fg border-accent'
                        : 'bg-surface-2 text-fg-muted border-line'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>

            {/* Discos del gimnasio. Estaba solo dentro de la calculadora, donde
                nadie lo encontraba: es una configuración del gimnasio que se
                pone una vez, así que su sitio es Ajustes. Los dos sitios
                escriben en el mismo store. */}
            <div className="px-4 py-3.5">
              <div className="text-base text-fg">{t('workout.plates_available')}</div>
              <div className="text-xs mb-2.5 text-fg-subtle">
                {t('workout.plates_available_help')}
              </div>
              <PlatesPicker />
            </div>

            {/* Mancuernas y máquinas no las describen los discos: una sala con
                discos de 1,25 puede tener las mancuernas de dos en dos y la
                prensa de cinco en cinco. Sin esto, la sugerencia de carga
                proponía pesos que no se pueden montar en ese material. */}
            <div className="px-4 py-3.5">
              <div className="text-base text-fg">{t('workout.equipment_steps')}</div>
              <div className="text-xs mb-2.5 text-fg-subtle">
                {t('workout.equipment_steps_help')}
              </div>
              <div className="space-y-4">
                <div>
                  <span className="label-caps text-fg-subtle">{t('workout.dumbbell_steps')}</span>
                  <EquipmentStepsEditor family="dumbbell" className="mt-1.5" />
                </div>
                <div>
                  <span className="label-caps text-fg-subtle">{t('workout.machine_steps')}</span>
                  <EquipmentStepsEditor family="machine" className="mt-1.5" />
                </div>
              </div>
            </div>

            {restAutoStart && (
              <div className="px-4 py-3.5">
                <div className="text-base text-fg">{t('settings.rest_duration')}</div>
                <div className="text-xs mb-2.5 text-fg-subtle">
                  {t('settings.rest_duration_desc')}
                </div>
                <div className="flex gap-1.5">
                  {[60, 90, 120, 180].map((seconds) => (
                    <button
                      type="button"
                      key={seconds}
                      onClick={() => setRestDuration(seconds)}
                      aria-pressed={restDuration === seconds}
                      className={`flex-1 min-h-11 rounded-sm text-sm font-display font-bold tabular border transition-colors ${
                        restDuration === seconds
                          ? 'bg-accent text-accent-fg border-accent'
                          : 'bg-surface-2 text-fg-muted border-line'
                      }`}
                    >
                      {seconds < 120 ? `${seconds}s` : `${seconds / 60}min`}
                    </button>
                  ))}
                </div>

                <div className="hairline-separator mt-4" />
                <div className="pt-3.5 flex items-center justify-between gap-3">
                  <div>
                    <div className="text-base text-fg">{t('settings.rest_by_exercise')}</div>
                    <div className="text-xs mt-0.5 text-fg-subtle">
                      {t('settings.rest_by_exercise_desc')}
                    </div>
                  </div>
                  <Toggle
                    checked={restByExercise}
                    onChange={setRestByExercise}
                    ariaLabel={t('settings.rest_by_exercise')}
                  />
                </div>
              </div>
            )}
          </div>
        </section>

        {/* Notificaciones */}
        <section>
          <SectionHeader title={t('settings.notifications')} />
          <div className="card">
            <SettingRow
              label={t('settings.notifications')}
              desc={t('settings.notifications_desc')}
              control={
                <Toggle
                  checked={notificationsEnabled}
                  onChange={() => handlePushToggle()}
                  ariaLabel={t('settings.notifications')}
                />
              }
              divider={isNative()}
            />
            {/* Decirlo en vez de dejar el toggle apagado sin explicación: el
                usuario cree que lo tiene activado y no le llega nada. */}
            {isNative() && osBlocked && (
              <SettingRow
                label={t('settings.notifications_blocked')}
                desc={t('settings.notifications_blocked_action')}
                control={null}
              />
            )}
            {/* Solo si el sistema nos está degradando la alarma a inexacta: si
                está concedido no hay nada que pedir y la fila sobra. */}
            {isNative() && exactAlarmsGranted === false && (
              <SettingRow
                label={t('settings.exact_alarms')}
                desc={t('settings.exact_alarms_desc')}
                control={
                  <button
                    type="button"
                    onClick={() => void handleExactAlarmsRequest()}
                    className="min-h-11 px-4 rounded-pill bg-accent text-accent-fg text-sm font-semibold"
                  >
                    {t('settings.exact_alarms_action')}
                  </button>
                }
              />
            )}
            {isNative() && (
              <SettingRow
                label={t('settings.biometric')}
                desc={t('settings.biometric_desc')}
                control={
                  <Toggle
                    checked={biometricEnabled}
                    onChange={() => handleBiometricToggle()}
                    ariaLabel={t('settings.biometric')}
                  />
                }
                divider={false}
              />
            )}
          </div>
        </section>

        {/* Horas de los avisos: solo tiene sentido si las notificaciones están
            encendidas, si no serían ajustes de algo que no va a sonar. */}
        {notificationsEnabled && <ReminderSettings onTimesChanged={handleReminderTimesChanged} />}

        {coachSection}

        {/* Datos */}
        <section>
          <SectionHeader title={t('settings.data')} />
          <div className="card">
            <NavRow
              icon={<IconWatch className="w-4 h-4" />}
              label={t('settings.wearables')}
              desc={t('settings.wearables_desc')}
              onClick={() => navigate('/wearables')}
            />
          </div>
        </section>

        {/* Cuenta */}
        {privacySection}

        <section>
          <SectionHeader title={t('settings.account')} />
          <div className="glass-2 rounded-card overflow-hidden">
            <button
              type="button"
              onClick={() => signOut()}
              className="w-full flex items-center gap-2.5 px-4 py-3.5 text-left text-error active:bg-hover"
            >
              <Logout className="w-4 h-4" />
              <span className="text-base font-semibold">{t('settings.logout')}</span>
            </button>
          </div>
        </section>

        <div className="pt-2 text-center">
          <div className="label-caps text-fg-subtle">
            {t('settings.version', { version: __APP_VERSION__ })} — {t('settings.tagline')}
          </div>
        </div>
      </div>
    </Layout>
  );
}
