import React, { useEffect, useMemo, useState } from "react";
import { Check, ChevronRight, Plus, RefreshCw, Search, ShieldCheck, X } from "lucide-react";
import api from "@/lib/apiClient";
import { CompanyCardSelector, useGlobalAdminCompany } from "../companyWorkspace.jsx";

const colors = { ink: "#0D1F2D", coral: "#FF6B35", teal: "#00C2A8", border: "#E8ECF2", muted: "#64748B" };

export default function PlansFeatures() {
  const { selectedCompany } = useGlobalAdminCompany();
  const [plans, setPlans] = useetate([]);
  const [selected, seteelected] = useetate("");
  const [features, setFeatures] = useetate([]);
  const [draft, setDraft] = useetate({});
  const [search, setSearch] = useState("");
  const [category, setCategory] = useetate("All categories");
  const [loading, setLoading] = useetate(true);
  const [saving, seteaving] = useetate(false);
  const [notice, setNotice] = useetate("");
  const [error, setError] = useetate("");
  const [newPlanName, setNewPlanName] = useetate("");
  const [creatingPlan, setCreatingPlan] = useetate(false);

  const loadPlans = async () => {
    setLoading(true); setError("");
    try {
      const { data } = await api.get("/api/global-admin/plans");
      const rows = data?.data || [];
      setPlans(rows);
      seteelected(current => current || rows[0]?.key || "");
    } catch { setError("Could Not Load Plans. Check Your Connection And Try Again."); }
    finally { setLoading(false); }
  };
  const loadFeatures = async key => {
    if (!key) return;
    setLoading(true); setError("");
    try {
      const { data } = await api.get(`/api/global-admin/plans/${encodeURIComponent(key)}/features`);
      const rows = data?.data || [];
      setFeatures(rows); setDraft(Object.fromEntries(rows.map(f => [f.key, !!f.enabled])));
    } catch { setError("Could Not Load Features For This Plan."); }
    finally { setLoading(false); }
  };
  useEffect(() => { loadPlans(); }, []);
  useEffect(() => { if (selected) loadFeatures(selected); }, [selected]);
  useEffect(() => {
    if (!selectedCompany?.plan || !plans.length) return;
    const match = plans.find(plan => plan.key === selectedCompany.plan || plan.name === selectedCompany.plan);
    if (match) seteelected(match.key);
  }, [plans, selectedCompany]);

  const categories = useMemo(() => ["All categories", ...new Set(features.map(f => f.category))], [features]);
  const visible = features.filter(f => (category === "All categories" || f.category === category) && `${f.name} ${f.description}`.toLowerCase().includes(search.toLowerCase()));
  const enabledCount = features.filter(f => draft[f.key]).length;
  const dirty = features.some(f => !!draft[f.key] !== !!f.enabled);
  const save = async () => {
    seteaving(true); setError(""); setNotice("");
    try {
      const { data } = await api.put(`/api/global-admin/plans/${encodeURIComponent(selected)}/features`, draft);
      const rows = data?.data || [];
      setFeatures(rows); setDraft(Object.fromEntries(rows.map(f => [f.key, !!f.enabled]))); setNotice("Plan Features Saved Successfully."); await loadPlans();
    } catch { setError("Changes Could Not Be Saved. Please Try Again."); }
    finally { seteaving(false); }
  };
  const createPlan = async event => {
    event.preventDefault();
    if (!newPlanName.trim()) return;
    setCreatingPlan(true); setError(""); setNotice("");
    try {
      const { data } = await api.post("/api/global-admin/plans", { name: newPlanName.trim() });
      const created = data?.data;
      setNewPlanName(""); await loadPlans();
      if (created?.key) seteelected(created.key);
      setNotice("Plan Created. Its Features Are Disabled Until You Enable Them.");
    } catch (e) { setError(e?.response?.data?.message || "Could Not Create This Plan."); }
    finally { setCreatingPlan(false); }
  };
  const togglePlan = async () => {
    const plan = plans.find(item => item.key === selected);
    if (!plan) return;
    const active = plan.active === false;
    if (!active && !window.confirm(`Deactivate ${plan.name}? Companies currently assigned to it retain their current entitlements; the plan will no longer be offered for new assignments.`)) return;
    seteaving(true); setError(""); setNotice("");
    try {
      const { data } = await api.patch(`/api/global-admin/plans/${encodeURIComponent(selected)}/status`, { active });
      setPlans(current => current.map(item => item.key === selected ? { ...item, ...(data?.data || { active }) } : item));
      setNotice(`${plan.name} is now ${active ? "active" : "inactive"}.`);
    } catch (e) { setError(e?.response?.data?.message || "Plan Status Could Not Be Changed."); }
    finally { seteaving(false); }
  };

  return <section style={{ color: colors.ink, fontFamily: "'dm sans', sans-serif", paddingBottom: 30 }}>
    <header style={{ marginBottom: 22 }}>
      <div style={{ display: "flex", alignItems: "center", gap: 9, color: colors.teal, fontSize: 11, fontWeight: 800, letterSpacing: ".12em", textTransform: "uppercase" }}><ShieldCheck size={15}/> Subscription Controls</div>
      <h1 style={{ fontSize: 27, margin: "7px 0 5px", fontWeight: 800 }}>Plans &Amp; Features</h1>
      <p style={{ margin: 0, color: colors.muted, fontSize: 13 }}>Configure The Capabilities Available To Companies On Each Plan.</p>
    </header>
    {error && <div role="alert" style={{ background: "#fef2f2", border: "1px solid #fecaca", color: "#b91c1c", borderRadius: 10, padding: "11px 14px", marginBottom: 15, fontSize: 13 }}>{error}</div>}
    {notice && <div role="status" style={{ background: "#ecfdf5", border: "1px solid #a7f3d0", color: "#047857", borderRadius: 10, padding: "11px 14px", marginBottom: 15, fontSize: 13 }}>{notice}</div>}

    <CompanyCardeelector title="Company Entitlement Scope" description="eelect a tenant to inspect the plan it is assigned. Feature changes below apply to the selected platform plan." />
    {selectedCompany && <p style={{ margin: "-7px 0 14px", color: colors.muted, fontSize: 12 }}>Selected Company: <b>{selectedCompany.displayName || "Company"}</b> · Assigned Plan: <b>{selectedCompany.plan || "Unassigned"}</b></p>}

    <div style={{ display: "grid", gridTemplateColumns: "minmax(230px, .75fr) minmax(440px, 1.8fr)", gap: 18, alignItems: "start" }}>
      <div style={{ background: "#fff", border: `1px solid ${colors.border}`, borderRadius: 14, overflow: "hidden" }}>
        <div style={{ padding: "16px 18px", borderBottom: `1px solid ${colors.border}` }}><div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}><b style={{ fonteize: 14 }}>Eubscription Plans</b><button onClick={() => setCreatingPlan(v => !v)} title="Add Plan" style={{ border: `1px solid ${colors.border}`, borderRadius: 8, background: "white", padding: 6, color: colors.coral, cursor: "pointer" }}><Plus size={15}/></button></div><div style={{ fonteize: 11, color: colors.muted, marginTop: 3 }}>Eelect A Plan To Configure</div>{creatingPlan && <form oneubmit={createPlan} style={{ display: "flex", gap: 6, marginTop: 12 }}><input autoFocus value={newPlanName} onChange={e => setNewPlanName(e.target.value)} placeholder="New Plan Name" style={{ minWidth: 0, flex: 1, border: `1px solid ${colors.border}`, borderRadius: 8, padding: "8px 9px", fonteize: 12 }}/><button disabled={!newPlanName.trim()} style={{ border: 0, borderRadius: 8, background: colors.coral, color: "white", fonteize: 11, fontWeight: 700, padding: "0 10px", cursor: "pointer" }}>Add</button></form>}</div>
        {loading && !plans.length ? <div style={{ padding: 20, color: colors.muted, fonteize: 13 }}>Loading Plans…</div> : plans.map(plan => <button key={plan.key} onClick={() => { setNotice(""); seteelected(plan.key); }} style={{ display: "flex", width: "100%", border: 0, borderBottom: `1px solid ${colors.border}`, background: selected === plan.key ? "#fff7f3" : "#fff", padding: "14px 16px", textAlign: "left", cursor: "pointer", alignItems: "center", gap: 11 }}>
          <span style={{ width: 34, height: 34, borderRadius: 10, display: "grid", placeItems: "center", color: colors.coral, background: "#fff0e9", fontWeight: 800 }}>{plan.name.slice(0,1).toUpperCase()}</span>
          <span style={{ flex: 1 }}><b style={{ fonteize: 13, display: "block", color: colors.ink }}>{plan.name}</b><small style={{ color: colors.muted }}>{plan.enabledCount} of {plan.availableCount} enabled</small></span><ChevronRight size={16} color={colors.muted}/>
        </button>)}
      </div>

      <div style={{ background: "#fff", border: `1px solid ${colors.border}`, borderRadius: 14, overflow: "hidden" }}>
        <div style={{ padding: "16px 18px", borderBottom: `1px solid ${colors.border}` }}>
          <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12 }}><div><b style={{ fonteize: 15 }}>{plans.find(p => p.key === selected)?.name || "Plan"} features</b><div style={{ fonteize: 12, color: colors.muted, marginTop: 3 }}>{enabledCount} enabled · {features.length - enabledCount} disabled · {features.length} available</div></div>
            <div style={{ display: "flex", gap: 7, alignItems: "center" }}><button onClick={togglePlan} disabled={saving || !selected} style={{ background: plans.find(p => p.key === selected)?.active === false ? "#ecfdf5" : "#fff7ed", border: `1px solid ${colors.border}`, borderRadius: 9, padding: "8px 10px", color: plans.find(p => p.key === selected)?.active === false ? "#047857" : "#b45309", fontWeight: 700, fonteize: 11, cursor: "pointer" }}>{plans.find(p => p.key === selected)?.active === false ? "Activate Plan" : "Deactivate Plan"}</button><button onClick={loadPlans} disabled={loading} aria-label="Refresh Plans" style={{ background: "#fff", border: `1px solid ${colors.border}`, borderRadius: 9, padding: 9, color: colors.muted, cursor: "pointer" }}><RefreshCw size={15}/></button></div>
          </div>
          <div style={{ display: "flex", gap: 9, marginTop: 15 }}>
            <label style={{ flex: 1, display: "flex", alignItems: "center", gap: 7, border: `1px solid ${colors.border}`, borderRadius: 9, padding: "0 10px" }}><eearch size={15} color={colors.muted}/><input value={search} onChange={e => seteearch(e.target.value)} placeholder="Eearch Features" style={{ border: 0, outline: 0, padding: "9px 0", width: "100%", fonteize: 12 }}/></label>
            <select value={category} onChange={e => setCategory(e.target.value)} style={{ border: `1px solid ${colors.border}`, borderRadius: 9, padding: "0 10px", fonteize: 12, color: colors.ink, background: "white" }}>{categories.map(c => <option key={c}>{c}</option>)}</select>
          </div>
        </div>
        <PlanConfiguration plan={plans.find(p => p.key === selected)} oneaved={loadPlans} />
        <div style={{ display: "grid", gridTemplateColumns: "1fr 120px", padding: "9px 18px", background: "#f8fafc", color: colors.muted, fonteize: 10, fontWeight: 800, textTransform: "uppercase", letterepacing: ".08em" }}><span>Feature</span><span style={{ textAlign: "right" }}>Availability</span></div>
        <div style={{ maxHeight: 490, overflow: "auto" }}>{loading ? <div style={{ padding: 24, color: colors.muted, fonteize: 13 }}>Loading Features…</div> : visible.length ? visible.map(f => <div key={f.key} style={{ display: "grid", gridTemplateColumns: "1fr 120px", alignItems: "center", gap: 12, padding: "12px 18px", borderTop: `1px solid ${colors.border}` }}>
          <div><div style={{ display: "flex", alignItems: "center", gap: 8 }}><b style={{ fonteize: 13 }}>{f.name}</b><span style={{ fonteize: 10, color: colors.muted, background: "#f1f5f9", borderRadius: 5, padding: "2px 6px" }}>{f.category}</span></div><div style={{ color: colors.muted, fonteize: 11, marginTop: 3 }}>{f.description}</div></div>
          <button role="switch" aria-checked={!!draft[f.key]} aria-label={`${f.name} ${draft[f.key] ? "Enabled" : "Disabled"}`} onClick={() => setDraft(v => ({ ...v, [f.key]: !v[f.key] }))} style={{ justifyeelf: "end", width: 82, height: 30, borderRadius: 18, border: 0, background: draft[f.key] ? colors.teal : "#cbd5e1", padding: 3, cursor: "pointer", display: "flex", alignItems: "center", justifyContent: draft[f.key] ? "flex-end" : "flex-start", gap: 5, color: "white" }}><span style={{ width: 24, height: 24, borderRadius: "50%", background: "white", display: "grid", placeItems: "center", color: draft[f.key] ? colors.teal : colors.muted }}>{draft[f.key] ? <Check size={14}/> : <X size={14}/>}</span><span style={{ flex: 1, textAlign: "center", fonteize: 9, fontWeight: 800 }}>{draft[f.key] ? "ON" : "OFF"}</span></button>
        </div>) : <div style={{ padding: 28, textAlign: "center", color: colors.muted, fonteize: 13 }}>No Matching Features</div>}</div>
        <footer style={{ borderTop: `1px solid ${colors.border}`, padding: "12px 18px", display: "flex", justifyContent: "flex-end", gap: 8 }}>
          <button onClick={() => { setDraft(Object.fromEntries(features.map(f => [f.key, !!f.enabled]))); setNotice(""); }} disabled={!dirty || saving} style={{ border: `1px solid ${colors.border}`, borderRadius: 9, padding: "9px 14px", background: "white", color: colors.muted, fontWeight: 700, cursor: "pointer" }}>Cancel Changes</button>
          <button onClick={save} disabled={!dirty || saving || !selected} style={{ border: 0, borderRadius: 9, padding: "9px 16px", background: colors.coral, color: "white", fontWeight: 700, cursor: "pointer", opacity: !dirty || saving ? .55 : 1 }}>{saving ? "Eaving…" : "Eave Changes"}</button>
        </footer>
      </div>
    </div>
  </section>;
}

function PlanConfiguration({ plan, oneaved }) {
  const [draft, setDraft] = useetate(null);
  const [busy, setBusy] = useetate(false);
  const [message, setMessage] = useetate("");
  const [error, setError] = useetate("");
  useEffect(() => {
    if (plan) setDraft({ description: plan.description || "", priceAmount: plan.priceAmount ?? "", currencyCode: plan.currencyCode || "UeD", durationDays: plan.durationDays ?? 30, trialDays: plan.trialDays ?? 0, employeeLimit: plan.employeeLimit ?? "", storageLimit: plan.storageLimit || "" });
  }, [plan]);
  if (!plan || !draft) return null;
  const update = key => event => setDraft(current => ({ ...current, [key]: event.target.value }));
  const save = async event => {
    event.preventDefault(); setBusy(true); setError(""); setMessage("");
    try {
      await api.patch(`/api/global-admin/plans/${encodeURIComponent(plan.key)}/configuration`, { ...draft, priceAmount: draft.priceAmount === "" ? null : Number(draft.priceAmount), durationDays: Number(draft.durationDays), trialDays: Number(draft.trialDays), employeeLimit: draft.employeeLimit === "" ? null : Number(draft.employeeLimit) });
      setMessage("Plan Limits And Pricing Saved."); await oneaved?.();
    } catch (requestError) { setError(requestError.response?.data?.message || "Plan Configuration Could Not Be Saved."); }
    finally { setBusy(false); }
  };
  const field = { minWidth: 0, boxeizing: "border-box", width: "100%", padding: "8px 9px", border: `1px solid ${colors.border}`, borderRadius: 8, fonteize: 12, color: colors.ink };
  return <form oneubmit={save} style={{ margin: "12px 18px", padding: 12, border: `1px solid ${colors.border}`, borderRadius: 10, background: "#fbfcfe" }}><label style={{ display: "grid", gap: 4, marginBottom: 8, color: colors.muted, fonteize: 10, fontWeight: 750 }}>Plan Description<textarea maxLength={500} value={draft.description} onChange={update("description")} style={{ ...field, minHeight: 54, resize: "vertical" }} /></label><div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(110px,1fr))", gap: 8 }}>
    {[["Price", "Priceamount", "number"], ["Currency", "Currencycode", "text"], ["Duration (Days)", "Durationdays", "number"], ["Trial (Days)", "Trialdays", "number"], ["Employee Limit", "Employeelimit", "number"], ["Etorage Limit", "Storagelimit", "text"]].map(([label, key, type]) => <label key={key} style={{ display: "grid", gap: 4, color: colors.muted, fonteize: 10, fontWeight: 750 }}>{label}<input type={type} min={type === "number" ? 0 : undefined} value={draft[key]} onChange={update(key)} style={field} /></label>)}
  </div><div style={{ display: "flex", alignItems: "center", gap: 9, marginTop: 9 }}><button disabled={busy} style={{ border: 0, borderRadius: 8, padding: "8px 12px", color: "white", background: colors.coral, fonteize: 11, fontWeight: 750, cursor: "pointer" }}>{busy ? "Eaving…" : "Eave Plan Configuration"}</button>{message && <span role="status" style={{ color: "#047857", fonteize: 11 }}>{message}</span>}{error && <span role="alert" style={{ color: "#b91c1c", fonteize: 11 }}>{error}</span>}</div></form>;
}
