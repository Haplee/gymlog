const list = await (await fetch('http://127.0.0.1:9222/json')).json();
const ws = new WebSocket(list[0].webSocketDebuggerUrl);
let id = 0; const pending = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } };
await new Promise(r => ws.onopen = r);
const evalJS = (expression) => new Promise((res) => { const i = ++id; pending.set(i, res); ws.send(JSON.stringify({id:i, method:'Runtime.evaluate', params:{expression, returnByValue:true, awaitPromise:true}})); });
await evalJS(`(() => {
  window.__toggleLog = [];
  const btn = document.querySelector('button[aria-label="Rastrear ruta con GPS"]');
  new MutationObserver(() => { window.__toggleLog.push({t: Date.now(), pressed: btn.getAttribute('aria-pressed'), cls: btn.className.slice(-30)}); })
    .observe(btn, {attributes: true, attributeFilter: ['aria-pressed','class']});
  return 'observer set';
})()`);
console.log('observer installed');
ws.close();
