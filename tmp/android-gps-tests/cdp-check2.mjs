const list = await (await fetch('http://127.0.0.1:9222/json')).json();
const ws = new WebSocket(list[0].webSocketDebuggerUrl);
let id = 0; const pending = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } };
await new Promise(r => ws.onopen = r);
const evalJS = (expression) => new Promise((res) => { const i = ++id; pending.set(i, res); ws.send(JSON.stringify({id:i, method:'Runtime.evaluate', params:{expression, returnByValue:true, awaitPromise:true}})); });
const r = await evalJS(`(() => {
  const btns = Array.from(document.querySelectorAll('button')).map(b => ({label: b.getAttribute('aria-label'), pressed: b.getAttribute('aria-pressed'), cls: b.className.slice(0,80), thumb: b.querySelector('span')?.className.slice(-30)}));
  return JSON.stringify(btns.filter(b => b.pressed !== null));
})()`);
console.log(r.result?.result?.value);
ws.close();
