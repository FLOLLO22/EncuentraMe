import { describe, expect, it } from 'vitest';
import { containsContactData, validatePost } from './validation';

const base = { type: 'LOST', title: 'Perdí mi cartera', description: 'Cartera café con credencial', categoryId: 1, zoneId: 1, incidentDate: '2026-11-20' };

describe('validatePost', () => {
  it('acepta una publicación válida', () => {
    expect(validatePost(base, '2026-11-24')).toEqual({});
  });
  it('rechaza fecha futura y título corto', () => {
    const e = validatePost({ ...base, title: 'abc', incidentDate: '2026-12-01' }, '2026-11-24');
    expect(e.title).toBeDefined();
    expect(e.incidentDate).toBeDefined();
  });
  it('advierte sobre datos de contacto en la descripción pública', () => {
    const e = validatePost({ ...base, description: 'Llámame al 777 123 4567 por favor' }, '2026-11-24');
    expect(e.description).toMatch(/teléfonos/);
  });
});

describe('containsContactData', () => {
  it('detecta correos y teléfonos', () => {
    expect(containsContactData('escríbeme a ana@mail.com')).toBe(true);
    expect(containsContactData('tel 7771234567')).toBe(true);
    expect(containsContactData('mochila azul con 2 bolsas')).toBe(false);
  });
});
