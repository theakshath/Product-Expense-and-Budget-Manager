let API_BASE = 'http://127.0.0.1:18080/api';

export async function initApiBase() {
  if (window.electronAPI && window.electronAPI.getApiBase) {
    API_BASE = await window.electronAPI.getApiBase();
  }
}

export async function apiFetch(path, options = {}) {
  const res = await fetch(`${API_BASE}${path}`, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options
  });
  if (res.status === 204) return null;
  const contentType = res.headers.get('content-type') || '';
  if (!res.ok) {
    let errMsg = `HTTP ${res.status}`;
    if (contentType.includes('application/json')) {
      const errJson = await res.json();
      errMsg = errJson.error || errMsg;
    }
    throw new Error(errMsg);
  }
  if (contentType.includes('application/json')) {
    return res.json();
  }
  return res;
}

export async function downloadEndpoint(path, filename) {
  const res = await fetch(`${API_BASE}${path}`);
  if (!res.ok) throw new Error(`Export failed (HTTP ${res.status})`);
  const buf = await res.arrayBuffer();
  if (window.electronAPI && window.electronAPI.saveBinaryFile) {
    const bytes = new Uint8Array(buf);
    let binary = '';
    for (let i = 0; i < bytes.byteLength; i++) {
      binary += String.fromCharCode(bytes[i]);
    }
    return window.electronAPI.saveBinaryFile(filename, btoa(binary));
  }
  return null;
}
