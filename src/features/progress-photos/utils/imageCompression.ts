/**
 * Utilidades de compresión y redimensionado de imágenes en cliente.
 *
 * Máximo 1440px de lado mayor, JPEG calidad 0.82.
 * Optimizado para minimizar consumo de datos y almacenamiento.
 * Rechaza HEIC/HEIF en web (no decodificables por Canvas API).
 */

export interface CompressedImage {
  file: File;
  width: number;
  height: number;
  originalSize: number;
  compressedSize: number;
  mimeType: string;
}

export interface CompressionOptions {
  maxDimension: number; // lado mayor máximo en px
  quality: number; // calidad JPEG 0-1
  outputMimeType: string; // 'image/jpeg' | 'image/webp'
}

/**
 * Extensiones permitidas para el nombre de archivo final.
 */
function extensionFromMimeType(mimeType: string): string {
  switch (mimeType) {
    case 'image/jpeg':
      return 'jpg';
    case 'image/png':
      return 'png';
    case 'image/webp':
      return 'webp';
    default:
      return 'jpg';
  }
}

/**
 * Detecta si el archivo es HEIC/HEIF (no soportado por Canvas en web).
 */
function isHeicFile(file: File): boolean {
  return file.type === 'image/heic' || file.type === 'image/heif';
}

/**
 * Comprime y redimensiona una imagen en el cliente usando Canvas API.
 * Devuelve un File comprimido listo para subir.
 * Lanza error si el archivo es HEIC/HEIF (no decodificable en web).
 */
export async function compressImage(
  file: File,
  options: Partial<CompressionOptions> = {},
): Promise<CompressedImage> {
  const opts: CompressionOptions = {
    maxDimension: options.maxDimension ?? 1440,
    quality: options.quality ?? 0.82,
    outputMimeType: options.outputMimeType ?? 'image/jpeg',
  };

  // Validar que es una imagen
  if (!file.type.startsWith('image/')) {
    throw new Error('El archivo no es una imagen válida');
  }

  // Rechazar HEIC/HEIF en web: Canvas API no los decodifica
  if (isHeicFile(file)) {
    throw new Error('Formato HEIC/HEIF no soportado en web. Convierte a JPEG/PNG antes de subir.');
  }

  // Leer la imagen
  const img = await loadImage(file);
  const originalSize = file.size;

  // Calcular nuevas dimensiones manteniendo aspect ratio
  const { width, height } = calculateDimensions(img.width, img.height, opts.maxDimension);

  // Dibujar en canvas y exportar
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;

  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('No se pudo obtener contexto 2D del canvas');

  // Calidad de imagen suave
  ctx.imageSmoothingEnabled = true;
  ctx.imageSmoothingQuality = 'high';
  ctx.drawImage(img, 0, 0, width, height);

  // Convertir a blob
  const blob = await new Promise<Blob | null>((resolve) => {
    canvas.toBlob(resolve, opts.outputMimeType, opts.quality);
  });

  if (!blob) throw new Error('Error al comprimir la imagen');

  // Crear File a partir del blob con extensión correcta
  const ext = extensionFromMimeType(opts.outputMimeType);
  const compressedFile = new File([blob], file.name.replace(/\.[^.]+$/, `.${ext}`), {
    type: opts.outputMimeType,
    lastModified: Date.now(),
  });

  return {
    file: compressedFile,
    width,
    height,
    originalSize,
    compressedSize: compressedFile.size,
    mimeType: opts.outputMimeType,
  };
}

/**
 * Carga una imagen en un elemento HTMLImageElement desde un File.
 */
function loadImage(file: File): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('No se pudo cargar la imagen'));
    img.src = URL.createObjectURL(file);
  });
}

/**
 * Calcula las nuevas dimensiones manteniendo el aspect ratio,
 * limitando el lado mayor a maxDimension.
 */
export function calculateDimensions(
  originalWidth: number,
  originalHeight: number,
  maxDimension: number,
): { width: number; height: number } {
  if (originalWidth <= maxDimension && originalHeight <= maxDimension) {
    return { width: originalWidth, height: originalHeight };
  }

  const ratio = originalWidth / originalHeight;

  if (originalWidth > originalHeight) {
    // Landscape: ancho es el lado mayor
    return {
      width: maxDimension,
      height: Math.round(maxDimension / ratio),
    };
  } else {
    // Portrait: alto es el lado mayor
    return {
      width: Math.round(maxDimension * ratio),
      height: maxDimension,
    };
  }
}

/**
 * Formatea bytes a string legible (KB, MB).
 */
export function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

/**
 * Genera la ruta de storage para una foto de progreso.
 * Estructura: <user_id>/<month_key>/<pose>-<timestamp>.<ext>
 * Ejemplo: abc123.../2026-11/front-1704067200000.jpg
 * Incluye timestamp para permitir múltiples fotos de la misma pose en el mismo mes.
 */
export function generateStoragePath(
  userId: string,
  monthKey: string,
  pose: string,
  extension = 'jpg',
): string {
  const timestamp = Date.now();
  return `${userId}/${monthKey}/${pose}-${timestamp}.${extension}`;
}

/**
 * Genera la ruta de storage con extensión basada en mimeType de salida.
 */
export function generateStoragePathFromMimeType(
  userId: string,
  monthKey: string,
  pose: string,
  outputMimeType: string,
): string {
  const ext = extensionFromMimeType(outputMimeType);
  return generateStoragePath(userId, monthKey, pose, ext);
}

/**
 * Obtiene la clave de mes actual en formato YYYY-MM (zona horaria local).
 */
export function getCurrentMonthKey(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  return `${year}-${month}`;
}

/**
 * Convierte una clave de mes YYYY-MM a nombre legible (ej. "Noviembre 2026").
 * Usa locale del parámetro (por defecto español).
 */
export function formatMonthKey(monthKey: string, locale = 'es'): string {
  const [year, month] = monthKey.split('-').map(Number);
  const date = new Date(year, month - 1, 1);
  return date.toLocaleDateString(locale, { month: 'long', year: 'numeric' });
}

/**
 * Valida que un archivo es una imagen válida y dentro de límites.
 * Límite: 5MB (coincide con bucket Supabase).
 * Rechaza HEIC/HEIF en web con mensaje específico.
 */
export function validateImageFile(file: File): { valid: boolean; error?: string } {
  const validTypes = ['image/jpeg', 'image/png', 'image/webp'];
  const maxSize = 5 * 1024 * 1024; // 5MB - coincide con bucket Supabase

  // Mensaje específico para HEIC/HEIF
  if (file.type === 'image/heic' || file.type === 'image/heif') {
    return {
      valid: false,
      error: 'Formato HEIC/HEIF no soportado en web. Convierte a JPEG, PNG o WebP (máx. 5 MB).',
    };
  }

  if (!validTypes.includes(file.type)) {
    return { valid: false, error: 'Formato no soportado. Usa JPEG, PNG o WebP (máx. 5 MB).' };
  }

  if (file.size > maxSize) {
    return { valid: false, error: 'La imagen supera 5 MB. Elige una foto más ligera.' };
  }

  return { valid: true };
}
