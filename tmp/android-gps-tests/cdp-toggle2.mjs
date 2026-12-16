const list = await (await fetch('http://127.0.0.1:9222/json')).json();
const ws = new WebSocket(list[0].webSocketDebuggerUrl);
let id = 0; const pending = new Map();
ws.onmessage = (e) => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } };
await new Promise(r => ws.onopen = r);
const evalJS = (expression) => new Promise((res) => { const i = ++id; pending.set(i, res); ws.send(JSON.stringify({id:i, method:'Runtime.evaluate', params:{expression, returnByValue:true, awaitPromise:true}})); });
const r = await evalJS(`(async () => {
  const all = Array.from(document.querySelectorAll('button[aria-label*="GPS" i]'));
  const info = all.map((b,i) => ({i, pressed: b.getAttribute('aria-pressed'), rect: b.getBoundingClientRect().toJSON(), vis: b.offsetParent !== null}));
  const vis = all.find(b => b.offsetParent !== null) || all[0];
  vis.click();
  await new Promise(r => setTimeout(r, 400));
  const info2 = all.map((b,i) => ({i, pressed: b.getAttribute('aria-pressed'), cls: b.className.slice(-40)}));
  return JSON.stringify({count: all.length, info, info2});
})()`);
console.log(r.result?.result?.value);
ws.close();
