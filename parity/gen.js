// Generates reference vectors from the ORIGINAL JS logic (local-api.js) to compare with the Kotlin port.
const fs = require('fs'), vm = require('vm');
const SRC = fs.readFileSync('/home/claude/src/teacher-app/mobile/www/local-api.js', 'utf8');
function load(fixed) {
  const store = {}, RealDate = Date;
  const FakeDate = fixed ? class extends RealDate { constructor(...a) { a.length ? super(...a) : super(fixed); } static now() { return new RealDate(fixed).getTime(); } } : Date;
  const ctx = { localStorage: { getItem: k => store[k] ?? null, setItem: (k, v) => store[k] = v, removeItem: k => delete store[k] },
    crypto: globalThis.crypto, console, TextEncoder, TextDecoder, atob, btoa, URLSearchParams, setTimeout, clearTimeout, JSON, Math, Date: FakeDate, Capacitor: { Plugins: {} } };
  ctx.window = ctx; vm.createContext(ctx); vm.runInContext(SRC, ctx);
  return { ctx, store, api: (...a) => ctx.LocalAPI.call(...a), D: ctx.LocalAPI._debug };
}
const P2 = n => String(n).padStart(2, '0');
const ymd = x => `${x.getFullYear()}-${P2(x.getMonth() + 1)}-${P2(x.getDate())}`;
let seed = 12345; const rnd = () => (seed = (seed * 1664525 + 1013904223) % 4294967296) / 4294967296;
(async () => {
  const h = load(); await new Promise(r => setTimeout(r, 50));
  const D = h.D, out = { monthly: [], summary: [], events: [] };
  // 1) monthlyStatus vectors
  for (const pay of ['prepaid', 'postpaid']) for (const cd of [1, 5, 10, 28, 29, 30, 31]) for (const cym of ['2026-12', '2027-01', '2027-02']) {
    const s = { pay_type: pay, cycle_ym: cym, cycle_day: cd };
    for (let i = 0; i < 200; i += 3) {
      const t = new Date(2026, 11, 1 + i);
      const keys = []; for (let k = -1; k < 8; k++) { const d = new Date(+cym.slice(0, 4), +cym.slice(5) - 1 + k, 1); keys.push(`${d.getFullYear()}-${P2(d.getMonth() + 1)}`); }
      const paid = keys.filter(() => rnd() < 0.45);
      const paidOn = {}; paid.forEach(k => { if (rnd() < 0.7) { const d = new Date(+k.slice(0, 4), +k.slice(5) - 1, 1 + Math.floor(rnd() * 40)); paidOn[k] = ymd(d); } });
      const r = D.monthlyStatus(s, new Set(paid), t, new Map(Object.entries(paidOn)));
      out.monthly.push({ pay, cd, cym, today: ymd(t), paid, paidOn, r });
    }
  }
  // 2) month summary vectors (students with various configs + payments)
  for (let n = 0; n < 60; n++) {
    const db = D.db; db.students.length = 0; db.payments.length = 0;
    const studs = [];
    for (let i = 1; i <= 6; i++) {
      const calc = rnd() < 0.3 ? 'lessons' : 'monthly', pay = rnd() < 0.5 ? 'prepaid' : 'postpaid';
      const cym = ['2026-11', '2026-12', '2027-01'][Math.floor(rnd() * 3)], cd = [1, 10, 29, 31][Math.floor(rnd() * 4)];
      const st = { id: i, teacher_id: 99, name: 'S' + i, pay_type: pay, fee: [100, 250, 300][Math.floor(rnd() * 3)], calc, anchor_kind: calc === 'monthly' ? 'last_payment' : '', cycle_ym: cym, cycle_day: cd,
        lessons_per: 8, lesson_count: Math.floor(rnd() * 12), lessons_paid: rnd() < 0.3 ? 1 : 0, start_date: '', created_at: '2026-10-01' };
      studs.push(st); db.students.push(st);
      for (let k = -1; k < 6; k++) if (rnd() < 0.5) {
        const d = new Date(+cym.slice(0, 4), +cym.slice(5) - 1 + k, 1); const key = calc === 'lessons' ? 'L' + (100 + i * 10 + k) : `${d.getFullYear()}-${P2(d.getMonth() + 1)}`;
        db.payments.push({ id: 1000 + i * 10 + k, student_id: i, month: key, amount: [100, 150, 250, 300][Math.floor(rnd() * 4)], paid_date: ymd(new Date(d.getFullYear(), d.getMonth(), 1 + Math.floor(rnd() * 28))), source: '' });
      }
    }
    const M = `${2026 + Math.floor(rnd() * 2)}-${P2(1 + Math.floor(rnd() * 12))}`, today = new Date(2027, 0, 20 + Math.floor(rnd() * 10));
    // the fixed date only affects 'today' (lessons status / current month rule)
    const r = D.monthSummary(99, M, today);
    out.summary.push({ M, today: ymd(today), students: JSON.parse(JSON.stringify(studs)), payments: JSON.parse(JSON.stringify(db.payments)), r });
  }
  // 3) events expansion: random events, compare occurrences + cancel flags
  const db = D.db; db.students.length = 0; db.payments.length = 0; db.events.length = 0; db.event_students.length = 0; db.event_exceptions.length = 0; db.event_cancels.length = 0;
  const evs = [];
  for (let i = 1; i <= 25; i++) {
    const weekly = rnd() < 0.7, base = new Date(2026, 10, 20 + Math.floor(rnd() * 60), 8 + Math.floor(rnd() * 12), [0, 30][Math.floor(rnd() * 2)]);
    const days = weekly && rnd() < 0.6 ? [...new Set([0, 1, 2].map(() => Math.floor(rnd() * 7)))].sort() : [];
    const e = { id: i, teacher_id: 99, kind: 'lecture', title: 'E' + i, location: '', start: `${ymd(base)}T${P2(base.getHours())}:${P2(base.getMinutes())}`, duration: 45, link: '', reminder: 15,
      repeat: weekly ? 'weekly' : 'none', repeat_until: weekly && rnd() < 0.4 ? ymd(new Date(2027, 0, 1 + Math.floor(rnd() * 60))) : '', repeat_days: days };
    // a weekly series with days must start on a chosen day (as saveEvent guarantees)
    if (days.length) { let b = new Date(base); while (!days.includes(b.getDay())) b.setDate(b.getDate() + 1); e.start = `${ymd(b)}T${P2(b.getHours())}:${P2(b.getMinutes())}`; }
    evs.push(e); db.events.push(e);
    if (weekly && rnd() < 0.4) db.event_exceptions.push({ event_id: i, day: ymd(new Date(2027, 0, 1 + Math.floor(rnd() * 40))) });
    if (rnd() < 0.4) db.event_cancels.push({ event_id: i, day: e.start.slice(0, 10) });
  }
  const ranges = [[new Date(2026, 11, 1), new Date(2026, 11, 8)], [new Date(2027, 0, 3, 9, 15), new Date(2027, 0, 10, 12, 0)], [new Date(2027, 1, 1), new Date(2027, 1, 2)], [new Date(2026, 10, 25), new Date(2027, 2, 1)]];
  out.events = { events: JSON.parse(JSON.stringify(evs)), exceptions: JSON.parse(JSON.stringify(db.event_exceptions)), cancels: JSON.parse(JSON.stringify(db.event_cancels)),
    ranges: ranges.map(([a, b]) => ({ from: ymd(a) + 'T' + P2(a.getHours()) + ':' + P2(a.getMinutes()), to: ymd(b) + 'T' + P2(b.getHours()) + ':' + P2(b.getMinutes()),
      res: D.eventsBetween(99, a, b).map(o => [o.id, o.start, !!o.cancelled]) })) };
  fs.writeFileSync('vectors.json', JSON.stringify(out));
  console.log('monthly', out.monthly.length, 'summary', out.summary.length, 'events ranges', out.events.ranges.map(r => r.res.length));
  // 4) crypto parity: an envelope made by the JS code (password 'pässword-123'), plus the password hash of a known salt
  const salt = new Uint8Array(16).map((_, i) => i * 7 + 1);
  const raw = await D.deriveRaw('pässword-123', salt, 310000);
  const env = await D.encryptWith({ salt: D.b64(salt), iter: 310000, key: D.b64(raw) }, JSON.stringify({ hello: 'مرحبا' }));
  fs.writeFileSync('env.json', env);
  const t = h.D.db.teachers.find(x => x.username === 'teacher'); fs.writeFileSync('teacher.json', JSON.stringify({ salt: t.salt, hash: t.password_hash }));
})();
