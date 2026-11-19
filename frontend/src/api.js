// Small fetch wrapper: adds the sign-in token, turns error responses into exceptions.

const TOKEN_KEY = 'lendloop.token';

export const token = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (value) => localStorage.setItem(TOKEN_KEY, value),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

export class ApiError extends Error {
  constructor(message, status, fields) {
    super(message);
    this.status = status;
    this.fields = fields || {};
  }
}

/**
 * Calls the API. `body` is sent as JSON, `form` (FormData) as multipart.
 * Returns parsed JSON, a Blob for files, or null for "204 No Content".
 */
export async function api(path, { method = 'GET', body, form } = {}) {
  const headers = {};
  const current = token.get();
  if (current) headers.Authorization = `Bearer ${current}`;
  let payload;
  if (form) {
    payload = form;
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  let res;
  try {
    res = await fetch(path, { method, headers, body: payload });
  } catch {
    throw new ApiError('Cannot reach the LendLoop server. Check your connection.', 0);
  }
  if (res.status === 401 && current) {
    token.clear();
    window.dispatchEvent(new Event('lendloop:signed-out'));
  }
  if (!res.ok) {
    let data = {};
    try { data = await res.json(); } catch { /* not JSON */ }
    throw new ApiError(data.message || 'Something went wrong. Please try again.', res.status, data.fields);
  }
  if (res.status === 204) return null;
  const type = res.headers.get('content-type') || '';
  return type.includes('application/json') ? res.json() : res.blob();
}

export const get = (path) => api(path);
export const post = (path, body) => api(path, { method: 'POST', body });
export const put = (path, body) => api(path, { method: 'PUT', body });
export const del = (path) => api(path, { method: 'DELETE' });

/** Multipart body with one JSON part plus files, as the listing and complaint endpoints expect. */
export function multipart(jsonName, json, files = {}) {
  const form = new FormData();
  form.append(jsonName, new Blob([JSON.stringify(json)], { type: 'application/json' }));
  Object.entries(files).forEach(([name, value]) => {
    (Array.isArray(value) ? value : [value]).filter(Boolean).forEach((file) => form.append(name, file));
  });
  return form;
}

/** Loads a protected image (needs the token) and returns an object URL for an <img>. */
export async function protectedImage(path) {
  const blob = await api(path);
  return URL.createObjectURL(blob);
}

/** Builds a query string, skipping empty values. */
export function query(params) {
  const q = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '' && v !== false) q.set(k, v);
  });
  const s = q.toString();
  return s ? `?${s}` : '';
}
