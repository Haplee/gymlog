import { forwardRef, type InputHTMLAttributes, type ReactNode } from 'react';
import { TextInput } from '@astryxdesign/core/TextInput';

interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  label?: string;
  helperText?: string;
  error?: string;
  iconLeft?: ReactNode;
  iconRight?: ReactNode;
  /** 'boxed' (defecto): caja con borde. 'underline': solo border-b estilo Stitch (search, formularios inline). */
  variant?: 'boxed' | 'underline';
}

type AstryxAutoCapitalize = 'off' | 'none' | 'on' | 'sentences' | 'words' | 'characters';

const AUTO_CAPITALIZE_VALUES: readonly AstryxAutoCapitalize[] = [
  'off',
  'none',
  'on',
  'sentences',
  'words',
  'characters',
];

function normalizeAutoCapitalize(value: string | undefined): AstryxAutoCapitalize | undefined {
  return value && (AUTO_CAPITALIZE_VALUES as readonly string[]).includes(value)
    ? (value as AstryxAutoCapitalize)
    : undefined;
}

function normalizeSpellCheck(value: InputHTMLAttributes<HTMLInputElement>['spellCheck']) {
  if (typeof value === 'boolean') return value;
  if (value === 'true') return true;
  if (value === 'false') return false;
  return undefined;
}

export const Input = forwardRef<HTMLInputElement, InputProps>(function Input(
  {
    label,
    helperText,
    error,
    iconLeft,
    iconRight,
    id,
    className = '',
    variant = 'boxed',
    value,
    onChange,
    type = 'text',
    disabled = false,
    readOnly = false,
    placeholder,
    autoComplete,
    inputMode,
    onKeyDown,
    name,
    autoFocus,
    spellCheck,
    autoCapitalize,
    size,
    ...props
  },
  ref,
) {
  const inputId = id ?? label?.toLowerCase().replace(/\s+/g, '-');
  const hasError = Boolean(error);

  if (
    typeof value === 'string' &&
    variant === 'boxed' &&
    !iconRight &&
    (type === 'text' ||
      type === 'password' ||
      type === 'email' ||
      type === 'search' ||
      type === 'tel' ||
      type === 'url')
  ) {
    const astryxType = type as 'text' | 'password' | 'email' | 'search' | 'tel' | 'url';
    return (
      <TextInput
        ref={ref}
        id={inputId}
        htmlName={name}
        type={astryxType}
        label={label ?? placeholder ?? 'Input'}
        isLabelHidden={!label}
        value={value}
        onChange={(_, e) => onChange?.(e)}
        description={helperText}
        status={error ? { type: 'error', message: error } : undefined}
        startIcon={iconLeft}
        isDisabled={disabled}
        isReadOnly={readOnly}
        placeholder={placeholder}
        autoComplete={autoComplete}
        inputMode={inputMode}
        autoCapitalize={normalizeAutoCapitalize(autoCapitalize)}
        hasSpellCheck={normalizeSpellCheck(spellCheck)}
        hasAutoFocus={Boolean(autoFocus)}
        onKeyDown={onKeyDown}
        controlClassName={className}
        {...props}
      />
    );
  }

  return (
    <div className="relative flex flex-col gap-1.5">
      {label && (
        <label
          htmlFor={inputId}
          className="text-xs font-medium"
          style={{ color: hasError ? 'var(--error)' : 'var(--text-secondary)' }}
        >
          {label}
        </label>
      )}

      <div className="relative flex items-center">
        {iconLeft && (
          <span className="absolute left-3.5 text-fg-subtle pointer-events-none">{iconLeft}</span>
        )}

        <input
          ref={ref}
          id={inputId}
          name={name}
          type={type}
          value={value}
          onChange={onChange}
          disabled={disabled}
          readOnly={readOnly}
          placeholder={placeholder}
          autoComplete={autoComplete}
          inputMode={inputMode}
          autoFocus={autoFocus}
          spellCheck={spellCheck}
          autoCapitalize={autoCapitalize}
          size={size}
          onKeyDown={onKeyDown}
          aria-describedby={
            error ? `${inputId}-error` : helperText ? `${inputId}-helper` : undefined
          }
          aria-invalid={hasError}
          className={[
            'w-full text-fg placeholder:text-fg-subtle',
            // `line-interactive` y no `line-strong`: el borde de un campo es el
            // límite de un componente de interfaz y WCAG 1.4.11 le exige 3:1.
            variant === 'underline'
              ? 'bg-transparent border-0 border-b border-line-interactive rounded-none px-1 py-3 text-base'
              : 'bg-surface-2 border border-line-interactive rounded-pill px-5 py-3.5 text-base',
            'transition-all duration-150',
            'focus:outline-none focus:border-accent',
            'disabled:opacity-50 disabled:cursor-not-allowed',
            iconLeft ? 'pl-10' : '',
            iconRight ? 'pr-10' : '',
            hasError ? 'border-error' : '',
            className,
          ].join(' ')}
          {...props}
        />

        {iconRight && <span className="absolute right-3.5 text-fg-subtle">{iconRight}</span>}
      </div>

      {error && (
        <p id={`${inputId}-error`} role="alert" className="text-xs text-error">
          {error}
        </p>
      )}
      {helperText && !error && (
        <p id={`${inputId}-helper`} className="text-xs text-fg-subtle">
          {helperText}
        </p>
      )}
    </div>
  );
});
