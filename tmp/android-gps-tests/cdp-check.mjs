const list = await (await fetch('http://127.0.0.1:9222/json')).json();
const ws = new WebSocket(list[0].webSocketDebuggerUrl);
let id = 0;
const pending = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } };
await new Promise(r => ws.onopen = r);
const evalJS = (expression) => new Promise((res) => { const i = ++id; pending.set(i, res); ws.send(JSON.stringify({id:i, method:'Runtime.evaluate', params:{expression, returnByValue:true, awaitPromise:true}})); });
const r1 = await evalJS(`(() => {
  const raw = localStorage.getItem('gymlog-cardio');
  const btn = Array.from(document.querySelectorAll('button')).find(b => (b.getAttribute('aria-label')||'').includes('RASTREAR'));
  return JSON.stringify({ raw, btnClass: btn && btn.className, pressed: btn && btn.getAttribute('aria-pressed'), thumb: btn && btn.querySelector('span')?.className });
})()`);
console.log(r1.result?.result?.value);
ws.close();
