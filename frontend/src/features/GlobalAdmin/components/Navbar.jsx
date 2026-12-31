import React, { useState, useEffect, useRef } from "react";
import { Bell, RefreshCw, LogOut, Settings, ChevronDown } from "lucide-react";
import NotificationBell from "@/features/shared/NotificationBell";
import RolePageSearch from "@/features/shared/RolePageSearch";

function SamayaNavLogo() {
  const [err, setErr] = React.useState(false);
  if (err) {
    return (
      <div style={{
        width: 36, height: 36, borderRadius: 9,
        background: "linear-gradient(135deg,#ff6b35,#ff8c5a)",
        display: "flex", alignItems: "center", justifyContent: "center",
        color: "#fff", fontSize: 14, fontWeight: 900, flexShrink: 0,
      }}>S</div>
    );
  }
  return (
    <img src="/SamayaHRSidebar.png" alt="SamayaHR"
      onError={() => setErr(true)}
      style={{ width: 36, height: 36, borderRadius: 9, objectFit: "contain", flexShrink: 0, boxShadow: "0 2px 8px rgba(0,0,0,.1)" }}
    />
  );
}

export default function Navbar({ navigateTo, onLogout, pageOptions }) {
  const [showProfileMenu, setShowProfileMenu] = useState(false);
  const [showNotifications, setShowNotifications] = useState(false);
  const [adminName, setAdminName] = useState("Admin");
  const [adminEmail, setAdminEmail] = useState("");
  const [notifCount, setNotifCount] = useState(0);
  const profileRef = useRef(null);

  useEffect(() => {
    setAdminName(localStorage.getItem("name") || localStorage.getItem("adminName") || "Global Admin");
    setAdminEmail(localStorage.getItem("email") || localStorage.getItem("adminEmail") || "");
    setNotifCount(Number(localStorage.getItem("notifCount")) || 0);

    const handleClickOutside = (e) => {
      if (profileRef.current && !profileRef.current.contains(e.target)) {
        setShowProfileMenu(false);
        setShowNotifications(false);
      }
    };
    document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, []);

  const initials = adminName
    .split(" ")
    .map((n) => n[0])
    .join("")
    .slice(0, 2)
    .toUpperCase();

  return (
    <header
      className="ga-topbar sticky top-0 z-40 px-6 py-3 flex items-center justify-between gap-4"
      style={{
        background: "rgba(255,255,255,0.97)",
        backdropFilter: "blur(12px)",
        borderBottom: "1px solid rgba(0,0,0,0.07)",
        boxShadow: "0 1px 12px rgba(0,0,0,0.05)",
      }}
    >
      {/* Left: Page context */}
      <div className="ga-nav-context flex flex-row items-center gap-2">
        <SamayaNavLogo />
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest" style={{ color: "#ff6b35" }}>
            SamayaHR
          </p>
        </div>
      </div>

      <RolePageSearch pages={pageOptions} navigateTo={navigateTo} />

      {/* Right: Actions */}
      <div className="ga-nav-actions flex items-center gap-2" ref={profileRef}>

        {/* Refresh */}
        <button
          onClick={() => window.location.reload()}
          className="w-9 h-9 rounded-xl flex items-center justify-center text-slate-500 hover:text-slate-700 hover:bg-slate-100 transition-all"
          title="Refresh"
        >
          <RefreshCw className="w-4 h-4" />
        </button>

        {/* Notifications */}
        <NotificationBell roleGroup="GLOBAL_ADMIN" navigateTo={navigateTo} className="w-9 h-9 rounded-xl flex items-center justify-center text-slate-500 hover:text-slate-700 hover:bg-slate-100 transition-all" />

        {/* Divider */}
        <div className="w-px h-6 mx-1 bg-slate-200" />

        {/* Profile */}
        <div className="relative">
          <button
            onClick={() => { setShowProfileMenu(!showProfileMenu); setShowNotifications(false); }}
            className="flex items-center gap-2.5 pl-1 pr-3 py-1 rounded-xl hover:bg-slate-100 transition-all"
          >
            <div
              className="w-8 h-8 rounded-xl flex items-center justify-center text-white text-xs font-bold flex-shrink-0"
              style={{ background: "linear-gradient(135deg, #0f172a, #1e3a5f)" }}
            >
              {initials}
            </div>
            <div className="text-left hidden sm:block">
              <p className="text-sm font-semibold text-slate-800 leading-tight">{adminName}</p>
              {adminEmail && <p className="text-[11px] text-slate-400 leading-tight">{adminEmail}</p>}
            </div>
            <ChevronDown className="w-3.5 h-3.5 text-slate-400" />
          </button>

          {showProfileMenu && (
            <div className="absolute right-0 mt-2 w-52 rounded-2xl overflow-hidden"
              style={{ background: "#fff", border: "1px solid rgba(0,0,0,0.08)", boxShadow: "0 8px 32px rgba(0,0,0,0.12)" }}>
              <div className="px-4 py-3" style={{ borderBottom: "1px solid rgba(0,0,0,0.06)" }}>
                <p className="text-sm font-semibold text-slate-800">{adminName}</p>
                {adminEmail && <p className="text-xs text-slate-400 mt-0.5">{adminEmail}</p>}
              </div>
              <div className="py-1">
                <button
                  onClick={() => { navigateTo?.("ga_config"); setShowProfileMenu(false); }}
                  className="w-full flex items-center gap-3 px-4 py-2.5 text-sm text-slate-600 hover:bg-slate-50 transition-colors"
                >
                  <Settings className="w-4 h-4" />
                  Settings
                </button>
                <button
                  onClick={() => { setShowProfileMenu(false); onLogout?.(); }}
                  className="w-full flex items-center gap-3 px-4 py-2.5 text-sm font-medium transition-colors"
                  style={{ color: "#ef4444" }}
                  onMouseEnter={e => e.currentTarget.style.background = "#Fef2F2"}
                  onMouseLeave={e => e.currentTarget.style.background = "transparent"}
                >
                  <LogOut className="w-4 h-4" />
                  Sign out
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
