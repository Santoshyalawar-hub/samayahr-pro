import { useRef, useState } from "react";
import { gsap } from "gsap";
import { useGSAP } from "@gsap/react";
import {
  Users,
  Timer,
  CalendarDays,
  IndianRupee,
  BarChart3,
  Smartphone,
  ShieldCheck,
  Rocket,
  Building2,
  FolderOpen,
  UserRoundCheck,
  Bell,
  ChevronLeft,
  ChevronRight,
} from "lucide-react";

gsap.registerPlugin(useGSAP);

const FEATURES = [
  [
    Users,
    "People",
    "People Directory",
    "Profiles, org chart, docs & history.",
    "employee-dashboard",
  ],
  [
    Timer,
    "Attendance",
    "Time & Attendance",
    "Attendance records and approval workflows.",
    "attendance",
  ],
  [
    CalendarDays,
    "Leave",
    "Leave Management",
    "Policies, accruals & one-click approvals.",
    "leave-management",
  ],
  [
    IndianRupee,
    "Payroll",
    "Payroll Engine",
    "TDS, PF & ESI in under 5 minutes.",
    "payroll",
  ],
  [
    BarChart3,
    "Analytics",
    "People Analytics",
    "Headcount, attrition & cost dashboards.",
    "analytics",
  ],
  [
    Smartphone,
    "Mobile",
    "Mobile-First App",
    "Full HR in your pocket. Works offline.",
    "mobile",
  ],
  [
    ShieldCheck,
    "Security",
    "Security & Access",
    "SSO, 2FA & complete audit trail.",
    "security",
  ],
  [
    Rocket,
    "Onboarding",
    "Onboarding & Exit",
    "E-signatures, digital offers & exit flows.",
    "onboarding",
  ],
  [
    Building2,
    "Departments",
    "Departments & Hierarchy",
    "View teams and reporting structures.",
    "hierarchy",
  ],
  [
    FolderOpen,
    "Documents",
    "HR Documents",
    "Keep employee documents organised.",
    "documents",
  ],
  [
    UserRoundCheck,
    "Self-Service",
    "Employee Self-Service",
    "Give employees access to their HR tools.",
    "employee-dashboard",
  ],
  [
    Bell,
    "Alerts",
    "Notifications",
    "Keep up with HR updates and requests.",
    "notifications",
  ],
];
const COUNT = FEATURES.length;
const STEP = 360 / COUNT;
const point = (radius, degrees) =>
  `${radius * Math.cos((degrees * Math.PI) / 180)} ${radius * Math.sin((degrees * Math.PI) / 180)}`;
const sector = (center, outer) => {
  const a = center - STEP / 2 + 1.1;
  const b = center + STEP / 2 - 1.1;
  return `M${point(outer, a)} A${outer} ${outer} 0 0 1 ${point(outer, b)} L${point(142, b)} A142 142 0 0 0 ${point(142, a)} Z`;
};

const styles = `
.orbit{position:relative;max-height:calc(100vh - 72px);overflow-x:hidden;overflow-y:auto;background:radial-gradient(ellipse at 72% 52%,#ffeadf 0%,#f7f8fa 48%,#f7f8fa 100%);color:#0d1f2d}
.orbit-inner{max-width:1480px;min-height:0;margin:auto;padding:32px;display:grid;grid-template-columns:minmax(280px,.82fr) minmax(480px,1.18fr);align-items:center;gap:20px}
.orbit-copy{position:relative;z-index:2;max-width:480px}
.orbit-badge{display:inline-flex;align-items:center;gap:8px;border:1px solid #ffd3bf;border-radius:99px;background:#fff4ee;padding:7px 16px;color:#e8590c;font-size:11px;font-weight:800;letter-spacing:.07em}
.orbit-copy h2{margin:19px 0 10px;font-size:clamp(32px,3.2vw,48px);line-height:1.15;font-weight:850;color:#0d1f2d}
.orbit-copy h2 span{color:#ff6b35}
.orbit-subtitle{margin:0 0 24px;color:#647284;font-size:15px}
.orbit-card{min-height:195px;padding:25px;border:1px solid #ffd3bf;border-radius:20px;background:#fff;box-shadow:0 18px 48px rgba(255,107,53,.12);animation:orbit-enter .38s ease both}
.orbit-icon{display:inline-flex;width:48px;height:48px;align-items:center;justify-content:center;border-radius:15px;background:linear-gradient(135deg,#ff8a4a,#ff5722);color:white;box-shadow:0 7px 18px rgba(255,87,34,.22)}
.orbit-card h3{margin:15px 0 6px;font-size:24px;font-weight:800}.orbit-card p{margin:0;color:#637184;font-size:15px;line-height:1.6}
.orbit-controls{display:flex;align-items:center;gap:9px;margin-top:18px;flex-wrap:wrap}
.orbit-controls button{display:inline-flex;align-items:center;justify-content:center;gap:7px;min-height:40px;padding:0 14px;border:1px solid #ffd3bf;border-radius:99px;background:white;color:#e8590c;font:inherit;font-size:13px;font-weight:700;cursor:pointer;transition:background .2s,transform .2s}
.orbit-controls button:hover{background:#fff4ee;transform:translateY(-1px)}.orbit-controls button:focus-visible,.orbit-slice:focus-visible{outline:3px solid #0d1f2d;outline-offset:3px}
.orbit-wheel-wrap{width:min(100%,min(690px,calc(100vh - 80px)));justify-self:center;touch-action:pan-y;user-select:none;cursor:grab}.orbit-wheel-wrap:active{cursor:grabbing}.orbit-svg{display:block;width:100%;height:auto;overflow:visible}
.orbit-slice{cursor:pointer}.orbit-slice path{fill:#fff4ee;stroke:#ffd0b9;stroke-width:2;transition:fill .25s,stroke .25s,filter .25s}.orbit-slice:hover path,.orbit-slice:focus-visible path{fill:#ffe4d7}.orbit-slice.is-active path{fill:url(#orbit-grad);stroke:#ff8a4a;filter:drop-shadow(0 6px 13px rgba(255,87,34,.28))}.orbit-label{pointer-events:none}.orbit-label text{font-family:inherit;fill:#0d1f2d;font-size:16px;font-weight:750}.orbit-slice.is-active .orbit-label{color:#fff}.orbit-slice.is-active .orbit-label text{fill:#fff}
.orbit-static-head{padding:38px 20px 0;text-align:center}.orbit-static-head h2{margin:15px 0 7px;font-size:clamp(30px,4vw,42px);font-weight:850}.orbit-static-head p{margin:0;color:#647284}.orbit-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:18px;max-width:1240px;margin:auto;padding:34px 24px 46px}.orbit-grid a{display:block;padding:22px;border:1px solid #e8ebef;border-radius:18px;background:#fff;box-shadow:0 3px 12px rgba(13,31,45,.05);color:inherit;text-decoration:none;transition:transform .2s,border-color .2s,box-shadow .2s}.orbit-grid a:hover,.orbit-grid a:focus-visible{transform:translateY(-3px);border-color:#ffc5aa;box-shadow:0 10px 25px rgba(13,31,45,.09);outline:none}.orbit-grid article>span{display:inline-flex;padding:10px;border-radius:12px;background:#fff1e9;color:#ff5722}.orbit-grid h3{margin:13px 0 6px;font-size:18px}.orbit-grid p{margin:0;color:#647284;font-size:14px;line-height:1.55}.orbit-grid small{display:block;margin-top:12px;color:#ff5722;font-size:12px;font-weight:750}
@keyframes orbit-enter{from{opacity:0;transform:translateX(-20px)}to{opacity:1;transform:translateX(0)}}
@media(max-width:900px){.orbit-inner{display:flex;min-height:0;flex-direction:column;padding:36px 18px 28px;gap:20px;text-align:center}.orbit-copy{max-width:560px}.orbit-copy h2{font-size:clamp(30px,8vw,42px)}.orbit-subtitle{margin-bottom:18px}.orbit-card{min-height:155px;padding:19px}.orbit-card h3{font-size:21px}.orbit-controls{justify-content:center}.orbit-wheel-wrap{width:132%;max-width:none;margin-top:-8px;aspect-ratio:1.9;overflow:hidden;cursor:grab}.orbit-svg{width:100%;transform:translateY(-9%)}.orbit-grid{padding:28px 18px}}
@media(prefers-reduced-motion:reduce){.orbit-card{animation:none!important}.orbit-controls button,.orbit-slice path{transition:none!important}}
`;

/** The feature section wheel, with the original grid retained for reduced-motion users. */
export default function HrOrbitWheel({
  topOffset = 96,
  logoSrc = "/SamayaHR-dark.png",
}) {
  const root = useRef(null);
  const wheelRef = useRef(null);
  const rotation = useRef({ value: 0 });
  const dragX = useRef(null);
  const dragged = useRef(false);
  const [active, setActive] = useState(0);
  const [mobile, setMobile] = useState(
    () => window.matchMedia("(max-width: 900px)").matches,
  );
  const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const angleBase = mobile ? 270 : 180;

  useGSAP(
    () => {
      const media = window.matchMedia("(max-width: 900px)");
      const update = () => setMobile(media.matches);
      media.addEventListener("change", update);
      return () => media.removeEventListener("change", update);
    },
    { scope: root },
  );

  useGSAP(
    () => {
      const wheel = wheelRef.current;
      if (!wheel) return;
      const desired = -active * STEP;
      const target =
        desired + Math.round((rotation.current.value - desired) / 360) * 360;
      const render = () => {
        wheel.setAttribute("transform", `rotate(${rotation.current.value})`);
        wheel
          .querySelectorAll(".orbit-label")
          .forEach((label) =>
            label.setAttribute(
              "transform",
              `${label.dataset.position} rotate(${-rotation.current.value})`,
            ),
          );
      };
      gsap.to(rotation.current, {
        value: target,
        duration: reduced ? 0 : 0.75,
        ease: "back.out(1.3)",
        onUpdate: render,
        onComplete: render,
      });
    },
    {
      scope: root,
      dependencies: [active, mobile, reduced],
      revertOnUpdate: true,
    },
  );

  const choose = (index) => {
    const next = (index + COUNT) % COUNT;
    setActive(next);
  };
  const skip = () => {
    root.current?.scrollIntoView({
      behavior: reduced ? "auto" : "smooth",
      block: "end",
    });
  };

  if (reduced)
    return (
      <section id="features" className="orbit" aria-label="Full feature suite">
        <style>{styles}</style>
        <header className="orbit-static-head">
          <span className="orbit-badge">◎ FULL FEATURE SUITE</span>
          <h2>One platform. Every HR need.</h2>
          <p>Less spreadsheets. More people.</p>
        </header>
        <div className="orbit-grid">
          {FEATURES.map(([FeatureIcon, , featureTitle, featureText, slug]) => (
            <a href={`/features/${slug}`} key={featureTitle}>
              <article>
                <span>
                  <FeatureIcon size={22} />
                </span>
                <h3>{featureTitle}</h3>
                <p>{featureText}</p>
                <small>Learn more →</small>
              </article>
            </a>
          ))}
        </div>
      </section>
    );

  const [Icon, , title, description] = FEATURES[active];
  return (
    <section
      id="features"
      ref={root}
      className="orbit"
      aria-label="Full feature suite"
      style={{ scrollMarginTop: topOffset }}
    >
      <style>{styles}</style>
      <div className="orbit-inner">
        <div className="orbit-copy">
          <span className="orbit-badge">
            <span aria-hidden="true">◎</span> FULL FEATURE SUITE
          </span>
          <h2>
            One platform.
            <br />
            <span>Every HR need.</span>
          </h2>
          <p className="orbit-subtitle">Less spreadsheets. More people.</p>
          <div className="orbit-card" key={active} aria-live="polite">
            <span className="orbit-icon">
              <Icon size={25} aria-hidden="true" />
            </span>
            <h3>{title}</h3>
            <p>{description}</p>
          </div>
          <div className="orbit-controls">
            <button
              type="button"
              aria-label="Previous feature"
              onClick={() => choose(active - 1)}
            >
              <ChevronLeft size={17} /> Previous
            </button>
            <button
              type="button"
              aria-label="Next feature"
              onClick={() => choose(active + 1)}
            >
              Next <ChevronRight size={17} />
            </button>
            <button type="button" onClick={skip}>
              Skip section
            </button>
          </div>
        </div>
        <div
          className="orbit-wheel-wrap"
          onPointerDown={(event) => {
            dragX.current = event.clientX;
            dragged.current = false;
            event.currentTarget.setPointerCapture(event.pointerId);
          }}
          onPointerUp={(event) => {
            if (dragX.current === null) return;
            const delta = event.clientX - dragX.current;
            if (Math.abs(delta) > 28) {
              dragged.current = true;
              choose(active + (delta < 0 ? 1 : -1));
            }
            dragX.current = null;
          }}
          onPointerCancel={() => {
            dragX.current = null;
          }}
        >
          <svg
            className="orbit-svg"
            viewBox={mobile ? "-430 -430 860 520" : "-430 -430 860 860"}
            role="group"
            aria-label="Select a feature from the HR Orbit wheel"
          >
            <defs>
              <linearGradient
                id="orbit-grad"
                x1="-360"
                y1="-360"
                x2="360"
                y2="360"
                gradientUnits="userSpaceOnUse"
              >
                <stop stopColor="#FF8A4A" />
                <stop offset="1" stopColor="#FF5722" />
              </linearGradient>
            </defs>
            <circle
              r="416"
              fill="none"
              stroke="#ff9a70"
              strokeWidth="2"
              strokeDasharray="2 13"
            />
            <g ref={wheelRef}>
              {FEATURES.map(([FeatureIcon, short], index) => {
                const center = angleBase + index * STEP;
                const pos = `translate(${point(267, center)})`;
                const isActive = index === active;
                return (
                  <g
                    key={short}
                    className={`orbit-slice${isActive ? " is-active" : ""}`}
                    role="button"
                    tabIndex={0}
                    aria-label={`Select ${FEATURES[index][2]}`}
                    aria-pressed={isActive}
                    onClick={() => {
                      if (!dragged.current) choose(index);
                      dragged.current = false;
                    }}
                    onKeyDown={(event) => {
                      if (event.key === "Enter" || event.key === " ") {
                        event.preventDefault();
                        choose(index);
                      }
                    }}
                  >
                    <path d={sector(center, isActive ? 405 : 378)} />
                    <g
                      className="orbit-label"
                      data-position={pos}
                      transform={pos}
                    >
                      <FeatureIcon
                        x={-20}
                        y={-39}
                        size={40}
                        strokeWidth={1.8}
                        aria-hidden="true"
                      />
                      <text y="28" textAnchor="middle">
                        {short}
                      </text>
                    </g>
                  </g>
                );
              })}
            </g>
            <circle r="137" fill="#0d1f2d" stroke="#ff8a4a" strokeWidth="4" />
            <image
              href={logoSrc}
              x="-92"
              y="-55"
              width="184"
              height="110"
              preserveAspectRatio="xMidYMid meet"
            />
          </svg>
        </div>
      </div>
    </section>
  );
}
