async function request(path, options = {}) {
  const response = await fetch('/api/' + path, {
    cache: 'no-store', signal: AbortSignal.timeout(15000), ...options
  });
  if (response.status === 401) location.assign('/vendor');
  if (!response.ok) throw new Error(response.status === 409
    ? 'The menu or order changed. Check availability and try again.'
    : 'Request failed. Please refresh and try again.');
  return response.headers.get('content-type')?.includes('application/json')
    ? response.json() : null;
}

export async function post(path, body) {
  const {token} = await request('csrf');
  return request(path, {
    method: 'POST',
    headers: {'Content-Type': 'application/json', 'X-CSRF-TOKEN': token},
    body: JSON.stringify(body)
  });
}

export function subscribe(path, apply) {
  const banner = document.getElementById('connBanner');
  let running = false, pending = false, last = '', delay = 1000;
  async function refresh() {
    if (running) { pending = true; return; }
    running = true;
    try {
      const data = await request(path);
      const version = JSON.stringify(data);
      if (last !== version) {
        apply(data);
        last = version;
      }
      banner.style.display = 'none';
    } catch (error) {
      console.error(error);
      banner.textContent = 'Connection lost. Retrying…';
      banner.style.display = 'block';
    } finally {
      running = false;
      if (pending) { pending = false; refresh(); }
    }
  }
  function connect() {
    const socket = new WebSocket((location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host + '/live');
    socket.onopen = () => { delay = 1000; refresh(); };
    socket.onmessage = refresh;
    socket.onclose = () => {
      setTimeout(connect, delay);
      delay = Math.min(30000, delay * 2);
    };
  }
  window.addEventListener('online', refresh);
  setInterval(refresh, 30000);
  refresh();
  connect();
  return refresh;
}
