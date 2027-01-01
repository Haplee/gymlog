import type { ButtonHTMLAttributes, ReactNode } from 'react';
import { isValidElement, memo } from 'react';
import { Button as AstryxButton } from '@astryxdesign/core/Button';

type Variant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'icon';
type Size = 'sm' | 'md' | 'lg';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant;
  size?: Size;
  loading?: boolean;
  children?: ReactNode;
}

const astryxVariantMap: Record<Variant, 'primary' | 'secondary' | 'ghost' | 'destructive'> = {
  primary: 'primary',
  secondary: 'secondary',
  ghost: 'ghost',
  danger: 'destructive',
  icon: 'ghost',
};

const variantStyles: Record<Variant, string> = {
  primary: 'bg-accent text-accent-fg font-semibold shadow-btn-accent active:scale-[0.97]',
  secondary: 'bg-surface-2 text-fg active:scale-[0.97]',
  ghost: 'bg-transparent text-fg-muted hover:bg-hover',
  danger: 'bg-error text-accent-fg active:scale-[0.97]',
  icon: 'bg-transparent text-fg-subtle hover:bg-hover aspect-square',
};

const sizeStyles: Record<Size, string> = {
  sm: 'h-9 px-4 text-sm rounded-pill',
  md: 'h-11 px-6 text-base rounded-pill',
  lg: 'h-12 px-7 text-base rounded-pill',
};

function getNodeText(node: ReactNode): string {
  if (typeof node === 'string' || typeof node === 'number') return String(node);
  if (Array.isArray(node)) {
    return node.map(getNodeText).filter(Boolean).join(' ');
  }
  if (isValidElement<{ children?: ReactNode; alt?: string; 'aria-label'?: string }>(node)) {
    const childText = getNodeText(node.props.children);
    if (childText) return childText;
    if (typeof node.props.alt === 'string' && node.props.alt) return node.props.alt;
    if (typeof node.props['aria-label'] === 'string' && node.props['aria-label']) {
      return node.props['aria-label'];
    }
  }
  return '';
}

/**
 * Astryx usa `label` como nombre accesible cuando children es un nodo React.
 * Para children compuestos extraemos su texto visible en vez de inventar
 * «Action»; si no hay texto, dejamos el nombre vacío en lugar de falsearlo.
 */
function resolveButtonLabel(children: ReactNode, ariaLabel: string | undefined): string {
  if (ariaLabel !== undefined) return ariaLabel;
  if (typeof children === 'string' || typeof children === 'number') return String(children);
  if (children != null) {
    return getNodeText(children).replace(/\s+/g, ' ').trim();
  }
  return 'Action';
}

const ButtonComponent = ({
  variant = 'primary',
  size = 'md',
  loading = false,
  disabled,
  children,
  className = '',
  type = 'button',
  'aria-label': ariaLabel,
  ...props
}: ButtonProps) => {
  const isDisabled = disabled || loading;
  const label = resolveButtonLabel(children, ariaLabel);

  return (
    <AstryxButton
      type={type}
      label={label}
      variant={astryxVariantMap[variant]}
      size={size}
      isLoading={loading}
      isDisabled={isDisabled}
      isIconOnly={variant === 'icon'}
      className={[
        'inline-flex items-center justify-center gap-2 cursor-pointer font-medium',
        'transition-all duration-100',
        'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent focus-visible:ring-offset-2 focus-visible:ring-offset-canvas',
        'disabled:opacity-50 disabled:cursor-not-allowed disabled:pointer-events-none',
        variantStyles[variant],
        sizeStyles[size],
        className,
      ].join(' ')}
      {...props}
    >
      {children}
    </AstryxButton>
  );
};

export const Button = memo(ButtonComponent);
