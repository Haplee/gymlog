// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { Input } from '../Input';

afterEach(cleanup);

describe('Input (rama Astryx TextInput)', () => {
  it('reenvía name, id, required, autoCapitalize, spellCheck y onBlur al input real', () => {
    const onBlur = vi.fn();
    render(
      <Input
        label="Correo"
        id="correo"
        name="correo"
        value="hola@example.com"
        onChange={() => {}}
        required
        maxLength={40}
        minLength={3}
        pattern=".+@.+"
        autoCapitalize="none"
        spellCheck={false}
        onBlur={onBlur}
        data-testid="correo-input"
      />,
    );

    const input = screen.getByRole('textbox', { name: 'Correo' });
    expect(input).toHaveAttribute('id', 'correo');
    expect(input).toHaveAttribute('name', 'correo');
    expect(input).toBeRequired();
    expect(input).toHaveAttribute('maxlength', '40');
    expect(input).toHaveAttribute('minlength', '3');
    expect(input).toHaveAttribute('pattern', '.+@.+');
    expect(input).toHaveAttribute('autocapitalize', 'none');
    expect(input).toHaveAttribute('spellcheck', 'false');
    expect(input).toHaveAttribute('data-testid', 'correo-input');

    fireEvent.blur(input);
    expect(onBlur).toHaveBeenCalledTimes(1);
  });

  it('reenvía autoFocus y atributos ARIA al input real', () => {
    render(
      <Input
        label="Contraseña"
        value="secreta"
        onChange={() => {}}
        type="password"
        autoFocus
        aria-describedby="ayuda"
        aria-label="Contraseña de la cuenta"
      />,
    );

    const input = screen.getByLabelText('Contraseña de la cuenta');
    expect(input).toHaveFocus();
    expect(input).toHaveAttribute('aria-describedby', 'ayuda');
  });
});
