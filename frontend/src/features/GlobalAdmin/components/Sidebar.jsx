import React, { useState } from "react";
import {
  LayoutDashboard, Building2, CreditCard, UserCog, BarChart3,
  Lock, Headphones, FileText, Settings, ChevronLeft, Receipt, SlidersHorizontal,
  Wrench, Mail,
} from "lucide-react";

/* SamayaHR sidebar icon (square mark) */
function SamayaIcon({ size = 44 }) {
  const [err, setErr] = useState(false);
  if (err) {
    return (
      <div style={{
        width: size, height: size, borderRadius: 12,
        background: "linear-gradient(135deg,#FF6B35,#FF8C5A)",
        display: "flex", alignItems: "center", justifyContent: "center",
        color: "#fff", fontSize: Math.round(size * 0.38), fontWeight: 900,
        flexShrink: 0, fontFamily: "'Sora',sans-serif",
        boxShadow: "0 6px 16px rgba(255,107,53,.3)",
      }}>S</div>
    );
  }
  return (
    <img src="/SamayaHRSidebar.png" alt="SamayaHR"
      onError={() => setErr(true)}
      style={{ width: size, height: size, borderRadius: 12, objectFit: "contain", flexShrink: 0,
        boxShadow: "0 4px 14px rgba(0,0,0,.12)" }}
    />
  );
}

const T = {
  coral:  "#FF6B35",
  navy:   "#0D1F2D",
  purple: "#7C3AED",
  border: "#E8ECF2",
  soft:   "#64748B",
};

const NAV_SECTIONS = [
  {
    label: "Platform Overview",
    items: [
      { key: "ga_home",     label: "Dashboard",            Icon: LayoutDashboard },
      { key: "ga_org",      label: "Companies",            Icon: Building2       },
      { key: "ga_reports",  label: "Analytics",            Icon: BarChart3       },
    ],
  },
  {
    label: "SaaS Business Management",
    items: [
      { key: "ga_billing",  label: "Subscriptions",        Icon: CreditCard      },
      { key: "ga_invoices", label: "Billing & Invoices",    Icon: Receipt         },
      { key: "ga_revenue", label: "Revenue Management",     Icon: BarChart3       },
      { key: "ga_features", label: "Plans & Features",      Icon: SlidersHorizontal },
    ],
  },
  {
    label: "Tenant Management",
    items: [
      { key: "ga_users",    label: "User Management",      Icon: UserCog         },
      { key: "ga_paysetup", label: "Salary Slip Settings", Icon: Receipt         },
    ],
  },
  {
    label: "Platform Operations",
    items: [
      { key: "ga_tickets",  label: "Support",              Icon: Headphones      },
      { key: "ga_communications", label: "Email Communications", Icon: Mail },
      { key: "ga_audit",    label: "System Logs",          Icon: FileText        },
      { key: "ga_security", label: "Security & Compliance", Icon: Lock            },
    ],
  },
  {
    label: "Platform Configuration",
    items: [
      { key: "ga_config",   label: "Platform Settings",    Icon: Settings        },
      { key: "ga_account", label: "Account Security", Icon: Lock },
      { key: "ga_maintenance", label: "Maintenance Mode", Icon: Wrench },
    ],
  },
];

const CSS = `
@import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600;700&display=swap');
.gasb * { font-family:'DM Sans',sans-serif; box-sizing:border-box; }
.gasb .fd { font-family:'Sora',sans-serif; }

.gasb-link {
  display:flex; align-items:center; gap:10px; padding:10px 12px;
  border-radius:14px; color:#64748B; font-size:13px; font-weight:600;
  transition:all .18s ease; position:relative;
  border:1px solid transparent; cursor:pointer; background:transparent;
  width:100%; text-align:left;
}
.gasb-link:hover {
  background:linear-gradient(135deg,rgba(255,107,53,.08),rgba(124,58,237,.04));
  color:${T.coral}; border-color:rgba(255,107,53,.10); transform:translateX(2px);
}
.gasb-link.active {
  background:linear-gradient(135deg,rgba(255,107,53,.14),rgba(124,58,237,.06));
  color:${T.navy}; font-weight:800; border-color:rgba(255,107,53,.14);
  box-shadow:inset 3px 0 0 ${T.coral},0 8px 18px rgba(255,107,53,.08);
}
.gasb-link.active .gasb-icon-wrap {
  background:linear-gradient(135deg,${T.coral},#FF8C5A);
  color:#fff; box-shadow:0 6px 14px rgba(255,107,53,.25);
}
.gasb-link.collapsed-link { justify-content:center; padding:11px 0; gap:0; }

.gasb-icon-wrap {
  width:30px; height:30px; border-radius:10px; flex-shrink:0;
  display:flex; align-items:center; justify-content:center;
  transition:all .18s ease; background:rgba(100,116,139,.10); color:inherit;
}
.gasb-link:hover .gasb-icon-wrap { background:rgba(255,107,53,.10); color:${T.coral}; }

.gasb-section-label {
  font-size:9px; font-weight:800; letter-spacing:.14em; text-transform:uppercase;
  color:#94A3B8; padding:8px 12px 6px; display:block;
}

.gasb-collapse-btn {
  position:absolute; top:12px; transform:none; right:8px; z-index:10;
  width:32px; height:32px; border-radius:9px;
  background:linear-gradient(135deg,${T.coral},#FF8C5A);
  color:#fff; border:2.5px solid #fff;
  display:flex; align-items:center; justify-content:center;
  cursor:pointer; box-shadow:0 4px 12px rgba(255,107,53,.30); transition:all .18s ease;
}
.gasb-collapse-btn:hover { transform:scale(1.05); }
`;

export default function Sidebar({ currentPage, navigateTo, layoutCollapsed, onLayoutCollapseChange }) {
  const [localCollapsed, setLocalCollapsed] = useState(false);
  const collapsed = layoutCollapsed ?? localCollapsed;
  const setCollapsed = next => { const value = typeof next === "function" ? next(collapsed) : next; setLocalCollapsed(value); onLayoutCollapseChange?.(value); };

  return (
    <aside className={`gasb${collapsed ? " is-collapsed" : ""}`} style={{
      position:"sticky", top:0, height:"100vh",
      width: collapsed ? 72 : 260,
      background:"#fff",
      borderRight:`1.5px solid ${T.border}`,
      display:"flex", flexDirection:"column",
      transition:"width .25s cubic-bezier(.4,0,.2,1)",
      flexShrink:0, zIndex:40,
      boxShadow:"4px 0 22px rgba(13,31,45,.06)",
      overflow:"hidden",
    }}>
      <style>{CSS}</style>

      {/* LOGO */}
      <div className="gasb-brand-header" style={{
        padding: "8px 42px 8px 12px",
        borderBottom:`1px solid ${T.border}`,
        display:"flex", flexDirection:"row", alignItems:"center", justifyContent:"flex-start", gap:9,
        flexShrink:0,
        background:"linear-gradient(180deg,rgba(255,255,255,1) 0%,rgba(250,251,253,1) 100%)",
      }}>
        {collapsed ? <SamayaIcon size={32} /> : <img src="/SamayaHR.png" alt="SamayaHR" style={{ width: 38, height: 38, objectFit: "contain", flexShrink: 0 }} />}
        <span className="gasb-brand-name" title="SamayaHR">SamayaHR</span>
      </div>

      {/* COLLAPSE TOGGLE */}
      <div style={{ position:"relative", height:0, flexShrink:0 }}>
        <button className="gasb-collapse-btn" onClick={() => setCollapsed(c => !c)} title="Collapse Sidebar">
          <ChevronLeft size={17} />
        </button>
      </div>

      {/* NAV */}
      <nav style={{ flex:1, overflowY:"auto", padding:"12px 8px 8px", display:"flex", flexDirection:"column", gap:2, scrollbarWidth:"none" }}>
        <style>{`.gasb nav::-webkit-scrollbar{display:none}`}</style>
        {NAV_SECTIONS.map(section => (
          <div key={section.label} style={{ marginBottom:6 }}>
            {!collapsed && <span className="gasb-section-label">{section.label}</span>}
            {section.items.map(({ key, label, Icon }) => {
              const active = currentPage === key;
              return (
                <button key={key} onClick={() => navigateTo(key)} title={collapsed ? label : undefined}
                  className={`gasb-link${active ? " active" : ""}$}${collapsed ? " collapsed-link" : ""}`}>
                  <span className="gasb-icon-wrap"><Icon size={15} strokeWidth={active ? 2.2 : 1.8} /></span>
                  {!collapsed && <span style={{ flex:1 }}>{label}</span>}
                  {!collapsed && active && (
                    <span style={{ width:6, height:6, borderRadius:"50%", background:T.coral, flexShrink:0, boxShadow:"0 0 0 4px rgba(255,107,53,.10)" }} />
                  )}
                </button>
              );
            })}
          </div>
        ))}
      </nav>

      {/* FOOTER */}
      <div style={{
        padding: collapsed ? "12px 8px" : "10px 12px 14px",
        borderTop: `1px solid ${T.border}`,
        flexShrink: 0,
        background: "rgba(250,251,253,.8)",
      }}>
        {/* Service health is shown only when it is backed by a health endpoint. */}
        <div style={{
          display: "flex", alignItems: "center",
          gap: collapsed ? 0 : 8,
          justifyContent: collapsed ? "center" : "flex-start",
          padding: collapsed ? "8px 0" : "8px 10px",
          borderRadius: 12,
          background: collapsed ? "transparent" : "#f5f7fb",
          border: collapsed ? "none" : `1px solid ${T.border}`,
          marginBottom: collapsed ? 0 : 8,
        }}>
          {!collapsed && (
            <span style={{ fontSize: 11, fontWeight: 600, color: T.soft, whiteSpace: "nowrap" }}>
              Global administration workspace
            </span>
          )}
        </div>

        {/* Version */}
        {!collapsed && (
          <p style={{ fontSize: 10, color: "#94a3b8", fontWeight: 600, margin: 0, textAlign: "center", letterSpacing: ".04Em" }}>
            v2.0.1 · © {new Date().getFullYear()} ZlabsHR
          </p>
        )}

      </div>
    </aside>
  );
}
