// hal-client.js — fetch HAL representations with the memory-only bearer.

export function createHalClient({ getToken }) {
  async function request(href, init = {}) {
    const token = getToken();
    const headers = { ...(init.headers ?? {}) };
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    const response = await fetch(href, { ...init, headers });
    if (!response.ok) {
      throw new Error(`HAL request failed (${response.status})`);
    }
    return response.json();
  }

  return {
    // fetchRoot — GET the namespace root (one-level: only immediate children).
    async fetchRoot() {
      const root = await request('/api/v1/groups');
      return { ...root, href: '/api/v1/groups' };
    },
    async fetchHref(href) {
      return request(href);
    },
  };
}
