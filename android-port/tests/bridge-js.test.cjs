const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const calls = [];
const clicks = {};
class FileReader {
  readAsDataURL(blob) {
    blob.arrayBuffer().then(bytes => { this.result = 'data:application/pdf;base64,' + Buffer.from(bytes).toString('base64'); this.onload(); });
  }
}
class XHR extends EventTarget {
  constructor() { super(); this.responseType = ''; this.timeout = 0; this.nativeState = 0; }
  get readyState() { return this.nativeState; }
  get status() { return 0; }
  get statusText() { return ''; }
  get responseText() { return ''; }
  get response() { return ''; }
  get responseURL() { return ''; }
  open(method, url, async) { this.nativeState = 1; this.url = url; this.dispatchEvent(new Event('readystatechange')); }
  send(body) { this.nativeBody = body; }
  abort() { this.nativeState = 0; }
  setRequestHeader() {}
  getResponseHeader() { return null; }
  getAllResponseHeaders() { return ''; }
  dispatchEvent(event) { const result = super.dispatchEvent(event); if (this['on' + event.type]) this['on' + event.type](event); return result; }
}
const sandbox = {
  URL, URLSearchParams, Request, Response, Blob, TextEncoder, TextDecoder,
  ArrayBuffer, Event, DOMException, WeakMap, Set, Promise, setTimeout, clearTimeout, FileReader,
  document: {addEventListener: (type, listener) => { clicks[type] = listener; }},
  open: url => ({external: url}),
  location: {href: 'https://weblabeling.gls-italy.com/settings.aspx'}, XMLHttpRequest: XHR,
  fetch: async url => new Response(String(url).startsWith('blob:') ? '%PDF-1.4\nfixture' : 'remote'),
  prompt: message => {
    assert.ok(message.startsWith('LABELBRIDGE_V1:'));
    const request = JSON.parse(message.slice(15)); calls.push(request);
    if (request.action) return '{}';
    return JSON.stringify({status: 200, contentType: 'application/json', body: request.url.includes('IsRunning') ? '{"IsRunning":true}' : '""'});
  }
};
sandbox.window = sandbox;
vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../app/src/main/assets/wlcs-bridge.js'), 'utf8'), sandbox);
(async () => {
  assert.deepEqual(await (await sandbox.fetch('https://127.0.0.1:1443/IsRunning', {method: 'POST', body: '{}'})).json(), {IsRunning: true});
  assert.equal(await (await sandbox.fetch('https://remote.test/')).text(), 'remote');
  const synchronous = new sandbox.XMLHttpRequest(); synchronous.open('POST', 'http://localhost:1412/IsRunning', false);
  synchronous.send('{}'); assert.equal(synchronous.readyState, 4); assert.equal(JSON.parse(synchronous.responseText).IsRunning, true);
  const asynchronous = new sandbox.XMLHttpRequest(); asynchronous.open('POST', 'https://127.0.0.1:1443/IsRunning', true);
  asynchronous.responseType = 'json';
  await new Promise((resolve, reject) => { asynchronous.onload = resolve; asynchronous.onerror = reject; asynchronous.send('{}'); });
  assert.equal(asynchronous.response.IsRunning, true); assert.equal(asynchronous.status, 200);
  assert.equal(asynchronous.getResponseHeader('Content-Type'), 'application/json');
  const aborted = new sandbox.XMLHttpRequest(); aborted.open('POST', 'http://localhost:1412/IsRunning', true);
  const before = calls.length; aborted.send('{}'); aborted.abort(); await new Promise(r => setTimeout(r, 15));
  assert.equal(calls.length, before); assert.equal(aborted.readyState, 0);
  const remote = new sandbox.XMLHttpRequest(); remote.open('POST', 'https://remote.test/'); remote.send('untouched'); assert.equal(remote.nativeBody, 'untouched');
  synchronous.open('POST', 'https://remote.test/'); synchronous.send('reused'); assert.equal(synchronous.nativeBody, 'reused');
  const body = '{"Command":"^XA^XZ"}';
  const printed = await sandbox.fetch(new Request('https://127.0.0.1:1443/PrintGlsViaNetwork', {method: 'POST', body}));
  assert.equal(await printed.json(), '');
  assert.equal(calls.at(-1).body, body);
  sandbox.print(); assert.equal(calls.at(-1).action, 'printPage');
  await sandbox.__labelBridgeDownload('blob:https://weblabeling.gls-italy.com/test');
  assert.equal(calls.at(-1).action, 'pdf');
  assert.equal(Buffer.from(calls.at(-1).data.split(',')[1], 'base64').toString(), '%PDF-1.4\nfixture');
  let prevented = false;
  clicks.click({target: {closest: () => ({href: 'blob:https://weblabeling.gls-italy.com/link'})}, preventDefault: () => { prevented = true; }});
  await new Promise(r => setTimeout(r, 15));
  assert.equal(prevented, true); assert.equal(calls.at(-1).action, 'pdf');
  assert.equal(sandbox.open('https://remote.test/').external, 'https://remote.test/');
  console.log('PASS fetch, remote delegation, sync/async XHR, JSON, abort, reuse, window.print and PDF blob links');
})().catch(error => { console.error(error); process.exitCode = 1; });
