import { describe, it, expect } from 'vitest';
import { resolveDateLocale } from '../dateLocale';
import { enUS, es } from 'date-fns/locale';

describe('resolveDateLocale', () => {
  it('resuelve inglés con y sin región', () => {
    expect(resolveDateLocale('en')).toBe(enUS);
    expect(resolveDateLocale('en-US')).toBe(enUS);
    expect(resolveDateLocale('EN-gb')).toBe(enUS);
  });

  it('resuelve español con y sin región', () => {
    expect(resolveDateLocale('es')).toBe(es);
    expect(resolveDateLocale('es-ES')).toBe(es);
  });

  it('cae a español para idiomas no soportados o valores vacíos', () => {
    expect(resolveDateLocale('fr')).toBe(es);
    expect(resolveDateLocale('')).toBe(es);
    expect(resolveDateLocale(undefined)).toBe(es);
    expect(resolveDateLocale(null)).toBe(es);
  });
});
