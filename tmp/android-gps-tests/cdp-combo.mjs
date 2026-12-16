const list = await (await fetch('http://127.0.0.1:9222/json')).json();
const ws = new WebSocket(list[0].webSocketDebuggerUrl);
let id = 0; const pending = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } };
await new Promise(r => ws.onopen = r);
const evalJS = (expression) => new Promise((res) => { const i = ++id; pending.set(i, res); ws.send(JSON.stringify({id:i, method:'Runtime.evaluate', params:{expression, returnByValue:true, awaitPromise:true}})); });
const r = await evalJS(`(async () => {
  const t = document.querySelector('button[aria-label="Rastrear ruta con GPS"]');
  const c = document.querySelector('button[aria-label="Empezar Correr"]');
  t.click(); c.click();
  await new Promise(r => setTimeout(r, 1200));
  const btn = document.querySelector('button[aria-label="Rastrear ruta con GPS"]');
  return JSON.stringify({pressed: btn?.getAttribute('aria-pressed'), body: document.body.innerText.slice(0, 300)});
})()`);
console.log(r.result?.result?.value);
ws.close();
