import React, { useEffect, useState } from "react";
import { Wrench, LogOut } from "lucide-react";
import api from "@/lib/apiClient";
import { clearSession } from "@/app/authGuard";

export default function MaintenancePage() {
  const [settings, setSettings] = useState(null);
  useEffect(() => {
    let mounted = true;
    const refresh = () => api.get("/api/platform/maintenance/status").then(r => {
      if (mounted) setSettings(r.data?.data || null);
    }).catch(() => {});
    refresh();
    const timer = setInterval(refresh, 15000);
    return () => { mounted = false; clearInterval(timer); };
  }, []);
  const logout = () => { clearSession(); window.location.replace("/login"); };
  const completion = settings?.estimatedCompletionAt
    ? new Date(settings.estimatedCompletionAt).toLocaleString()
    : null;
  return <main style={{ minHeight: "100vh", display: "grid", placeItems: "center", padding: 24, background: "#f4f6fb", color: "#0d1f2d", fontFamily: "inter,system-ui,sans-serif" }}>
    <section style={{ width: "min(100%, 620px)", textAlign: "center", background: "#fff", borderRadius: 24, padding: "clamp(28px,6vw,56px)", boxShadow: "0 20px 60px rgba(13,31,45,.10)" }}>
      <div style={{ width: 64, height: 64, margin: "0 auto 22px", borderRadius: 18, display: "grid", placeItems: "center", color: "#ff6b35", background: "#fff1eb" }}><Wrench size={30}/></div>
      <p style={{ margin: "0 0 8px", color: "#ff6b35", fontSize: 12, fontWeight: 800, letterSpacing: ".14em", textTransform: "uppercase" }}>Service Maintenance</p>
      <h1 style={{ margin: "0 0 14px", fontSize: "clamp(26px,5vw,38px)" }}>We’Ll Be Back Soon</h1>
      <p style={{ color: "#64748b", lineHeight: 1.7, margin: "0 auto", maxWidth: 480 }}>{settings?.message || "The Service Is Currently Undergoing Scheduled Maintenance. Please Try Again Later."}</p>
      {completion && <p style={{ marginTop: 20, color: "#334155", fontWeight: 650 }}>Estimated completion: {completion}</p>}
      <button onClick={logout} style={{ marginTop: 30, display: "inline-flex", alignItems: "center", gap: 8, border: 0, borderRadius: 12, padding: "12px 18px", color: "#fff", background: "#0d1f2d", fontWeight: 700, cursor: "pointer" }}><LogOut size={16}/> Log Out</button>
    </section>
  </main>;
}
