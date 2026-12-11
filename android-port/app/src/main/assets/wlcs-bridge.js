(function () {
  'use strict';
  if (window.__labelBridgeInstalled) return;
  window.__labelBridgeInstalled = true;
  const nativePrompt = window.prompt.bind(window);
  const paths = new Set(['/', '/getinfo', '/isrunning', '/getmachinename', '/getprinterslist',
    '/printglsvianetwork', '/printzplviadriver', '/printepl', '/printpdf',
    '/printglsviaserialport', '/printzplviaserialport', '/selectdirectory',
    '/getonefilefromdirectory', '/writefile', '/deletefile', '/writebarcodefile', '/writelog']);
  function local(url) {
    try {
      const u = new URL(String(url), window.location.href);
      const path = u.pathname.length > 1 ? u.pathname.replace(/\/+$/, '').toLowerCase() : '/';
      return /^https?:$/.test(u.protocol) && ['localhost', '127.0.0.1', '[::1]'].includes(u.hostname)
        && !u.username && !u.password && paths.has(path) ? u : null;
    } catch (_) { return null; }
  }
  function call(method, url, body) {
    const response = nativePrompt('LABELBRIDGE_V1:' + JSON.stringify({
      method: String(method).toUpperCase(), url: url.href, body: body == null ? '' : String(body)
    }), '');
    if (!response) throw new Error('Collegamento LabelBridge non disponibile');
    const result = JSON.parse(response);
    if (result.bridgeError) throw new Error(result.bridgeError);
    return result;
  }
  function content(body) {
    if (body == null || typeof body === 'string') return Promise.resolve(body || '');
    if (typeof URLSearchParams !== 'undefined' && body instanceof URLSearchParams) return Promise.resolve(body.toString());
    if (typeof Blob !== 'undefined' && body instanceof Blob) return body.text();
    if (body instanceof ArrayBuffer) return Promise.resolve(new TextDecoder().decode(body));
    if (ArrayBuffer.isView(body)) return Promise.resolve(new TextDecoder().decode(body));
    return Promise.reject(new TypeError('Formato richiesta locale non supportato'));
  }
  const originalFetch = window.fetch && window.fetch.bind(window);
  function action(request) {
    const reply = nativePrompt('LABELBRIDGE_V1:' + JSON.stringify(request), '');
    if (!reply) throw new Error('Collegamento LabelBridge non disponibile');
    const response = JSON.parse(reply);
    if (response.bridgeError) throw new Error(response.bridgeError);
  }
  // WebView has no built-in window.print support. Keep site print commands inside
  // the same session and hand PDF downloads to Android, separately from the Zebra.
  window.print = function () { action({action: 'printPage'}); };
  let downloading = false;
  window.__labelBridgeDownload = async function (url) {
    if (downloading) return;
    const target = String(url);
    if (!target.startsWith('blob:') && !target.startsWith('data:application/pdf')) return;
    downloading = true;
    try {
      const response = await originalFetch(target);
      const blob = await response.blob();
      if (blob.size > 10 * 1024 * 1024) throw new Error('PDF oltre 10 MB');
      const data = await new Promise((resolve, reject) => {
        const reader = new FileReader(); reader.onload = () => resolve(reader.result); reader.onerror = reject;
        // Force the MIME of the data URI; native code also checks the PDF signature.
        reader.readAsDataURL(new Blob([blob], {type: 'application/pdf'}));
      });
      action({action: 'pdf', data});
    } catch (_) { action({action: 'downloadError'}); }
    finally { downloading = false; }
  };
  if (typeof document !== 'undefined') document.addEventListener('click', function (event) {
    const anchor = event.target && event.target.closest && event.target.closest('a[href]');
    if (!anchor) return;
    const url = anchor.href;
    if (url.startsWith('blob:') || url.startsWith('data:application/pdf')) {
      event.preventDefault(); window.__labelBridgeDownload(url);
    }
  }, true);
  if (window.open) {
    const originalOpen = window.open.bind(window);
    window.open = function (url) {
      const target = String(url || '');
      if (target.startsWith('blob:') || target.startsWith('data:application/pdf')) {
        window.__labelBridgeDownload(target); return null;
      }
      return originalOpen.apply(window, arguments);
    };
  }
  if (originalFetch) window.fetch = async function (input, options) {
    const url = local(input && input.url ? input.url : input);
    if (!url) return originalFetch(input, options);
    const request = typeof Request !== 'undefined' && input instanceof Request ? input : null;
    const method = options && options.method || request && request.method || 'GET';
    const signal = options && options.signal || request && request.signal;
    if (signal && signal.aborted) throw new DOMException('Aborted', 'AbortError');
    const body = options && Object.prototype.hasOwnProperty.call(options, 'body')
      ? await content(options.body) : request ? await request.clone().text() : '';
    if (signal && signal.aborted) throw new DOMException('Aborted', 'AbortError');
    const r = call(method, url, body);
    return new Response(r.body, {status: r.status, headers: {'Content-Type': r.contentType}});
  };

  const NativeXHR = window.XMLHttpRequest;
  const open = NativeXHR.prototype.open, send = NativeXHR.prototype.send;
  const abort = NativeXHR.prototype.abort, header = NativeXHR.prototype.setRequestHeader;
  const getHeader = NativeXHR.prototype.getResponseHeader, allHeaders = NativeXHR.prototype.getAllResponseHeaders;
  const states = new WeakMap();
  function event(xhr, type) { xhr.dispatchEvent(new Event(type)); }
  function installProperties(xhr, state) {
    for (const key of ['readyState', 'status', 'statusText', 'responseURL']) {
      Object.defineProperty(xhr, key, {configurable: true, get: () => state[key]});
    }
    Object.defineProperty(xhr, 'responseText', {configurable: true, get: () => {
      if (xhr.responseType && xhr.responseType !== 'text') throw new DOMException('Invalid responseType', 'InvalidStateError');
      return state.text;
    }});
    Object.defineProperty(xhr, 'response', {configurable: true, get: () => {
      if (state.readyState !== 4) return xhr.responseType === 'json' ? null : '';
      if (xhr.responseType === 'json') { try { return JSON.parse(state.text); } catch (_) { return null; } }
      if (xhr.responseType === 'arraybuffer') return new TextEncoder().encode(state.text).buffer;
      if (xhr.responseType === 'blob') return new Blob([state.text], {type: state.contentType});
      return state.text;
    }});
  }
  NativeXHR.prototype.open = function (method, target, async) {
    const old = states.get(this); if (old && old.timer) clearTimeout(old.timer);
    const url = local(target);
    if (!url) {
      if (old) {
        states.delete(this);
        for (const name of ['readyState', 'status', 'statusText', 'responseURL', 'responseText', 'response']) delete this[name];
      }
      return open.apply(this, arguments);
    }
    const state = {url, method, async: async !== false, readyState: 1, status: 0,
      statusText: '', responseURL: '', text: '', contentType: '', sent: false, aborted: false, timer: null};
    // Initialize the platform object too, so native timeout/responseType setters remain usable.
    open.call(this, method, url.href, true);
    states.set(this, state); installProperties(this, state); event(this, 'readystatechange');
  };
  NativeXHR.prototype.setRequestHeader = function () {
    const state = states.get(this);
    if (!state) return header.apply(this, arguments);
    if (state.readyState !== 1 || state.sent) throw new DOMException('Not opened', 'InvalidStateError');
  };
  NativeXHR.prototype.getResponseHeader = function (name) {
    const state = states.get(this);
    if (!state) return getHeader.apply(this, arguments);
    return state.readyState >= 2 && String(name).toLowerCase() === 'content-type' ? state.contentType : null;
  };
  NativeXHR.prototype.getAllResponseHeaders = function () {
    const state = states.get(this);
    if (!state) return allHeaders.apply(this, arguments);
    return state.readyState >= 2 ? 'content-type: ' + state.contentType + '\r\n' : '';
  };
  NativeXHR.prototype.abort = function () {
    const state = states.get(this);
    if (!state) return abort.apply(this, arguments);
    const active = state.sent && state.readyState !== 4;
    state.aborted = true; if (state.timer) clearTimeout(state.timer);
    state.status = 0; state.text = ''; state.readyState = 0;
    if (active) { event(this, 'readystatechange'); event(this, 'abort'); event(this, 'loadend'); }
  };
  NativeXHR.prototype.send = function (body) {
    const state = states.get(this);
    if (!state) return send.apply(this, arguments);
    if (state.readyState !== 1 || state.sent) throw new DOMException('Not opened', 'InvalidStateError');
    state.sent = true; event(this, 'loadstart');
    const finish = (text) => {
      if (state.aborted || states.get(this) !== state) return;
      try {
        const r = call(state.method, state.url, text);
        state.status = r.status; state.statusText = r.status < 400 ? 'OK' : 'Error';
        state.responseURL = state.url.href; state.contentType = r.contentType;
        state.readyState = 2; event(this, 'readystatechange');
        state.readyState = 3; event(this, 'readystatechange');
        state.text = r.body; state.readyState = 4; event(this, 'readystatechange');
        event(this, 'load'); event(this, 'loadend');
      } catch (_) {
        state.status = 0; state.text = ''; state.readyState = 4;
        event(this, 'readystatechange'); event(this, 'error'); event(this, 'loadend');
      }
    };
    if (!state.async) {
      if (body != null && typeof body !== 'string' && !(body instanceof URLSearchParams))
        throw new DOMException('Unsupported synchronous request body', 'NotSupportedError');
      finish(body == null ? '' : String(body));
    } else state.timer = setTimeout(() => content(body).then(finish).catch(() => {
      if (!state.aborted) { state.status = 0; state.readyState = 4; event(this, 'error'); event(this, 'loadend'); }
    }), 0);
  };
})();
