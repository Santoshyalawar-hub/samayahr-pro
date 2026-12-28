import { useCallback, useEffect, useState } from "react";
import api from "@/lib/apiClient";

const MODES = [
  ["wfoEnabled", "Work from office"], ["wfhEnabled", "Work from home"],
  ["hybridEnabled", "Hybrid"], ["rotationalEnabled", "Rotational"],
  ["flexibleEnabled", "Flexible"],
];
const emptyOffice = { officeName: "", address: "", latitude: "", longitude: "", geofenceRadiusMeters: 100, geofenceRadiusOverride: false, active: true };
const emptyShift = { shiftName: "", shiftCode: "", startTime: "09:00", endTime: "18:00", breakDurationMinutes: 60, gracePeriodMinutes: 0, weeklyOffDays: "SATURDAY,SUNDAY", applicableWorkModes: "", active: true };
const emptyHoliday = { holidayDate: "", name: "", repeatsAnnually: false, active: true };
const sectionStyle = { background: "#fff", border: "1px solid #e5e7eb", borderRadius: 14, padding: 22, marginBottom: 18 };
const inputStyle = { width: "100%", boxSizing: "border-box", padding: "10px 12px", border: "1px solid #cbd5e1", borderRadius: 8, marginTop: 6 };
const buttonStyle = { padding: "10px 16px", border: 0, borderRadius: 8, background: "#2563eb", color: "white", fontWeight: 600, cursor: "pointer" };

export default function WorkArrangementSettings() {
  const isSuperAdmin = ["SUPER_ADMIN", "COMPANY_ADMIN"].includes((localStorage.getItem("role") || "").toUpperCase().replace(/^ROLE_/, ""));
  const [policy, setPolicy] = useState({ wfoEnabled: true, wfhEnabled: false, hybridEnabled: false, rotationalEnabled: false, flexibleEnabled: false, defaultGeofenceRadiusMeters: 100, timeZone: "Asia/Kolkata", verifyCheckOutLocation: false, continuousLocationEnabled: false, locationRetentionDays: 30, locationUpdateIntervalSeconds: 30 });
  const [offices, setOffices] = useState([]);
  const [shifts, setShifts] = useState([]);
  const [holidays, setHolidays] = useState([]);
  const [admins, setAdmins] = useState([]);
  const [pendingRequests, setPendingRequests] = useState([]);
  const [office, setOffice] = useState(emptyOffice);
  const [shift, setShift] = useState(emptyShift);
  const [officeId, setOfficeId] = useState(null);
  const [shiftId, setShiftId] = useState(null);
  const [holiday, setHoliday] = useState(emptyHoliday);
  const [holidayId, setHolidayId] = useState(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");

  const load = useCallback(async () => {
    const requests = [
      api.get("/api/work-arrangements/policy"), api.get("/api/work-arrangements/offices"), api.get("/api/work-arrangements/shifts"), api.get("/api/work-arrangements/holidays"),
    ];
    requests.push(api.get("/api/work-arrangements/requests/pending"));
    if (isSuperAdmin) requests.push(api.get("/api/work-arrangements/admin-permissions"));
    const [policyResponse, officeResponse, shiftResponse, holidayResponse, pendingResponse, adminsResponse] = await Promise.all(requests);
    setPolicy(policyResponse.data?.data || { wfoEnabled: true, wfhEnabled: false, hybridEnabled: false, rotationalEnabled: false, flexibleEnabled: false, defaultGeofenceRadiusMeters: 100, timeZone: "Asia/Kolkata" });
    setOffices(officeResponse.data?.data || []);
    setShifts(shiftResponse.data?.data || []);
    setHolidays(holidayResponse.data?.data || []);
    setAdmins(adminsResponse?.data?.data || []);
    setPendingRequests(pendingResponse?.data?.data || []);
  }, [isSuperAdmin]);

  useEffect(() => { load().catch((error) => setNotice(error.response?.data?.message || "Could not load company work settings.")); }, [load]);

  const run = async (action, successText) => {
    setBusy(true); setNotice("");
    try { await action(); await load(); setNotice(successText); }
    catch (error) { setNotice(error.response?.data?.message || error.message || "Could not save changes."); }
    finally { setBusy(false); }
  };

  const saveOffice = (event) => {
    event.preventDefault();
    const payload = { ...office, latitude: Number(office.latitude), longitude: Number(office.longitude), geofenceRadiusMeters: Number(office.geofenceRadiusMeters) };
    run(() => officeId ? api.put(`/api/work-arrangements/offices/${officeId}`, payload) : api.post("/api/work-arrangements/offices", payload), officeId ? "Office updated." : "Office added.");
    setOffice(emptyOffice); setOfficeId(null);
  };

  const saveShift = (event) => {
    event.preventDefault();
    const payload = { ...shift, breakDurationMinutes: Number(shift.breakDurationMinutes), gracePeriodMinutes: Number(shift.gracePeriodMinutes), applicableWorkModes: shift.applicableWorkModes || null, effectiveFrom: shift.effectiveFrom || null, effectiveTo: shift.effectiveTo || null };
    run(() => shiftId ? api.put(`/api/work-arrangements/shifts/${shiftId}`, payload) : api.post("/api/work-arrangements/shifts", payload), shiftId ? "Shift updated." : "Shift added.");
    setShift(emptyShift); setShiftId(null);
  };

  const saveHoliday = (event) => {
    event.preventDefault();
    run(() => holidayId ? api.put(`/api/work-arrangements/holidays/${holidayId}`, holiday) : api.post("/api/work-arrangements/holidays", holiday), holidayId ? "Holiday updated." : "Holiday added.");
    setHoliday(emptyHoliday); setHolidayId(null);
  };

  const decideRequest = (requestId, approved) => {
    const reason = approved ? "Approved by company HR" : window.prompt("Enter the reason for rejecting this request:");
    if (reason === null) return;
    if (!approved && !reason.trim()) { setNotice("A rejection reason is required."); return; }
    run(() => api.put(`/api/work-arrangements/requests/${requestId}/decision`, { approved, reason }), approved ? "Request approved and assignment updated." : "Request rejected.");
  };

  const field = (label, value, onChange, type = "text", required = true) => <label style={{ display: "block", color: "#334155", fontSize: 13, fontWeight: 600 }}>{label}<input style={inputStyle} type={type} value={value ?? ""} required={required} onChange={(event) => onChange(event.target.value)} /></label>;

  return <main style={{ maxWidth: 1100, margin: "0 auto", padding: "28px 22px", color: "#0f172a" }}>
    <h1 style={{ margin: "0 0 8px", fontSize: 26 }}>Work arrangements</h1>
    <p style={{ color: "#64748b", margin: "0 0 22px" }}>Set the work modes, office locations, and shifts available to this company.</p>
    {notice && <div role="status" style={{ padding: 12, borderRadius: 8, background: "#eff6ff", color: "#1d4ed8", marginBottom: 16 }}>{notice}</div>}

    <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Company work policy</h2>
      <div style={{ display: "flex", flexWrap: "wrap", gap: "10px 24px", margin: "18px 0" }}>{MODES.map(([key, label]) => <label key={key} style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={!!policy[key]} onChange={(event) => setPolicy({ ...policy, [key]: event.target.checked })} />{label}</label>)}</div>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(200px,1fr))", gap: 14, marginBottom: 16 }}>
        {field("Default geo-fence radius (metres)", policy.defaultGeofenceRadiusMeters, (v) => setPolicy({ ...policy, defaultGeofenceRadiusMeters: Number(v) }), "number")}
        {field("Company time zone", policy.timeZone, (v) => setPolicy({ ...policy, timeZone: v }))}
      </div>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(220px,1fr))", gap: 12, marginBottom: 16 }}>
        <label><input type="checkbox" checked={!!policy.verifyCheckOutLocation} onChange={(event) => setPolicy({ ...policy, verifyCheckOutLocation: event.target.checked })} /> Verify office location at check-out</label>
        <label><input type="checkbox" checked={!!policy.continuousLocationEnabled} onChange={(event) => setPolicy({ ...policy, continuousLocationEnabled: event.target.checked })} /> Track office location during active WFO sessions</label>
        {field("Location update interval (seconds)", policy.locationUpdateIntervalSeconds ?? 30, (v) => setPolicy({ ...policy, locationUpdateIntervalSeconds: Number(v) }), "number")}
        {field("Location retention (days)", policy.locationRetentionDays ?? 30, (v) => setPolicy({ ...policy, locationRetentionDays: Number(v) }), "number")}
      </div>
      <p style={{ color: "#64748b", fontSize: 12 }}>Continuous location is collected only during active office sessions while the employee page is open. Browser or device suspension can pause updates.</p>
      <button disabled={busy} style={buttonStyle} onClick={() => run(() => api.put("/api/work-arrangements/policy", policy), "Work policy saved.")}>Save work policy</button>
    </section>

    <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Company holidays</h2>
      <div style={{ display: "grid", gap: 8, marginBottom: 16 }}>{holidays.map((item) => <button key={item.id} type="button" onClick={() => { setHolidayId(item.id); setHoliday({ holidayDate: item.holidayDate, name: item.holidayName, repeatsAnnually: item.repeatsAnnually, active: item.active }); }} style={{ textAlign: "left", padding: 12, border: "1px solid #e2e8f0", borderRadius: 8, background: "#f8fafc", cursor: "pointer" }}><strong>{item.holidayName}</strong> · {item.holidayDate}{item.repeatsAnnually ? " · annual" : ""} · {item.active ? "Active" : "Inactive"}</button>)}</div>
      <form onSubmit={saveHoliday}>
        <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 14 }}>
          {field("Holiday name", holiday.name, (v) => setHoliday({ ...holiday, name: v }))}
          {field("Date", holiday.holidayDate, (v) => setHoliday({ ...holiday, holidayDate: v }), "date")}
        </div>
        <div style={{ display: "flex", gap: 16, alignItems: "center", marginTop: 14 }}><label><input type="checkbox" checked={!!holiday.repeatsAnnually} onChange={(event) => setHoliday({ ...holiday, repeatsAnnually: event.target.checked })} /> Repeats annually</label><label><input type="checkbox" checked={!!holiday.active} onChange={(event) => setHoliday({ ...holiday, active: event.target.checked })} /> Active</label><button disabled={busy} style={buttonStyle}>{holidayId ? "Update holiday" : "Add holiday"}</button>{holidayId && <button type="button" onClick={() => { setHoliday(emptyHoliday); setHolidayId(null); }}>Cancel edit</button>}</div>
      </form>
    </section>

    <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Office locations</h2>
      <div style={{ display: "grid", gap: 8, marginBottom: 16 }}>{offices.map((item) => <button key={item.id} type="button" onClick={() => { setOfficeId(item.id); setOffice({ officeName: item.officeName, address: item.address, latitude: item.latitude, longitude: item.longitude, geofenceRadiusMeters: item.geofenceRadiusMeters, geofenceRadiusOverride: item.geofenceRadiusOverride, active: item.active }); }} style={{ textAlign: "left", padding: 12, border: "1px solid #e2e8f0", borderRadius: 8, background: "#f8fafc", cursor: "pointer" }}><strong>{item.officeName}</strong> · {item.active ? "Active" : "Inactive"} · {item.geofenceRadiusOverride ? `${item.geofenceRadiusMeters} m office override` : `${policy.defaultGeofenceRadiusMeters} m company radius`}</button>)}</div>
      <form onSubmit={saveOffice}>
        <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 14 }}>
          {field("Office name", office.officeName, (v) => setOffice({ ...office, officeName: v }))}
          {field("Address", office.address, (v) => setOffice({ ...office, address: v }))}
          {field("Latitude", office.latitude, (v) => setOffice({ ...office, latitude: v }), "number")}
          {field("Longitude", office.longitude, (v) => setOffice({ ...office, longitude: v }), "number")}
          <label style={{ display: "flex", alignItems: "center", gap: 8, alignSelf: "end", minHeight: 42 }}><input type="checkbox" checked={!!office.geofenceRadiusOverride} onChange={(event) => setOffice({ ...office, geofenceRadiusOverride: event.target.checked })} />Use office-specific radius</label>
          {office.geofenceRadiusOverride && field("Geo-fence radius (metres)", office.geofenceRadiusMeters, (v) => setOffice({ ...office, geofenceRadiusMeters: v }), "number")}
        </div>
        <div style={{ display: "flex", gap: 12, alignItems: "center", marginTop: 14 }}><label><input type="checkbox" checked={!!office.active} onChange={(event) => setOffice({ ...office, active: event.target.checked })} /> Active</label><button disabled={busy} style={buttonStyle}>{officeId ? "Update office" : "Add office"}</button>{officeId && <button type="button" onClick={() => { setOffice(emptyOffice); setOfficeId(null); }}>Cancel edit</button>}</div>
      </form>
    </section>

    <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Shifts</h2>
      <div style={{ display: "grid", gap: 8, marginBottom: 16 }}>{shifts.map((item) => <button key={item.id} type="button" onClick={() => { setShiftId(item.id); setShift({ shiftName: item.shiftName, shiftCode: item.shiftCode, startTime: item.startTime?.slice(0, 5), endTime: item.endTime?.slice(0, 5), breakDurationMinutes: item.breakDurationMinutes, gracePeriodMinutes: item.gracePeriodMinutes, weeklyOffDays: item.weeklyOffDays || "", applicableWorkModes: item.applicableWorkModes || "", effectiveFrom: item.effectiveFrom || "", effectiveTo: item.effectiveTo || "", active: item.active }); }} style={{ textAlign: "left", padding: 12, border: "1px solid #e2e8f0", borderRadius: 8, background: "#f8fafc", cursor: "pointer" }}><strong>{item.shiftName}</strong> ({item.shiftCode}) · {item.startTime?.slice(0, 5)}–{item.endTime?.slice(0, 5)} · {item.active ? "Active" : "Inactive"}</button>)}</div>
      <form onSubmit={saveShift}>
        <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 14 }}>
          {field("Shift name", shift.shiftName, (v) => setShift({ ...shift, shiftName: v }))}
          {field("Shift code", shift.shiftCode, (v) => setShift({ ...shift, shiftCode: v }))}
          {field("Start time", shift.startTime, (v) => setShift({ ...shift, startTime: v }), "time")}
          {field("End time", shift.endTime, (v) => setShift({ ...shift, endTime: v }), "time")}
          {field("Break (minutes)", shift.breakDurationMinutes, (v) => setShift({ ...shift, breakDurationMinutes: v }), "number")}
          {field("Grace period (minutes)", shift.gracePeriodMinutes, (v) => setShift({ ...shift, gracePeriodMinutes: v }), "number")}
          {field("Weekly off days", shift.weeklyOffDays, (v) => setShift({ ...shift, weeklyOffDays: v }), "text", false)}
          {field("Applicable modes (comma separated)", shift.applicableWorkModes, (v) => setShift({ ...shift, applicableWorkModes: v }), "text", false)}
          {field("Effective from", shift.effectiveFrom, (v) => setShift({ ...shift, effectiveFrom: v }), "date", false)}
          {field("Effective to", shift.effectiveTo, (v) => setShift({ ...shift, effectiveTo: v }), "date", false)}
        </div>
        <div style={{ display: "flex", gap: 12, alignItems: "center", marginTop: 14 }}><label><input type="checkbox" checked={!!shift.active} onChange={(event) => setShift({ ...shift, active: event.target.checked })} /> Active</label><button disabled={busy} style={buttonStyle}>{shiftId ? "Update shift" : "Add shift"}</button>{shiftId && <button type="button" onClick={() => { setShift(emptyShift); setShiftId(null); }}>Cancel edit</button>}</div>
      </form>
    </section>

    <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Pending employee requests</h2>
      {pendingRequests.length === 0 ? <p style={{ color: "#64748b", fontSize: 13 }}>No pending work arrangement requests.</p> : pendingRequests.map((request) => <div key={request.id} style={{ padding: "14px 0", borderTop: "1px solid #e2e8f0" }}>
        <strong>Employee #{request.employeeId} · {request.requestType}</strong>
        <p style={{ margin: "6px 0", color: "#475569", fontSize: 13 }}>{request.currentWorkMode || "Unassigned"} → {request.proposedWorkMode} · Effective {request.effectiveFrom}</p>
        <p style={{ margin: "6px 0 12px", color: "#64748b", fontSize: 13 }}>{request.reason}</p>
        <div style={{ display: "flex", gap: 8 }}><button disabled={busy} style={buttonStyle} onClick={() => decideRequest(request.id, true)}>Approve</button><button disabled={busy} style={{ ...buttonStyle, background: "#dc2626" }} onClick={() => decideRequest(request.id, false)}>Reject</button></div>
      </div>)}
    </section>

    {isSuperAdmin && <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Admin permissions</h2>
      <p style={{ color: "#64748b", fontSize: 13 }}>Grant work arrangement and office management access only to the company Admins who need it.</p>
      {admins.length === 0 ? <p style={{ color: "#64748b", fontSize: 13 }}>No company Admin accounts are available.</p> : admins.map((admin) => <label key={admin.id} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, padding: "12px 0", borderTop: "1px solid #e2e8f0" }}><span><strong>{admin.name}</strong><small style={{ display: "block", color: "#64748b" }}>{admin.email}</small></span><span><input type="checkbox" checked={admin.canManageWorkArrangements} disabled={busy} onChange={(event) => run(() => api.put(`/api/work-arrangements/admin-permissions/${admin.id}`, { canManageWorkArrangements: event.target.checked }), "Admin permission updated.")} /> Can manage work arrangements</span></label>)}
    </section>}
  </main>;
}
