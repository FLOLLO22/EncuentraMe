// Cliente HTTP: token de acceso solo en memoria; el refresh viaja en cookie HttpOnly (no accesible desde JS).
let accessToken = null;
let refreshPromise = null;
let onSessionExpired = () => {};

export class ApiError extends Error {
  constructor(message, status, fields) {
    super(message);
    this.status = status;
    this.fields = fields || null;
  }
}

export function setAccessToken(token) {
  accessToken = token;
}

export function setSessionExpiredHandler(fn) {
  onSessionExpired = fn;
}

async function parse(res) {
  const text = await res.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

export async function refreshSession() {
  if (!refreshPromise) {
    refreshPromise = fetch('/api/auth/refresh', { method: 'POST', credentials: 'same-origin' })
      .then(async (res) => {
        const body = await parse(res);
        if (!res.ok || !body?.data) throw new ApiError('Sesión expirada', res.status);
        accessToken = body.data.accessToken;
        return body.data;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }
  return refreshPromise;
}

export async function request(path, { method = 'GET', body, params, retry = true } = {}) {
  const url = new URL('/api' + path, window.location.origin);
  if (params) {
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, v);
    });
  }
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;

  let res;
  try {
    res = await fetch(url, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      credentials: 'same-origin',
    });
  } catch {
    throw new ApiError('No se pudo conectar con el servidor. Revisa tu conexión.', 0);
  }

  if (res.status === 401 && retry && !path.startsWith('/auth/')) {
    try {
      await refreshSession();
      return request(path, { method, body, params, retry: false });
    } catch {
      accessToken = null;
      onSessionExpired();
      throw new ApiError('Tu sesión expiró. Inicia sesión de nuevo.', 401);
    }
  }

  const payload = await parse(res);
  if (!res.ok || payload?.error) {
    const fields = payload?.data && typeof payload.data === 'object' && !Array.isArray(payload.data) ? payload.data : null;
    throw new ApiError(payload?.message || 'Ocurrió un error inesperado', res.status, fields);
  }
  return payload?.data;
}

/** Sube un archivo (multipart). No se fija Content-Type para que el navegador agregue el boundary. */
export async function upload(path, file, retry = true) {
  const form = new FormData();
  form.append('file', file);
  const headers = { Accept: 'application/json' };
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  let res;
  try {
    res = await fetch('/api' + path, { method: 'POST', headers, body: form, credentials: 'same-origin' });
  } catch {
    throw new ApiError('No se pudo conectar con el servidor.', 0);
  }
  if (res.status === 401 && retry) {
    await refreshSession();
    return upload(path, file, false);
  }
  const payload = await parse(res);
  if (!res.ok || payload?.error) throw new ApiError(payload?.message || 'No se pudo subir la imagen', res.status);
  return payload?.data;
}

/** Descarga protegida (p. ej. imágenes): devuelve un Blob usando el token de acceso. */
export async function fetchBlob(path, retry = true) {
  const headers = {};
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  const res = await fetch('/api' + path, { headers, credentials: 'same-origin' });
  if (res.status === 401 && retry) {
    await refreshSession();
    return fetchBlob(path, false);
  }
  if (!res.ok) throw new ApiError('No se pudo cargar el archivo', res.status);
  return res.blob();
}

export const api = {
  get: (path, params) => request(path, { params }),
  post: (path, body) => request(path, { method: 'POST', body: body ?? {} }),
  put: (path, body) => request(path, { method: 'PUT', body }),
  patch: (path, body) => request(path, { method: 'PATCH', body }),
  del: (path) => request(path, { method: 'DELETE' }),
};
