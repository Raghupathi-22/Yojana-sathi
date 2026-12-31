// Small fetch wrapper shared by the citizen site and the admin panel.
const Api = (() => {
  const base = () => (window.YS_CONFIG && window.YS_CONFIG.apiBase) || '';

  async function request(method, path, body, auth) {
    const headers = { 'X-Client': 'web' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (auth) headers['Authorization'] = 'Basic ' + auth;
    let response;
    try {
      response = await fetch(base() + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (e) {
      throw { status: 0, message: 'Cannot reach the server. Please check your internet connection or try again later.' };
    }
    const text = await response.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch (_) {
      throw {status: response.status, message: response.ok ? "Unexpected server response" : "Service returned HTTP "+response.status};
    }
    if (!response.ok) {
      const fields = data && data.fields ? Object.entries(data.fields).map(([k, v]) => `${k}: ${v}`).join('; ') : '';
      throw { status: response.status, message: (data && data.error ? data.error : 'Request failed') + (fields ? ` (${fields})` : ''), data };
    }
    return data;
  }

  return {
    get: (path, auth) => request('GET', path, undefined, auth),
    post: (path, body, auth) => request('POST', path, body, auth),
    put: (path, body, auth) => request('PUT', path, body, auth),
    patch: (path, body, auth) => request('PATCH', path, body, auth),
  };
})();

// Escapes text before inserting it into HTML (scheme data comes from admins and must never run as code).
function esc(value) {
  return String(value === null || value === undefined ? '' : value)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

function safeUrl(url) {
  return /^https?:\/\//i.test(url || '') ? url : '#';
}

function rupees(amount) {
  if (amount === null || amount === undefined) return '';
  return 'Rs ' + Number(amount).toLocaleString('en-IN');
}

function pretty(value) {
  return String(value || '').toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, c => c.toUpperCase());
}
