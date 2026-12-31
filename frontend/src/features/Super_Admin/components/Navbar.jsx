import React, { useState, useEffect } from "react";
import { useCompanyBranding } from "@/features/shared/useCompanyBranding";
import NotificationBell from "@/features/shared/NotificationBell";
import RolePageSearch from "@/features/shared/RolePageSearch";

const Ic = ({ d, size = 18 }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none"
    stroke="currentColor" strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round">
    {Array.isArray(d) ? d.map((p, i) => <path key={i} d={p} />) : <path d={d} />}
  </svg>
);

const BELL   = "M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9";
const LOGOUT = "M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1";
const CLOCK  = "M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z";

/* Company logo pill — reads cached logo from localStorage */
function CompanyBrandPill({ role }) {
  const { logoUrl, companyName, initials } = useCompanyBranding();
  const [logoErr, setLogoErr] = useState(false);
  useEffect(() => setLogoErr(false), [logoUrl]);

  return (
    <div style={{ display:"flex", flexDirection:"row", alignItems:"center", justifyContent:"flex-start", gap:9, minWidth:0, maxWidth:210, padding:0, borderRadius:0, background:"transparent", boxShadow:"none" }}>
      {logoUrl && !logoErr ? (
        <img src={logoUrl} alt={companyName} onError={() => setLogoErr(true)}
          style={{ width:36, height:36, borderRadius:9, objectFit:"contain", background:"#fff", padding:3, flexShrink:0 }} />
      ) : (
        <div style={{ width:36, height:36, borderRadius:9, flexShrink:0, background:"linear-gradient(135deg, #ff6b35, #f97316)", display:"flex", alignItems:"center", justifyContent:"center", fontSize:14, fontWeight:900, color:"#fff" }}>
          {initials || "C"}
        </div>
      )}
      <div style={{ lineHeight:1.15, overflow:"hidden", maxWidth:155 }}>
        <div className="brand" style={{ fontSize:13, fontWeight:800, color:"#0f172a", overflow:"hidden", textOverflow:"ellipsis", whiteSpace:"nowrap", textAlign:"left", maxWidth:155 }}>{companyName}</div>
      </div>
    </div>
  );
}

export default function TopNav({ onLogout, navigateTo, pageOptions }) {
  const [time, setTime] = useState(new Date());

  useEffect(() => {
    const id = setInterval(() => setTime(new Date()), 1000);
    return () => clearInterval(id);
  }, []);

  const formatted = time.toLocaleTimeString("en-IN", { hour: "2-digit", minute: "2-digit", second: "2-digit" });
  const dateStr   = time.toLocaleDateString("en-IN", { weekday: "short", month: "short", day: "numeric" });

  const role = (() => {
    try { return (localStorage.getItem("role") || "SUPER_ADMIN").toUpperCase(); } catch { return "SUPER_ADMIN"; }
  })();

  return (
    <>
      <style>{`
        @import url('https://fonts.googleapis.com/css2?family=Outfit:wght@600;700;800;900&family=Figtree:wght@400;500;600;700&display=swap');
        .samaya-topnav { font-family: 'Figtree', sans-serif; }
        .samaya-topnav .brand { font-family: 'Outfit', sans-serif; }
        .samaya-topnav .search-input {
          outline: none; background: transparent; border: none;
          font-size: 13px; color: #0f172a; width: 100%;
          font-family: 'Figtree', sans-serif;
        }
        .samaya-topnav .search-input::placeholder { color: #94a3b8; }
        .samaya-topnav .icon-btn {
          width: 38px; height: 38px; border-radius: 10px; border: 1px solid #e2e8f0;
          background: #fff; display: flex; align-items: center; justify-content: center;
          color: #64748b; cursor: pointer; transition: all 0.18s;
          box-shadow: 0 1px 4px rgba(0,0,0,0.06);
        }
        .samaya-topnav .icon-btn:hover {
          background: #f8fafc; border-color: #cbd5e1; color: #0f172a;
          box-shadow: 0 2px 8px rgba(0,0,0,0.1);
        }
        .samaya-topnav .logout-btn {
          display: flex; align-items: center; gap: 8px;
          padding: 8px 18px; border-radius: 10px; border: none; cursor: pointer;
          font-size: 13px; font-weight: 700; color: #fff;
          background: linear-gradient(135deg, #0f172a 0%, #1e293b 50%, #ff6b35 150%);
          box-shadow: 0 4px 14px rgba(255,107,53,0.3);
          transition: all 0.2s; font-family: 'Figtree', sans-serif;
          letter-spacing: 0.02em;
        }
        .samaya-topnav .logout-btn:hover {
          box-shadow: 0 6px 20px rgba(255,107,53,0.45);
          transform: translateY(-1px);
        }
        .samaya-topnav .role-badge {
          font-size: 9px; font-weight: 800; letter-spacing: 0.1em;
          text-transform: uppercase; padding: 2px 8px; border-radius: 99px;
          background: linear-gradient(135deg, rgba(255,107,53,0.12), rgba(251,191,36,0.1));
          color: #ff6b35; border: 1px solid rgba(255,107,53,0.25);
        }
        /* subtle top border accent */
        .samaya-topnav::before {
          content: ''; position: absolute; top: 0; left: 0; right: 0; height: 2px;
          background: linear-gradient(90deg, #ff6b35, #fbbf24, #ff6b35);
        }
        @keyframes nav-in {
          from { opacity: 0; transform: translateY(-8px); }
          to   { opacity: 1; transform: translateY(0); }
        }
        .samaya-topnav { animation: nav-in 0.35s ease forwards; }
        .samaya-topnav { box-sizing:border-box; width:100%; min-width:0; }
        .samaya-topnav > * { min-width:0; }
        .samaya-brand-pill { flex:0 1 auto; min-width:0; max-width:min(34vw,250px); }
        .samaya-brand-pill > div:last-child { min-width:0; max-width:100%; }
        .samaya-clock-pill, .samaya-search-box, .samaya-user-pill, .samaya-logout { flex:0 0 auto; }
        .samaya-user-copy { min-width:0; }
        @media (max-width: 1100px) {
          .samaya-topnav { padding-inline:10px !important; gap:7px !important; }
          .samaya-clock-pill { display:none !important; }
          .samaya-brand-pill { max-width:160px; padding-right:8px !important; }
          .samaya-brand-pill .brand { max-width:90px !important; }
          .samaya-search-box { width:38px !important; height:38px; justify-content:center; padding:6px !important; }
          .samaya-search-box > span { display:none; }
          .samaya-user-pill { padding-right:4px !important; }
          .samaya-user-copy { display:none; }
          .samaya-logout { width:38px; height:38px; justify-content:center; padding:0 !important; }
          .samaya-logout > span { display:none; }
        }
        @media (max-width: 720px) {
          .samaya-topnav { padding-inline:8px !important; gap:6px !important; }
          .samaya-brand-pill { max-width:calc(100% - 205px); padding-right:8px !important; }
          .samaya-brand-pill .brand { max-width:90px !important; font-size:10px !important; }
          .samaya-brand-pill > div > img,
          .samaya-brand-pill > div > div:first-child { width:34px !important; height:34px !important; }
        }
        @media (max-width: 380px) {
          .samaya-brand-pill { max-width:calc(100% - 132px); gap:6px !important; }
          .samaya-brand-pill .role-badge { padding-inline:5px; font-size:8px; }
        }
      `}</style>

      <nav className="samaya-topnav"
        style={{
          position: "sticky", top: 0, zIndex: 100,
          background: "rgba(255,255,255,0.92)",
          backdropFilter: "blur(16px)",
          borderBottom: "1px solid rgba(226,232,240,0.8)",
          boxShadow: "0 1px 20px rgba(15,23,42,0.06)",
          padding: "0 28px",
          height: 72,
          display: "flex", alignItems: "center",
          gap: 16,
        }}>

        {/* ── Left: Brand pill (company logo + name) ── */}
        <div className="samaya-brand-pill"><CompanyBrandPill role={role} /></div>

        {/* ── Live clock ── */}
        <div className="samaya-clock-pill" style={{
          display: "flex", alignItems: "center", gap: 7, padding: "5px 12px",
          borderRadius: 10, background: "#f8fafc", border: "1px solid #e2e8f0",
        }}>
          <Ic d={CLOCK} size={13} />
          <div style={{ fontSize: 11, color: "#64748b", fontWeight: 600 }}>
            <span style={{ color: "#0f172a", fontWeight: 700, fontFamily: "'outfit', monospace" }}>{formatted}</span>
            <span style={{ margin: "0 4px", color: "#cbd5e1" }}>·</span>
            {dateStr}
          </div>
        </div>

        {/* ── Spacer ── */}
        <div style={{ flex: 1 }} />

        <RolePageSearch pages={pageOptions} navigateTo={navigateTo} />

        {/* ── Notification bell ── */}
        <NotificationBell roleGroup="SUPER_ADMIN" navigateTo={navigateTo} className="icon-btn" />

        {/* ── User avatar ── */}
        <div className="samaya-user-pill" style={{
          display: "flex", alignItems: "center", gap: 9,
          padding: "4px 12px 4px 4px",
          borderRadius: 11, background: "#f8fafc",
          border: "1px solid #e2e8f0",
          cursor: "default",
        }}>
          <div style={{
            width: 32, height: 32, borderRadius: 9, flexShrink: 0,
            background: "linear-gradient(135deg, #0f172a, #334155)",
            display: "flex", alignItems: "center", justifyContent: "center",
            fontSize: 11, fontWeight: 800, color: "#fff",
          }}>Sa</div>
          <div className="samaya-user-copy" style={{ lineHeight: 1.2 }}>
            <div style={{ fontSize: 12, fontWeight: 700, color: "#0f172a" }}>Super Admin</div>
          </div>
        </div>

        {/* ── Logout ── */}
        <button className="logout-btn samaya-logout" onClick={onLogout}>
          <Ic d={LOGOUT} size={15} />
          <span>Logout</span>
        </button>
      </nav>
    </>
  );
}
