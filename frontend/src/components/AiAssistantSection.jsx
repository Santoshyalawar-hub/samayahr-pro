import { useEffect, useRef, useState } from "react";

const SECONDS = 4;
const ROLES = [
  ["Employee", "employee", "Employee assistant"], ["HR", "hr", "HR assistant"],
  ["Manager", "manager", "Manager assistant"], ["Payroll", "payroll", "Payroll assistant"],
  ["Recruitment", "recruitment", "Recruitment assistant"], ["Leadership", "leadership", "Leadership assistant"],
  ["New joiner", "new_joiner", "New joiner assistant"], ["Reports", "reports", "Reports assistant"],
  ["Shifts", "shifts", "Shift planning assistant"], ["Support", "support", "Support assistant"],
  ["Admin", "admin", "Admin assistant"],
];
const TWO = ["employee", "hr", "manager", "payroll", "admin"]; // roles with a second "_2" image
const SLIDES = ROLES.flatMap(([role, file, title]) =>
  (TWO.includes(file) ? ["", "_2"] : [""]).map((s) => ({
    role, title, src: `/AI%20Feature/ai_chat_${file}${s}.png`,
  })));

const CSS = `
.aia{box-sizing:border-box;max-height:calc(100vh - 72px);overflow-x:hidden;overflow-y:auto;background:radial-gradient(circle at 72% 50%,#ffe9de 0,#fff 45%);padding:48px 24px;color:#0d1f2d}
.aia-wrap{max-width:1440px;margin:0 auto;display:grid;grid-template-columns:minmax(0,5fr) minmax(0,7fr);gap:32px;align-items:center}
.aia-badge{display:inline-block;border:1px solid #ff8a5c;color:#e8590c;border-radius:30px;padding:9px 28px;font-weight:700;font-size:14px}
.aia h2{font-size:clamp(34px,4vw,62px);line-height:1.12;margin:22px 0;font-weight:800;color:#0d1f2d}
.aia h2 span{color:#ff6b35}
.aia p{color:#4f5d6b;font-size:18px;line-height:1.6;max-width:560px}
.aia-roles{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;max-width:560px;margin:26px 0}
.aia button{font:inherit;cursor:pointer}
.aia-role{border:1px solid #ffd3bf;background:#fff4ee;color:#0d1f2d;border-radius:30px;padding:10px 12px;white-space:nowrap}
.aia-role[aria-pressed=true]{background:#ff6b35;border-color:#ff6b35;color:#fff;font-weight:700}
.aia-start{background:#ff6b35;color:#fff;border:0;border-radius:12px;padding:16px 32px;font-weight:700}
.aia-stage{position:relative;width:100%;max-width:820px;margin:0 auto;aspect-ratio:780/505;touch-action:pan-y;cursor:grab;user-select:none}
.aia-card{position:absolute;top:0;left:21.8%;width:56.4%;aspect-ratio:341/382;overflow:hidden;border-radius:20px;background:#fff;
  box-shadow:0 18px 45px rgba(13,31,45,.14);transition:transform .7s ease,opacity .7s ease,filter .7s ease}
.aia-card img{position:absolute;width:121.1%;max-width:none;left:-10.6%;top:-3.9%;pointer-events:none}
.aia-name{text-align:center;font-weight:700;font-size:20px;margin-top:14px}
.aia-nav{display:flex;justify-content:center;gap:10px;margin-top:10px}
.aia-nav button{border:1px solid #ffd3bf;background:#fff;color:#e8590c;border-radius:30px;padding:6px 16px}
@media(max-width:900px){.aia-wrap{grid-template-columns:minmax(0,1fr)}
  .aia-roles{display:flex;overflow-x:auto;padding-bottom:6px}.aia-card{left:10%;width:80%}.aia-stage{aspect-ratio:341/305}}
@media(prefers-reduced-motion:reduce){.aia-card{transition:none}}
`;

export default function AiAssistantSection({ onGetStarted }) {
  const [i, setI] = useState(0);
  const [paused, setPaused] = useState(false);
  const startX = useRef(null);
  const n = SLIDES.length;
  const go = (step) => setI((v) => (v + step + n) % n);

  // Restarts after every change, so a clicked card also stays for the full time
  useEffect(() => {
    if (paused) return undefined;
    const t = setTimeout(() => setI((v) => (v + 1) % n), SECONDS * 1000);
    return () => clearTimeout(t);
  }, [i, paused, n]);

  const endDrag = (e) => {
    if (startX.current === null) return;
    const dx = e.clientX - startX.current;
    startX.current = null;
    if (Math.abs(dx) > 40) go(dx < 0 ? 1 : -1);
  };

  return (
    <section className="aia" aria-label="Upcoming AI Assistant">
      <style>{CSS}</style>
      <div className="aia-wrap">
        <div>
          <span className="aia-badge">UPCOMING FEATURE</span>
          <h2>Upcoming AI<br /><span>Assistant</span></h2>
          <p>A concept of how an assistant could help every HR role. AI chat is not yet connected in this application.</p>
          <div className="aia-roles">
            {ROLES.map(([role]) => (
              <button type="button" key={role} className="aia-role" aria-pressed={SLIDES[i].role === role}
                onClick={() => setI(SLIDES.findIndex((s) => s.role === role))}>{role}</button>
            ))}
          </div>
          <button type="button" className="aia-start" onClick={onGetStarted}>Get Started →</button>
        </div>
        <div>
          <div className="aia-stage"
            onPointerDown={(e) => { startX.current = e.clientX; e.currentTarget.setPointerCapture(e.pointerId); }}
            onPointerUp={endDrag} onPointerCancel={() => { startX.current = null; }}>
            {SLIDES.map((s, k) => {
              let d = (k - i + n) % n;
              if (d > n / 2) d -= n;
              const side = Math.max(-1, Math.min(1, d));
              const far = Math.abs(d) > 1;
              return (
                <div key={s.src} className="aia-card" aria-hidden={d !== 0}
                  style={{
                    transform: `translateX(${side * 54.5}%) scale(${d === 0 ? 1 : 0.68})`,
                    opacity: d === 0 ? 1 : far ? 0 : 0.45,
                    filter: d === 0 ? "none" : "blur(2px)",
                    zIndex: d === 0 ? 3 : far ? 1 : 2,
                  }}>
                  <img src={s.src} alt={d === 0 ? `${s.title}, sample conversation` : ""} draggable="false" />
                </div>
              );
            })}
          </div>
          <div className="aia-name">{SLIDES[i].title}</div>
          <div className="aia-nav">
            <button type="button" aria-label="Previous assistant" onClick={() => go(-1)}>‹</button>
            <button type="button" onClick={() => setPaused((v) => !v)}>{paused ? "Play" : "Pause"}</button>
            <button type="button" aria-label="Next assistant" onClick={() => go(1)}>›</button>
          </div>
        </div>
      </div>
    </section>
  );
}
