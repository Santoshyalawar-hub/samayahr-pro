import React, { useEffect, useState } from "react";
import { ArrowRight, Building2, CreditCard, FileText, Mail, Settings, Shield, SlidersHorizontal, Wrench } from "lucide-react";
import api from "@/lib/apiClient";

const items = [
  { page: "ga_features", title: "Plans and feature entitlements", description: "Review active subscription plans and control their product features.", icon: SlidersHorizontal, category: "Product access" },
  { page: "ga_paysetup", title: "Salary slip defaults", description: "Configure the platform defaults used for salary slip presentation.", icon: FileText, category: "HR configuration" },
  { page: "ga_maintenance", title: "Maintenance and availability", description: "Publish a maintenance notice and control the platform maintenance filter.", icon: Wrench, category: "Operations" },
  { page: "ga_communications", title: "Platform email", description: "Manage platform templates, delivery settings, and authorized communications.", icon: Mail, category: "Communications" },
  { page: "ga_security", title: "Security and compliance", description: "Review platform activity signals and account access information.", icon: Shield, category: "Security" },
  { page: "ga_audit", title: "System activity logs", description: "Inspect recorded platform events and export the available audit trail.", icon: FileText, category: "Operations" },
];

export default function SystemSettings({ navigateTo }) {
  const [summary, setSummary] = useState({ maintenance: null, planCount: null });
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    Promise.allSettled([
      api.get("/api/platform/maintenance/status"),
      api.get("/api/global-admin/plans"),
    ]).then(([maintenanceResult, plansResult]) => {
      if (!active) return;
      if (maintenanceResult.status === "fulfilled") setSummary(current => ({ ...current, maintenance: maintenanceResult.value.data?.data?.enabled === true }));
      if (plansResult.status === "fulfilled") setSummary(current => ({ ...current, planCount: Array.isArray(plansResult.value.data?.data) ? plansResult.value.data.data.length : 0 }));
      if (maintenanceResult.status === "rejected" && plansResult.status === "rejected") setError("Platform Configuration Status Could Not Be Loaded.");
    });
    return () => { active = false; };
  }, []);

  const summaryCards = [
    { label: "Maintenance", value: summary.maintenance == null ? "Unavailable" : summary.maintenance ? "Active" : "Inactive", icon: Wrench, color: summary.maintenance ? "#C2410C" : "#047857" },
    { label: "Configured plans", value: summary.planCount == null ? "Unavailable" : summary.planCount, icon: CreditCard, color: "#1D4ED8" },
    { label: "Configuration areas", value: items.length, icon: Settings, color: "#7C3AED" },
  ];

  return <section style={{ color: "#0d1f2d", paddingBottom: 32 }}>
    <header style={{ marginBottom: 20 }}><p style={{ margin: "0 0 5px", color: "#00a991", fontSize: 11, fontWeight: 800, textTransform: "uppercase", letterSpacing: ".1em" }}>Platform Control Center</p><h1 style={{ margin: 0, fontSize: 26, fontWeight: 800 }}>Platform Settings</h1><p style={{ maxWidth: 720, margin: "6px 0 0", color: "#64748b", fontSize: 13, lineHeight: 1.55 }}>Open A Configuration Area To Manage Its Saved Platform Settings. These Controls Are Backed By The Corresponding Platform Services.</p></header>
    {error && <div role="alert" style={{ marginBottom: 14, padding: 12, borderRadius: 10, background: "#fef2f2", border: "1px solid #fecaca", color: "#b91c1c", fontSize: 13 }}>{error}</div>}
    <div style={{ display: "grid", gridTemplateColumns: "repeat(3,minmax(0,1fr))", gap: 12, marginBottom: 18 }}>{summaryCards.map(({ label, value, icon: Icon, color }) => <div key={label} style={{ display: "flex", alignItems: "center", gap: 12, padding: 16, borderRadius: 13, border: "1px solid #e8ecf2", background: "#fff" }}><span style={{ display: "grid", placeItems: "center", width: 38, height: 38, borderRadius: 11, background: `${color}12`, color }}><Icon size={18} /></span><div><div style={{ color: "#64748b", fontSize: 11, fontWeight: 700, textTransform: "uppercase", letterSpacing: ".05em" }}>{label}</div><strong style={{ display: "block", marginTop: 3, fontSize: 17 }}>{value}</strong></div></div>)}</div>
    <div className="platform-settings-grid" style={{ display: "grid", gridTemplateColumns: "repeat(2,minmax(0,1fr))", gap: 12 }}>{items.map(({ page, title, description, icon: Icon, category }) => <button key={page} onClick={() => navigateTo?.(page)} style={{ display: "flex", alignItems: "flex-start", gap: 14, textAlign: "left", padding: 18, border: "1px solid #e8ecf2", borderRadius: 14, background: "#fff", color: "#0d1f2d", cursor: "pointer" }}><span style={{ width: 40, height: 40, display: "grid", placeItems: "center", borderRadius: 12, background: "#fff1ea", color: "#ff6b35", flexShrink: 0 }}><Icon size={19} /></span><span style={{ minWidth: 0, flex: 1 }}><small style={{ display: "block", color: "#64748b", fontWeight: 700, textTransform: "uppercase", letterSpacing: ".06em", fontSize: 10 }}>{category}</small><strong style={{ display: "block", marginTop: 4, fontSize: 14 }}>{title}</strong><span style={{ display: "block", marginTop: 5, color: "#64748b", fontSize: 12, lineHeight: 1.5 }}>{description}</span></span><ArrowRight size={16} style={{ marginTop: 4, color: "#94a3b8", flexShrink: 0 }} /></button>)}</div>
    <aside style={{ marginTop: 14, padding: 14, borderRadius: 12, background: "#f5f7fb", color: "#64748b", fontSize: 12, lineHeight: 1.55 }}><Building2 size={15} style={{ verticalAlign: "-3px", marginRight: 6 }} />Tenant-Specific Settings Remain Scoped To Each Company. Global Defaults And Entitlement Changes Are Managed In Their Dedicated Modules Above.</aside>
    <style>{"@media(max-width:760px){.platform-settings-grid{grid-template-columns:minmax(0,1fr)}}"}</style>
  </section>;
}
