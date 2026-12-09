import { useTranslation } from 'react-i18next';

interface BilboBadgeProps {
  /** Tamaño del badge */
  size?: 'sm' | 'md' | 'lg';
  /** Si mostrar el texto "Bilbo" o solo icono */
  showLabel?: boolean;
  /** Clases adicionales */
  className?: string;
  /** Si es un récord Bilbo */
  isRecord?: boolean;
}

/**
 * Badge visual distintivo para Serie Bilbo.
 * Usa tokens semánticos: --color-interactive-primary, --color-interactive-primary-fg
 */
export function BilboBadge({
  size = 'md',
  showLabel = true,
  className,
  isRecord = false,
}: BilboBadgeProps) {
  const { t } = useTranslation();
  const label = t('bilbo.badge_label');
  const recordLabel = t('bilbo.record_badge');

  const sizeClasses = {
    sm: 'px-1.5 py-0.5 text-[10px]',
    md: 'px-2 py-1 text-xs',
    lg: 'px-3 py-1.5 text-sm',
  };

  const baseClasses = [
    'inline-flex items-center gap-1 rounded-full font-medium',
    'bg-primary/15 text-primary border border-primary/30',
    'dark:bg-primary/20 dark:text-primary dark:border-primary/40',
    sizeClasses[size],
    isRecord && 'ring-2 ring-offset-2 ring-amber-500/50 dark:ring-amber-400/50',
    className,
  ]
    .filter(Boolean)
    .join(' ');

  return (
    <span className={baseClasses} aria-label={isRecord ? recordLabel : label}>
      <span aria-hidden="true" className="relative">
        ⚡
        {isRecord && (
          <span className="absolute -top-0.5 -right-0.5 w-3 h-3" aria-hidden="true">
            <svg viewBox="0 0 12 12" fill="none" className="w-full h-full">
              <circle cx="6" cy="6" r="5.5" stroke="currentColor" strokeWidth="1.5" />
              <path
                d="M6 2v8M2 6h8"
                stroke="currentColor"
                strokeWidth="1.5"
                strokeLinecap="round"
              />
            </svg>
          </span>
        )}
      </span>
      {showLabel && <span className="font-medium">{isRecord ? recordLabel : label}</span>}
    </span>
  );
}

/** Badge compacto solo icono (para listas densas) */
export function BilboIconBadge({
  isRecord = false,
  className,
}: {
  isRecord?: boolean;
  className?: string;
}) {
  return <BilboBadge size="sm" showLabel={false} isRecord={isRecord} className={className} />;
}
