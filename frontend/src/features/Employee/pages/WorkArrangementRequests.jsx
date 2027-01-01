import React, { useEffect, useState } from "react";
import { CalendarClock, Clock3, MapPin, Send, BriefcaseBusiness } from "lucide-react";
import api from "@/lib/apiClient";

const MODES = [["wfoEnabled", "WFO"], ["wfhEnabled", "WFH"], ["hybridEnabled", "HYBRID"], ["rotationalEnabled", "ROTATIONAL"], ["flexibleEnabled", "FLEXIBLE"]];
const initialDraft = () => ({ requestType: "WORK_MODE_CHANGE", workMode: "", shiftId: "", primaryOfficeId: "", effectiveFrom: new Date().toISOString().slice(0, 10), scheduleJson: "{}", reason: "" });

export default function WorkArrangementRequests() {
  const [config, setConfig] = useState({ policy: null, offices: [], shifts: [] });
  const [requests, setRequests] = useState([]);
  const [draft, setDraft] = useState(initialDraft);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");

  useEffect(() => {
    let active = true;
    Promise.all([
      api.get("/api/work-arrangements/policy"),
      api.get("/api/work-arrangements/offices"),
      api.get("/api/work-arrangements/shifts"),
      api.get("/api/work-arrangements/requests/mine"),
    ]).then(([policy, offices, shifts, history]) => {
      if (!active) return;
      setConfig({ policy: policy.data?.data || null, offices: offices.data?.data || [], shifts: shifts.data?.data || [] });
      setRequests(history.data?.data || []);
    }).catch((error) => { if (active) setNotice(error.response?.data?.message || "Work arrangement options could not be loaded."); });
    return () => { active = false; };
  }, []);

  const update = (field, value) => setDraft((current) => ({ ...current, [field]: value }));
  const submit = async (event) => {
    event.preventDefault(); setBusy(true); setNotice("");
    try {
      const response = await api.post("/api/work-arrangements/requests", {
        ...draft,
        shiftId: draft.shiftId ? Number(draft.shiftId) : null,
        primaryOfficeId: draft.primaryOfficeId ? Number(draft.primaryOfficeId) : null,
        scheduleJson: draft.scheduleJson || null,
      });
      setRequests((current) => [response.data.data, ...current]);
      setNotice("Your work arrangement request was submitted.");
      setDraft(initialDraft());
    } catch (error) { setNotice(error.response?.data?.message || "Could not submit your request."); }
    finally { setBusy(false); }
  };

  const field = { width: "100%", marginTop: 6, border: "1px solid #dbe3ed", borderRadius: 9, padding: "10px 11px", color: "#0d1f2d", background: "#fff", font: "inherit", boxSizing: "border-box" };
  const label = { display: "block", fontSize: 12, fontWeight: 700, color: "#475569" };
  const policy = config.policy;
  return <main style={{ minHeight: "100vh", padding: "24px", background: "#f5f7fb", color: "#0d1f2d", boxSizing: "border-box" }}>
    <header style={{ margin: "0 auto 18px", maxWidth: 1200 }}>
      <div style={{ display: "flex", alignItems: "center", gap: 12 }}><span style={{ width: 42, height: 42, display: "grid", placeItems: "center", borderRadius: 12, background: "#fff0e9", color: "#ff6b35" }}><CalendarClock size={21}/></span><div><h1 style={{ margin: 0, fontSize: 23 }}>Work Arrangement Requests</h1><p style={{ margin: "5px 0 0", color: "#64748b", fontSize: 13 }}>Request a work mode, shift, or office change and track its review status.</p></div></div>
    </header>
    <div className="employee-work-request-grid" style={{ maxWidth: 1200, margin: "auto", display: "grid", gridTemplateColumns: "minmax(0, 1.2fr) minmax(280px, .8fr)", gap: 16, alignItems: "start" }}>
      <section style={{ background: "#fff", border: "1px solid #e2e8f0", borderRadius: 16, padding: 20, boxShadow: "0 3px 14px rgba(13,31,45,.04)" }}>
        <h2 style={{ margin: "0 0 16px", fontSize: 17 }}>Submit a request</h2>
        {policy?.id ? <form onSubmit={submit} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(190px,1fr))", gap: 14 }}>
          <label style={label}>Request type<select style={field} required value={draft.requestType} onChange={(e) => update("requestType", e.target.value)}><option value="WORK_MODE_CHANGE">Work mode change</option><option value="SHIFT_CHANGE">Shift change</option><option value="OFFICE_CHANGE">Office change</option><option value="TEMPORARY_ARRANGEMENT">Temporary arrangement</option></select></label>
          <label style={label}>Requested mode<select style={field} required value={draft.workMode} onChange={(e) => update("workMode", e.target.value)}><option value="">Select mode</option>{MODES.filter(([key]) => policy[key]).map(([, mode]) => <option key={mode} value={mode}>{mode}</option>)}</select></label>
          {draft.workMode && draft.workMode !== "FLEXIBLE" && <label style={label}><Clock3 size={13} style={{ verticalAlign: "-2px" }}/> Shift<select style={field} required value={draft.shiftId} onChange={(e) => update("shiftId", e.target.value)}><option value="">Select shift</option>{config.shifts.map((item) => <option key={item.id} value={item.id}>{item.shiftName}</option>)}</select></label>}
          {["WFO", "HYBRID", "ROTATIONAL"].includes(draft.workMode) && <label style={label}><MapPin size={13} style={{ verticalAlign: "-2px" }}/> Office<select style={field} required value={draft.primaryOfficeId} onChange={(e) => update("primaryOfficeId", e.target.value)}><option value="">Select office</option>{config.offices.map((item) => <option key={item.id} value={item.id}>{item.officeName}</option>)}</select></label>}
          <label style={label}>Effective date<input style={field} required type="date" value={draft.effectiveFrom} onChange={(e) => update("effectiveFrom", e.target.value)}/></label>
          {["HYBRID", "ROTATIONAL", "FLEXIBLE"].includes(draft.workMode) && <label style={{ ...label, gridColumn: "1/-1" }}>Proposed schedule<textarea style={{ ...field, resize: "vertical" }} required rows={4} value={draft.scheduleJson} onChange={(e) => update("scheduleJson", e.target.value)}/><small style={{ display: "block", marginTop: 5, color: "#64748b", fontWeight: 500 }}>{draft.workMode === "HYBRID" ? 'For each day use WFO, WFH, or OFF. Example: {"MONDAY":"WFO","TUESDAY":"WFH","WEDNESDAY":"WFO","THURSDAY":"WFH","FRIDAY":"WFO","SATURDAY":"OFF","SUNDAY":"OFF"}.' : "Use the schedule format described by your HR team."}</small></label>}
          <label style={{ ...label, gridColumn: "1/-1" }}>Reason<textarea style={{ ...field, resize: "vertical" }} required maxLength={1000} rows={3} value={draft.reason} onChange={(e) => update("reason", e.target.value)}/></label>
          <div style={{ gridColumn: "1/-1", display: "flex", gap: 12, alignItems: "center", flexWrap: "wrap" }}><button disabled={busy} style={{ display: "inline-flex", alignItems: "center", gap: 8, border: 0, borderRadius: 10, padding: "11px 16px", color: "white", fontWeight: 700, background: "linear-gradient(135deg,#10b981,#34d399)", cursor: busy ? "wait" : "pointer", opacity: busy ? .7 : 1 }}><Send size={15}/>{busy ? "Sending…" : "Submit request"}</button>{notice && <span role="status" style={{ fontSize: 13, color: "#475569" }}>{notice}</span>}</div>
        </form> : <p role="status" style={{ margin: 0, color: "#64748b", fontSize: 13 }}>{notice || "Work arrangement settings are not available yet. Please contact your administrator."}</p>}
      </section>
      <section style={{ background: "#fff", border: "1px solid #e2e8f0", borderRadius: 16, padding: 20, boxShadow: "0 3px 14px rgba(13,31,45,.04)" }}>
        <h2 style={{ margin: "0 0 5px", fontSize: 17 }}><BriefcaseBusiness size={17} style={{ verticalAlign: "-3px", marginRight: 8, color: "#ff6b35" }}/>Request history</h2><p style={{ margin: "0 0 14px", color: "#64748b", fontSize: 12 }}>Recent submissions and their approval status.</p>
        {requests.length ? <div style={{ display: "grid", gap: 10 }}>{requests.map((request) => <article key={request.id} style={{ padding: 12, border: "1px solid #e2e8f0", borderRadius: 11, background: "#fbfcfe" }}><div style={{ display: "flex", justifyContent: "space-between", gap: 10, alignItems: "center" }}><strong style={{ fontSize: 12 }}>{String(request.requestType || "Request").replaceAll("_", " ")}</strong><span style={{ borderRadius: 20, padding: "4px 8px", background: String(request.status).toUpperCase() === "APPROVED" ? "#eafaf3" : String(request.status).toUpperCase() === "REJECTED" ? "#fff0f0" : "#fff7e6", color: "#334155", fontSize: 10, fontWeight: 800 }}>{request.status}</span></div><p style={{ margin: "7px 0 0", fontSize: 12, color: "#64748b" }}>{request.proposedWorkMode || "Arrangement"} · Effective {request.effectiveFrom || "date pending"}</p></article>)}</div> : <p style={{ border: "1px dashed #cbd5e1", borderRadius: 10, padding: 14, color: "#64748b", fontSize: 13 }}>You have no work arrangement requests yet.</p>}
      </section>
    </div>
    <style>{"@media(max-width:760px){.employee-work-request-grid{grid-template-columns:1fr!important}}"}</style>
  </main>;
}
