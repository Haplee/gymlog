const list = await (await fetch('http://127.0.0.1:9222/json')).json();
const ws = new WebSocket(list[0].webSocketDebuggerUrl);
let id = 0; const pending = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } };
await new Promise(r => ws.onopen = r);
const evalJS = (expression) => new Promise((res) => { const i = ++id; pending.set(i, res); ws.send(JSON.stringify({id:i, method:'Runtime.evaluate', params:{expression, returnByValue:true, awaitPromise:true}})); });
await evalJS(`(() => {
  window.__log2 = [];
  new MutationObserver((muts) => {
    for (const m of muts) {
      if (m.attributeName === 'aria-pressed') {
        window.__log2.push({t: Date.now(), label: m.target.getAttribute('aria-label'), old: m.oldValue, now: m.target.getAttribute('aria-pressed')});
      }
    }
  }).observe(document.body, {attributes: true, subtree: true, attributeFilter: ['aria-pressed'], attributeOldValue: true});
  return 'observer2 set';
})()`);
console.log('observer2 installed');
ws.close();
