import React, { useState, useEffect, useRef } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { ArrowRight, Eye, EyeOff, KeyRound, LockKeyhole, Mail } from "lucide-react";
import logo from "/SamayaHRSidebar.png?url";
import { isTokenValid, clearSession } from "./app/authGuard";
import { API_BASE_URL } from "@/lib/apiClient";
import api from "@/lib/apiClient";


// ─────────────────────────────────────────────────────────────────────────────
//  ROLE → PAGE KEY MAP
// ─────────────────────────────────────────────────────────────────────────────
const ROLE_DEFAULT_PAGE = {
  GLOBAL_ADMIN:  "ga_home",
  GLOBALADMIN:   "ga_home",
  SUPER_ADMIN:   "sa_home",
  SUPERADMIN:    "sa_home",
  COMPANY_ADMIN: "sa_home",
  COMPANYADMIN:  "sa_home",
  ADMIN:         "ad_home",
  EMPLOYEE:      "em_home",
};

const seedCurrentPage = (role = "") => {
  const key = ROLE_DEFAULT_PAGE[role.toUpperCase().trim()];
  if (key) sessionStorage.setItem("currentPage", key);
};

// ─────────────────────────────────────────────────────────────────────────────
//  SECURE ERROR MESSAGE MAPPER
//  Never reveals which field is wrong — uses friendly, non-technical language
// ─────────────────────────────────────────────────────────────────────────────
const getSecureErrorMessage = (rawMessage = "", tab = "employee") => {
  const msg = rawMessage.toLowerCase();

  // Network / server issues
  if (msg.includes("failed to fetch") || msg.includes("networkerror") || msg.includes("network"))
    return { text: "Unable to connect. Please check your internet and try again.", color: "#7C3AED", bg: "#F5F3FF", border: "#DDD6FE", icon: "🌐" };

  if (msg.includes("token missing"))
    return { text: "Session could not be established. Please try again.", color: "#B45309", bg: "#FFFBEB", border: "#FDE68A", icon: "⚠️" };

  if (msg.includes("server") || msg.includes("500") || msg.includes("internal"))
    return { text: "Something went wrong on our end. Please try again in a moment.", color: "#B45309", bg: "#FFFBEB", border: "#FDE68A", icon: "⚠️" };

  // Auth failures — never tell them which field is wrong
  if (
    msg.includes("invalid") || msg.includes("incorrect") ||
    msg.includes("wrong") || msg.includes("mismatch") ||
    msg.includes("not found") || msg.includes("no user") ||
    msg.includes("unauthorized") || msg.includes("401") ||
    msg.includes("bad credentials") || msg.includes("failed") ||
    msg.includes("password") || msg.includes("email") ||
    msg.includes("tenant") || msg.includes("code") ||
    msg.includes("does not exist") || msg.includes("not match") ||
    msg.includes("login failed") || msg.includes("company login failed") ||
    msg.includes("not exist") || msg.includes("no account")
  ) {
    if (tab === "company")
      return { text: "Access denied. Your credentials could not be verified.", color: "#DC2626", bg: "#FFF0F0", border: "#FECACA", icon: "🔒" };
    return { text: "Access denied. Your credentials could not be verified.", color: "#DC2626", bg: "#FFF0F0", border: "#FECACA", icon: "🔒" };
  }

  // Account state issues
  if (msg.includes("disabled") || msg.includes("blocked") || msg.includes("suspended") || msg.includes("deactivated"))
    return { text: "Your account access has been restricted. Please contact your administrator.", color: "#9D174D", bg: "#FDF2F8", border: "#FBCFE8", icon: "🚫" };

  if (msg.includes("expired"))
    return { text: "Your session or credentials have expired. Please sign in again.", color: "#B45309", bg: "#FFFBEB", border: "#FDE68A", icon: "⏳" };

  // Rate limit
  if (msg.includes("too many") || msg.includes("rate limit") || msg.includes("limit"))
    return { text: "Too many attempts. Please wait a moment before trying again.", color: "#B45309", bg: "#FFFBEB", border: "#FDE68A", icon: "⏳" };

  // Fallback — generic, never reveals info
  return { text: "Sign-in unsuccessful. Please check your details and try again.", color: "#DC2626", bg: "#FFF0F0", border: "#FECACA", icon: "🔒" };
};

// ─────────────────────────────────────────────────────────────────────────────
//  LEFT PANEL — animated orbit canvas
// ─────────────────────────────────────────────────────────────────────────────
function HROrbitScene() {
  const canvasRef = useRef(null);
  const animRef   = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    let W = canvas.offsetWidth, H = canvas.offsetHeight;
    canvas.width = W; canvas.height = H;

    const resize = () => {
      W = canvas.offsetWidth; H = canvas.offsetHeight;
      canvas.width = W; canvas.height = H;
    };
    window.addEventListener("resize", resize);

    const ICONS  = ["💸","⏱️","🏖️","📊","🔐","📱","🎯","🚀","👥","📋"];
    const orbits = [
      { r: 78,  speed:  0.009,  nodes: 3, offset: 0 },
      { r: 138, speed: -0.006,  nodes: 5, offset: Math.PI / 5 },
      { r: 198, speed:  0.004,  nodes: 6, offset: Math.PI / 9 },
    ];
    const COLS  = ["rgba(255,107,53,", "rgba(255,160,80,", "rgba(255,70,30,"];
    const PCOLS = ["rgba(255,107,53,", "rgba(255,160,80,", "rgba(255,200,100,", "rgba(0,194,168,"];

    const particles = Array.from({ length: 65 }, () => ({
      x: Math.random() * W, y: Math.random() * H,
      r: Math.random() * 1.8 + 0.4,
      vx: (Math.random() - 0.5) * 0.35, vy: (Math.random() - 0.5) * 0.35,
      alpha: Math.random() * 0.6 + 0.15,
      col: PCOLS[Math.floor(Math.random() * PCOLS.length)],
    }));
    const pulses = [0, 85, 170].map(s => ({ r: s, max: 215, speed: 0.65 }));
    let t = 0;

    const draw = () => {
      ctx.clearRect(0, 0, W, H);
      const cx = W / 2, cy = H / 2;
      t += 0.016;

      ctx.save(); ctx.strokeStyle = "rgba(255,107,53,0.05)"; ctx.lineWidth = 1;
      for (let x = 0; x < W; x += 44) { ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, H); ctx.stroke(); }
      for (let y = 0; y < H; y += 44) { ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(W, y); ctx.stroke(); }
      ctx.restore();

      particles.forEach(p => {
        p.x += p.vx; p.y += p.vy;
        if (p.x < 0) p.x = W; if (p.x > W) p.x = 0;
        if (p.y < 0) p.y = H; if (p.y > H) p.y = 0;
        ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
        ctx.fillStyle = p.col + p.alpha + ")";
        ctx.shadowBlur = 8; ctx.shadowColor = p.col + "0.9)"; ctx.fill(); ctx.shadowBlur = 0;
      });

      pulses.forEach(p => {
        p.r += p.speed; if (p.r > p.max) p.r = 0;
        const a = (1 - p.r / p.max) * 0.22;
        ctx.beginPath(); ctx.arc(cx, cy, p.r, 0, Math.PI * 2);
        ctx.strokeStyle = `rgba(255,107,53,${a})`; ctx.lineWidth = 1.5; ctx.stroke();
      });

      orbits.forEach((orb, oi) => {
        ctx.beginPath(); ctx.arc(cx, cy, orb.r, 0, Math.PI * 2);
        ctx.strokeStyle = COLS[oi] + "0.15)"; ctx.lineWidth = 1;
        ctx.setLineDash([5, 10]); ctx.stroke(); ctx.setLineDash([]);

        for (let n = 0; n < orb.nodes; n++) {
          const angle = (2 * Math.PI * n) / orb.nodes + t * orb.speed + orb.offset;
          const nx = cx + orb.r * Math.cos(angle), ny = cy + orb.r * Math.sin(angle);

          const lg = ctx.createLinearGradient(cx, cy, nx, ny);
          lg.addColorStop(0, "transparent"); lg.addColorStop(1, COLS[oi] + "0.2)");
          ctx.beginPath(); ctx.moveTo(cx, cy); ctx.lineTo(nx, ny);
          ctx.strokeStyle = lg; ctx.lineWidth = 1; ctx.stroke();

          const rg = ctx.createRadialGradient(nx, ny, 0, nx, ny, 22);
          rg.addColorStop(0, COLS[oi] + "0.42)"); rg.addColorStop(1, "transparent");
          ctx.beginPath(); ctx.arc(nx, ny, 22, 0, Math.PI * 2); ctx.fillStyle = rg; ctx.fill();

          ctx.beginPath(); ctx.arc(nx, ny, 13, 0, Math.PI * 2);
          ctx.fillStyle = "rgba(10,5,2,0.92)"; ctx.fill();
          ctx.strokeStyle = COLS[oi] + "0.8)"; ctx.lineWidth = 1.5; ctx.stroke();
          ctx.font = "11px serif"; ctx.textAlign = "center"; ctx.textBaseline = "middle";
          ctx.fillText(ICONS[(oi * 4 + n) % ICONS.length], nx, ny);
        }
      });

      const cg = ctx.createRadialGradient(cx, cy, 0, cx, cy, 55);
      cg.addColorStop(0, "rgba(255,107,53,0.42)");
      cg.addColorStop(0.5, "rgba(255,80,20,0.14)");
      cg.addColorStop(1, "transparent");
      ctx.beginPath(); ctx.arc(cx, cy, 55, 0, Math.PI * 2); ctx.fillStyle = cg; ctx.fill();

      ctx.save(); ctx.translate(cx, cy); ctx.rotate(t * 0.4);
      ctx.beginPath(); ctx.arc(0, 0, 32, 0, Math.PI * 2);
      ctx.strokeStyle = "rgba(255,107,53,0.55)"; ctx.lineWidth = 1.5;
      ctx.setLineDash([6, 6]); ctx.stroke(); ctx.setLineDash([]); ctx.restore();

      ctx.save(); ctx.translate(cx, cy); ctx.rotate(-t * 0.25);
      ctx.beginPath(); ctx.arc(0, 0, 23, 0, Math.PI * 2);
      ctx.strokeStyle = "rgba(255,160,80,0.4)"; ctx.lineWidth = 1;
      ctx.setLineDash([3, 8]); ctx.stroke(); ctx.setLineDash([]); ctx.restore();

      ctx.beginPath(); ctx.arc(cx, cy, 17, 0, Math.PI * 2);
      ctx.fillStyle = "rgba(8,4,2,0.96)"; ctx.fill();
      ctx.strokeStyle = "rgba(255,107,53,0.95)"; ctx.lineWidth = 2; ctx.stroke();

      animRef.current = requestAnimationFrame(draw);
    };
    draw();
    return () => { cancelAnimationFrame(animRef.current); window.removeEventListener("resize", resize); };
  }, []);

  return <canvas ref={canvasRef} style={{ position: "absolute", inset: 0, width: "100%", height: "100%" }} />;
}

function MCard({ style, icon, title, sub, subColor }) {
  return (
    <div style={{
      position: "absolute", zIndex: 10,
      background: "rgba(10,4,2,0.85)", border: "1px solid rgba(255,107,53,0.35)",
      backdropFilter: "blur(16px)", borderRadius: 14, padding: "9px 14px",
      display: "flex", alignItems: "center", gap: 10,
      boxShadow: "0 8px 28px rgba(0,0,0,0.45), 0 0 18px rgba(255,107,53,0.12)", ...style
    }}>
      <div style={{ width: 30, height: 30, borderRadius: 9, background: "rgba(255,107,53,0.14)", display: "flex", alignItems: "center", justifyContent: "center", fontSize: 14, flexShrink: 0 }}>{icon}</div>
      <div>
        <div style={{ fontSize: 11, fontWeight: 700, color: "#fff", fontFamily: "sora,sans-serif" }}>{title}</div>
        <div style={{ fontSize: 10, color: subColor, marginTop: 1 }}>{sub}</div>
      </div>
    </div>
  );
}

// ─────────────────────────────────────────────────────────────────────────────
//  RIGHT PANEL — animated canvas (light background)
// ─────────────────────────────────────────────────────────────────────────────
function VisualAnimation() {
  const canvasRef = useRef(null);
  const animRef   = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    let W = canvas.offsetWidth, H = canvas.offsetHeight;
    canvas.width = W; canvas.height = H;
    const onResize = () => { W = canvas.offsetWidth; H = canvas.offsetHeight; canvas.width = W; canvas.height = H; };
    window.addEventListener("resize", onResize);

    let t = 0;
    const orbs = Array.from({ length: 6 }, (_, i) => ({
      x: W * (0.15 + ((i * 0.18) % 0.85)), y: H * (0.2 + ((i * 0.27) % 0.7)),
      r: 28 + i * 8, speedX: (Math.random() - 0.5) * 0.5, speedY: (Math.random() - 0.5) * 0.5,
      phase: (i * Math.PI) / 3,
    }));
    const sparks = Array.from({ length: 22 }, () => ({
      x: Math.random() * W, y: Math.random() * H,
      r: Math.random() * 2.5 + 0.5, speed: Math.random() * 0.02 + 0.008,
      phase: Math.random() * Math.PI * 2,
    }));
    const hexNodes = []; const hexSize = 38;
    for (let row = 0; row < 5; row++)
      for (let col = 0; col < 8; col++)
        hexNodes.push({ x: col * hexSize * 1.8 + (row % 2 === 0 ? 0 : hexSize * 0.9) - 20, y: row * hexSize * 1.1 - 10, pulse: Math.random() * Math.PI * 2, speed: 0.018 + Math.random() * 0.012 });

    const draw = () => {
      ctx.clearRect(0, 0, W, H); t += 0.018;
      const bg = ctx.createLinearGradient(0, 0, W, H);
      bg.addColorStop(0, "#fff8f5"); bg.addColorStop(0.5, "#fff3ee"); bg.addColorStop(1, "#fff8f5");
      ctx.fillStyle = bg; ctx.fillRect(0, 0, W, H);

      ctx.save();
      hexNodes.forEach((n, i) => {
        n.pulse += n.speed;
        const glow = (Math.sin(n.pulse) + 1) / 2, alpha = 0.06 + glow * 0.18, radius = 2 + glow * 3;
        hexNodes.forEach((m, j) => {
          if (j <= i) return;
          const dx = n.x - m.x, dy = n.y - m.y, dist = Math.sqrt(dx * dx + dy * dy);
          if (dist < hexSize * 2.2) {
            ctx.beginPath(); ctx.moveTo(n.x, n.y); ctx.lineTo(m.x, m.y);
            ctx.strokeStyle = `rgba(255,107,53,${(1 - dist / (hexSize * 2.2)) * 0.08})`; ctx.lineWidth = 0.8; ctx.stroke();
          }
        });
        ctx.beginPath(); ctx.arc(n.x, n.y, radius, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(255,107,53,${alpha})`; ctx.fill();
      });
      ctx.restore();

      for (let w = 0; w < 5; w++) {
        const phase = t * 0.7 + (w * Math.PI * 2) / 5, yBase = H * (0.2 + w * 0.15), amp = 12 + w * 5, alpha = 0.08 + w * 0.025;
        ctx.beginPath();
        for (let x = 0; x <= W; x += 3) {
          const y = yBase + Math.sin((x / W) * Math.PI * 3 + phase) * amp + Math.sin((x / W) * Math.PI * 6 + phase * 1.3) * (amp * 0.4);
          x === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y);
        }
        ctx.strokeStyle = `rgba(255,107,53,${alpha})`; ctx.lineWidth = 1.5; ctx.stroke();
      }

      orbs.forEach((o, i) => {
        o.x += o.speedX + Math.sin(t * 0.4 + o.phase) * 0.3;
        o.y += o.speedY + Math.cos(t * 0.35 + o.phase) * 0.3;
        if (o.x < -o.r) o.x = W + o.r; if (o.x > W + o.r) o.x = -o.r;
        if (o.y < -o.r) o.y = H + o.r; if (o.y > H + o.r) o.y = -o.r;
        const pulse = (Math.sin(t * 0.9 + o.phase) + 1) / 2, r = o.r * (0.85 + pulse * 0.3), alpha = 0.55 + pulse * 0.3;
        const grad = ctx.createRadialGradient(o.x, o.y, 0, o.x, o.y, r);
        grad.addColorStop(0, `rgba(255,${100 + i * 12},${30 + i * 8},${alpha})`);
        grad.addColorStop(0.5, `rgba(255,107,53,${alpha * 0.4})`); grad.addColorStop(1, "transparent");
        ctx.beginPath(); ctx.arc(o.x, o.y, r, 0, Math.PI * 2); ctx.fillStyle = grad; ctx.fill();
      });

      const cx = W / 2, cy = H / 2;
      for (let ring = 0; ring < 3; ring++) {
        const rr = 30 + ring * 22, rot = t * (ring % 2 === 0 ? 0.5 : -0.35) + ring, ringAlpha = 0.15 + ring * 0.05;
        ctx.save(); ctx.translate(cx, cy); ctx.rotate(rot);
        ctx.beginPath(); ctx.arc(0, 0, rr, 0, Math.PI * 2);
        ctx.strokeStyle = `rgba(255,107,53,${ringAlpha})`; ctx.lineWidth = 1.5;
        ctx.setLineDash([6, 10]); ctx.stroke(); ctx.setLineDash([]);
        const dotCount = 3 + ring;
        for (let d = 0; d < dotCount; d++) {
          const angle = (d / dotCount) * Math.PI * 2, dx = Math.cos(angle) * rr, dy = Math.sin(angle) * rr;
          const glow = (Math.sin(t * 2 + d + ring) + 1) / 2;
          ctx.beginPath(); ctx.arc(dx, dy, 3 + glow * 2, 0, Math.PI * 2);
          ctx.fillStyle = `rgba(255,107,53,${0.5 + glow * 0.5})`;
          ctx.shadowBlur = 8 + glow * 8; ctx.shadowColor = "#FF6B35"; ctx.fill(); ctx.shadowBlur = 0;
        }
        ctx.restore();
      }

      const coreGlow = ctx.createRadialGradient(cx, cy, 0, cx, cy, 24);
      coreGlow.addColorStop(0, `rgba(255,107,53,${0.5 + Math.sin(t * 1.2) * 0.2})`);
      coreGlow.addColorStop(0.5, "rgba(255,107,53,0.15)"); coreGlow.addColorStop(1, "transparent");
      ctx.beginPath(); ctx.arc(cx, cy, 24, 0, Math.PI * 2); ctx.fillStyle = coreGlow; ctx.fill();
      ctx.beginPath(); ctx.arc(cx, cy, 7, 0, Math.PI * 2);
      ctx.fillStyle = "#FF6B35"; ctx.shadowBlur = 16; ctx.shadowColor = "#FF6B35"; ctx.fill(); ctx.shadowBlur = 0;

      sparks.forEach(s => {
        s.phase += s.speed;
        const a = (Math.sin(s.phase) + 1) / 2;
        ctx.beginPath(); ctx.arc(s.x, s.y, s.r * a, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(255,107,53,${a * 0.7})`;
        ctx.shadowBlur = a * 6; ctx.shadowColor = "#FF6B35"; ctx.fill(); ctx.shadowBlur = 0;
      });

      animRef.current = requestAnimationFrame(draw);
    };
    draw();
    return () => { cancelAnimationFrame(animRef.current); window.removeEventListener("resize", onResize); };
  }, []);

  return (
    <div className="fu2" style={{ borderRadius: 16, overflow: "hidden", marginBottom: 18, border: "1.5px solid rgba(255,107,53,0.18)", boxShadow: "0 4px 24px rgba(255,107,53,0.1)", position: "relative", height: 180 }}>
      <canvas ref={canvasRef} style={{ width: "100%", height: "100%", display: "block" }} />
      <div style={{ position: "absolute", bottom: 12, left: "50%", transform: "translatex(-50%)", display: "flex", alignItems: "center", gap: 6, background: "rgba(255,255,255,0.85)", backdropFilter: "blur(8px)", border: "1px solid rgba(255,107,53,0.25)", borderRadius: 999, padding: "4px 14px", boxShadow: "0 2px 12px rgba(255,107,53,0.15)", whiteSpace: "nowrap" }}>
        <div style={{ width: 6, height: 6, borderRadius: "50%", background: "#ff6b35", animation: "ping-dot 1.6s ease-in-out infinite" }} />
        <span style={{ fontSize: 11, fontWeight: 700, color: "#ff6b35" }}>Company Access</span>
      </div>
    </div>
  );
}

// ─────────────────────────────────────────────────────────────────────────────
//  MAIN LOGIN PAGE
// ─────────────────────────────────────────────────────────────────────────────
export default function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();

  const [showForm,  setShowForm]  = useState(false);
  const [activeTab, setActiveTab] = useState("employee");
  const [loading,   setLoading]   = useState(false);
  const [showPass,  setShowPass]  = useState(false);
  const [error,     setError]     = useState(null); // { text, color, bg, border, icon }
  const [formData,  setFormData]  = useState({ email: "", password: "", companyKey: "" });
  const [googleClientId, setGoogleClientId] = useState("");
  const googleButtonRef = useRef(null);
  const googleHandler = useRef(null);

  useEffect(() => {
    let cancelled = false;
    api.get("/api/auth/google/config").then(response => {
      if (!cancelled) setGoogleClientId(response.data?.data?.clientId || "");
    }).catch(() => { if (!cancelled) setGoogleClientId(""); });
    return () => { cancelled = true; };
  }, []);

  googleHandler.current = async credential => {
    setLoading(true); setError(null); clearSession();
    try {
      const response = await api.post("/api/auth/google", { credential });
      const data = response.data?.data || {};
      if (!data.token || !data.role || !data.email) throw new Error("Google sign-in could not be verified.");
      const role = String(data.role).toUpperCase();
      localStorage.setItem("token", `Bearer ${data.token}`);
      localStorage.setItem("userId", String(data.userId || ""));
      localStorage.setItem("userEmail", data.email);
      localStorage.setItem("employeeName", data.fullName || "");
      localStorage.setItem("employeeId", data.employeeId || "");
      localStorage.setItem("role", role); localStorage.setItem("userRole", role);
      saveCommonData(data);
      seedCurrentPage(role);
      navigate(getPostLoginDestination(), { replace: true });
    } catch (requestError) {
      setError(getSecureErrorMessage(requestError.response?.data?.message || requestError.message || "Google Sign-In Failed", "employee"));
    } finally { setLoading(false); }
  };

  useEffect(() => {
    if (!googleClientId || !showForm || activeTab === "company" || !googleButtonRef.current) return;
    let cancelled = false;
    const renderButton = () => {
      if (cancelled || !window.google?.accounts?.id || !googleButtonRef.current) return;
      googleButtonRef.current.innerHTML = "";
      window.google.accounts.id.initialize({
        client_id: googleClientId,
        callback: result => googleHandler.current?.(result.credential),
        auto_select: false,
        cancel_on_tap_outside: true,
      });
      window.google.accounts.id.renderButton(googleButtonRef.current, {
        type: "standard", theme: "outline", size: "large", shape: "rectangular",
        text: "continue_with", width: Math.min(360, googleButtonRef.current.clientWidth || 360),
      });
    };
    if (window.google?.accounts?.id) renderButton();
    else {
      let script = document.querySelector('script[src="https://accounts.google.com/gsi/client"]');
      if (!script) {
        script = document.createElement("script");
        script.src = "https://accounts.google.com/gsi/client";
        script.async = true; script.defer = true;
        document.head.appendChild(script);
      }
      script.addEventListener("load", renderButton);
    }
    return () => { cancelled = true; };
  }, [googleClientId, showForm, activeTab]);

  const getPostLoginDestination = () => {
    const candidate = new URLSearchParams(location.search).get("returnTo");
    if (!candidate || !candidate.startsWith("/") || candidate.startsWith("//") || candidate.includes("\\")) return "/";
    try {
      const parsed = new URL(candidate, window.location.origin);
      return parsed.origin === window.location.origin ? `${parsed.pathname}${parsed.search}${parsed.hash}` : "/";
    } catch {
      return "/";
    }
  };

  useEffect(() => {
    if (isTokenValid()) navigate("/", { replace: true });
  }, [navigate]);

  const handleChange = (e) => {
    setError(null);
    setFormData(p => ({ ...p, [e.target.name]: e.target.value }));
  };

  const getLoginApi = () => {
    const b = API_BASE_URL.replace(/\/+$/, "");
    return activeTab === "company"
      ? b ? `${b}/api/global-admin/companies/company-login` : "/api/global-admin/companies/company-login"
      : b ? `${b}/api/auth/login` : "/api/auth/login";
  };

  const saveCommonData = (data = {}) => {
    const tenantCode = String(data?.tenantCode || "").trim();
    localStorage.setItem("tenantCode", tenantCode);
    if (tenantCode) localStorage.setItem("companyBrandTenantCode", tenantCode);
    else localStorage.removeItem("companyBrandTenantCode");
    localStorage.setItem("companyId",   String(data?.companyId || ""));
    localStorage.setItem("companyName", data?.companyName || data?.displayName || "");
    if (data?.logoUrl) localStorage.setItem("companyLogoUrl", data.logoUrl);
    else localStorage.removeItem("companyLogoUrl");
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    clearSession();

    try {
      if (activeTab === "company") {
        // ── COMPANY / SUPER-ADMIN LOGIN ────────────────────────────────────
        // Send officialEmail + tenantCode as the API expects
        const payload = {
          officialEmail: formData.email.trim(),
          tenantCode:    formData.companyKey.trim(),
        };

        let res, data;
        try {
          res  = await fetch(getLoginApi(), {
            method:  "POST",
            headers: { "Content-Type": "application/json" },
            body:    JSON.stringify(payload),
          });
          data = await res.json();
        } catch (networkErr) {
          throw new Error("network");
        }

        if (!res.ok || !data.success) {
          throw new Error(data?.message || "company login failed");
        }

        // Support multiple token locations in response
        const token =
          data?.data?.token ||
          data?.token       ||
          data?.data?.accessToken ||
          data?.accessToken;

        if (!token) throw new Error("token missing");

        const role = String(
          data?.data?.role     ||
          data?.data?.userRole ||
          data?.data?.roleName ||
          data?.role           ||
          "COMPANY_ADMIN"
        ).toUpperCase();

        localStorage.setItem("token", `Bearer ${token}`);
        localStorage.setItem("role", role);
        localStorage.setItem("userRole", role);
        if (data?.data?.userId) localStorage.setItem("userId", String(data.data.userId));
        if (data?.data?.fullName) localStorage.setItem("employeeName", data.data.fullName);
        if (data?.data?.fullName) localStorage.setItem('firstName', data.data.fullName.trim().split(/\s+/)[0]);
        if (data?.data?.userEmail) localStorage.setItem("userEmail", data.data.userEmail);
        if (data?.data?.logoUrl) localStorage.setItem("companyLogoUrl", data.data.logoUrl);
        saveCommonData(data?.data || data || {});

        seedCurrentPage(role);
        navigate(getPostLoginDestination(), { replace: true });

      } else {
        // ── EMPLOYEE LOGIN ─────────────────────────────────────────────────
        const payload = {
          email:    formData.email.trim(),
          password: formData.password,
        };

        let res, data;
        try {
          res  = await fetch(getLoginApi(), {
            method:  "POST",
            headers: { "Content-Type": "application/json" },
            body:    JSON.stringify(payload),
          });
          data = await res.json();
        } catch (networkErr) {
          throw new Error("network");
        }

        if (!res.ok || !data.success) {
          throw new Error(data?.message || "login failed");
        }

        const token =
          data?.data?.token ||
          data?.token       ||
          data?.data?.accessToken ||
          data?.accessToken;

        if (!token) throw new Error("token missing");

        const role = String(
          data?.data?.role     ||
          data?.data?.userRole ||
          data?.role           ||
          "EMPLOYEE"
        ).toUpperCase();

        const uid = data?.data?.userId || data?.data?.id || data?.userId || "";

        localStorage.setItem("token",        `Bearer ${token}`);
        localStorage.setItem("userId",       String(uid));
        localStorage.setItem("employeeName", data?.data?.fullName || data?.data?.name || "");
        localStorage.setItem("employeeId",   data?.data?.employeeId || "");
        localStorage.setItem("role",         role);
        localStorage.setItem("userRole",     role);
        saveCommonData(data?.data || data || {});

        seedCurrentPage(role);
        navigate(getPostLoginDestination(), { replace: true });
      }
    } catch (err) {
      // Always map to secure, friendly message — never expose field names
      setError(getSecureErrorMessage(err.message || "", activeTab));
    } finally {
      setLoading(false);
    }
  };

  // ─────────────────────────────────────────────────────────────────────────
  //  RENDER
  // ─────────────────────────────────────────────────────────────────────────
  return (
    <div style={{ minHeight: "100vh", background: "#f7f8fa" }}>
      <style>{`
        @import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600&display=swap');
        *, *::before, *::after { font-family: 'DM Sans', sans-serif; box-sizing: border-box; }
        .sora { font-family: 'Sora', sans-serif !important; }
        @keyframes floatA   { 0%,100%{transform:translateY(0) rotate(-1deg)} 50%{transform:translateY(-11px) rotate(1deg)} }
        @keyframes floatB   { 0%,100%{transform:translateY(0) rotate(1deg)}  50%{transform:translateY(9px) rotate(-1deg)} }
        @keyframes floatC   { 0%,100%{transform:translateY(0)} 50%{transform:translateY(-8px)} }
        @keyframes fadeUp   { from{opacity:0;transform:translateY(18px)} to{opacity:1;transform:translateY(0)} }
        @keyframes ping-dot { 0%,100%{opacity:1;transform:scale(1)} 50%{opacity:.25;transform:scale(2.2)} }
        @keyframes gp       { 0%,100%{opacity:.25} 50%{opacity:.55} }
        @keyframes spin-loader { from{transform:rotate(0deg)} to{transform:rotate(360deg)} }
        @keyframes slideInError { from{opacity:0;transform:translateY(-6px)} to{opacity:1;transform:translateY(0)} }
        .fu1 { animation: fadeUp .45s ease both .05s }
        .fu2 { animation: fadeUp .45s ease both .15s }
        .fu3 { animation: fadeUp .45s ease both .25s }
        .fu4 { animation: fadeUp .45s ease both .35s }
        .fu5 { animation: fadeUp .45s ease both .45s }
        .lg-input {
          width: 100%; border: 1.5px solid #e5e7eb; border-radius: 12px;
          background: #fff; padding: 11px 14px 11px 42px; font-size: 14px;
          color: #0D1F2D; outline: none; transition: border-color .2s, box-shadow .2s;
        }
        .lg-input::placeholder { color: #9ca3af; }
        .lg-input:focus { border-color: #FF6B35; box-shadow: 0 0 0 3px rgba(255,107,53,.1); }
        .coral-btn {
          width: 100%;
          background: linear-gradient(135deg,#FF6B35 0%,#FF5722 50%,#ff7043 100%);
          background-size: 200% auto; color: #fff; font-weight: 800; font-size: 15px;
          padding: 13px; border-radius: 14px; border: none; cursor: pointer;
          box-shadow: 0 4px 24px rgba(255,107,53,.38);
          transition: transform .22s, box-shadow .22s, background-position .4s;
          display: flex; align-items: center; justify-content: center; gap: 8px;
        }
        .coral-btn:hover    { transform: translateY(-2px); box-shadow: 0 10px 32px rgba(255,107,53,.5); background-position: right center; }
        .coral-btn:disabled { opacity: .65; cursor: not-allowed; transform: none; }
        .tab-btn { flex: 1; padding: 9px; border-radius: 10px; font-size: 12px; font-weight: 700; cursor: pointer; border: none; transition: all .2s; }
        .error-banner { animation: slideInError .3s ease both; }
        @media (max-width: 767px) {
          .login-layout .lg-photo { display: none !important; }
          .login-layout > div:last-child { flex: 1 1 100% !important; padding: 28px 20px !important; }
        }
      `}</style>

      {/* ── HEADER ───────────────────────────────────────────────────────── */}
      <header style={{ background: "#fff", borderBottom: "1px solid #f0f0f0", position: "sticky", top: 0, zIndex: 100, boxShadow: "0 1px 10px rgba(0,0,0,.05)" }}>
        <nav style={{ width: "100%", margin: "0 auto", padding: "0 clamp(16px, 3vw, 48px)", height: 64, display: "flex", alignItems: "center", justifyContent: "space-between" }}>
          <div style={{ display: "flex", alignItems: "center", gap: 9 }}>
            {activeTab === "company" ? <span aria-hidden="true" style={{ width: 32, height: 32, display: "grid", placeItems: "center", borderRadius: 10, background: "#f1f5f9", color: "#475569", fontWeight: 800 }}>C</span> : <><img src="/SamayaHRSidebar.png" alt="SamayaHR" style={{ width: 32, height: 32, borderRadius: 10, objectFit: "contain" }} onError={e=>{e.target.style.display="none";}} /><span className="sora" style={{ fontWeight: 900, fontSize: 20, color: "#0d1f2d" }}>Samaya<span style={{ color: "#ff6b35" }}>HR</span></span></>}
          </div>
          <button
            onClick={() => navigate("/")}
            style={{ display: "flex", alignItems: "center", gap: 6, fontSize: 13, fontWeight: 600, color: "#6b7280", background: "none", border: "1.5px solid #e5e7eb", borderRadius: 10, padding: "7px 16px", cursor: "pointer", transition: "all .2s" }}
            onMouseEnter={e => { e.currentTarget.style.borderColor = "#FF6B35"; e.currentTarget.style.color = "#FF6B35"; }}
            onMouseLeave={e => { e.currentTarget.style.borderColor = "#e5e7eb"; e.currentTarget.style.color = "#6b7280"; }}>
            <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24" strokeWidth="2.5"><path strokeLinecap="round" strokeLinejoin="round" d="M10 19l-7-7m0 0l7-7m-7 7h18" /></svg>
            Back to Home
          </button>
        </nav>
      </header>

      {/* ── BODY ─────────────────────────────────────────────────────────── */}
      <div style={{ width: "100%", margin: "0 auto", padding: "24px clamp(16px, 2vw, 32px) 32px" }}>
        <div className="login-layout" style={{ display: "flex", borderRadius: 28, overflow: "hidden", boxShadow: "0 20px 70px rgba(13,31,45,.15)" }}>

          {/* ── LEFT PANEL ─────────────────────────────────────────────── */}
          <div className="lg-photo" style={{ width: "55%", flexShrink: 0, background: "#f4f6fa", position: "relative", overflow: "hidden", minHeight: 560 }}>
            <div style={{ display: "none" }}>
            <div style={{ position: "absolute", top: -80, left: -60, width: 360, height: 360, borderRadius: "50%", filter: "blur(90px)", background: "rgba(255,107,53,0.28)", pointerEvents: "none", zIndex: 1, animation: "gp 4s ease-in-out infinite" }} />
            <div style={{ position: "absolute", bottom: -60, right: -40, width: 300, height: 300, borderRadius: "50%", filter: "blur(80px)", background: "rgba(255,60,10,0.22)", pointerEvents: "none", zIndex: 1, animation: "gp 4s ease-in-out infinite 1s" }} />
            <div style={{ position: "absolute", top: 0, right: 0, width: 1, height: "100%", background: "linear-gradient(to bottom,transparent,rgba(255,107,53,0.45) 30%,rgba(255,107,53,0.45) 70%,transparent)", zIndex: 20, pointerEvents: "none" }} />

            <HROrbitScene />

            <MCard style={{ top: 26, left: 18, animation: "floata 4.5s ease-in-out infinite" }}   icon="💸" title="Payroll Done"   sub="✓ 248 employees"     subColor="#4ade80" />
            <MCard style={{ bottom: 52, right: 14, animation: "floatb 5.5s ease-in-out infinite" }} icon="⏰" title="Team Check-In" sub="48 / 50 present"     subColor="#fbbf24" />
            <MCard style={{ top: "43%", right: 12, animation: "floatc 6s ease-in-out infinite" }}  icon="🏖️" title="Leave Approved" sub="3 requests · instant" subColor="#fb923c" />

            <div style={{ position: "absolute", top: "50%", left: "50%", transform: "translate(-50%,-50%)", zIndex: 5, pointerEvents: "none", width: 36, height: 36, borderRadius: 11, background: "rgba(8,3,1,0.96)", border: "1.5px solid rgba(255,107,53,0.9)", display: "flex", alignItems: "center", justifyContent: "center", boxShadow: "0 0 22px rgba(255,107,53,0.7)" }}>
              {activeTab !== "company" && <img src={logo} alt="SamayaHR" style={{ width: 22, height: 22, objectFit: "contain" }} />}
            </div>
            <div style={{ position: "absolute", top: 20, left: "50%", transform: "translatex(-50%)", zIndex: 10 }}>
              <div style={{ display: "inline-flex", alignItems: "center", gap: 7, background: "rgba(255,107,53,.14)", border: "1px solid rgba(255,107,53,.3)", borderRadius: 999, padding: "5px 14px" }}>
                <span style={{ width: 6, height: 6, borderRadius: "50%", background: "#ff6b35", display: "inline-block", animation: "ping-dot 1.8s ease-in-out infinite" }} />
                <span style={{ fontSize: 10, fontWeight: 700, letterSpacing: ".1em", color: "#ff6b35", textTransform: "uppercase", whiteSpace: "nowrap" }}>Live · Secure Access</span>
              </div>
            </div>
          </div>

          {/* ── RIGHT PANEL ────────────────────────────────────────────── */}
            <img src={showForm ? "/assets/homepage/workplace_square_HD.jpg" : "/assets/homepage/workspace_square_HD.jpg"} alt={showForm ? "Coworkers Collaborating At A Laptop In A Bright Office" : "People Working Together In A Modern Workspace"} style={{ position: "absolute", inset: 0, width: "100%", height: "100%", minHeight: 560, objectFit: "contain", objectPosition: "center", background: "#f4f6fa" }} />
          </div>

          <div style={{ flex: 1, background: "#fff", padding: "44px 40px", display: "flex", flexDirection: "column", justifyContent: "center", overflowY: "auto" }}>
            <div style={{ maxWidth: 360, margin: "0 auto", width: "100%" }}>

              {/* Header */}
              <div className="fu1" style={{ marginBottom: 24 }}>
                <div style={{ display: "flex", alignItems: "center", gap: 10, marginBottom: 12 }}>
                  <div style={{ width: 44, height: 44, borderRadius: 13, background: "#FF6B35", display: "flex", alignItems: "center", justifyContent: "center", boxShadow: "0 4px 16px rgba(255,107,53,.3)", flexShrink: 0, position: "relative" }}>
                    <img src={logo} alt="SamayaHR" style={{ width: 30, height: 30, objectFit: "contain", filter: "brightness(0) invert(1)" }} />
                    <div style={{ position: "absolute", top: -2, right: -2, width: 11, height: 11, borderRadius: "50%", background: "#22c55e", border: "2px solid #fff" }} />
                  </div>
                  <div>
                    <h3 className="sora" style={{ fontSize: 22, fontWeight: 900, color: "#0d1f2d", margin: 0 }}>
                      {showForm ? "Sign In To Workspace" : "Welcome Back 👋"}
                    </h3>
                    <p style={{ fontSize: 12, color: "#9ca3af", margin: "3px 0 0" }}>
                      {activeTab === "company" ? "Enter Your Company Credentials To Continue." : "Takes 10 Seconds · Pick Up Where You Left Off."}
                    </p>
                  </div>
                </div>
              </div>

              {/* ── LANDING STATE ── */}
              {!showForm ? (
                <>
                  <div style={{ borderRadius: 16, overflow: "hidden", marginBottom: 18, border: "1.5px solid rgba(255,107,53,0.18)", boxShadow: "0 4px 24px rgba(255,107,53,0.1)", position: "relative", height: 180 }}>
                    <video autoPlay muted loop playsInline poster="/assets/homepage/samayahr_hero_wide.jpg" aria-label="SamayaHR workplace preview" style={{ width: "100%", height: "100%", display: "block", objectFit: "cover" }}>
                      <source src="/Vedio_Animation/workspace-entry.mp4" type="video/mp4" />
                    </video>
                    <div style={{ position: "absolute", bottom: 12, left: "50%", transform: "translatex(-50%)", display: "flex", alignItems: "center", gap: 6, background: "rgba(255,255,255,0.9)", border: "1px solid rgba(255,107,53,0.25)", borderRadius: 999, padding: "4px 14px", whiteSpace: "nowrap" }}>
                      <span style={{ width: 6, height: 6, borderRadius: "50%", background: "#ff6b35", animation: "ping-dot 1.6s ease-in-out infinite" }} />
                      <span style={{ fontSize: 11, fontWeight: 700, color: "#ff6b35" }}>Company Access</span>
                    </div>
                  </div>
                  <button className="fu4 coral-btn" onClick={() => setShowForm(true)}>
                    Access My Workspace
                    <svg width="15" height="15" fill="none" stroke="Currentcolor" viewBox="0 0 24 24" strokeWidth="2.5"><path strokeLinecap="round" strokeLinejoin="round" d="M13 7L5 5M0 0L-5 5M5-5H6" /></svg>
                  </button>
                  <p className="fu5" style={{ textAlign: "center", marginTop: 14, fontSize: 12, color: "#9ca3af" }}>
                    New here?{" "}
                    <a href="/solutions/bookdemo" style={{ color: "#ff6b35", fontWeight: 700, textDecoration: "none" }}>Get A Free Personalised Demo →</a>
                  </p>
                  <div style={{ display: "flex", flexWrap: "wrap", gap: 14, background: "#f7f8fa", borderRadius: 12, padding: "11px 14px", marginTop: 16 }}>
                    {[["🔒", "Secure & Private"], ["⚡", "Instant Login"]].map(([ic, tx]) => (
                      <div key={tx} style={{ display: "flex", alignItems: "center", gap: 6, fontSize: 12, color: "#6b7280", fontWeight: 500 }}><span>{ic}</span>{tx}</div>
                    ))}
                  </div>
                </>
              ) : (
                <>
                  {/* Tab switcher */}
                  <div className="fu1" style={{ display: "flex", gap: 4, borderRadius: 12, padding: 4, background: "#f3f4f6", marginBottom: 20, border: "1px solid #e5e7eb" }}>
                    {[["employee", "👤 Employee"], ["company", "🏢 Company"]].map(([tab, label]) => (
                      <button key={tab} className="tab-btn"
                        onClick={() => { setActiveTab(tab); setError(null); }}
                        style={{
                          background:  activeTab === tab ? "linear-gradient(135deg,#ff6b35,#ff5722)" : "transparent",
                          color:       activeTab === tab ? "#fff" : "#6b7280",
                          boxShadow:   activeTab === tab ? "0 2px 10px rgba(255,107,53,.3)" : "none",
                        }}>
                        {label}
                      </button>
                    ))}
                  </div>

                  {/* ── SECURE ERROR BANNER ── */}
                  {error && (
                    <div className="error-banner" style={{
                      marginBottom: 14,
                      background: error.bg,
                      border: `1.5px solid ${error.border}`,
                      borderRadius: 12,
                      padding: "11px 14px",
                      display: "flex",
                      alignItems: "flex-start",
                      gap: 10,
                    }}>
                      {/* Left accent bar */}
                      <div style={{ width: 3, borderRadius: 999, background: error.color, alignSelf: "stretch", flexShrink: 0, minHeight: 18 }} />
                      <span style={{ fontSize: 15, flexShrink: 0, marginTop: 1 }}>{error.icon}</span>
                      <div style={{ flex: 1 }}>
                        <p style={{ margin: 0, fontSize: 12.5, fontWeight: 700, color: error.color, lineHeight: 1.5 }}>
                          {error.text}
                        </p>
                        <p style={{ margin: "3px 0 0", fontSize: 11, color: error.color, opacity: 0.7, fontWeight: 500 }}>
                          Please verify your details and try again.
                        </p>
                      </div>
                      {/* Dismiss */}
                      <button
                        onClick={() => setError(null)}
                        style={{ background: "none", border: "none", cursor: "pointer", color: error.color, opacity: 0.5, padding: 0, fontSize: 14, flexShrink: 0, marginTop: 1 }}
                        aria-label="Dismiss">✕</button>
                    </div>
                  )}

                  {/* Form */}
                  <form onSubmit={handleSubmit} style={{ display: "flex", flexDirection: "column", gap: 14 }}>

                    {/* Email */}
                    <div className="fu2">
                      <label style={{ display: "block", fontSize: 12, fontWeight: 700, color: "#374151", textTransform: "uppercase", letterSpacing: ".06em", marginBottom: 5 }}>
                        Email address <span style={{ color: "#ff6b35" }}>*</span>
                      </label>
                      <div style={{ position: "relative" }}>
                        <div aria-hidden="true" style={{ position: "absolute", left: 13, top: "50%", transform: "translateY(-50%)", color: "#9ca3af", pointerEvents: "none", display: "flex" }}>
                          <Mail size={15} strokeWidth={1.8} />
                        </div>
                        <input type="email" name="email" className="lg-input"
                          placeholder={activeTab === "Company" ? "Admin@Company.Com" : "You@Company.Com"}
                          value={formData.email} onChange={handleChange} required />
                      </div>
                    </div>

                    {/* Pass code (company) OR Password (employee) */}
                    {activeTab === "company" ? (
                      <div className="fu3">
                        <div style={{ display: "flex", justifyContent: "space-between", marginBottom: 5 }}>
                          <label style={{ fontSize: 12, fontWeight: 700, color: "#374151", textTransform: "uppercase", letterSpacing: ".06em" }}>
                            Company access key <span style={{ color: "#ff6b35" }}>*</span>
                          </label>
                          <a href="mailto:support@samayahr.com" style={{ fontSize: 11, fontWeight: 700, color: "#ff6b35", textDecoration: "none" }}>Request Access →</a>
                        </div>
                        <div style={{ position: "relative" }}>
                          <div style={{ position: "absolute", left: 13, top: "50%", transform: "translatey(-50%)", color: "#9ca3af" }}>
                            <KeyRound size={15} strokeWidth={1.8} />
                          </div>
                          <input type="password" autoComplete="off" name="companyKey" className="lg-input"
                            placeholder="Enter Company Access Key"
                            value={formData.companyKey} onChange={handleChange} required />
                        </div>
                        <p style={{ fontSize: 11, color: "#9ca3af", margin: "6px 0 0", lineHeight: 1.5 }}>
                          Use the company access key provided by your administrator. Contact your company administrator if you need access.
                        </p>
                      </div>
                    ) : (
                      <div className="fu3">
                        <div style={{ display: "flex", justifyContent: "space-between", marginBottom: 5 }}>
                          <label style={{ fontSize: 12, fontWeight: 700, color: "#374151", textTransform: "uppercase", letterSpacing: ".06em" }}>
                            Password <span style={{ color: "#ff6b35" }}>*</span>
                          </label>
                          <a href="/forgot-password" style={{ fontSize: 11, fontWeight: 700, color: "#ff6b35", textDecoration: "none" }}>Forgot Password?</a>
                        </div>
                        <div style={{ position: "relative" }}>
                          <div style={{ position: "absolute", left: 13, top: "50%", transform: "translatey(-50%)", color: "#9ca3af" }}>
                            <LockKeyhole size={15} strokeWidth={1.8} />
                          </div>
                          <input type={showPass ? "text" : "password"} name="password" className="lg-input"
                            placeholder="••••••••" style={{ paddingRight: 42 }}
                            value={formData.password} onChange={handleChange} required />
                          <button type="button" onClick={() => setShowPass(p => !p)}
                            style={{ position: "absolute", right: 13, top: "50%", transform: "translatey(-50%)", background: "none", border: "none", cursor: "pointer", color: "#9ca3af", padding: 0 }}>
                            {showPass ? <EyeOff size={15} strokeWidth={1.8} /> : <Eye size={15} strokeWidth={1.8} />}
                          </button>
                        </div>
                      </div>
                    )}

                    {/* Submit */}
                    <button type="submit" disabled={loading} className="fu4 coral-btn" style={{ marginTop: 4 }}>
                      {loading
                        ? <><svg style={{ animation: "spin-loader 1s linear infinite", width: 15, height: 15 }} fill="none" viewBox="0 0 24 24"><circle style={{ opacity: .25 }} cx="12" cy="12" r="10" stroke="Currentcolor" strokeWidth="4" /><path style={{ opacity: .75 }} fill="Currentcolor" d="M4 12A8 8 0 018-8V0C5.373 0 0 5.373 0 12H4Z" /></svg>Signing In...</>
                        : <>Sign In <ArrowRight size={14} strokeWidth={2.5} /></>
                      }
                    </button>
                  </form>

                  {activeTab !== "company" && googleClientId && <div style={{ marginTop: 18 }}><div style={{ display: "flex", alignItems: "center", gap: 10, marginBottom: 14, color: "#94a3b8", fontSize: 11 }}><span style={{ flex: 1, height: 1, background: "#e5e7eb" }} />Or Sign In With Google<span style={{ flex: 1, height: 1, background: "#e5e7eb" }} /></div><div ref={googleButtonRef} style={{ display: "flex", justifyContent: "center", minHeight: 42 }} /></div>}

                  <button onClick={() => setShowForm(false)} style={{ marginTop: 14, width: "100%", background: "none", border: "none", cursor: "pointer", fontSize: 12, fontWeight: 600, color: "#9ca3af", textAlign: "center" }}>
                    ← Back to sign-in screen
                  </button>
                </>
              )}

              <p className="fu5" style={{ marginTop: 16, textAlign: "center", fontSize: 11, color: "#9ca3af", lineHeight: 1.7 }}>
                By signing in, you agree to our{" "}
                <a href="/terms" style={{ color: "#ff6b35", textDecoration: "none" }}>Terms Of Service</a>{" "}&{" "}
                <a href="/privacy" style={{ color: "#ff6b35", textDecoration: "none" }}>Privacy Policy</a>.
              </p>

            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
