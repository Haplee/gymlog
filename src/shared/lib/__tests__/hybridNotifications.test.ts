import { describe, it, expect, vi, beforeEach } from 'vitest';

const cap = vi.hoisted(() => ({ isNativePlatform: vi.fn(() => true) }));
const plugin = vi.hoisted(() => ({
  cancel: vi.fn(async (_opts: { notifications: { id: number }[] }) => undefined),
  schedule: vi.fn(async (_opts: { notifications: Record<string, unknown>[] }) => undefined),
  checkPermissions: vi.fn(async () => ({ display: 'granted' })),
  createChannel: vi.fn(async () => undefined),
  addListener: vi.fn(async () => ({ remove: vi.fn() })),
}));

vi.mock('@capacitor/core', () => ({ Capacitor: cap }));
vi.mock('@capacitor/local-notifications', () => ({ LocalNotifications: plugin }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));
vi.mock('@shared/lib/devtools', () => ({ devError: vi.fn(), devLog: vi.fn() }));

const store = new Map<string, string>();
vi.stubGlobal('localStorage', {
  getItem: (k: string) => store.get(k) ?? null,
  setItem: (k: string, v: string) => void store.set(k, v),
  removeItem: (k: string) => void store.delete(k),
  clear: () => store.clear(),
});

const { scheduleHybridNotifications, cancelHybridNotifications } =
  await import('@shared/lib/notifications');

interface ScheduledNotification {
  id: number;
  title: string;
  body: string;
  channelId: string;
  schedule: { at?: Date; allowWhileIdle?: boolean };
}
const scheduleArg = (n: number): { notifications: ScheduledNotification[] } =>
  plugin.schedule.mock.calls[n]![0] as unknown as { notifications: ScheduledNotification[] };

const SPECS = [
  { id: 993001, atMs: 10_000, title: 'Trabajo terminado', body: 'Sigue' },
  { id: 993002, atMs: 20_000, title: 'Descanso terminado', body: 'A por la siguiente' },
];

beforeEach(() => {
  vi.clearAllMocks();
  cap.isNativePlatform.mockReturnValue(true);
  plugin.checkPermissions.mockResolvedValue({ display: 'granted' });
  localStorage.clear();
});

describe('scheduleHybridNotifications', () => {
  it('en web no programa nada', async () => {
    cap.isNativePlatform.mockReturnValue(false);
    expect(await scheduleHybridNotifications(SPECS)).toEqual([]);
    expect(plugin.schedule).not.toHaveBeenCalled();
  });

  it('un permiso denegado no lanza ni programa: el bloque sigue funcionando', async () => {
    plugin.checkPermissions.mockResolvedValue({ display: 'denied' });
    await expect(scheduleHybridNotifications(SPECS)).resolves.toEqual([]);
    expect(plugin.schedule).not.toHaveBeenCalled();
  });

  it('programa en el canal hybrid-timer y devuelve los ids para poder cancelarlos', async () => {
    const ids = await scheduleHybridNotifications(SPECS);

    expect(ids).toEqual([993001, 993002]);
    expect(plugin.schedule).toHaveBeenCalledTimes(1);
    const notifications = scheduleArg(0).notifications;
    expect(notifications).toHaveLength(2);
    expect(notifications[0]).toMatchObject({ id: 993001, channelId: 'hybrid-timer' });
    expect(notifications[0]?.schedule.at).toBeInstanceOf(Date);
    expect(notifications[0]?.schedule.allowWhileIdle).toBe(true);
  });

  it('sin avisos no llama al plugin', async () => {
    expect(await scheduleHybridNotifications([])).toEqual([]);
    expect(plugin.schedule).not.toHaveBeenCalled();
  });
});

describe('cancelHybridNotifications', () => {
  it('cancela exactamente los ids indicados', async () => {
    await cancelHybridNotifications([993001, 993010]);
    expect(plugin.cancel).toHaveBeenCalledTimes(1);
    expect(plugin.cancel.mock.calls[0]?.[0]).toEqual({
      notifications: [{ id: 993001 }, { id: 993010 }],
    });
  });

  it('sin ids no llama al plugin', async () => {
    await cancelHybridNotifications([]);
    expect(plugin.cancel).not.toHaveBeenCalled();
  });

  it('en web no toca el plugin', async () => {
    cap.isNativePlatform.mockReturnValue(false);
    await cancelHybridNotifications([993001]);
    expect(plugin.cancel).not.toHaveBeenCalled();
  });
});
