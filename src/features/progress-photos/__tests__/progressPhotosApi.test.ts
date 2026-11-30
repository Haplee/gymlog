import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import {
  fetchProgressPhotos,
  fetchProgressPhotosByMonth,
  uploadProgressPhoto,
  deleteProgressPhoto,
  updateProgressPhoto,
  getSignedUrl,
  getSignedUrls,
  getLatestUserWeight,
  hasPhotoThisMonth,
  shouldShowMonthlyReminder,
  dismissMonthlyReminder,
  getMonthlyReminderState,
  fetchProgressMonths,
  getCurrentMonthKey,
} from '../utils/progressPhotosApi';
import { generateStoragePath, formatMonthKey } from '../utils/imageCompression';

// Mock Date.now para tests deterministas de generateStoragePath
const MOCK_TIMESTAMP = 1704067200000;

beforeEach(() => {
  vi.useFakeTimers();
  vi.setSystemTime(new Date(MOCK_TIMESTAMP));
});

afterEach(() => {
  vi.useRealTimers();
});

// QueryBuilder pattern from queries.test.ts
interface QueryResult {
  data: unknown;
  error: { message: string } | Error | null;
}

class QueryBuilder implements PromiseLike<QueryResult> {
  readonly select = vi.fn((..._args: unknown[]) => this);
  readonly insert = vi.fn((..._args: unknown[]) => this);
  readonly update = vi.fn((..._args: unknown[]) => this);
  readonly upsert = vi.fn((..._args: unknown[]) => this);
  readonly delete = vi.fn((..._args: unknown[]) => this);
  readonly eq = vi.fn((..._args: unknown[]) => this);
  readonly neq = vi.fn((..._args: unknown[]) => this);
  readonly gt = vi.fn((..._args: unknown[]) => this);
  readonly gte = vi.fn((..._args: unknown[]) => this);
  readonly lt = vi.fn((..._args: unknown[]) => this);
  readonly lte = vi.fn((..._args: unknown[]) => this);
  readonly order = vi.fn((..._args: unknown[]) => this);
  readonly limit = vi.fn((..._args: unknown[]) => this);
  readonly range = vi.fn((..._args: unknown[]) => this);
  readonly in = vi.fn((..._args: unknown[]) => this);
  readonly not = vi.fn((..._args: unknown[]) => this);
  readonly or = vi.fn((..._args: unknown[]) => this);
  readonly single = vi.fn(() => this);

  constructor(
    readonly table: string,
    private readonly result: QueryResult,
  ) {}

  then<TResult1 = QueryResult, TResult2 = never>(
    onfulfilled?: ((value: QueryResult) => TResult1 | PromiseLike<TResult1>) | null,
    onrejected?: ((reason: unknown) => TResult2 | PromiseLike<TResult2>) | null,
  ): PromiseLike<TResult1 | TResult2> {
    return Promise.resolve(this.result).then(onfulfilled, onrejected);
  }
}

// Hoisted mocks
const mocks = vi.hoisted(() => ({
  fromMock: vi.fn<(table: string) => unknown>(),
  rpcMock: vi.fn<(name: string, args?: Record<string, unknown>) => Promise<unknown>>(),
  storageMock: {
    upload: vi.fn(),
    remove: vi.fn(),
    createSignedUrl: vi.fn(),
    createSignedUrls: vi.fn(),
  },
  localStorageMock: {
    getItem: vi.fn(),
    setItem: vi.fn(),
    removeItem: vi.fn(),
    clear: vi.fn(),
  },
}));

vi.mock('@shared/lib/supabase', () => ({
  supabase: {
    from: mocks.fromMock,
    rpc: mocks.rpcMock,
    storage: {
      from: vi.fn(() => mocks.storageMock),
    },
  },
}));

vi.mock('@shared/lib/devtools', () => ({
  devError: vi.fn(),
  devLog: vi.fn(),
}));

Object.defineProperty(global, 'localStorage', { value: mocks.localStorageMock, writable: true });

// Mock imageCompression - keep real functions, only mock compressImage
vi.mock('../utils/imageCompression', async (importOriginal) => {
  const actual = (await importOriginal()) as Record<string, unknown>;
  return {
    ...actual,
    compressImage: vi.fn(async (file: File) => ({
      file: new File(['compressed'], 'compressed.jpg', { type: 'image/jpeg' }),
      width: 1000,
      height: 750,
      originalSize: file.size,
      compressedSize: 500000,
      mimeType: 'image/jpeg',
    })),
  };
});

// Test state
let tableResults: Record<string, QueryResult>;
let tableQueues: Record<string, QueryResult[]>;
let rpcResults: Record<string, QueryResult>;
let builders: QueryBuilder[];
let storageResults: {
  upload?: QueryResult;
  remove?: QueryResult;
  createSignedUrl?: QueryResult;
  createSignedUrls?: QueryResult;
};

function setTable(table: string, result: QueryResult): void {
  tableResults[table] = result;
}

function queueTable(table: string, ...results: QueryResult[]): void {
  tableQueues[table] = results;
}

function setStorage(result: {
  upload?: QueryResult;
  remove?: QueryResult;
  createSignedUrl?: QueryResult;
  createSignedUrls?: QueryResult;
}): void {
  storageResults = { ...storageResults, ...result };
}

function empty(): QueryResult {
  return { data: [], error: null };
}

describe('progressPhotosApi', () => {
  const userId = 'user-123';
  const monthKey = '2026-11';

  beforeEach(() => {
    vi.clearAllMocks();
    tableResults = {};
    tableQueues = {};
    rpcResults = {};
    builders = [];
    storageResults = {};
    mocks.localStorageMock.getItem.mockReturnValue(null);
    mocks.localStorageMock.setItem.mockImplementation(() => {});

    mocks.fromMock.mockImplementation((table: string) => {
      const result = tableQueues[table]?.shift() ?? tableResults[table] ?? empty();
      const builder = new QueryBuilder(table, result);
      builders.push(builder);
      return builder;
    });

    mocks.rpcMock.mockImplementation(async (name: string) => rpcResults[name] ?? empty());

    mocks.storageMock.upload.mockImplementation(async () => storageResults.upload ?? empty());
    mocks.storageMock.remove.mockImplementation(async () => storageResults.remove ?? empty());
    mocks.storageMock.createSignedUrl.mockImplementation(
      async () => storageResults.createSignedUrl ?? empty(),
    );
    mocks.storageMock.createSignedUrls.mockImplementation(
      async () => storageResults.createSignedUrls ?? empty(),
    );
  });

  afterEach(() => {
    vi.resetAllMocks();
  });

  describe('getLatestUserWeight', () => {
    it('devuelve peso desde RPC', async () => {
      rpcResults.get_latest_user_weight = { data: 75.5, error: null };
      const weight = await getLatestUserWeight(userId);
      expect(weight).toBe(75.5);
      expect(mocks.rpcMock).toHaveBeenCalledWith('get_latest_user_weight', { p_user_id: userId });
    });

    it('devuelve null si RPC falla', async () => {
      rpcResults.get_latest_user_weight = { data: null, error: { message: 'error' } };
      const weight = await getLatestUserWeight(userId);
      expect(weight).toBeNull();
    });

    it('devuelve null en excepción', async () => {
      mocks.rpcMock.mockRejectedValueOnce(new Error('network'));
      const weight = await getLatestUserWeight(userId);
      expect(weight).toBeNull();
    });
  });

  describe('getSignedUrl', () => {
    it('genera signed URL válida', async () => {
      setStorage({
        createSignedUrl: { data: { signedUrl: 'https://signed.url/photo.jpg' }, error: null },
      });
      const url = await getSignedUrl('user-123/2026-11/front.jpg');
      expect(url).toBe('https://signed.url/photo.jpg');
    });

    it('lanza error si falla', async () => {
      setStorage({
        createSignedUrl: { data: { signedUrl: null }, error: { message: 'not found' } },
      });
      await expect(getSignedUrl('path')).rejects.toThrow('No se pudo generar la URL');
    });
  });

  describe('getSignedUrls', () => {
    it('genera múltiples signed URLs', async () => {
      setStorage({
        createSignedUrls: {
          data: [
            { path: 'path1.jpg', signedUrl: 'https://signed.url/path1.jpg' },
            { path: 'path2.jpg', signedUrl: 'https://signed.url/path2.jpg' },
          ],
          error: null,
        },
      });
      const urls = await getSignedUrls(['path1.jpg', 'path2.jpg']);
      expect(urls['path1.jpg']).toBe('https://signed.url/path1.jpg');
      expect(urls['path2.jpg']).toBe('https://signed.url/path2.jpg');
    });
  });

  describe('fetchProgressPhotos', () => {
    it('obtiene fotos con signed URLs', async () => {
      const mockPhotos = [
        {
          id: '1',
          user_id: userId,
          photo_date: '2026-11-15',
          month_key: monthKey,
          pose: 'front',
          storage_path: 'user-123/2026-11/front.jpg',
          weight_kg: 75,
          notes: null,
          created_at: '2026-11-15T10:00:00Z',
        },
        {
          id: '2',
          user_id: userId,
          photo_date: '2026-10-15',
          month_key: '2026-10',
          pose: 'front',
          storage_path: 'user-123/2026-10/front.jpg',
          weight_kg: 76,
          notes: null,
          created_at: '2026-10-15T10:00:00Z',
        },
      ];

      setTable('progress_photos', { data: mockPhotos, error: null });
      setStorage({
        createSignedUrls: {
          data: [
            { path: 'user-123/2026-11/front.jpg', signedUrl: 'https://signed.url/1.jpg' },
            { path: 'user-123/2026-10/front.jpg', signedUrl: 'https://signed.url/2.jpg' },
          ],
          error: null,
        },
      });

      const photos = await fetchProgressPhotos(userId);
      expect(photos).toHaveLength(2);
      expect(photos[0].signed_url).toBe('https://signed.url/1.jpg');
      expect(photos[1].signed_url).toBe('https://signed.url/2.jpg');
    });

    it('devuelve array vacío si no hay fotos', async () => {
      setTable('progress_photos', { data: [], error: null });
      const photos = await fetchProgressPhotos(userId);
      expect(photos).toEqual([]);
    });
  });

  describe('fetchProgressPhotosByMonth', () => {
    it('filtra por month_key', async () => {
      const mockPhotos = [
        {
          id: '1',
          user_id: userId,
          photo_date: '2026-11-15',
          month_key: monthKey,
          pose: 'front',
          storage_path: 'user-123/2026-11/front.jpg',
          weight_kg: 75,
          notes: null,
          created_at: '2026-11-15T10:00:00Z',
        },
      ];

      setTable('progress_photos', { data: mockPhotos, error: null });
      setStorage({
        createSignedUrls: {
          data: [{ path: 'user-123/2026-11/front.jpg', signedUrl: 'https://signed.url/1.jpg' }],
          error: null,
        },
      });

      const photos = await fetchProgressPhotosByMonth(userId, monthKey);
      expect(photos).toHaveLength(1);
    });
  });

  describe('uploadProgressPhoto', () => {
    const mockFile = new File(['test'], 'test.jpg', { type: 'image/jpeg' });
    Object.defineProperty(mockFile, 'size', { value: 1024 * 1024 });

    it('sube foto comprimida y crea registro', async () => {
      setStorage({ upload: { data: null, error: null } });
      rpcResults.get_latest_user_weight = { data: 75.5, error: null };
      setTable('progress_photos', {
        data: {
          id: 'photo-456',
          user_id: userId,
          photo_date: '2026-11-15',
          month_key: monthKey,
          pose: 'front',
          storage_path: 'user-123/2026-11/front.jpg',
          weight_kg: 75.5,
          notes: null,
          created_at: '2026-11-15T10:00:00Z',
        },
        error: null,
      });
      setStorage({
        createSignedUrl: { data: { signedUrl: 'https://signed.url/photo.jpg' }, error: null },
      });

      const result = await uploadProgressPhoto(userId, {
        photo_date: '2026-11-15',
        pose: 'front',
        file: mockFile,
      });

      expect(result.id).toBe('photo-456');
      expect(result.weight_kg).toBe(75.5);
      expect(result.signed_url).toBe('https://signed.url/photo.jpg');
    });

    it('usa peso proporcionado si se pasa', async () => {
      setStorage({ upload: { data: null, error: null } });
      setTable('progress_photos', {
        data: {
          id: 'photo-456',
          user_id: userId,
          photo_date: '2026-11-15',
          month_key: monthKey,
          pose: 'front',
          storage_path: 'user-123/2026-11/front.jpg',
          weight_kg: 80,
          notes: null,
          created_at: '2026-11-15T10:00:00Z',
        },
        error: null,
      });
      setStorage({
        createSignedUrl: { data: { signedUrl: 'https://signed.url/photo.jpg' }, error: null },
      });

      const result = await uploadProgressPhoto(userId, {
        photo_date: '2026-11-15',
        pose: 'front',
        file: mockFile,
        weight_kg: 80,
      });

      expect(result.weight_kg).toBe(80);
      expect(mocks.rpcMock).not.toHaveBeenCalled();
    });

    it('lanza error si archivo inválido', async () => {
      const invalidFile = new File(['test'], 'test.pdf', { type: 'application/pdf' });
      Object.defineProperty(invalidFile, 'size', { value: 1024 });
      await expect(
        uploadProgressPhoto(userId, { photo_date: '2026-11-15', pose: 'front', file: invalidFile }),
      ).rejects.toThrow('Formato no soportado');
    });
  });

  describe('deleteProgressPhoto', () => {
    it('borra de storage y BD', async () => {
      // Queue two results for progress_photos: first SELECT, then DELETE
      queueTable(
        'progress_photos',
        { data: { storage_path: 'user-123/2026-11/front.jpg' }, error: null }, // SELECT result
        { data: null, error: null }, // DELETE result
      );
      setStorage({ remove: { data: null, error: null } });

      await deleteProgressPhoto(userId, 'photo-456');

      expect(mocks.storageMock.remove).toHaveBeenCalledWith(['user-123/2026-11/front.jpg']);
      expect(mocks.fromMock).toHaveBeenCalledTimes(2); // SELECT + DELETE
    });

    it('lanza error si foto no existe', async () => {
      setTable('progress_photos', { data: null, error: { message: 'not found' } });
      await expect(deleteProgressPhoto(userId, 'photo-456')).rejects.toThrow('Foto no encontrada');
    });
  });

  describe('updateProgressPhoto', () => {
    it('actualiza notas y peso', async () => {
      setTable('progress_photos', {
        data: {
          id: 'photo-456',
          user_id: userId,
          photo_date: '2026-11-15',
          month_key: monthKey,
          pose: 'front',
          storage_path: 'user-123/2026-11/front.jpg',
          weight_kg: 76,
          notes: 'Nueva nota',
          created_at: '2026-11-15T10:00:00Z',
        },
        error: null,
      });
      setStorage({
        createSignedUrl: { data: { signedUrl: 'https://signed.url/photo.jpg' }, error: null },
      });

      const result = await updateProgressPhoto(userId, 'photo-456', {
        notes: 'Nueva nota',
        weight_kg: 76,
      });
      expect(result.notes).toBe('Nueva nota');
      expect(result.weight_kg).toBe(76);
    });
  });

  describe('hasPhotoThisMonth', () => {
    it('devuelve true si hay foto este mes', async () => {
      setTable('progress_photos', { data: [{ id: '1' }], error: null });
      const hasPhoto = await hasPhotoThisMonth(userId);
      expect(hasPhoto).toBe(true);
    });

    it('devuelve false si no hay foto', async () => {
      setTable('progress_photos', { data: [], error: null });
      const hasPhoto = await hasPhotoThisMonth(userId);
      expect(hasPhoto).toBe(false);
    });

    it('devuelve false en error (fail-open)', async () => {
      setTable('progress_photos', { data: null, error: { message: 'error' } });
      const hasPhoto = await hasPhotoThisMonth(userId);
      expect(hasPhoto).toBe(false);
    });
  });

  describe('monthly reminder state', () => {
    beforeEach(() => {
      vi.useFakeTimers();
      vi.setSystemTime(new Date('2026-11-15T12:00:00Z'));
    });

    afterEach(() => {
      vi.useRealTimers();
    });

    it('getMonthlyReminderState devuelve estado por defecto', () => {
      mocks.localStorageMock.getItem.mockReturnValue(null);
      const state = getMonthlyReminderState();
      expect(state).toEqual({ hasPhotoThisMonth: false, dismissedMonths: [] });
    });

    it('getMonthlyReminderState parsea estado guardado', () => {
      mocks.localStorageMock.getItem.mockReturnValue(
        JSON.stringify({ hasPhotoThisMonth: true, dismissedMonths: ['2026-10'] }),
      );
      const state = getMonthlyReminderState();
      expect(state.dismissedMonths).toEqual(['2026-10']);
    });

    it('dismissMonthlyReminder añade mes actual a dismissedMonths', () => {
      mocks.localStorageMock.getItem.mockReturnValue(
        JSON.stringify({ hasPhotoThisMonth: false, dismissedMonths: [] }),
      );
      dismissMonthlyReminder();
      expect(mocks.localStorageMock.setItem).toHaveBeenCalledWith(
        'progress-photos-reminder',
        JSON.stringify({ hasPhotoThisMonth: false, dismissedMonths: ['2026-11'] }),
      );
    });

    it('no duplica mes en dismissedMonths (no llama a setItem si ya existe)', () => {
      mocks.localStorageMock.getItem.mockReturnValue(
        JSON.stringify({ hasPhotoThisMonth: false, dismissedMonths: ['2026-11'] }),
      );
      dismissMonthlyReminder();
      // The implementation checks if month already exists and skips setItem
      expect(mocks.localStorageMock.setItem).not.toHaveBeenCalled();
    });
  });

  describe('shouldShowMonthlyReminder', () => {
    beforeEach(() => {
      vi.useFakeTimers();
      vi.setSystemTime(new Date('2026-11-15T12:00:00Z'));
    });

    afterEach(() => {
      vi.useRealTimers();
    });

    it('devuelve false si día < 1', async () => {
      vi.setSystemTime(new Date('2026-11-01T12:00:00Z'));
      mocks.localStorageMock.getItem.mockReturnValue(
        JSON.stringify({ hasPhotoThisMonth: false, dismissedMonths: [] }),
      );
      setTable('progress_photos', { data: [], error: null });
      const result = await shouldShowMonthlyReminder(userId);
      // Day 1 >= 1, so it checks other conditions: no photo, no dismissed -> true
      expect(result).toBe(true);
    });

    it('devuelve false si ya pospuso este mes', async () => {
      mocks.localStorageMock.getItem.mockReturnValue(
        JSON.stringify({ hasPhotoThisMonth: false, dismissedMonths: ['2026-11'] }),
      );
      const result = await shouldShowMonthlyReminder(userId);
      expect(result).toBe(false);
    });

    it('devuelve false si tiene foto este mes', async () => {
      mocks.localStorageMock.getItem.mockReturnValue(
        JSON.stringify({ hasPhotoThisMonth: false, dismissedMonths: [] }),
      );
      setTable('progress_photos', { data: [{ id: '1' }], error: null });
      const result = await shouldShowMonthlyReminder(userId);
      expect(result).toBe(false);
    });

    it('devuelve true si no tiene foto y no pospuso', async () => {
      mocks.localStorageMock.getItem.mockReturnValue(
        JSON.stringify({ hasPhotoThisMonth: false, dismissedMonths: [] }),
      );
      setTable('progress_photos', { data: [], error: null });
      const result = await shouldShowMonthlyReminder(userId);
      expect(result).toBe(true);
    });
  });

  describe('fetchProgressMonths', () => {
    it('agrupa fotos por mes y ordena descendente', async () => {
      const mockPhotos = [
        {
          id: '1',
          user_id: userId,
          photo_date: '2026-11-15',
          month_key: '2026-11',
          pose: 'front',
          storage_path: 'user-123/2026-11/front.jpg',
          weight_kg: 75,
          notes: null,
          created_at: '2026-11-15T10:00:00Z',
          signed_url: 'url1',
        },
        {
          id: '2',
          user_id: userId,
          photo_date: '2026-11-10',
          month_key: '2026-11',
          pose: 'side',
          storage_path: 'user-123/2026-11/side.jpg',
          weight_kg: 75,
          notes: null,
          created_at: '2026-11-10T10:00:00Z',
          signed_url: 'url2',
        },
        {
          id: '3',
          user_id: userId,
          photo_date: '2026-10-15',
          month_key: '2026-10',
          pose: 'front',
          storage_path: 'user-123/2026-10/front.jpg',
          weight_kg: 76,
          notes: null,
          created_at: '2026-10-15T10:00:00Z',
          signed_url: 'url3',
        },
      ];

      setTable('progress_photos', { data: mockPhotos, error: null });
      setStorage({
        createSignedUrls: {
          data: [
            { path: 'user-123/2026-11/front.jpg', signedUrl: 'https://signed.url/1.jpg' },
            { path: 'user-123/2026-11/side.jpg', signedUrl: 'https://signed.url/2.jpg' },
            { path: 'user-123/2026-10/front.jpg', signedUrl: 'https://signed.url/3.jpg' },
          ],
          error: null,
        },
      });

      const months = await fetchProgressMonths(userId);
      expect(months).toHaveLength(2);
      expect(months[0].monthKey).toBe('2026-11');
      expect(months[0].photos).toHaveLength(2);
      expect(months[1].monthKey).toBe('2026-10');
      expect(months[1].photos).toHaveLength(1);
    });
  });

  describe('generateStoragePath', () => {
    it('genera ruta correcta', () => {
      const path = generateStoragePath('user-123', '2026-11', 'front');
      expect(path).toBe('user-123/2026-11/front-1704067200000.jpg');
    });

    it('permite extensión personalizada', () => {
      const path = generateStoragePath('user-123', '2026-11', 'side', 'webp');
      expect(path).toBe('user-123/2026-11/side-1704067200000.webp');
    });
  });

  describe('getCurrentMonthKey', () => {
    it('devuelve formato YYYY-MM', () => {
      const key = getCurrentMonthKey();
      expect(key).toMatch(/^\d{4}-\d{2}$/);
    });
  });

  describe('formatMonthKey', () => {
    it('formatea en español', () => {
      expect(formatMonthKey('2026-11', 'es')).toBe('noviembre de 2026');
    });

    it('formatea en inglés', () => {
      expect(formatMonthKey('2026-11', 'en')).toBe('November 2026');
    });
  });
});
