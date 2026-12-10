const dateTime = new Intl.DateTimeFormat('es-MX', { dateStyle: 'medium', timeStyle: 'short' });
const date = new Intl.DateTimeFormat('es-MX', { dateStyle: 'medium' });

export const formatDateTime = (v) => (v ? dateTime.format(new Date(v)) : '');
export const formatDate = (v) => (v ? date.format(new Date(`${v}T00:00:00`)) : '');

export function isoDate(d = new Date()) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export const TYPE_LABELS = { LOST: 'Perdido', FOUND: 'Encontrado' };
export const TYPE_TONES = { LOST: 'danger', FOUND: 'success' };

export const POST_STATUS = {
  PUBLISHED: { label: 'Publicado', tone: 'primary' },
  IN_REVIEW: { label: 'Con solicitud en revisión', tone: 'warning' },
  RESOLVED: { label: 'Devuelto', tone: 'success' },
  CLOSED: { label: 'Cerrado', tone: 'secondary' },
  REMOVED: { label: 'Retirado por moderación', tone: 'dark' },
};

export const CLAIM_STATUS = {
  PENDING: { label: 'Pendiente', tone: 'warning' },
  ACCEPTED: { label: 'Aceptada', tone: 'primary' },
  REJECTED: { label: 'Rechazada', tone: 'secondary' },
  WITHDRAWN: { label: 'Retirada', tone: 'secondary' },
  CANCELLED: { label: 'Cancelada', tone: 'secondary' },
  COMPLETED: { label: 'Entregado', tone: 'success' },
};

export const REPORT_REASONS = {
  SPAM: 'Spam o publicidad',
  INAPPROPRIATE: 'Contenido inapropiado',
  FRAUD: 'Posible fraude',
  PERSONAL_DATA: 'Expone datos personales',
  OTHER: 'Otro',
};

export const ROLE_LABELS = { USER: 'Usuario', MODERATOR: 'Moderador', ADMIN: 'Administrador' };
export const USER_STATUS = { PENDING: 'Sin verificar', ACTIVE: 'Activo', SUSPENDED: 'Suspendido' };
