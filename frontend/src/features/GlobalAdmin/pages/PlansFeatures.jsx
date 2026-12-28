import React, { useEffect, useMemo, useState } from "react";
import { Check, ChevronRight, Plus, RefreshCw, Search, ShieldCheck, X } from "lucide-react";
import api from "@/lib/apiClient";

const colors = { ink: "#0D1F2D", coral: "#FF6B35", teal: "#00C2A8", border: "#E8ECF2", muted: "#64748B" };

export default function PlansFeatures() {
  const [plans, setPlans] = useState([]);
  const [selected, setSelected] = useState("");
  const [features, setFeatures] = useState([]);
  const [draft, setDraft] = useState({});
  const [search, setSearch] = useState("");
  const [category, setCategory] = useState("All categories");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  const [newPlanName, setNewPlanName] = useState("");
  const [creatingPlan, setCreatingPlan] = useState(false);

  const loadPlans = async () => {
    setLoading(true); setError("");
    try {
      const { data } = await api.get("/api/global-admin/plans");
      const rows = data?.data || [];
      setPlans(rows);
      setSelected(current => current || rows[0]?.key || "");
    } catch { setError("Could not load plans. Check your connection and try again."); }
    finally { setLoading(false); }
  };
  const loadFeatures = async key => {
    if (!key) return;
    setLoading(true); setError("");
    try {
      const { data } = await api.get(`/api/global-admin/plans/${encodeURIComponent(key)}/features`);
      const rows = data?.data || [];
      setFeatures(rows); setDraft(Object.fromEntries(rows.map(f => [f.key, !!f.enabled])));
    } catch { setError("Could not load features for this plan."); }
    finally { setLoading(false); }
  };
  useEffect(() => { loadPlans(); }, []);
  useEffect(() => { if (selected) loadFeatures(selected); }, [selected]);

  const categories = useMemo(() => ["All categories", ...new Set(features.map(f => f.category))], [features]);
  const visible = features.filter(f => (category === "All categories" || f.category === category) && `${f.name} ${f.description}`.toLowerCase().includes(search.toLowerCase()));
  const enabledCount = features.filter(f => draft[f.key]).length;
  const dirty = features.some(f => !!draft[f.key] !== !!f.enabled);
  const save = async () => {
    setSaving(true); setError(""); setNotice("");
    try {
      const { data } = await api.put(`/api/global-admin/plans/${encodeURIComponent(selected)}/features`, draft);
      const rows = data?.data || [];
      setFeatures(rows); setDraft(Object.fromEntries(rows.map(f => [f.key, !!f.enabled]))); setNotice("Plan features saved successfully."); await loadPlans();
    } catch { setError("Changes could not be saved. Please try again."); }
    finally { setSaving(false); }
  };
  const createPlan = async event => {
    event.preventDefault();
    if (!newPlanName.trim()) return;
    setCreatingPlan(true); setError(""); setNotice("");
    try {
      const { data } = await api.post("/api/global-admin/plans", { name: newPlanName.trim() });
      const created = data?.data;
      setNewPlanName(""); await loadPlans();
      if (created?.key) setSelected(created.key);
      setNotice("Plan created. Its features are disabled until you enable them.");
    } catch (e) { setError(e?.response?.data?.message || "Could not create this plan."); }
    finally { setCreatingPlan(false); }
  };

  return <section style={{ color: colors.ink, fontFamily: "'DM Sans', sans-serif", paddingBottom: 30 }}>
    <header style={{ marginBottom: 22 }}>
      <div style={{ display: "flex", alignItems: "center", gap: 9, color: colors.teal, fontSize: 11, fontWeight: 800, letterSpacing: ".12em", textTransform: "uppercase" }}><ShieldCheck size={15}/> Subscription controls</div>
      <h1 style={{ fontSize: 27, margin: "7px 0 5px", fontWeight: 800 }}>Plans &amp; Features</h1>
      <p style={{ margin: 0, color: colors.muted, fontSize: 13 }}>Configure the capabilities available to companies on each plan.</p>
    </header>
    {error && <div role="alert" style={{ background: "#FEF2F2", border: "1px solid #FECACA", color: "#B91C1C", borderRadius: 10, padding: "11px 14px", marginBottom: 15, fontSize: 13 }}>{error}</div>}
    {notice && <div role="status" style={{ background: "#ECFDF5", border: "1px solid #A7F3D0", color: "#047857", borderRadius: 10, padding: "11px 14px", marginBottom: 15, fontSize: 13 }}>{notice}</div>}

    <div style={{ display: "grid", gridTemplateColumns: "minmax(230px, .75fr) minmax(440px, 1.8fr)", gap: 18, alignItems: "start" }}>
      <div style={{ background: "#fff", border: `1px solid ${colors.border}`, borderRadius: 14, overflow: "hidden" }}>
        <div style={{ padding: "16px 18px", borderBottom: `1px solid ${colors.border}` }}><div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}><b style={{ fontSize: 14 }}>Subscription plans</b><button onClick={() => setCreatingPlan(v => !v)} title="Add plan" style={{ border: `1px solid ${colors.border}`, borderRadius: 8, background: "white", padding: 6, color: colors.coral, cursor: "pointer" }}><Plus size={15}/></button></div><div style={{ fontSize: 11, color: colors.muted, marginTop: 3 }}>Select a plan to configure</div>{creatingPlan && <form onSubmit={createPlan} style={{ display: "flex", gap: 6, marginTop: 12 }}><input autoFocus value={newPlanName} onChange={e => setNewPlanName(e.target.value)} placeholder="New plan name" style={{ minWidth: 0, flex: 1, border: `1px solid ${colors.border}`, borderRadius: 8, padding: "8px 9px", fontSize: 12 }}/><button disabled={!newPlanName.trim()} style={{ border: 0, borderRadius: 8, background: colors.coral, color: "white", fontSize: 11, fontWeight: 700, padding: "0 10px", cursor: "pointer" }}>Add</button></form>}</div>
        {loading && !plans.length ? <div style={{ padding: 20, color: colors.muted, fontSize: 13 }}>Loading plans…</div> : plans.map(plan => <button key={plan.key} onClick={() => { setNotice(""); setSelected(plan.key); }} style={{ display: "flex", width: "100%", border: 0, borderBottom: `1px solid ${colors.border}`, background: selected === plan.key ? "#FFF7F3" : "#fff", padding: "14px 16px", textAlign: "left", cursor: "pointer", alignItems: "center", gap: 11 }}>
          <span style={{ width: 34, height: 34, borderRadius: 10, display: "grid", placeItems: "center", color: colors.coral, background: "#FFF0E9", fontWeight: 800 }}>{plan.name.slice(0,1).toUpperCase()}</span>
          <span style={{ flex: 1 }}><b style={{ fontSize: 13, display: "block", color: colors.ink }}>{plan.name}</b><small style={{ color: colors.muted }}>{plan.enabledCount} of {plan.availableCount} enabled</small></span><ChevronRight size={16} color={colors.muted}/>
        </button>)}
      </div>

      <div style={{ background: "#fff", border: `1px solid ${colors.border}`, borderRadius: 14, overflow: "hidden" }}>
        <div style={{ padding: "16px 18px", borderBottom: `1px solid ${colors.border}` }}>
          <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12 }}><div><b style={{ fontSize: 15 }}>{plans.find(p => p.key === selected)?.name || "Plan"} features</b><div style={{ fontSize: 12, color: colors.muted, marginTop: 3 }}>{enabledCount} enabled · {features.length - enabledCount} disabled · {features.length} available</div></div>
            <button onClick={loadPlans} disabled={loading} aria-label="Refresh plans" style={{ background: "#fff", border: `1px solid ${colors.border}`, borderRadius: 9, padding: 9, color: colors.muted, cursor: "pointer" }}><RefreshCw size={15}/></button>
          </div>
          <div style={{ display: "flex", gap: 9, marginTop: 15 }}>
            <label style={{ flex: 1, display: "flex", alignItems: "center", gap: 7, border: `1px solid ${colors.border}`, borderRadius: 9, padding: "0 10px" }}><Search size={15} color={colors.muted}/><input value={search} onChange={e => setSearch(e.target.value)} placeholder="Search features" style={{ border: 0, outline: 0, padding: "9px 0", width: "100%", fontSize: 12 }}/></label>
            <select value={category} onChange={e => setCategory(e.target.value)} style={{ border: `1px solid ${colors.border}`, borderRadius: 9, padding: "0 10px", fontSize: 12, color: colors.ink, background: "white" }}>{categories.map(c => <option key={c}>{c}</option>)}</select>
          </div>
        </div>
        <div style={{ display: "grid", gridTemplateColumns: "1fr 120px", padding: "9px 18px", background: "#F8FAFC", color: colors.muted, fontSize: 10, fontWeight: 800, textTransform: "uppercase", letterSpacing: ".08em" }}><span>Feature</span><span style={{ textAlign: "right" }}>Availability</span></div>
        <div style={{ maxHeight: 490, overflow: "auto" }}>{loading ? <div style={{ padding: 24, color: colors.muted, fontSize: 13 }}>Loading features…</div> : visible.length ? visible.map(f => <div key={f.key} style={{ display: "grid", gridTemplateColumns: "1fr 120px", alignItems: "center", gap: 12, padding: "12px 18px", borderTop: `1px solid ${colors.border}` }}>
          <div><div style={{ display: "flex", alignItems: "center", gap: 8 }}><b style={{ fontSize: 13 }}>{f.name}</b><span style={{ fontSize: 10, color: colors.muted, background: "#F1F5F9", borderRadius: 5, padding: "2px 6px" }}>{f.category}</span></div><div style={{ color: colors.muted, fontSize: 11, marginTop: 3 }}>{f.description}</div></div>
          <button role="switch" aria-checked={!!draft[f.key]} aria-label={`${f.name} ${draft[f.key] ? "enabled" : "disabled"}`} onClick={() => setDraft(v => ({ ...v, [f.key]: !v[f.key] }))} style={{ justifySelf: "end", width: 82, height: 30, borderRadius: 18, border: 0, background: draft[f.key] ? colors.teal : "#CBD5E1", padding: 3, cursor: "pointer", display: "flex", alignItems: "center", justifyContent: draft[f.key] ? "flex-end" : "flex-start", gap: 5, color: "white" }}><span style={{ width: 24, height: 24, borderRadius: "50%", background: "white", display: "grid", placeItems: "center", color: draft[f.key] ? colors.teal : colors.muted }}>{draft[f.key] ? <Check size={14}/> : <X size={14}/>}</span><span style={{ flex: 1, textAlign: "center", fontSize: 9, fontWeight: 800 }}>{draft[f.key] ? "ON" : "OFF"}</span></button>
        </div>) : <div style={{ padding: 28, textAlign: "center", color: colors.muted, fontSize: 13 }}>No matching features</div>}</div>
        <footer style={{ borderTop: `1px solid ${colors.border}`, padding: "12px 18px", display: "flex", justifyContent: "flex-end", gap: 8 }}>
          <button onClick={() => { setDraft(Object.fromEntries(features.map(f => [f.key, !!f.enabled]))); setNotice(""); }} disabled={!dirty || saving} style={{ border: `1px solid ${colors.border}`, borderRadius: 9, padding: "9px 14px", background: "white", color: colors.muted, fontWeight: 700, cursor: "pointer" }}>Cancel changes</button>
          <button onClick={save} disabled={!dirty || saving || !selected} style={{ border: 0, borderRadius: 9, padding: "9px 16px", background: colors.coral, color: "white", fontWeight: 700, cursor: "pointer", opacity: !dirty || saving ? .55 : 1 }}>{saving ? "Saving…" : "Save changes"}</button>
        </footer>
      </div>
    </div>
  </section>;
}
