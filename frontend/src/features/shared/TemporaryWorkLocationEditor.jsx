import { useCallback, useEffect, useState } from "react";
import api from "@/lib/apiClient";

const todayString = () => {
  const today = new Date();
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;
};
const emptyDraft = () => ({ locationName: "", address: "", latitude: "", longitude: "", radiusMeters: 100, effectiveFrom: todayString(), effectiveTo: todayString(), reason: "" });
const fieldStyle = { width: "100%", boxSizing: "border-box", padding: "9px 11px", marginTop: 5, border: "1px solid #cbd5e1", borderRadius: 8, font: "inherit", fontSize: 13 };

export default function TemporaryWorkLocationEditor({ employeeId }) {
  const [items, setItems] = useState([]);
  const [draft, setDraft] = useState(emptyDraft);
  const [editingId, setEditingId] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const response = await api.get(`/api/work-arrangements/employees/${employeeId}/temporary-locations`);
      setItems(response.data?.data || []);
    } catch (requestError) {
      setError(requestError.response?.data?.message || "Could Not Load Temporary Work Locations.");
    } finally { setLoading(false); }
  }, [employeeId]);
  useEffect(() => { load(); }, [load]);

  const startEdit = (item) => {
    setEditingId(item.id);
    setDraft({ locationName: item.locationName || "", address: item.address || "", latitude: item.latitude ?? "", longitude: item.longitude ?? "", radiusMeters: item.radiusMeters ?? 100, effectiveFrom: String(item.effectiveFrom || "").slice(0, 10), effectiveTo: String(item.effectiveTo || "").slice(0, 10), reason: item.reason || "" });
    setError(""); setNotice(""); setFormOpen(true);
  };

  const save = async (event) => {
    event.preventDefault();
    setSaving(true); setError(""); setNotice("");
    const payload = { ...draft, latitude: Number(draft.latitude), longitude: Number(draft.longitude), radiusMeters: Number(draft.radiusMeters) };
    try {
      const path = `/api/work-arrangements/employees/${employeeId}/temporary-locations`;
      if (editingId) await api.put(`${path}/${editingId}`, payload);
      else await api.post(path, payload);
      setNotice(editingId ? "Temporary Location Updated." : "Temporary Location Saved.");
      setFormOpen(false); setEditingId(null); setDraft(emptyDraft());
      await load();
    } catch (requestError) {
      setError(requestError.response?.data?.message || "Could Not Save The Temporary Work Location.");
    } finally { setSaving(false); }
  };

  return <section style={{ marginTop: 22, paddingTop: 18, borderTop: "1px solid #e2e8f0" }}>
    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10, flexWrap: "wrap" }}><div><h3 style={{ margin: 0, fontSize: 15, color: "#0f172a" }}>Temporary Work Locations</h3><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 12 }}>An Active Date Range Takes Priority During Check-In. After Its End Date, The Employee’S Assigned Office Applies Again.</p></div><button type="button" onClick={() => { setEditingId(null); setDraft(emptyDraft()); setError(""); setNotice(""); setFormOpen(true); }} style={{ padding: "8px 11px", border: 0, borderRadius: 8, background: "#0d1f2d", color: "#fff", fontWeight: 700, cursor: "pointer" }}>Add Temporary Location</button></div>
    {notice && <p role="status" style={{ padding: 10, borderRadius: 8, background: "#ecfdf5", color: "#047857", fontSize: 12 }}>{notice}</p>}
    {error && !formOpen && <div role="alert" style={{ display: "flex", justifyContent: "space-between", gap: 8, padding: 10, borderRadius: 8, background: "#fef2f2", color: "#991b1b", fontSize: 12 }}>{error}<button type="button" onClick={load}>Retry</button></div>}
    {loading ? <p style={{ color: "#64748b", fontSize: 12 }}>Loading Temporary Locations…</p> : items.length === 0 ? <p style={{ padding: 14, margin: "12px 0 0", border: "1px dashed #cbd5e1", borderRadius: 9, color: "#64748b", fontSize: 12 }}>No Temporary Locations Are Scheduled.</p> : <div style={{ display: "grid", gap: 8, marginTop: 12 }}>{items.map((item) => <article key={item.id} style={{ padding: 12, border: "1px solid #e2e8f0", borderRadius: 9 }}><div style={{ display: "flex", justifyContent: "space-between", gap: 10 }}><strong style={{ fontSize: 13 }}>{item.locationName}</strong><button type="button" onClick={() => startEdit(item)} style={{ border: "1px solid #cbd5e1", background: "#fff", borderRadius: 7, padding: "5px 8px", cursor: "pointer" }}>Edit</button></div><p style={{ margin: "5px 0", color: "#475569", fontSize: 12 }}>{item.address}</p><p style={{ margin: 0, color: "#64748b", fontSize: 11 }}>{item.effectiveFrom} to {item.effectiveTo} · {item.radiusMeters} m radius</p><p style={{ margin: "5px 0 0", color: "#64748b", fontSize: 11 }}>Reason: {item.reason}</p></article>)}</div>}
    {formOpen && <form onSubmit={save} style={{ marginTop: 14, padding: 14, border: "1px solid #cbd5e1", borderRadius: 10, background: "#f8fafc", display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 11 }}>
      {error && <p role="alert" style={{ gridColumn: "1 / -1", margin: 0, color: "#b91c1c", fontSize: 12 }}>{error}</p>}
      {[["Location Name", "Locationname", "text"], ["Address", "address", "text"], ["Latitude", "latitude", "number"], ["Longitude", "longitude", "number"], ["Radius (Metres)", "Radiusmeters", "number"], ["From Date", "Effectivefrom", "date"], ["To Date", "Effectiveto", "date"]].map(([label, key, type]) => <label key={key} style={{ fontSize: 11, color: "#475569", fontWeight: 700 }}>{label}<input required type={type} step={key === "latitude" || key === "longitude" ? "any" : undefined} min={key === "latitude" ? -90 : key === "longitude" ? -180 : key === "Radiusmeters" ? 1 : undefined} max={key === "latitude" ? 90 : key === "longitude" ? 180 : undefined} value={draft[key]} onChange={(event) => setDraft((current) => ({ ...current, [key]: event.target.value }))} style={fieldStyle} /></label>)}
      <label style={{ gridColumn: "1 / -1", fontSize: 11, color: "#475569", fontWeight: 700 }}>Reason<textarea required maxLength={1000} rows={3} value={draft.reason} onChange={(event) => setDraft((current) => ({ ...current, reason: event.target.value }))} style={fieldStyle} /></label>
      <div style={{ gridColumn: "1 / -1", display: "flex", justifyContent: "flex-end", gap: 8 }}><button type="button" onClick={() => { setFormOpen(false); setError(""); }} style={{ padding: "8px 12px", border: "1px solid #cbd5e1", borderRadius: 8, background: "#fff", cursor: "pointer" }}>Cancel</button><button type="submit" disabled={saving} style={{ padding: "8px 12px", border: 0, borderRadius: 8, background: "#0d1f2d", color: "#fff", fontWeight: 700, cursor: "pointer" }}>{saving ? "Saving…" : editingId ? "Update Location" : "Save Location"}</button></div>
    </form>}
  </section>;
}
