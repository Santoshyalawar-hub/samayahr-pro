import { useEffect, useState } from "react";
import api from "@/lib/apiClient";

const isoDate = (date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
const nextAssignmentDate = (current) => {
  if (!current) return isoDate(new Date());
  const tomorrow = new Date(); tomorrow.setDate(tomorrow.getDate() + 1); tomorrow.setHours(0, 0, 0, 0);
  const starts = current?.effectiveFrom ? new Date(`${current.effectiveFrom}T00:00:00`) : null;
  const today = isoDate(new Date());
  if (current.effectiveFrom > today) return current.effectiveFrom;
  if (current.effectiveTo && current.effectiveTo >= isoDate(tomorrow)) {
    const afterEnd = new Date(`${current.effectiveTo}T00:00:00`); afterEnd.setDate(afterEnd.getDate() + 1); return isoDate(afterEnd);
  }
  return isoDate(tomorrow);
};
const nextHistoryDate = (assignments) => {
  const latest = [...assignments].sort((a, b) => (b.effectiveFrom || "").localeCompare(a.effectiveFrom || ""))[0];
  if (!latest) return isoDate(new Date());
  if (latest.effectiveTo) {
    const next = new Date(`${latest.effectiveTo}T00:00:00`);
    next.setDate(next.getDate() + 1);
    const tomorrow = new Date(); tomorrow.setDate(tomorrow.getDate() + 1); tomorrow.setHours(0, 0, 0, 0);
    return isoDate(next < tomorrow ? tomorrow : next);
  }
  if (latest.effectiveFrom >= isoDate(new Date())) {
    const afterStart = new Date(`${latest.effectiveFrom}T00:00:00`);
    afterStart.setDate(afterStart.getDate() + 1);
    return isoDate(afterStart);
  }
  return nextAssignmentDate(latest);
};
const parseSchedule = (raw) => { try { const value = JSON.parse(raw || "{}"); return value && typeof value === "object" && !Array.isArray(value) ? value : {}; } catch { return {}; } };
const newOverride = (effectiveFrom) => ({ from: effectiveFrom && effectiveFrom > isoDate(new Date()) ? effectiveFrom : isoDate(new Date()), to: "", workMode: "WFO", shiftId: "" });
const WEEKDAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"];
const dayLabel = (day) => day[0] + day.slice(1).toLowerCase();
const weeklyEntry = (schedule, day, index) => {
  const value = schedule[day];
  if (value && typeof value === "object") return { workMode: value.workMode || value.mode || (index < 5 ? "WFO" : "OFF"), shiftId: value.shiftId ? String(value.shiftId) : "" };
  return { workMode: value || (index < 5 ? "WFO" : "OFF"), shiftId: "" };
};

export default function EmployeeWorkArrangementEditor({ employeeId, onSaved }) {
  const [policy, setPolicy] = useState(null);
  const [offices, setOffices] = useState([]);
  const [shifts, setShifts] = useState([]);
  const [draft, setDraft] = useState({ workMode: "", shiftId: "", primaryOfficeId: "", effectiveFrom: "", effectiveTo: "", scheduleJson: "{}" });
  const [dateOverrides, setDateOverrides] = useState([]);
  const [editAssignmentId, setEditAssignmentId] = useState(null);
  const [currentAssignmentId, setCurrentAssignmentId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState("");

  useEffect(() => { setNotice(""); }, [draft, dateOverrides]);

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      api.get("/api/work-arrangements/policy"), api.get("/api/work-arrangements/offices"),
      api.get("/api/work-arrangements/shifts"), api.get(`/api/work-arrangements/employees/${employeeId}/assignments`),
    ]).then(([policyResponse, officesResponse, shiftsResponse, assignmentsResponse]) => {
      if (cancelled) return;
      const assignments = assignmentsResponse.data?.data || [];
      const today = isoDate(new Date());
      const latest = assignments[0] || null;
      const active = assignments.find(item => item.effectiveFrom <= today && (!item.effectiveTo || item.effectiveTo >= today)) || null;
      setCurrentAssignmentId(active?.id || null);
      const schedule = parseSchedule(latest?.scheduleJson || "{}");
      // Date overrides belong to their original dated assignment. Carrying
      // them into a new row would duplicate old days and can change history.
      delete schedule.dateOverrides;
      const scheduleJson = JSON.stringify(schedule);
      setPolicy(policyResponse.data?.data || null);
      setOffices(officesResponse.data?.data || []);
      setShifts(shiftsResponse.data?.data || []);
      setDateOverrides([]);
      // This form appends a new assignment. Existing future rows are not
      // selected for editing implicitly when another week is assigned.
      setEditAssignmentId(null);
      setDraft({
        workMode: latest?.workMode || "", shiftId: latest?.shiftId ? String(latest.shiftId) : "",
        primaryOfficeId: latest?.primaryOfficeId ? String(latest.primaryOfficeId) : "",
        effectiveFrom: nextHistoryDate(assignments), effectiveTo: "", scheduleJson,
      });
    }).catch(error => {
      if (!cancelled) setNotice(error.response?.data?.message || "Work Arrangement Settings Could Not Be Loaded. Check Admin Permissions And Company Policy.");
    }).finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [employeeId]);

  const save = async () => {
    if (!draft.workMode) { setNotice("Select A Work Mode First."); return; }
    if (draft.effectiveTo && draft.effectiveTo < draft.effectiveFrom) { setNotice("Effective To Must Be On Or After Effective From."); return; }
    if (draft.workMode !== "FLEXIBLE" && !draft.shiftId) { setNotice("Select An Active Company Shift."); return; }
    if (["WFO", "HYBRID", "ROTATIONAL"].includes(draft.workMode) && !draft.primaryOfficeId) { setNotice("Select An Active Company Office For Wfo Rotation Days."); return; }
    const outOfRangeOverride = dateOverrides.find(item => item.from && (item.from < draft.effectiveFrom || (draft.effectiveTo && item.from > draft.effectiveTo) || (item.to && (item.to < item.from || (draft.effectiveTo && item.to > draft.effectiveTo)))));
    if (outOfRangeOverride) { setNotice("Date assignments must stay within the arrangement's effective dates, and their end date cannot precede their start date."); return; }
    let schedule = parseSchedule(draft.scheduleJson);
    schedule.dateOverrides = dateOverrides.filter(item => item.from && item.workMode).map(item => ({ ...item, shiftId: item.shiftId ? Number(item.shiftId) : null }));
    setSaving(true); setNotice("");
    try {
      const assignmentPayload = {
        employeeId: Number(employeeId), workMode: draft.workMode,
        shiftId: draft.shiftId ? Number(draft.shiftId) : null,
        primaryOfficeId: ["WFO", "HYBRID", "ROTATIONAL"].includes(draft.workMode) && draft.primaryOfficeId ? Number(draft.primaryOfficeId) : null,
        effectiveFrom: draft.effectiveFrom, effectiveTo: draft.effectiveTo || null,
        scheduleJson: Object.keys(schedule).length ? JSON.stringify(schedule) : null,
      };
      if (editAssignmentId) await api.put(`/api/work-arrangements/assignments/${editAssignmentId}`, assignmentPayload);
      else await api.post("/api/work-arrangements/assignments", assignmentPayload);
      setNotice(`Work arrangement saved; it takes effect ${draft.effectiveFrom}. Previous dates remain in the assignment history.`);
      onSaved?.();
    } catch (error) {
      const reason = error.response?.data?.message || error.response?.data?.error || error.message;
      setNotice(reason ? `Could not save the work arrangement: ${reason}` : "Could not save the work arrangement. Check the server connection and try again.");
    }
    finally { setSaving(false); }
  };

  const endExisting = async () => {
    if (!currentAssignmentId || !draft.effectiveTo) { setNotice("Choose an Effective To date before ending this arrangement."); return; }
    setSaving(true); setNotice("");
    try {
      await api.put(`/api/work-arrangements/assignments/${currentAssignmentId}/end-date`, { effectiveTo: draft.effectiveTo });
      setNotice(`Work arrangement ends on ${draft.effectiveTo}.`);
      setCurrentAssignmentId(null); setEditAssignmentId(null); onSaved?.();
    } catch (error) { setNotice(error.response?.data?.message || "Could Not End The Work Arrangement."); }
    finally { setSaving(false); }
  };

  const modes = [["wfoEnabled", "WFO"], ["wfhEnabled", "WFH"], ["hybridEnabled", "HYBRID"], ["rotationalEnabled", "ROTATIONAL"], ["flexibleEnabled", "FLEXIBLE"]];
  const modeEnabledForDraft = (policyKey) => Boolean(policy?.[policyKey]
    || (draft.workMode === "HYBRID" && policy?.hybridEnabled && ["wfoEnabled", "wfhEnabled"].includes(policyKey)));
  const patchSchedule = (patcher) => setDraft(current => {
    const schedule = parseSchedule(current.scheduleJson);
    return { ...current, scheduleJson: JSON.stringify(patcher(schedule), null, 2) };
  });
  const updateWeeklyEntry = (day, key, value) => patchSchedule(schedule => {
    const index = WEEKDAYS.indexOf(day);
    const previous = weeklyEntry(schedule, day, index);
    schedule[day] = { ...previous, [key]: value };
    if (!schedule[day].shiftId) delete schedule[day].shiftId;
    return schedule;
  });
  const updateRotation = (index, key, value) => patchSchedule(schedule => {
    const rotation = Array.isArray(schedule.rotation) ? [...schedule.rotation] : [];
    rotation[index] = { ...(rotation[index] || { workMode: "WFO" }), [key]: value };
    if (!rotation[index].shiftId) delete rotation[index].shiftId;
    schedule.rotation = rotation;
    return schedule;
  });
  const addDateOverride = () => {
    const item = newOverride(draft.effectiveFrom);
    setDateOverrides(current => [...current, item]);
    if (draft.effectiveTo && item.from > draft.effectiveTo) setDraft(current => ({ ...current, effectiveTo: item.from }));
  };
  const updateDateOverride = (index, key, value) => {
    setDateOverrides(current => current.map((item, rowIndex) => rowIndex === index ? { ...item, [key]: value } : item));
    if ((key === "from" || key === "to") && value && draft.effectiveTo && value > draft.effectiveTo)
      setDraft(current => ({ ...current, effectiveTo: value }));
  };
  const labelStyle = { fontSize: 11, fontWeight: 700, color: "#64748b" };
  const fieldStyle = { display: "block", width: "100%", boxSizing: "border-box", marginTop: 5, padding: "8px 9px", border: "1px solid #cbd5e1", borderRadius: 7, background: "#fff", color: "#0f172a" };
  return <section style={{ marginTop: 20, padding: 15, border: "1px solid #e8ecf2", borderRadius: 12, background: "#f8fafc" }}>
    <h3 style={{ margin: "0 0 5px", color: "#0d1f2d", fontSize: 14 }}>Work Arrangement</h3>
    <p style={{ margin: "0 0 12px", color: "#64748b", fontSize: 12 }}>New changes are versioned from their effective date, preserving past assignments and shift history.</p>
    {loading ? <p style={{ color: "#64748b", fontSize: 12 }}>Loading Company Work Settings…</p> : policy ? <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 10 }}>
      <label style={labelStyle}>Work Mode<select className="me-select" value={draft.workMode} onChange={event => setDraft(current => {
        const workMode = event.target.value;
        const schedule = parseSchedule(current.scheduleJson);
        const hasWeek = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"].every(day => schedule[day]);
        if (workMode === "HYBRID" && !hasWeek) Object.assign(schedule, { MONDAY:"WFO", TUESDAY:"WFO", WEDNESDAY:"WFO", THURSDAY:"WFO", FRIDAY:"WFO", SATURDAY:"OFF", SUNDAY:"OFF" });
        if (workMode === "HYBRID") WEEKDAYS.forEach((day, index) => {
          if (!schedule[day]) schedule[day] = { workMode: index < 5 ? "WFO" : "OFF" };
        });
        if (workMode === "ROTATIONAL" && (!Array.isArray(schedule.rotation) || schedule.rotation.length === 0)) {
          schedule.anchorDate = current.effectiveFrom || isoDate(new Date());
          schedule.rotation = [{ workMode: "WFO", ...(current.shiftId ? { shiftId: Number(current.shiftId) } : {}) }];
        }
        return { ...current, workMode, scheduleJson: JSON.stringify(schedule, null, 2), primaryOfficeId: ["WFO", "HYBRID", "ROTATIONAL"].includes(workMode) ? current.primaryOfficeId : "" };
      })}><option value="">Select Work Mode</option>{modes.filter(([key]) => policy[key]).map(([, mode]) => <option key={mode} value={mode}>{mode}</option>)}</select>{modes.some(([key]) => !policy[key]) && <small style={{ display: "block", marginTop: 5, fontWeight: 400, lineHeight: 1.45 }}>Only enabled modes appear here. To add {modes.filter(([key]) => !policy[key]).map(([, mode]) => mode).join(", ")}, enable them in Work Arrangements → Settings → Company Work Policy, then save.</small>}</label>
      {draft.workMode && draft.workMode !== "FLEXIBLE" && <label style={labelStyle}>Shift<select className="me-select" value={draft.shiftId} onChange={event => setDraft(current => ({ ...current, shiftId: event.target.value }))}><option value="">Select Active Shift</option>{shifts.filter(item => item.active === true).map(item => <option key={item.id} value={item.id}>{item.shiftName} ({item.startTime?.slice(0, 5)}–{item.endTime?.slice(0, 5)})</option>)}</select></label>}
      {["WFO", "HYBRID", "ROTATIONAL"].includes(draft.workMode) && <label style={labelStyle}>Primary Office<select className="me-select" value={draft.primaryOfficeId} onChange={event => setDraft(current => ({ ...current, primaryOfficeId: event.target.value }))}><option value="">Select Active Office</option>{offices.filter(item => item.active === true).map(item => <option key={item.id} value={item.id}>{item.officeName}</option>)}</select></label>}
      <label style={labelStyle}>Effective From<input required className="me-input" type="date" value={draft.effectiveFrom} onChange={event => setDraft(current => ({ ...current, effectiveFrom: event.target.value }))} /></label>
      <label style={labelStyle}>Effective To (Optional)<input className="me-input" type="date" value={draft.effectiveTo} onChange={event => setDraft(current => ({ ...current, effectiveTo: event.target.value }))} /></label>
      {currentAssignmentId && <button type="button" onClick={endExisting} disabled={saving || !draft.effectiveTo} style={{ justifySelf: "start", padding: "8px 12px", border: "1px solid #fecaca", borderRadius: 8, background: "#fff1f2", color: "#b91c1c", fontSize: 11, fontWeight: 800, cursor: saving ? "wait" : "pointer" }}>End Existing Arrangement On This Date</button>}
      {draft.workMode === "HYBRID" && <section style={{ gridColumn: "1 / -1", padding: 11, border: "1px solid #dbe3ec", borderRadius: 10, background: "#fff" }}>
        <strong style={{ display: "block", color: "#0d1f2d", fontSize: 12 }}>Weekly Plan · Repeats Between Effective Dates</strong>
        <small style={{ display: "block", margin: "4px 0 10px", color: "#64748b", fontWeight: 400 }}>Set each weekday to WFO, WFH, or Off. Choose a day-specific shift, or leave it blank to use the assigned shift above.</small>
        <div style={{ display: "grid", gap: 7 }}>{WEEKDAYS.map((day, index) => { const entry = weeklyEntry(parseSchedule(draft.scheduleJson), day, index); return <div key={day} style={{ display: "grid", gridTemplateColumns: "minmax(54px,.55fr) minmax(82px,.8fr) minmax(0,1.5fr)", alignItems: "center", gap: 8 }}>
          <strong style={{ fontSize: 11, color: "#475569" }}>{dayLabel(day)}</strong>
          <select aria-label={`${dayLabel(day)} work mode`} className="me-select" value={entry.workMode} onChange={event => updateWeeklyEntry(day, "workMode", event.target.value)}><option value="WFO" disabled={!modeEnabledForDraft("wfoEnabled")}>WFO</option><option value="WFH" disabled={!modeEnabledForDraft("wfhEnabled")}>WFH</option><option value="OFF">Off</option></select>
          <select aria-label={`${dayLabel(day)} shift`} className="me-select" value={entry.shiftId} disabled={entry.workMode === "OFF"} onChange={event => updateWeeklyEntry(day, "shiftId", event.target.value)}><option value="">Use assigned shift</option>{shifts.filter(item => item.active === true).map(item => <option key={item.id} value={String(item.id)}>{item.shiftName} ({item.startTime?.slice(0, 5)}–{item.endTime?.slice(0, 5)})</option>)}</select>
        </div>; })}</div>
      </section>}
      {draft.workMode === "ROTATIONAL" && <section style={{ gridColumn: "1 / -1", padding: 11, border: "1px solid #dbe3ec", borderRadius: 10, background: "#fff" }}>
        <strong style={{ display: "block", color: "#0d1f2d", fontSize: 12 }}>Repeating Week Cycle · Starts On Anchor Date</strong>
        <label style={{ ...labelStyle, display: "block", marginTop: 8 }}>Cycle Anchor Date<input type="date" className="me-input" value={parseSchedule(draft.scheduleJson).anchorDate || draft.effectiveFrom} onChange={event => patchSchedule(schedule => ({ ...schedule, anchorDate: event.target.value }))} /></label>
        {(Array.isArray(parseSchedule(draft.scheduleJson).rotation) ? parseSchedule(draft.scheduleJson).rotation : []).map((entry, index) => <div key={index} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(112px,1fr))", alignItems: "end", gap: 8, marginTop: 8 }}>
          <strong style={{ paddingBottom: 9, color: "#475569", fontSize: 11 }}>Week {index + 1}</strong>
          <select aria-label={`Week ${index + 1} work mode`} className="me-select" value={entry.workMode || entry.mode || "WFO"} onChange={event => updateRotation(index, "workMode", event.target.value)}><option value="WFO" disabled={!policy.wfoEnabled}>WFO</option><option value="WFH" disabled={!policy.wfhEnabled}>WFH</option><option value="OFF">Off</option></select>
          <select aria-label={`Week ${index + 1} shift`} className="me-select" value={entry.shiftId ? String(entry.shiftId) : ""} disabled={(entry.workMode || entry.mode) === "OFF"} onChange={event => updateRotation(index, "shiftId", event.target.value ? Number(event.target.value) : null)}><option value="">Use assigned shift</option>{shifts.filter(item => item.active === true).map(item => <option key={item.id} value={String(item.id)}>{item.shiftName} ({item.startTime?.slice(0, 5)}–{item.endTime?.slice(0, 5)})</option>)}</select>
          <button type="button" onClick={() => patchSchedule(schedule => ({ ...schedule, rotation: (schedule.rotation || []).filter((_, itemIndex) => itemIndex !== index) }))} style={{ ...fieldStyle, width: "auto", margin: 0, color: "#b91c1c", cursor: "pointer" }}>Remove</button>
        </div>)}
        <button type="button" onClick={() => patchSchedule(schedule => ({ ...schedule, rotation: [...(Array.isArray(schedule.rotation) ? schedule.rotation : []), { workMode: "WFO", ...(draft.shiftId ? { shiftId: Number(draft.shiftId) } : {}) }] }))} style={{ ...fieldStyle, width: "auto", marginTop: 9, fontWeight: 700, cursor: "pointer" }}>Add Week To Cycle</button>
        <small style={{ display: "block", marginTop: 6, color: "#64748b", fontWeight: 400 }}>The cycle repeats until the arrangement's Effective To date. Add one row for each week in the repeating cycle.</small>
      </section>}
      {draft.workMode === "FLEXIBLE" && <label style={{ ...labelStyle, gridColumn: "1 / -1" }}>Flexible Schedule Settings<textarea className="me-input" rows={4} value={draft.scheduleJson} onChange={event => setDraft(current => ({ ...current, scheduleJson: event.target.value }))} /><small style={{ display: "block", marginTop: 4, fontWeight: 400 }}>Enter the required flexible schedule settings as JSON.</small></label>}
      <div style={{ gridColumn: "1 / -1", borderTop: "1px solid #dbe3ec", paddingTop: 12 }}>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 8, flexWrap: "wrap" }}><strong style={{ fontSize: 12, color: "#0d1f2d" }}>Date-wise / Date-range Assignments</strong><button type="button" onClick={addDateOverride} style={{ ...fieldStyle, width: "auto", margin: 0, fontWeight: 700, cursor: "pointer" }}>Add Date Assignment</button></div>
        <p style={{ color: "#64748b", fontSize: 11, margin: "5px 0 9px" }}>Use this for a one-day change or a monthly/date-range change. It takes priority over the weekly plan. Overlapping date ranges are rejected.</p>
        {dateOverrides.map((item, index) => <div key={`${index}-${item.from}`} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(130px,1fr))", alignItems: "end", gap: 8, padding: 9, marginTop: 7, border: "1px solid #e2e8f0", borderRadius: 9, background: "#fff" }}>
          <label style={labelStyle}>From<input type="date" style={fieldStyle} value={item.from || ""} min={draft.effectiveFrom || undefined} onChange={event => updateDateOverride(index, "from", event.target.value)} /></label>
          <label style={labelStyle}>To (same day if blank)<input type="date" style={fieldStyle} value={item.to || ""} min={item.from || draft.effectiveFrom || undefined} onChange={event => updateDateOverride(index, "to", event.target.value)} /></label>
          <label style={labelStyle}>Work Mode<select style={fieldStyle} value={item.workMode || "WFO"} onChange={event => updateDateOverride(index, "workMode", event.target.value)}><option value="OFF">Weekly Off</option>{modes.filter(([key]) => modeEnabledForDraft(key)).map(([, mode]) => <option key={mode} value={mode}>{mode}</option>)}</select></label>
          <label style={labelStyle}>Shift (optional)<select style={fieldStyle} value={item.shiftId || ""} onChange={event => updateDateOverride(index, "shiftId", event.target.value)}><option value="">Use assigned shift</option>{shifts.filter(shift => shift.active === true).map(shift => <option key={shift.id} value={shift.id}>{shift.shiftName}</option>)}</select></label>
          <button type="button" aria-label="Remove date assignment" onClick={() => setDateOverrides(current => current.filter((_, i) => i !== index))} style={{ ...fieldStyle, width: "auto", margin: 0, color: "#b91c1c", cursor: "pointer" }}>Remove</button>
        </div>)}
      </div>
      <button type="button" onClick={save} disabled={saving} style={{ justifySelf: "start", padding: "9px 14px", border: 0, borderRadius: 9, background: "#0d1f2d", color: "#fff", fontSize: 12, fontWeight: 800, cursor: saving ? "wait" : "pointer" }}>{saving ? "Saving…" : "Save Work Arrangement"}</button>
      {notice && <p role="status" style={{ gridColumn: "1 / -1", margin: 0, color: "#475569", fontSize: 12 }}>{notice}</p>}
    </div> : <p role="status" style={{ margin: 0, color: "#64748b", fontSize: 12 }}>{notice || "Company Work Policy Is Unavailable."}</p>}
  </section>;
}
