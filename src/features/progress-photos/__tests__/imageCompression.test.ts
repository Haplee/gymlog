// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach } from 'vitest';
import {
  calculateDimensions,
  formatFileSize,
  generateStoragePath,
  getCurrentMonthKey,
  formatMonthKey,
  validateImageFile,
} from '../utils/imageCompression';

// Mock para URL.createObjectURL
global.URL.createObjectURL = vi.fn(() => 'blob:mock-url');
global.URL.revokeObjectURL = vi.fn();

// Mock para HTMLImageElement
class MockImage {
  width = 2000;
  height = 1500;
  onload: (() => void) | null = null;
  onerror: (() => void) | null = null;
  src = '';

  constructor() {
    // Simular carga asíncrona
    setTimeout(() => this.onload?.(), 0);
  }
}

global.Image = MockImage as unknown as typeof global.Image;

// Mock Date.now para tests deterministas de generateStoragePath
const MOCK_TIMESTAMP = 1704067200000;
vi.spyOn(global.Date, 'now').mockReturnValue(MOCK_TIMESTAMP);

// Mock para canvas
const mockCanvas = {
  width: 0,
  height: 0,
  getContext: vi.fn(() => ({
    drawImage: vi.fn(),
    imageSmoothingEnabled: true,
    imageSmoothingQuality: 'high',
  })),
  toBlob: vi.fn((callback, type) => {
    // Simular blob comprimido
    const blob = new Blob(['compressed'], { type: type || 'image/jpeg' });
    callback(blob);
  }),
};

global.document.createElement = vi.fn((tag) => {
  if (tag === 'canvas') return mockCanvas;
  return document.createElement(tag);
});

describe('imageCompression utils', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe('calculateDimensions', () => {
    it('mantiene dimensiones si ya son menores al máximo', () => {
      const result = calculateDimensions(800, 600, 1440);
      expect(result.width).toBe(800);
      expect(result.height).toBe(600);
    });

    it('reduce ancho en landscape manteniendo aspect ratio', () => {
      const result = calculateDimensions(2000, 1500, 1440);
      expect(result.width).toBe(1440);
      expect(result.height).toBe(1080); // 1440 * (1500/2000) = 1080
    });

    it('reduce alto en portrait manteniendo aspect ratio', () => {
      const result = calculateDimensions(1500, 2000, 1440);
      expect(result.width).toBe(1080); // 1440 * (1500/2000) = 1080
      expect(result.height).toBe(1440);
    });

    it('maneja imágenes cuadradas', () => {
      const result = calculateDimensions(2000, 2000, 1440);
      expect(result.width).toBe(1440);
      expect(result.height).toBe(1440);
    });
  });

  describe('formatFileSize', () => {
    it('formatea bytes', () => {
      expect(formatFileSize(500)).toBe('500 B');
    });

    it('formatea KB', () => {
      expect(formatFileSize(1500)).toBe('1.5 KB');
      expect(formatFileSize(1024 * 500)).toBe('500.0 KB');
    });

    it('formatea MB', () => {
      expect(formatFileSize(1024 * 1024 * 2)).toBe('2.00 MB');
      expect(formatFileSize(1024 * 1024 * 1.5)).toBe('1.50 MB');
    });
  });

  describe('generateStoragePath', () => {
    it('genera ruta correcta con user_id, month_key y pose', () => {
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
    it('formatea mes en español', () => {
      expect(formatMonthKey('2026-11', 'es')).toBe('noviembre de 2026');
      expect(formatMonthKey('2026-01', 'es')).toBe('enero de 2026');
      expect(formatMonthKey('2026-12', 'es')).toBe('diciembre de 2026');
    });

    it('formatea mes en inglés', () => {
      expect(formatMonthKey('2026-11', 'en')).toBe('November 2026');
      expect(formatMonthKey('2026-01', 'en')).toBe('January 2026');
    });
  });

  describe('validateImageFile', () => {
    it('acepta JPEG válido', () => {
      const file = new File(['test'], 'test.jpg', { type: 'image/jpeg' });
      Object.defineProperty(file, 'size', { value: 1024 * 1024 }); // 1MB
      expect(validateImageFile(file).valid).toBe(true);
    });

    it('acepta PNG válido', () => {
      const file = new File(['test'], 'test.png', { type: 'image/png' });
      Object.defineProperty(file, 'size', { value: 1024 * 1024 });
      expect(validateImageFile(file).valid).toBe(true);
    });

    it('acepta WebP válido', () => {
      const file = new File(['test'], 'test.webp', { type: 'image/webp' });
      Object.defineProperty(file, 'size', { value: 1024 * 1024 });
      expect(validateImageFile(file).valid).toBe(true);
    });

    it('rechaza HEIC (no soportado en web)', () => {
      const file = new File(['test'], 'test.heic', { type: 'image/heic' });
      Object.defineProperty(file, 'size', { value: 1024 * 1024 });
      const result = validateImageFile(file);
      expect(result.valid).toBe(false);
      expect(result.error).toContain('HEIC');
    });

    it('rechaza tipo no soportado', () => {
      const file = new File(['test'], 'test.pdf', { type: 'application/pdf' });
      Object.defineProperty(file, 'size', { value: 1024 * 1024 });
      const result = validateImageFile(file);
      expect(result.valid).toBe(false);
      expect(result.error).toContain('Formato no soportado');
    });

    it('rechaza archivo muy grande (>5MB)', () => {
      const file = new File(['test'], 'test.jpg', { type: 'image/jpeg' });
      Object.defineProperty(file, 'size', { value: 10 * 1024 * 1024 }); // 10MB > 5MB
      const result = validateImageFile(file);
      expect(result.valid).toBe(false);
      expect(result.error).toContain('5 MB');
    });
  });
});
