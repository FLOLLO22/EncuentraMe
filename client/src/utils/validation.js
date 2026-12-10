export const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/;
export const EMAIL_RULE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

// Patrones que suelen indicar datos de contacto; se advierte al usuario antes de publicarlos.
const PHONE = /(\+?\d[\d\s-]{8,}\d)/;
const EMAIL_IN_TEXT = /[^\s@]+@[^\s@]+\.[^\s@]+/;

export function containsContactData(text) {
  return PHONE.test(text || '') || EMAIL_IN_TEXT.test(text || '');
}

export function validatePost(p, today) {
  const e = {};
  if (!p.type) e.type = 'Indica si perdiste o encontraste el objeto';
  const title = (p.title || '').trim();
  if (title.length < 5 || title.length > 120) e.title = 'Entre 5 y 120 caracteres';
  const desc = (p.description || '').trim();
  if (desc.length < 10 || desc.length > 2000) e.description = 'Entre 10 y 2000 caracteres';
  else if (containsContactData(desc)) e.description = 'No incluyas teléfonos ni correos en la descripción pública';
  if ((p.privateDetails || '').length > 1000) e.privateDetails = 'Máximo 1000 caracteres';
  if (!p.categoryId) e.categoryId = 'Selecciona una categoría';
  if (!p.zoneId) e.zoneId = 'Selecciona una zona';
  if (!p.incidentDate) e.incidentDate = 'Indica la fecha aproximada';
  else if (p.incidentDate > today) e.incidentDate = 'La fecha no puede ser futura';
  return e;
}
