import React, { useState, useEffect } from "react";
import { useCompanyBranding } from "@/features/shared/useCompanyBranding";
import NotificationBell from "@/features/shared/NotificationBell";
import RolePageSearch from "@/features/shared/RolePageSearch";

/*
  EmployeeNavbar
  ─────────────────────────────────────────────────────────────────
  • Left  : Company logo (fetched by tenantCode, same as AdminTopNav)
            API: GET /api/global-admin/companies/by-tenant/{tenantCode}
            Response: { data: { logoUrl, name, tenantCode } }
  • Center: pageTitle
  • Right : Logout button
*/

const T = { navy: "#0D1F2D", coral: "#FF6B35", border: "#E8ECF2" };

export default function EmployeeNavbar({ onLogout, navigateTo, pageOptions }) {
  const [logoErr,      setLogoErr]      = useState(false);
  const [scrolled,     setScrolled]     = useState(false);
  const { logoUrl, companyName, initials } = useCompanyBranding();

  /* ── Scroll shadow ── */
  useEffect(() => {
    const fn = () => setScrolled(window.scrollY > 4);
    window.addEventListener("scroll", fn);
    return () => window.removeEventListener("scroll", fn);
  }, []);

  /* ── Fetch company logo by tenantCode ────────────────────────────────────
     Same endpoint as AdminSidebar / AdminTopNav.
     Result cached in localStorage so sidebar + topnav stay in sync.
  ─────────────────────────────────────────────────────────────────────────── */
  useEffect(() => { setLogoErr(false); }, [logoUrl]);

  /* ── Company initials fallback ── */

  const LogoBrand = () => (
      <div style={{ display: "flex", flexDirection: "row", alignItems: "center", justifyContent: "flex-start", gap: 9, minWidth: 0, maxWidth: 190 }}>
      {/* Company logo / initials */}
      <div style={{
        width: 36, height: 36, borderRadius: 10, overflow: "hidden",
        border: `1.5px solid ${T.border}`,
        background: "#fff",
        boxShadow: "0 2px 10px rgba(13,31,45,.07)",
        flexShrink: 0, display: "flex", alignItems: "center", justifyContent: "center",
      }}>
        {logoUrl && !logoErr
          ? <img src={logoUrl} alt={companyName || "Company"}
              onError={() => setLogoErr(true)}
              style={{ width: "100%", height: "100%", objectFit: "contain", padding: 4 }} />
          : <div style={{
              width: "100%", height: "100%", display: "flex",
              alignItems: "center", justifyContent: "center",
              background: "linear-gradient(135deg,#ff6b35,#ff8c5a)",
              color: "#fff", fontSize: 13, fontWeight: 900,
              fontFamily: "'sora',sans-serif",
            }}>{initials}</div>
        }
      </div>

      {/* Company name */}
      <div style={{ lineHeight: 1.2, minWidth: 0, maxWidth: 145 }}>
        <p style={{
          fontSize: 13, fontWeight: 800, color: T.navy,
          fontFamily: "'sora',sans-serif", margin: 0,
          overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap",
        }}>
          {companyName}
        </p>
      </div>
    </div>
  );

  return (
    <>
      <style>{`
        @import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600;700&display=swap');
        .en-nav { font-family: 'DM Sans', sans-serif; }
        .en-nav-left { display:flex; align-items:center; gap:14px; min-width:0; }
        .en-nav-right { display:flex; align-items:center; justify-content:flex-end; gap:12px; flex-shrink:0; }
        .en-logout:hover {
          background: linear-gradient(135deg,#E85A24,#FF6B35) !important;
          box-shadow: 0 10px 22px rgba(255,107,53,.38) !important;
          transform: translateY(-1px);
        }
        .en-nav { width:100%; min-width:0; box-sizing:border-box; }
        @media (max-width: 720px) {
          .en-nav { padding-inline:10px !important; gap:8px !important; }
          .en-nav > h1 { position:static !important; transform:none !important; flex:1 1 auto; min-width:0; max-width:none !important; font-size:13px !important; text-align:center; }
          .en-nav-left { min-width:0; flex:0 1 auto; gap:8px; }
          .en-nav-left > div:first-child { min-width:0; flex:0 1 auto; }
          .en-nav-left > div:first-child > div:first-child { width:36px !important; height:36px !important; }
          .en-nav-left > div:first-child > div:last-child { max-width:90px !important; }
          .en-nav-right { gap:8px; }
          .en-nav-right .en-notification-button { width:36px !important; height:36px !important; flex:0 0 36px; }
          .en-logout { width:40px; height:40px; padding:0 !important; justify-content:center; font-size:0 !important; flex:0 0 40px; }
        }
      `}</style>

      <nav className="en-nav" style={{
        position: "sticky", top: 0, zIndex: 50,
        height: 72,
        padding: "0 24px",
        display: "flex", alignItems: "center", justifyContent: "space-between", gap: 16,
        background: "rgba(255,255,255,0.92)",
        backdropFilter: "blur(14px)",
        borderBottom: `1.5px solid ${T.border}`,
        boxShadow: scrolled ? "0 8px 24px rgba(13,31,45,.08)" : "none",
        transition: "box-shadow .2s",
      }}>

        {/* LEFT — company brand */}
        <div className="en-nav-left"><LogoBrand /></div>

        <RolePageSearch pages={pageOptions} navigateTo={navigateTo} />

        {/* RIGHT — notifications and logout */}
        <div className="en-nav-right">
        <NotificationBell roleGroup="EMPLOYEE" navigateTo={navigateTo} className="en-notification-button" style={{ width: 40, height: 40, display: "grid", placeItems: "center", border: `1px solid ${T.border}`, borderRadius: 10, background: "#fff", color: T.navy, cursor: "pointer", flexShrink: 0 }} />
        <button
          className="en-logout"
          onClick={onLogout}
          style={{
            display: "flex", alignItems: "center", gap: 7,
            padding: "9px 18px", borderRadius: 11, border: "none",
            background: "linear-gradient(135deg,#ff6b35,#ff8c5a)",
            color: "#fff", fontSize: 13, fontWeight: 700, cursor: "pointer",
            boxShadow: "0 6px 16px rgba(255,107,53,.25)",
            transition: "all .18s", fontFamily: "'dm sans',sans-serif",
            flexShrink: 0,
          }}
        >
          <svg width={15} height={15} viewBox="0 0 24 24" fill="none"
            stroke="currentColor" strokeWidth={2.5} strokeLinecap="round" strokeLinejoin="round">
            <path d="M9 21H5a2 2 0 01-2-2V5a2 2 0 012-2h4"/>
            <polyline points="16 17 21 12 16 7"/>
            <line x1="21" y1="12" x2="9" y2="12"/>
          </svg>
          Logout
        </button>
        </div>
      </nav>
    </>
  );
}
