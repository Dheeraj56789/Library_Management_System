/**
 * LibraSphere API Client with CSRF & Session Cookie Support
 */
const Api = (() => {
  function getCookie(name) {
    const match = document.cookie.match(new RegExp('(?:^|; )' + name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '=([^;]*)'));
    return match ? decodeURIComponent(match[1]) : null;
  }

  async function ensureCsrfToken() {
    let token = getCookie('XSRF-TOKEN');
    if (!token) {
      await fetch('/api/v1/auth/csrf', { credentials: 'same-origin' });
      token = getCookie('XSRF-TOKEN');
    }
    return token;
  }

  async function request(url, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const headers = new Headers(options.headers || {});
    headers.set('Accept', 'application/json');

    const isFormData = options.body instanceof FormData;
    if (!isFormData && options.body && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }

    if (['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) {
      const csrf = await ensureCsrfToken();
      if (csrf) {
        headers.set('X-XSRF-TOKEN', csrf);
      }
    }

    const res = await fetch(url, {
      ...options,
      method,
      headers,
      credentials: 'same-origin'
    });

    if (res.status === 401 && !options.skipAuthRedirect) {
      const onPublic = ['/', '/index.html', '/login.html', '/register.html', '/catalog.html', '/book-details.html']
        .includes(window.location.pathname);
      if (!onPublic) {
        window.location.href = '/login.html?expired=true';
      }
    }

    if (res.status === 204) {
      return null;
    }

    const contentType = res.headers.get('Content-Type') || '';
    const data = contentType.includes('application/json') ? await res.json() : await res.text();

    if (!res.ok) {
      const msg = (data && data.message) ? data.message : `Request failed (${res.status})`;
      const err = new Error(msg);
      err.status = res.status;
      err.payload = data;
      throw err;
    }

    return data;
  }

  return {
    get: (url, opts) => request(url, { ...opts, method: 'GET' }),
    post: (url, body, opts) => request(url, { ...opts, method: 'POST', body: body instanceof FormData ? body : JSON.stringify(body) }),
    put: (url, body, opts) => request(url, { ...opts, method: 'PUT', body: JSON.stringify(body) }),
    patch: (url, body, opts) => request(url, { ...opts, method: 'PATCH', body: JSON.stringify(body) }),
    del: (url, opts) => request(url, { ...opts, method: 'DELETE' }),
    ensureCsrfToken
  };
})();
