import React, { useEffect, useState } from "react";
import { Save, ShieldAlert } from "lucide-react";
import api from "@/lib/apiClient";
import PageShell from "@/components/ui/PageShell";
import { Button, Card } from "@/components/ui/DesignSystem";

const DEFAULT_MESSAGE = "SamayaHR is currently undergoing scheduled maintenance. We are working to improve your experience. Please try again later. Thank you for your patience.";
export default function MaintenanceMode() {
  const [form, setForm] = useState({ enabled: false, message: DEFAULT_MESSAGE, estimatedCompletionAt: "" });
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  useEffect(() => { api.get("/api/platform/maintenance/status").then(r => {
    const data = r.data?.data;
    if (data) setForm({ enabled: Boolean(data.enabled), message: data.message || DEFAULT_MESSAGE, estimatedCompletionAt: data.estimatedCompletionAt || "" });
  }).catch(() => setNotice("Could not load maintenance settings.")); }, []);
  const save = async () => {
    const nextEnabled = form.enabled;
    const confirmed = window.confirm(`${nextEnabled ? "Enable" : "Disable"} platform maintenance mode?`);
    if (!confirmed) return;
    setBusy(true); setNotice("");
    try {
      const payload = { ...form, enabled: nextEnabled, estimatedCompletionAt: form.estimatedCompletionAt || null };
      const r = await api.put("/api/global-admin/maintenance", payload);
      setForm({ ...form, enabled: nextEnabled, ...(r.data?.data || {}) });
      setNotice(nextEnabled ? "Maintenance mode is now enabled." : "Maintenance mode is disabled.");
    } catch (e) { setNotice(e.response?.data?.message || "Unable to save maintenance settings."); }
    finally { setBusy(false); }
  };
  return <PageShell title="Maintenance mode" subtitle="Publish a platform notice and restrict non Global Admin access while maintenance is active." className="maintenance-page">
    {notice && <div role="status" style={{ padding: 12, marginBottom: 16, background: "#FFF7ED", borderRadius: 10 }}>{notice}</div>}
    <div className="maintenance-grid" style={{ display: "grid", gridTemplateColumns: "minmax(0,1fr) minmax(260px,.8fr)", gap: 18 }}>
      <Card>
        <label style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 14, padding: "12px 0 18px", fontWeight: 750 }}>Maintenance status <input aria-label="Maintenance mode" type="checkbox" checked={form.enabled} onChange={e => setForm({ ...form, enabled: e.target.checked })}/></label>
        <label style={{ display: "block", fontWeight: 700, margin: "12px 0 8px" }}>Message</label>
        <textarea rows={5} value={form.message} onChange={e => setForm({ ...form, message: e.target.value })} style={{ width: "100%", boxSizing: "border-box", border: "1px solid #CBD5E1", borderRadius: 10, padding: 12, resize: "vertical", font: "inherit" }}/>
        <label style={{ display: "block", fontWeight: 700, margin: "16px 0 8px" }}>Estimated completion (optional)</label>
        <input type="datetime-local" value={form.estimatedCompletionAt ? form.estimatedCompletionAt.slice(0,16) : ""} onChange={e => setForm({ ...form, estimatedCompletionAt: e.target.value })} style={{ width: "100%", boxSizing: "border-box", border: "1px solid #CBD5E1", borderRadius: 10, padding: 12, font: "inherit" }}/>
        <Button disabled={busy} onClick={save} style={{ marginTop: 20, display: "inline-flex", gap: 8, alignItems: "center", cursor: busy ? "wait" : "pointer" }}><Save size={16}/>{busy ? "Saving…" : "Save and publish"}</Button>
      </Card>
      <aside style={{ background: "#F8FAFC", border: "1px solid #E8ECF2", borderRadius: 16, padding: 22 }}><div style={{ display: "flex", gap: 8, alignItems: "center", color: form.enabled ? "#B45309" : "#15803D", fontWeight: 800 }}><ShieldAlert size={18}/>{form.enabled ? "Currently active" : "Currently inactive"}</div><div style={{ marginTop: 20, background: "white", border: "1px solid #E8ECF2", borderRadius: 14, padding: 20, textAlign: "center" }}><h2 style={{ fontSize: 20 }}>We’ll be back soon</h2><p style={{ color: "#64748B", lineHeight: 1.6 }}>{form.message || DEFAULT_MESSAGE}</p>{form.estimatedCompletionAt && <small>Estimated completion: {new Date(form.estimatedCompletionAt).toLocaleString()}</small>}</div></aside>
    </div>
    <style>{"@media(max-width:700px){.maintenance-grid{grid-template-columns:minmax(0,1fr)!important}}"}</style>
  </PageShell>;
}
