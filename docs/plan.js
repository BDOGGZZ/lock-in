/* The daily plan, the saved progress and the clock maths. Nothing leaves this device. */
(() => {
const KEY = "lockin-v1", pad = n => String(n).padStart(2, "0");
const STEPS = window.STEPS = [
  { g: "am", id: "sleep", t: "Slept 8 to 9 hours", d: "8 hours at least, 9 at most." },
  { g: "am", id: "ready", t: "Get ready for the day", d: "Wash up, get dressed, brush your teeth." },
  { g: "am", id: "mind", t: "Pray, meditate or journal", d: "After you are ready. A few quiet minutes is enough." },
  { g: "am", id: "food", t: "Eat a healthy breakfast", d: "Something nutritious before you leave." },
  { g: "am", id: "room", t: "Make your bed and clean your room", d: "Bed first, then the floor." },
  { g: "am", id: "sun", t: "5 minutes of sunshine", d: "Step outside.", min: 5 },
  { g: "am", id: "hour", t: "No phone for the first hour", d: "Do the steps above, then check them off after." },
  { g: "sc", id: "learn", t: "Learn everything your teachers teach", d: "Be intentional. Ask one question in class.", school: 1 },
  { g: "pm", id: "move", t: "30 minutes outdoors or active", d: "Minimum. Walk, lift, practice, anything.", min: 30 },
  { g: "pm", id: "work", t: "Homework hour, phone locked", d: "One hour of schoolwork.", min: 60, school: 1 },
  { g: "nt", id: "alarm", t: "Set tomorrow's alarm", d: "Do this before the phone goes away." },
  { g: "nt", id: "down", t: "Phone down for the last hour", d: "It stays down until morning." },
  { g: "nt", id: "read", t: "Read 5 pages", d: "A book on a topic you are interested in." },
  { g: "nt", id: "write", t: "Write down one thing", d: "Something that genuinely interested you today. Use paper." } ];
window.GROUPS = { am: "Morning", sc: "School", pm: "After school", nt: "Before bed" };
window.COLORS = [["#0D5C75", "Teal"], ["#1D2F6F", "Navy"], ["#A3221E", "Red"], ["#1E6B3C", "Green"], ["#55308D", "Purple"], ["#A84300", "Orange"], ["#262A30", "Black"]];
const obj = x => x && typeof x === "object" && !Array.isArray(x) ? x : {}, hm = (s, d) => /^([01]\d|2[0-3]):[0-5]\d$/.test(s) ? s : d, mask = (s, d) => /^[01]{7}$/.test(s) ? s : d;
const cfg = c => { c = obj(c); return { alarm: c.alarm === true, wake: hm(c.wake, "06:00"), days: mask(c.days, "1111111"), sleep: [8, 8.5, 9].includes(c.sleep) ? c.sleep : 8.5, out: hm(c.out, "15:00"), school: mask(c.school, "0111110"), nightLock: c.nightLock !== false, morningLock: c.morningLock !== false, voice: c.voice !== false,
  color: COLORS.some(x => x[0] === c.color) ? c.color : COLORS[0][0], extra: (Array.isArray(c.extra) ? c.extra : []).slice(0, 8).map(obj).filter(e => /^x[a-z0-9]{1,12}$/.test(e.id) && e.t && GROUPS[e.g]).map(e => ({ id: e.id, t: String(e.t).slice(0, 60), g: e.g })), locks: (Array.isArray(c.locks) ? c.locks : []).slice(0, 5).map(obj).filter(l => /^l[a-z0-9]{1,12}$/.test(l.id)).map(l => ({ id: l.id, n: String(l.n || "Phone away").slice(0, 30), at: hm(l.at, "18:00"), min: [15, 30, 45, 60, 90, 120].includes(l.min) ? l.min : 45, days: mask(l.days, "1111111"), on: l.on !== false })), allow: Array.isArray(c.allow) ? c.allow.filter(x => typeof x === "string").slice(0, 60) : [], once: /^\d{4}-\d\d-\d\d$/.test(obj(c.once).d) ? { d: c.once.d, t: hm(c.once.t, "06:00") } : null } };
const clean = x => { x = obj(x); const days = {}; for (const [k, v] of Object.entries(obj(x.days))) if (/^\d{4}-\d\d-\d\d$/.test(k)) days[k] = { d: [...new Set((Array.isArray(obj(v).d) ? v.d : []).filter(i => STEPS.some(s => s.id === i) || /^x[a-z0-9]{1,12}$/.test(i)))], n: Math.max(1, +obj(v).n || STEPS.length), m: ["pray", "meditate", "journal"].includes(obj(v).m) ? v.m : "" };
  const t = obj(x.timer); const seen = {}; for (const k of Object.keys(obj(x.seen)).sort().slice(-90)) seen[k] = 1;
  const D8 = /^\d{4}-\d\d-\d\d$/, arr = a => (Array.isArray(a) ? a : []).map(obj), int = (n, m) => Math.min(m, Math.max(0, Math.round(+n || 0))), id = s => String(s ?? "").replace(/[^a-z0-9]/g, "").slice(0, 14), pages = {}, zz = {};
  for (const [k, v] of Object.entries(obj(x.pages))) if (D8.test(k) && int(v, 5000)) pages[k] = int(v, 5000); for (const [k, v] of Object.entries(obj(x.zz))) if (D8.test(k) && hm(obj(v).b) && hm(v.w)) zz[k] = { b: v.b, w: v.w };
  const own = { jr: arr(x.jr).slice(-3000).filter(e => id(e.id) && D8.test(e.d) && e.t).map(e => ({ id: id(e.id), d: e.d, q: String(e.q || "My day").slice(0, 120), t: String(e.t).slice(0, 8000) })), pages, zz,
    books: arr(x.books).slice(0, 300).filter(b => id(b.id) && b.n).map(b => ({ id: id(b.id), n: String(b.n).slice(0, 80), at: int(b.at, 99999), of: int(b.of, 99999), fin: D8.test(b.fin) ? b.fin : "" })),
    goals: arr(x.goals).slice(0, 8).filter(g => id(g.id) && g.t).map(g => ({ id: id(g.id), t: String(g.t).slice(0, 60), n: Math.max(1, int(g.n, 7)), w: Object.fromEntries(Object.entries(obj(g.w)).filter(([k, v]) => D8.test(k) && int(v, 50)).slice(-60).map(([k, v]) => [k, int(v, 50)])) })),
    q: ["pray", "meditate", "read"].includes(obj(x.q).k) ? { k: x.q.k, n: [3, 5, 10, 15, 20].includes(x.q.n) ? x.q.n : 5 } : null };
  return { ...own, cfg: cfg(x.cfg), days, seen, hi: x.hi === true, timer: (STEPS.some(s => s.id === t.id && s.min) || ["mind", "free"].includes(t.id)) && t.end > 0 ? { id: t.id, start: +t.start, end: +t.end, ...(["pray", "meditate", "read", "focus", "family", "homework"].includes(t.k) ? { k: t.k } : {}) } : null } };
const P = window.Plan = {
  S: null, clean,
  load() { try { this.S = clean(JSON.parse(localStorage.getItem(KEY) || "null")) } catch (e) {} },
  save() { try { localStorage.setItem(KEY, JSON.stringify(this.S)) } catch (e) {} },
  key: d => d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate()),
  /* a day runs from 4 a.m. to 4 a.m., so a late night still counts for the right day */
  now() { const d = new Date(); d.setHours(d.getHours() - 4); return d },
  today() { return this.key(this.now()) },
  date: k => new Date(k + "T12:00:00"),
  back(n) { const d = this.date(this.today()); d.setDate(d.getDate() - n); return this.key(d) },
  isSchool(k) { return this.S.cfg.school[this.date(k).getDay()] === "1" },
  steps(k = this.today()) { const s = this.isSchool(k); const e = this.S.cfg.extra, l = STEPS.filter(x => s || !x.school); return Object.keys(GROUPS).flatMap(g => [...l.filter(x => x.g === g), ...e.filter(x => x.g === g && (g !== "sc" || s)).map(x => ({ ...x, d: "", own: 1 }))]) },
  rec(k = this.today()) { return this.S.days[k] ||= { d: [], n: this.steps(k).length, m: "" } },
  has(id, k = this.today()) { return !!this.S.days[k]?.d.includes(id) },
  set(id, on, k = this.today()) { const r = this.rec(k), had = r.d.includes(id); if (k === this.today()) r.n = this.steps(k).length; if (on && !had) r.d.push(id); if (!on && had) r.d = r.d.filter(x => x !== id); this.save(); return on && !had },
  count(k = this.today()) { const ids = this.steps(k).map(s => s.id); return (this.S.days[k]?.d || []).filter(i => ids.includes(i)).length },
  full(k) { const r = this.S.days[k]; return !!r && r.d.length >= r.n },
  streak() { let i = this.full(this.today()) ? 0 : 1, n = 0; while (this.full(this.back(i))) { n++; i++ } return n },
  best() { let b = 0, run = 0, prev = 0; for (const k of Object.keys(this.S.days).filter(k => this.full(k)).sort()) { const t = Math.round(this.date(k) / 864e5); run = t - prev === 1 ? run + 1 : 1; prev = t; b = Math.max(b, run) } return b },
  mins: s => +s.slice(0, 2) * 60 + +s.slice(3),
  /* lights out and the start of the last hour, as minutes after midnight, for a given wake time */
  bed(w = this.S.cfg.wake) { return (this.mins(w) - this.S.cfg.sleep * 60 + 1440) % 1440 },
  lockAt(w) { return (this.bed(w) - 60 + 1440) % 1440 },
  say(m) { const h = Math.floor(m / 60) % 24; return (h % 12 || 12) + ":" + pad(m % 60) + (h < 12 ? " AM" : " PM") },
  /* the date and time of the next alarm */
  nextWake() { const c = this.S.cfg, now = new Date(); for (let i = 0; i < 9; i++) { const d = new Date(now); d.setDate(d.getDate() + i); const k = this.key(d), one = c.once?.d === k; if (!one && c.days[d.getDay()] !== "1") continue; const t = one ? c.once.t : c.wake; d.setHours(+t.slice(0, 2), +t.slice(3), 0, 0); if (d > now) return { k, t, at: +d } } return null },
  group() { const n = new Date(), m = n.getHours() * 60 + n.getMinutes(), out = this.mins(this.S.cfg.out), l = this.lockAt() - 30; if (m < 240 || (l > out ? m >= l : m >= 1200)) return "nt"; if (!this.isSchool(this.today())) return m < 720 ? "am" : "pm"; return m < Math.min(this.mins(this.S.cfg.wake) + 150, 600) ? "am" : m < out ? "sc" : "pm" },
  next() { const l = this.steps().filter(s => !this.has(s.id)), g = Object.keys(GROUPS), i = g.indexOf(this.group()); return l.find(s => g.indexOf(s.g) >= i) || l[0] || null }
};
P.S = clean(null); P.load();
})();
