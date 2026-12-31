import { useEffect, useState } from "react";
import api from "@/lib/apiClient";

const nextAssignmentDate = (current) => {
  if (!current) {
    const today = new Date();
    return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;
  }
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);
  tomorrow.setHours(0, 0, 0, 0);
  const start = current?.effectiveFrom ? new Date(`${current.effectiveFrom}T00:00:00`) : null;
  if (start && start >= tomorrow) start.setDate(start.getDate() + 1);
  const date = start && start > tomorrow ? start : tomorrow;
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
};

export default function EmployeeWorkArrangementEditor({ employeeId, onSaved }) {
  const [policy, setPolicy] = useState(null);
  const [offices, setOffices] = useState([]);
  const [shifts, setShifts] = useState([]);
  const [draft, setDraft] = useState({ workMode: "", shiftId: "", primaryOfficeId: "", effectiveFrom: "", scheduleJson: "{}" });
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState("");

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      api.get("/api/work-arrangements/policy"),
      api.get("/api/work-arrangements/offices"),
      api.get("/api/work-arrangements/shifts"),
      api.get(`/api/work-arrangements/employees/${employeeId}/assignments`),
    ]).then(([policyResponse, officesResponse, shiftsResponse, assignmentsResponse]) => {
      if (cancelled) return;
      const assignments = assignmentsResponse.data?.data || [];
      const current = assignments.find(item => !item.effectiveTo) || assignments[0];
      setPolicy(policyResponse.data?.data || null);
      setOffices(officesResponse.data?.data || []);
      setShifts(shiftsResponse.data?.data || []);
      setDraft({
        workMode: current?.workMode || "",
        shiftId: current?.shiftId ? String(current.shiftId) : "",
        primaryOfficeId: current?.primaryOfficeId ? String(current.primaryOfficeId) : "",
        effectiveFrom: nextAssignmentDate(current),
        scheduleJson: current?.scheduleJson || "{}",
      });
    }).catch(error => {
      if (!cancelled) setNotice(error.response?.data?.message || "Work Arrangement Settings Could Not Be Loaded. Check Admin Permissions And Company Policy.");
    }).finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [employeeId]);

  const save = async () => {
    if (!draft.workMode) { setNotice("Select A Work Mode First."); return; }
    if (draft.workMode !== "FLEXIBLE" && !draft.shiftId) { setNotice("Select An Active Company Shift."); return; }
    if (["WFO", "HYBRID", "ROTATIONAL"].includes(draft.workMode) && !draft.primaryOfficeId) { setNotice("Select An Active Company Office For Wfo Rotation Days."); return; }
    setSaving(true); setNotice("");
    try {
      await api.post("/api/work-arrangements/assignments", {
        employeeId: Number(employeeId), workMode: draft.workMode,
        shiftId: draft.shiftId ? Number(draft.shiftId) : null,
        primaryOfficeId: ["WFO", "HYBRID", "ROTATIONAL"].includes(draft.workMode) && draft.primaryOfficeId ? Number(draft.primaryOfficeId) : null,
        effectiveFrom: draft.effectiveFrom,
        scheduleJson: ["HYBRID", "ROTATIONAL", "FLEXIBLE"].includes(draft.workMode) ? draft.scheduleJson : null,
      });
      setNotice(`Work arrangement saved; it takes effect ${draft.effectiveFrom}.`);
      onSaved?.();
    } catch (error) {
      setNotice(error.response?.data?.message || "Could Not Save The Work Arrangement.");
    } finally { setSaving(false); }
  };

  const modes = [["wfoEnabled", "WFO"], ["wfhEnabled", "WFH"], ["hybridEnabled", "HYBRID"], ["rotationalEnabled", "ROTATIONAL"], ["flexibleEnabled", "FLEXIBLE"]];
  const labelStyle = { fontSize: 11, fontWeight: 700, color: "#64748b" };
  return <section style={{ marginTop: 20, padding: 15, border: "1px solid #e8ecf2", borderRadius: 12, background: "#f8fafc" }}>
    <h3 style={{ margin: "0 0 5px", color: "#0d1f2d", fontSize: 14 }}>Work Arrangement</h3>
    <p style={{ margin: "0 0 12px", color: "#64748b", fontSize: 12 }}>Choose When This Arrangement Takes Effect. Set Today For An Unassigned Employee Who Needs To Clock In Now. WFH Does Not Need An Office Or Home Coordinates.</p>
    {loading ? <p style={{ color: "#64748b", fontSize: 12 }}>Loading Company Work Settings…</p> : Policy ? <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 10 }}>
      <label style={labelStyle}>Work Mode<select className="me-select" value={draft.workMode} onChange={event => setDraft(current => ({ ...current, workMode: event.target.value, primaryOfficeId: ["WFO", "HYBRID", "ROTATIONAL"].includes(event.target.value) ? current.primaryOfficeId : "" }))}><option value="">Select Work Mode</option>{modes.filter(([key]) => policy[key]).map(([, mode]) => <option key={mode} value={mode}>{mode}</option>)}</select></label>
      {draft.workMode && draft.workMode !== "FLEXIBLE" && <label style={labelStyle}>Shift<select className="me-select" value={draft.shiftId} onChange={event => setDraft(current => ({ ...current, shiftId: event.target.value }))}><option value="">Select Active Shift</option>{shifts.filter(item => item.active === true).map(item => <option key={item.id} value={item.id}>{item.shiftName} ({item.startTime?.slice(0, 5)}–{item.endTime?.slice(0, 5)})</option>)}</select></label>}
      {["WFO", "HYBRID", "ROTATIONAL"].includes(draft.workMode) && <label style={labelStyle}>Primary Office<select className="me-select" value={draft.primaryOfficeId} onChange={event => setDraft(current => ({ ...current, primaryOfficeId: event.target.value }))}><option value="">Select Active Office</option>{offices.filter(item => item.active === true).map(item => <option key={item.id} value={item.id}>{item.officeName}</option>)}</select></label>}
      <label style={labelStyle}>Effective From<input required className="me-input" type="date" value={draft.effectiveFrom} onChange={event => setDraft(current => ({ ...current, effectiveFrom: event.target.value }))} /></label>
      {["HYBRID", "ROTATIONAL", "FLEXIBLE"].includes(draft.workMode) && <label style={{ ...labelStyle, gridColumn: "1 / -1" }}>Daily Schedule<textarea className="me-input" rows={4} value={draft.scheduleJson} onChange={event => setDraft(current => ({ ...current, scheduleJson: event.target.value }))} /><small style={{ display: "block", marginTop: 4, fontWeight: 400 }}>{draft.workMode === "HYBRID" ? 'Set Every Monday Through Sunday To Wfo, WFH, Or Off. Example: {"Monday":"Wfo","Tuesday":"WFH","Wednesday":"Wfo","Thursday":"WFH","Friday":"Wfo","Saturday":"Off","Sunday":"Off"}.' : draft.workMode === "ROTATIONAL" ? 'Set A Repeating Weekly Cycle. Example: {"Anchordate":"2026-12-28","Rotation":[{"Shiftid":1,"Workmode":"Wfo"},{"Shiftid":2,"Workmode":"WFH"},{"Shiftid":3,"Workmode":"Wfo"}]}. Replace Shift Ids With Active Company Shift Ids.' : "Flexible Schedules Need Checkinstart, Checkinend, Corestart, Coreend, And Dailyworkhours."}</small></label>}
      <button type="button" onClick={save} disabled={saving} style={{ justifySelf: "start", padding: "9px 14px", border: 0, borderRadius: 9, background: "#0d1f2d", color: "#fff", fontSize: 12, fontWeight: 800, cursor: saving ? "wait" : "pointer" }}>{saving ? "Saving…" : "Save Work Arrangement"}</button>
      {notice && <p role="status" style={{ gridColumn: "1 / -1", margin: 0, color: "#475569", fontSize: 12 }}>{notice}</p>}
    </div> : <p role="status" style={{ margin: 0, color: "#64748b", fontSize: 12 }}>{notice || "Company Work Policy Is Unavailable."}</p>}
  </section>;
}
