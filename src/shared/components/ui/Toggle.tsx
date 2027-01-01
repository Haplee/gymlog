import { memo } from 'react';
import { Switch } from '@astryxdesign/core/Switch';

interface ToggleProps {
  checked: boolean;
  onChange: (checked: boolean) => void;
  disabled?: boolean;
  /** Etiqueta accesible cuando no hay label visible asociado */
  ariaLabel?: string;
}

/**
 * Switch migrado a @astryxdesign/core/Switch manteniendo el contrato ToggleProps.
 */
const ToggleComponent = ({ checked, onChange, disabled = false, ariaLabel }: ToggleProps) => (
  <Switch
    label={ariaLabel ?? 'Toggle'}
    isLabelHidden
    value={checked}
    onChange={(next) => onChange(next)}
    isDisabled={disabled}
    size="md"
  />
);

export const Toggle = memo(ToggleComponent);
