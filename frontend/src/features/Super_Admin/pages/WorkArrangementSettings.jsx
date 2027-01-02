import { useCallback, useEffect, useState } from "react";
import api from "@/lib/apiClient";
import EmployeeWorkArrangementEditor from "@/features/shared/EmployeeWorkArrangementEditor";
import TemporaryWorkLocationEditor from "@/features/shared/TemporaryWorkLocationEditor";
import { PageHeader } from "@/components/ui/DesignSystem";

const MODES = [
  ["wfoEnabled", "Work from office"], ["wfhEnabled", "Work from home"],
  ["hybridEnabled", "Hybrid"], ["rotationalEnabled", "Rotational"],
  ["flexibleEnabled", "Flexible"],
];
const emptyOffice = { officeName: "", address: "", latitude: "", longitude: "", geofenceEnabled: true, geofenceRadiusMeters: 100, geofenceRadiusOverride: false, active: true };
const emptyShift = { shiftName: "", shiftCode: "", startTime: "09:00", endTime: "18:00", breakDurationMinutes: 60, gracePeriodMinutes: 0, weeklyOffDays: "SATURDAY,SUNDAY", applicableWorkModes: "", active: true };
const emptyHoliday = { holidayDate: "", name: "", repeatsAnnually: false, active: true };
const sectionStyle = { background: "#fff", border: "1px solid #e5e7eb", borderRadius: 14, padding: 22, marginBottom: 18 };
const inputStyle = { width: "100%", boxSizing: "border-box", padding: "10px 12px", border: "1px solid #cbd5e1", borderRadius: 8, marginTop: 6 };
const buttonStyle = { padding: "10px 16px", border: 0, borderRadius: 8, background: "#2563eb", color: "white", fontWeight: 600, cursor: "pointer" };

function EditorPanel({ title, onClose, children }) {
  return <div role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }} style={{ position: "fixed", inset: 0, zIndex: 95, background: "rgba(15,23,42,.4)" }}>
    <aside role="dialog" aria-modal="true" aria-label={title} style={{ position: "absolute", inset: "0 0 0 auto", height: "100dvh", overflowY: "auto", width: "min(560px, 100vw)", boxSizing: "border-box", padding: "22px clamp(16px, 4vw, 28px)", background: "#fff", boxShadow: "-12px 0 40px rgba(15,23,42,.16)" }}>
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, borderBottom: "1px solid #e5e7eb", paddingBottom: 14, marginBottom: 18 }}><h2 style={{ margin: 0, fontSize: 19 }}>{title}</h2><button type="button" onClick={onClose} aria-label="Close Panel" style={{ padding: "7px 11px", border: "1px solid #e2e8f0", borderRadius: 8, background: "#fff", cursor: "pointer" }}>Close</button></div>
      {children}
    </aside>
  </div>;
}

export default function WorkArrangementSettings() {
  const isSuperAdmin = (localStorage.getItem("role") || "").toUpperCase().replace(/^ROLE_/, "") === "SUPER_ADMIN";
  const [policy, setPolicy] = useState({ wfoEnabled: true, wfhEnabled: false, hybridEnabled: false, rotationalEnabled: false, flexibleEnabled: false, geofenceEnabled: true, defaultGeofenceRadiusMeters: 100, timeZone: "Asia/Kolkata", verifyCheckOutLocation: false, continuousLocationEnabled: false, locationRetentionDays: 30, locationUpdateIntervalSeconds: 30 });
  const [offices, setOffices] = useState([]);
  const [shifts, setShifts] = useState([]);
  const [holidays, setHolidays] = useState([]);
  const [admins, setAdmins] = useState([]);
  const [pendingRequests, setPendingRequests] = useState([]);
  const [employeeRows, setEmployeeRows] = useState([]);
  const [selectedEmployee, setSelectedEmployee] = useState(null);
  const [employeeSearch, setEmployeeSearch] = useState("");
  const [employeeMode, setEmployeeMode] = useState("ALL");
  const [employeePage, setEmployeePage] = useState(1);
  const [employeePageInfo, setEmployeePageInfo] = useState({ total: 0, totalPages: 1, counts: {} });
  const [employeeLoading, setEmployeeLoading] = useState(false);
  const [employeeError, setEmployeeError] = useState("");
  const [employeeReload, setEmployeeReload] = useState(0);
  const [departments, setDepartments] = useState([]);
  const [selectedEmployees, setSelectedEmployees] = useState([]);
  const [selectedDepartments, setSelectedDepartments] = useState([]);
  const [bulkDraft, setBulkDraft] = useState({ workMode: "", shiftId: "", primaryOfficeId: "", effectiveFrom: new Date().toLocaleDateString("en-CA"), effectiveTo: "" });
  const [bulkPreview, setBulkPreview] = useState(false);
  const [office, setOffice] = useState(emptyOffice);
  const [shift, setShift] = useState(emptyShift);
  const [officeId, setOfficeId] = useState(null);
  const [shiftId, setShiftId] = useState(null);
  const [editorPanel, setEditorPanel] = useState(null);
  const [holiday, setHoliday] = useState(emptyHoliday);
  const [holidayId, setHolidayId] = useState(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [settingsLoading, setSettingsLoading] = useState(true);
  const [activeTab, setActiveTab] = useState("employees");

  const load = useCallback(async () => {
    setSettingsLoading(true);
    try {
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
    } finally { setSettingsLoading(false); }
  }, [isSuperAdmin]);

  useEffect(() => { load().catch((error) => setNotice(error.response?.data?.message || "Could Not Load Company Work Settings.")); }, [load]);

  useEffect(() => {
    api.get("/api/work-arrangements/departments")
      .then((response) => setDepartments(response.data?.data || []))
      .catch(() => setDepartments([]));
  }, [employeeReload]);

  const bulkEmployeeCount = departments.filter((item) => selectedDepartments.includes(item.name)).reduce((sum, item) => sum + Number(item.employeeCount || 0), 0);
  const saveBulkAssignment = async () => {
    if (!bulkDraft.workMode) { setNotice("Select a work mode for the bulk assignment."); return; }
    if (bulkDraft.effectiveTo && bulkDraft.effectiveTo < bulkDraft.effectiveFrom) { setNotice("End date must be on or after start date."); return; }
    if (bulkDraft.workMode !== "FLEXIBLE" && !bulkDraft.shiftId) { setNotice("Select a shift for this work mode."); return; }
    if (["WFO", "HYBRID", "ROTATIONAL"].includes(bulkDraft.workMode) && !bulkDraft.primaryOfficeId) { setNotice("Select an office for this work mode."); return; }
    setBusy(true); setNotice("");
    try {
      const result = await api.post("/api/work-arrangements/assignments/bulk", {
        employeeIds: selectedEmployees,
        departments: selectedDepartments,
        workMode: bulkDraft.workMode,
        shiftId: bulkDraft.shiftId ? Number(bulkDraft.shiftId) : null,
        primaryOfficeId: bulkDraft.primaryOfficeId ? Number(bulkDraft.primaryOfficeId) : null,
        effectiveFrom: bulkDraft.effectiveFrom,
        effectiveTo: bulkDraft.effectiveTo || null,
        scheduleJson: null,
      });
      const assignedCount = result.data?.data?.assignedCount || 0;
      setSelectedEmployees([]); setSelectedDepartments([]); setBulkPreview(false);
      await load(); setEmployeeReload((value) => value + 1);
      setNotice(`Work arrangement saved for ${assignedCount} employees. Previous dates are preserved; any conflict prevents the whole batch from saving.`);
    } catch (error) { setNotice(error.response?.data?.message || "Could not save the bulk work arrangement."); }
    finally { setBusy(false); }
  };

  useEffect(() => {
    let cancelled = false;
    const timer = window.setTimeout(async () => {
      setEmployeeLoading(true);
      setEmployeeError("");
      try {
        const response = await api.get("/api/work-arrangements/employees", {
          params: { search: employeeSearch, mode: employeeMode, page: employeePage },
        });
        const payload = response.data?.data ?? response.data ?? {};
        if (!cancelled) {
          setEmployeeRows(Array.isArray(payload.employees) ? payload.employees : []);
          setEmployeePageInfo({ total: Number(payload.total) || 0, totalPages: Math.max(1, Number(payload.totalPages) || 1), counts: payload.counts || {} });
          if (payload.page && payload.page !== employeePage) setEmployeePage(payload.page);
        }
      } catch (error) {
        if (!cancelled) {
          const details = error.response?.data?.message || error.response?.data?.error;
          const status = error.response?.status;
          setEmployeeError(details || (status ? `Could not load employee arrangements (HTTP ${status}). Check your company selection and permissions.` : "Could not reach the server while loading employee arrangements. Check that the backend is running and retry."));
        }
      } finally {
        if (!cancelled) setEmployeeLoading(false);
      }
    }, employeeSearch ? 250 : 0);
    return () => { cancelled = true; window.clearTimeout(timer); };
  }, [employeeSearch, employeeMode, employeePage, employeeReload]);

  const run = async (action, successText) => {
    setBusy(true); setNotice("");
    try { await action(); await load(); setNotice(successText); return true; }
    catch (error) { setNotice(error.response?.data?.message || error.message || "Could Not Save Changes."); return false; }
    finally { setBusy(false); }
  };

  const saveOffice = async (event) => {
    event.preventDefault();
    const hasLatitude = office.latitude !== "" && office.latitude != null;
    const hasLongitude = office.longitude !== "" && office.longitude != null;
    if (hasLatitude !== hasLongitude) { setNotice("Enter Both Office Latitude And Longitude, Or Leave Both Blank."); return; }
    const latitude = hasLatitude ? Number(office.latitude) : null;
    const longitude = hasLongitude ? Number(office.longitude) : null;
    const payload = { ...office, latitude, longitude, geofenceEnabled: hasLatitude && hasLongitude && office.geofenceEnabled, geofenceRadiusMeters: Number(office.geofenceRadiusMeters) };
    if (hasLatitude && (!Number.isFinite(latitude) || latitude < -90 || latitude > 90 || !Number.isFinite(longitude) || longitude < -180 || longitude > 180)) {
      setNotice("Enter A Latitude From -90 To 90 And Longitude From -180 To 180."); return;
    }
    if (payload.geofenceRadiusOverride && (!Number.isFinite(payload.geofenceRadiusMeters) || payload.geofenceRadiusMeters <= 0)) {
      setNotice("Office Radius Must Be A Positive Number Of Metres."); return;
    }
    const saved = await run(() => officeId ? api.put(`/api/work-arrangements/offices/${officeId}`, payload) : api.post("/api/work-arrangements/offices", payload), officeId ? "Office updated." : "Office added.");
    if (saved) { setOffice(emptyOffice); setOfficeId(null); setEditorPanel(null); }
  };

  const getCurrentLocation = () => {
    if (!navigator.geolocation) { setNotice("This Browser Does Not Provide Location Services."); return; }
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => setOffice((current) => ({ ...current, latitude: coords.latitude.toFixed(7), longitude: coords.longitude.toFixed(7) })),
      (error) => setNotice(error.code === error.PERMISSION_DENIED ? "Location Permission Was Denied." : "Current Location Is Unavailable. Enter Coordinates Manually."),
      { enableHighAccuracy: true, timeout: 12000, maximumAge: 0 },
    );
  };

  const saveShift = async (event) => {
    event.preventDefault();
    const payload = { ...shift, breakDurationMinutes: Number(shift.breakDurationMinutes), gracePeriodMinutes: Number(shift.gracePeriodMinutes), applicableWorkModes: shift.applicableWorkModes || null, effectiveFrom: shift.effectiveFrom || null, effectiveTo: shift.effectiveTo || null };
    const saved = await run(() => shiftId ? api.put(`/api/work-arrangements/shifts/${shiftId}`, payload) : api.post("/api/work-arrangements/shifts", payload), shiftId ? "Shift updated." : "Shift added.");
    if (saved) { setShift(emptyShift); setShiftId(null); setEditorPanel(null); }
  };

  const saveHoliday = async (event) => {
    event.preventDefault();
    const saved = await run(() => holidayId ? api.put(`/api/work-arrangements/holidays/${holidayId}`, holiday) : api.post("/api/work-arrangements/holidays", holiday), holidayId ? "Holiday updated." : "Holiday added.");
    if (saved) { setHoliday(emptyHoliday); setHolidayId(null); setEditorPanel(null); }
  };

  const decideRequest = (requestId, approved) => {
    const reason = approved ? "Approved by company HR" : window.prompt("Enter The Reason For Rejecting This Request:");
    if (reason === null) return;
    if (!approved && !reason.trim()) { setNotice("A Rejection Reason Is Required."); return; }
    run(() => api.put(`/api/work-arrangements/requests/${requestId}/decision`, { approved, reason }), approved ? "Request approved and assignment updated." : "Request rejected.");
  };

  const field = (label, value, onChange, type = "text", required = true) => <label style={{ display: "block", color: "#334155", fontSize: 13, fontWeight: 600 }}>{label}<input style={inputStyle} type={type} value={value ?? ""} required={required} onChange={(event) => onChange(event.target.value)} /></label>;

  return <main style={{ width: "100%", maxWidth: "none", boxSizing: "border-box", margin: 0, padding: "0 22px 22px", color: "#0f172a" }}>
    <PageHeader title="Work Arrangements" description="Set The Work Modes, Office Locations, And Shifts Available To This Company." />
    {notice && <div role="status" style={{ padding: 12, borderRadius: 8, background: "#eff6ff", color: "#1d4ed8", marginBottom: 16 }}>{notice}</div>}
    {settingsLoading && <div role="status" style={{ padding: 10, color: "#64748b", fontSize: 13 }}>Loading Work Arrangement Settings…</div>}

    <div role="tablist" aria-label="Work Arrangement Sections" style={{ display: "flex", gap: 6, overflowX: "auto", padding: 4, marginBottom: 18, borderBottom: "1px solid #e5e7eb" }}>
      {[["employees", "Employees"], ["requests", "Requests"], ["offices", "Offices"], ["shifts", "Shifts"], ["holidays", "Holidays"], ["settings", "Settings"]].map(([id, label]) => <button key={id} type="button" role="tab" aria-selected={activeTab === id} onClick={() => setActiveTab(id)} style={{ flex: "0 0 auto", padding: "10px 14px", border: 0, borderBottom: activeTab === id ? "3px solid #ff6b35" : "3px solid transparent", borderRadius: "9px 9px 0 0", background: activeTab === id ? "#fff7f3" : "transparent", color: activeTab === id ? "#0d1f2d" : "#64748b", fontWeight: activeTab === id ? 800 : 600, cursor: "pointer" }}>{label}</button>)}
    </div>

    {activeTab === "employees" && <section style={sectionStyle}>
      <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 14, flexWrap: "wrap" }}>
        <div><h2 style={{ margin: "0 0 5px", fontSize: 18 }}>Employees</h2><p style={{ color: "#64748b", fontSize: 13, margin: 0 }}>Select An Employee To Assign Or Schedule Their Work Arrangement.</p></div>
        <label style={{ width: "min(100%, 320px)", color: "#334155", fontSize: 12, fontWeight: 700 }}>Search name or employee ID
          <input type="search" value={employeeSearch} onChange={(event) => { setEmployeeSearch(event.target.value); setEmployeePage(1); }} placeholder="Search Employees" style={inputStyle} />
        </label>
      </div>
      <section aria-label="Bulk work arrangement assignment" style={{ marginTop: 16, padding: 15, border: "1px solid #fed7c3", borderRadius: 11, background: "#fffaf7" }}>
        <h3 style={{ margin: "0 0 4px", fontSize: 15 }}>Bulk schedule assignment</h3>
        <p style={{ margin: "0 0 12px", color: "#64748b", fontSize: 12 }}>Choose departments below, or select individual employees with the checkboxes in the employee list. Date ranges apply to each selected employee.</p>
        <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 10 }}>
          <fieldset style={{ minWidth: 0, margin: 0, padding: "9px 10px", border: "1px solid #dbe3ec", borderRadius: 9, background: "#fff" }}>
            <legend style={{ padding: "0 4px", color: "#334155", fontSize: 12, fontWeight: 700 }}>Departments</legend>
            <div style={{ display: "grid", gap: 5, maxHeight: 110, overflowY: "auto" }}>
              {departments.length === 0 ? <span style={{ color: "#64748b", fontSize: 12 }}>No departments found</span> : departments.map((item) => <label key={item.name} style={{ display: "flex", alignItems: "center", gap: 7, color: "#334155", fontSize: 12, fontWeight: 500, cursor: "pointer" }}><input type="checkbox" checked={selectedDepartments.includes(item.name)} onChange={(event) => setSelectedDepartments((current) => event.target.checked ? [...current, item.name] : current.filter((name) => name !== item.name))} />{item.name} <span style={{ color: "#64748b" }}>({item.employeeCount})</span></label>)}
            </div>
          </fieldset>
          <label style={{ color: "#334155", fontSize: 12, fontWeight: 700 }}>Work mode
            <select value={bulkDraft.workMode} onChange={(event) => setBulkDraft((current) => ({ ...current, workMode: event.target.value }))} style={inputStyle}>
              <option value="">Select work mode</option>{MODES.filter(([key]) => policy?.[key]).map(([, label]) => <option key={label} value={label === "Work from office" ? "WFO" : label === "Work from home" ? "WFH" : label.toUpperCase()}>{label}</option>)}
            </select>
          </label>
          <label style={{ color: "#334155", fontSize: 12, fontWeight: 700 }}>Shift
            <select value={bulkDraft.shiftId} onChange={(event) => setBulkDraft((current) => ({ ...current, shiftId: event.target.value }))} style={inputStyle}><option value="">Select shift</option>{shifts.filter((item) => item.active).map((item) => <option key={item.id} value={item.id}>{item.shiftName} ({item.startTime?.slice(0, 5)}–{item.endTime?.slice(0, 5)})</option>)}</select>
          </label>
          {["WFO", "HYBRID", "ROTATIONAL"].includes(bulkDraft.workMode) && <label style={{ color: "#334155", fontSize: 12, fontWeight: 700 }}>Office
            <select value={bulkDraft.primaryOfficeId} onChange={(event) => setBulkDraft((current) => ({ ...current, primaryOfficeId: event.target.value }))} style={inputStyle}><option value="">Select office</option>{offices.filter((item) => item.active).map((item) => <option key={item.id} value={item.id}>{item.officeName}</option>)}</select>
          </label>}
          <label style={{ color: "#334155", fontSize: 12, fontWeight: 700 }}>Start date<input type="date" value={bulkDraft.effectiveFrom} onChange={(event) => setBulkDraft((current) => ({ ...current, effectiveFrom: event.target.value }))} style={inputStyle} /></label>
          <label style={{ color: "#334155", fontSize: 12, fontWeight: 700 }}>End date<input type="date" value={bulkDraft.effectiveTo} min={bulkDraft.effectiveFrom} onChange={(event) => setBulkDraft((current) => ({ ...current, effectiveTo: event.target.value }))} style={inputStyle} /></label>
        </div>
        <p style={{ margin: "10px 0", color: "#475569", fontSize: 12 }}>Selected departments: <strong>{selectedDepartments.length}</strong> · Department employees: <strong>{bulkEmployeeCount}</strong> · Individually selected: <strong>{selectedEmployees.length}</strong> (department overlaps are deduplicated)</p>
        {bulkPreview && <div role="status" style={{ marginBottom: 10, padding: 10, borderRadius: 8, background: "#fff", border: "1px solid #e2e8f0", color: "#334155", fontSize: 12 }}>Review: {bulkDraft.workMode || "No work mode"}, {bulkDraft.effectiveFrom || "no start date"}{bulkDraft.effectiveTo ? ` through ${bulkDraft.effectiveTo}` : " onward"}; up to {bulkEmployeeCount + selectedEmployees.length} selected employees (department and individual overlaps are deduplicated by the server). Existing conflicts or completed date restrictions will reject the batch without partial changes.</div>}
        <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
          <span style={{ alignSelf: "center", color: "#475569", fontSize: 12 }}>Select individual employees in the table below using the Select checkboxes.</span>
          <button type="button" disabled={busy || (!selectedDepartments.length && !selectedEmployees.length)} onClick={() => setBulkPreview(true)} style={buttonStyle}>Review assignment</button>
          {bulkPreview && <button type="button" disabled={busy} onClick={saveBulkAssignment} style={{ ...buttonStyle, background: "#ff6b35" }}>{busy ? "Saving…" : "Confirm and save"}</button>}
          {bulkPreview && <button type="button" onClick={() => setBulkPreview(false)} style={{ ...buttonStyle, background: "#64748b" }}>Cancel</button>}
        </div>
      </section>
      <div aria-label="Filter Employees By Arrangement" style={{ display: "flex", gap: 7, overflowX: "auto", padding: "15px 0 12px" }}>
        {[["ALL", "All"], ["NOT_ASSIGNED", "Not Assigned"], ["WFO", "WFO"], ["WFH", "WFH"], ["HYBRID", "Hybrid"], ["ROTATIONAL", "Rotational"], ["FLEXIBLE", "Flexible"]].map(([value, label]) => <button type="button" key={value} aria-pressed={employeeMode === value} onClick={() => { setEmployeeMode(value); setEmployeePage(1); }} style={{ flex: "0 0 auto", border: employeeMode === value ? "1px solid #ff6b35" : "1px solid #e2e8f0", background: employeeMode === value ? "#fff7f3" : "#fff", color: employeeMode === value ? "#9a3412" : "#475569", borderRadius: 999, padding: "7px 11px", fontSize: 12, fontWeight: 700, cursor: "pointer" }}>{label} <span style={{ marginLeft: 4, color: "#64748b" }}>{employeePageInfo.counts?.[value] ?? 0}</span></button>)}
      </div>
      {employeeError && <div role="alert" style={{ marginBottom: 12, padding: 12, background: "#fef2f2", color: "#991b1b", borderRadius: 9, display: "flex", justifyContent: "space-between", alignItems: "center", gap: 10 }}>{employeeError}<button type="button" onClick={() => setEmployeeReload((value) => value + 1)} style={{ ...buttonStyle, background: "#991b1b" }}>Retry</button></div>}
      <div style={{ overflowX: "auto", border: "1px solid #e5e7eb", borderRadius: 10 }}>
        <div style={{ padding: "9px 12px", background: "#fff", borderBottom: "1px solid #e5e7eb", fontSize: 12, color: "#475569" }}>
          <label><input type="checkbox" checked={employeeRows.length > 0 && employeeRows.every((row) => selectedEmployees.includes(row.id))} onChange={(event) => setSelectedEmployees((current) => event.target.checked ? [...new Set([...current, ...employeeRows.map((row) => row.id)])] : current.filter((id) => !employeeRows.some((row) => row.id === id)))} /> Select all {employeeRows.length} employees on this page</label>
          <span style={{ marginLeft: 12, fontWeight: 700 }}>{selectedEmployees.length} individually selected across pages</span>
        </div>
        <table style={{ width: "100%", borderCollapse: "collapse", minWidth: 700, fontSize: 13 }}>
          <thead><tr style={{ background: "#f8fafc", color: "#64748b", textAlign: "left" }}>{["Select", "Employee", "ID", "Department", "Work Mode", "Shift", "Office"].map((label) => <th key={label} style={{ padding: "11px 12px", fontSize: 11, textTransform: "uppercase", letterSpacing: ".04em" }}>{label}</th>)}</tr></thead>
          <tbody>
            {employeeLoading && <tr><td colSpan={7} style={{ padding: 28, textAlign: "center", color: "#64748b" }}>Loading Employees…</td></tr>}
            {!employeeLoading && !employeeError && employeeRows.length === 0 && <tr><td colSpan={7} style={{ padding: 28, textAlign: "center", color: "#64748b" }}>{employeeSearch || employeeMode !== "ALL" ? "No Employees Match These Filters." : "No Employees Have Been Added To This Company Yet."}</td></tr>}
            {!employeeLoading && employeeRows.map((employee) => <tr key={employee.id} onClick={() => setSelectedEmployee(employee)} tabIndex={0} onKeyDown={(event) => { if (event.key === "Enter" || event.key === " ") { event.preventDefault(); setSelectedEmployee(employee); } }} style={{ borderTop: "1px solid #eef2f6", cursor: "pointer" }}>
              <td style={{ padding: "12px" }}><input type="checkbox" aria-label={`Select ${employee.name || "employee"}`} checked={selectedEmployees.includes(employee.id)} onClick={(event) => event.stopPropagation()} onChange={(event) => setSelectedEmployees((current) => event.target.checked ? [...new Set([...current, employee.id])] : current.filter((id) => id !== employee.id))} /></td><td style={{ padding: "12px", fontWeight: 700, color: "#0f172a" }}>{employee.name || "Employee"}</td><td style={{ padding: "12px", color: "#475569" }}>{employee.employeeId || "—"}</td><td style={{ padding: "12px", color: "#475569" }}>{employee.department || "—"}</td><td style={{ padding: "12px" }}><span style={{ padding: "4px 8px", borderRadius: 999, background: employee.workMode ? "#eff6ff" : "#fff7ed", color: employee.workMode ? "#1d4ed8" : "#9a3412", fontWeight: 700, fontSize: 11 }}>{employee.workMode || "Not Assigned"}</span></td><td style={{ padding: "12px", color: "#475569" }}>{employee.shiftName || "—"}</td><td style={{ padding: "12px", color: "#475569" }}>{employee.officeName || "—"}</td>
            </tr>)}
          </tbody>
        </table>
      </div>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 10, flexWrap: "wrap", marginTop: 13 }}>
        <span style={{ fontSize: 12, color: "#64748b" }}>{employeePageInfo.total} employee{employeePageInfo.total === 1 ? "" : "s"} · Page {employeePage} of {employeePageInfo.totalPages}</span>
        <div style={{ display: "flex", gap: 5, alignItems: "center" }}>
          <button type="button" disabled={employeeLoading || employeePage <= 1} onClick={() => setEmployeePage((page) => Math.max(1, page - 1))} style={{ ...buttonStyle, background: "#fff", border: "1px solid #cbd5e1", color: "#334155", opacity: employeePage <= 1 ? .5 : 1 }}>Previous</button>
          {Array.from({ length: Math.min(5, employeePageInfo.totalPages) }, (_, index) => Math.max(1, Math.min(employeePageInfo.totalPages - 4, employeePage - 2)) + index).filter((page) => page <= employeePageInfo.totalPages).map((page) => <button type="button" key={page} aria-current={page === employeePage ? "page" : undefined} disabled={employeeLoading} onClick={() => setEmployeePage(page)} style={{ minWidth: 35, padding: "8px 10px", border: page === employeePage ? "1px solid #ff6b35" : "1px solid #e2e8f0", borderRadius: 8, color: page === employeePage ? "#9a3412" : "#475569", background: page === employeePage ? "#fff7f3" : "#fff", cursor: "pointer" }}>{page}</button>)}
          <button type="button" disabled={employeeLoading || employeePage >= employeePageInfo.totalPages} onClick={() => setEmployeePage((page) => Math.min(employeePageInfo.totalPages, page + 1))} style={{ ...buttonStyle, background: "#fff", border: "1px solid #cbd5e1", color: "#334155", opacity: employeePage >= employeePageInfo.totalPages ? .5 : 1 }}>Next</button>
        </div>
      </div>
    </section>}

    {selectedEmployee && <div role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) setSelectedEmployee(null); }} style={{ position: "fixed", inset: 0, zIndex: 90, background: "rgba(15,23,42,.35)" }}>
      <aside role="dialog" aria-modal="true" aria-labelledby="employee-arrangement-title" style={{ position: "absolute", top: 0, right: 0, height: "100dvh", width: "min(560px, 100vw)", overflowY: "auto", padding: "22px clamp(16px, 4vw, 28px)", boxSizing: "border-box", background: "#fff", boxShadow: "-12px 0 40px rgba(15,23,42,.16)" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 12, marginBottom: 6 }}><div><h2 id="employee-arrangement-title" style={{ margin: 0, fontSize: 20 }}>{selectedEmployee.name || "Employee Arrangement"}</h2><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 13 }}>{selectedEmployee.employeeId || "ID Unavailable"}{selectedEmployee.department ? ` · ${selectedEmployee.department}` : ""}</p></div><button type="button" aria-label="Close Employee Arrangement" onClick={() => setSelectedEmployee(null)} style={{ border: "1px solid #e2e8f0", background: "#fff", borderRadius: 9, padding: "8px 11px", cursor: "pointer" }}>Close</button></div>
        <EmployeeWorkArrangementEditor key={selectedEmployee.id} employeeId={selectedEmployee.id} onSaved={() => setEmployeeReload((value) => value + 1)} />
        <TemporaryWorkLocationEditor employeeId={selectedEmployee.id} />
      </aside>
    </div>}

    {activeTab === "settings" && <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Company Work Policy</h2>
      <div style={{ display: "flex", flexWrap: "wrap", gap: "10px 24px", margin: "18px 0" }}>{MODES.map(([key, label]) => <label key={key} style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={!!policy[key]} onChange={(event) => setPolicy({ ...policy, [key]: event.target.checked })} />{label}</label>)}</div>
      <p style={{ color: "#64748b", fontSize: 12, margin: "-6px 0 16px" }}>WFH Does Not Require An Office Or Home Coordinates. Hybrid Assignments Require An Office And A Daily Wfo, WFH, Or Off Schedule. Turning A Mode Off Prevents New Assignments And Change Requests; Existing Assignments Keep Working.</p>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(200px,1fr))", gap: 14, marginBottom: 16 }}>
        <label style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={policy.geofenceEnabled !== false} onChange={(event) => setPolicy({ ...policy, geofenceEnabled: event.target.checked })} /> Enable Company Geo-Fencing (Master Switch)</label>
        {field("Default Geo-Fence Radius (Metres)", policy.defaultGeofenceRadiusMeters, (v) => setPolicy({ ...policy, defaultGeofenceRadiusMeters: Number(v) }), "number")}
        {field("Company Time Zone", policy.timeZone, (v) => setPolicy({ ...policy, timeZone: v }))}
      </div>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(220px,1fr))", gap: 12, marginBottom: 16 }}>
        <label><input type="checkbox" checked={!!policy.verifyCheckOutLocation} onChange={(event) => setPolicy({ ...policy, verifyCheckOutLocation: event.target.checked })} /> Verify Office Location At Check-Out</label>
        {field("Location Update Interval (Seconds)", policy.locationUpdateIntervalSeconds ?? 30, (v) => setPolicy({ ...policy, locationUpdateIntervalSeconds: Number(v) }), "number")}
        {field("Location Retention (Days)", policy.locationRetentionDays ?? 30, (v) => setPolicy({ ...policy, locationRetentionDays: Number(v) }), "number")}
      </div>
      <p style={{ color: "#64748b", fontSize: 12 }}>When Enabled, Active Temporary Locations Use Their Own Radius. Otherwise WFH And Off Days Skip Office Fencing; Wfo Checks The Assigned Office When That Office's Switch Is On.</p>
      <button disabled={busy} style={buttonStyle} onClick={() => run(() => api.put("/api/work-arrangements/policy", policy), "Work Policy Saved.")}>Save Work Policy</button>
    </section>}

    {activeTab === "holidays" && <section style={sectionStyle}>
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap", marginBottom: 14 }}><div><h2 style={{ margin: 0, fontSize: 18 }}>Company Holidays</h2><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 12 }}>{holidays.length} holiday record{holidays.length === 1 ? "" : "s"}</p></div><button type="button" onClick={() => { setHoliday(emptyHoliday); setHolidayId(null); setEditorPanel("holiday"); }} style={buttonStyle}>Add Holiday</button></div>
      {holidays.length === 0 ? <p style={{ padding: 24, margin: 0, textAlign: "center", color: "#64748b", border: "1px dashed #cbd5e1", borderRadius: 10 }}>No Company Holidays Have Been Added.</p> : <div style={{ display: "grid", gap: 9 }}>{holidays.map((item) => <div key={item.id} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap", padding: 13, border: "1px solid #e2e8f0", borderRadius: 10 }}><div><strong>{item.holidayName}</strong><div style={{ marginTop: 4, color: "#64748b", fontSize: 12 }}>{item.holidayDate}{item.repeatsAnnually ? " · Repeats Annually" : ""} · {item.active ? "Active" : "Inactive"}</div></div><div style={{ display: "flex", gap: 7 }}><button type="button" onClick={() => { setHolidayId(item.id); setHoliday({ holidayDate: item.holidayDate, name: item.holidayName, repeatsAnnually: item.repeatsAnnually, active: item.active }); setEditorPanel("holiday"); }} style={{ ...buttonStyle, background: "#f1f5f9", color: "#334155" }}>Edit</button><button type="button" disabled={busy || !item.active} onClick={() => { if (window.confirm(`Remove ${item.holidayName}?`)) run(() => api.delete(`/api/work-arrangements/holidays/${item.id}`), "Holiday Removed."); }} style={{ ...buttonStyle, background: "#fff1f2", color: "#be123c" }}>Remove</button></div></div>)}</div>}
    </section>}

    {activeTab === "offices" && <section style={sectionStyle}>
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap", marginBottom: 14 }}><div><h2 style={{ margin: 0, fontSize: 18 }}>Office Locations</h2><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 12 }}>{offices.length} office location{offices.length === 1 ? "" : "s"}</p></div><button type="button" onClick={() => { setOffice(emptyOffice); setOfficeId(null); setEditorPanel("office"); }} style={buttonStyle}>Add Office</button></div>
      {offices.length === 0 ? <p style={{ padding: 24, margin: 0, textAlign: "center", color: "#64748b", border: "1px dashed #cbd5e1", borderRadius: 10 }}>No Office Locations Have Been Added.</p> : <div style={{ overflowX: "auto" }}><table style={{ width: "100%", minWidth: 720, borderCollapse: "collapse", fontSize: 13 }}><thead><tr style={{ textAlign: "left", background: "#f8fafc", color: "#64748b" }}>{["Office", "Address", "Coordinates", "Radius", "Status", "Actions"].map((label) => <th key={label} style={{ padding: 11, fontSize: 11, textTransform: "uppercase" }}>{label}</th>)}</tr></thead><tbody>{offices.map((item) => <tr key={item.id} style={{ borderTop: "1px solid #eef2f6" }}><td style={{ padding: 11, fontWeight: 700 }}>{item.officeName}</td><td style={{ padding: 11, color: "#475569" }}>{item.address}</td><td style={{ padding: 11, color: "#475569" }}>{item.latitude ?? "Not Set"}, {item.longitude ?? "Not Set"}</td><td style={{ padding: 11, color: "#475569" }}>{item.geofenceEnabled === false ? "Off" : item.geofenceRadiusOverride ? `${item.geofenceRadiusMeters} m` : `${policy.defaultGeofenceRadiusMeters} m default`}</td><td style={{ padding: 11 }}>{item.active ? "Active" : "Inactive"}</td><td style={{ padding: 11, whiteSpace: "nowrap" }}><button type="button" onClick={() => { setOfficeId(item.id); setOffice({ officeName: item.officeName, address: item.address, latitude: item.latitude ?? "", longitude: item.longitude ?? "", geofenceEnabled: item.geofenceEnabled !== false, geofenceRadiusMeters: item.geofenceRadiusMeters ?? 100, geofenceRadiusOverride: item.geofenceRadiusOverride, active: item.active }); setEditorPanel("office"); }} style={{ ...buttonStyle, background: "#f1f5f9", color: "#334155", marginRight: 6 }}>Edit</button><button type="button" disabled={busy || !item.active} onClick={() => { if (window.confirm(`Remove ${item.officeName}? Employees assigned to this office must be reassigned first.`)) run(() => api.delete(`/api/work-arrangements/offices/${item.id}`), "Office Removed."); }} style={{ ...buttonStyle, background: "#fff1f2", color: "#be123c" }}>Remove</button></td></tr>)}</tbody></table></div>}
    </section>}

    {activeTab === "shifts" && <section style={sectionStyle}>
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap", marginBottom: 14 }}><div><h2 style={{ margin: 0, fontSize: 18 }}>Shifts</h2><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 12 }}>{shifts.length} company shift{shifts.length === 1 ? "" : "s"}</p></div><button type="button" onClick={() => { setShift(emptyShift); setShiftId(null); setEditorPanel("shift"); }} style={buttonStyle}>Add Shift</button></div>
      {shifts.length === 0 ? <p style={{ padding: 24, margin: 0, textAlign: "center", color: "#64748b", border: "1px dashed #cbd5e1", borderRadius: 10 }}>No Shifts Have Been Configured.</p> : <div style={{ overflowX: "auto" }}><table style={{ width: "100%", minWidth: 650, borderCollapse: "collapse", fontSize: 13 }}><thead><tr style={{ textAlign: "left", background: "#f8fafc", color: "#64748b" }}>{["Shift", "Hours", "Break", "Grace", "Status", "Actions"].map((label) => <th key={label} style={{ padding: 11, fontSize: 11, textTransform: "uppercase" }}>{label}</th>)}</tr></thead><tbody>{shifts.map((item) => <tr key={item.id} style={{ borderTop: "1px solid #eef2f6" }}><td style={{ padding: 11 }}><strong>{item.shiftName}</strong><small style={{ display: "block", color: "#64748b" }}>{item.shiftCode}</small></td><td style={{ padding: 11 }}>{item.startTime?.slice(0, 5)}–{item.endTime?.slice(0, 5)}</td><td style={{ padding: 11 }}>{item.breakDurationMinutes} min</td><td style={{ padding: 11 }}>{item.gracePeriodMinutes} min</td><td style={{ padding: 11 }}>{item.active ? "Active" : "Inactive"}</td><td style={{ padding: 11, whiteSpace: "nowrap" }}><button type="button" onClick={() => { setShiftId(item.id); setShift({ shiftName: item.shiftName, shiftCode: item.shiftCode, startTime: item.startTime?.slice(0, 5), endTime: item.endTime?.slice(0, 5), breakDurationMinutes: item.breakDurationMinutes, gracePeriodMinutes: item.gracePeriodMinutes, weeklyOffDays: item.weeklyOffDays || "", applicableWorkModes: item.applicableWorkModes || "", effectiveFrom: item.effectiveFrom || "", effectiveTo: item.effectiveTo || "", active: item.active }); setEditorPanel("shift"); }} style={{ ...buttonStyle, background: "#f1f5f9", color: "#334155", marginRight: 6 }}>Edit</button><button type="button" disabled={busy || !item.active} onClick={() => { if (window.confirm(`Deactivate ${item.shiftName}? Existing assignments and attendance will remain unchanged.`)) run(() => api.delete(`/api/work-arrangements/shifts/${item.id}`), "Shift Deactivated."); }} style={{ ...buttonStyle, background: "#fff1f2", color: "#be123c" }}>Remove</button></td></tr>)}</tbody></table></div>}
    </section>}
    {activeTab === "requests" && <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Pending Employee Requests</h2>
      {pendingRequests.length === 0 ? <p style={{ color: "#64748b", fontSize: 13 }}>No Pending Work Arrangement Requests.</p> : pendingRequests.map((request) => <div key={request.id} style={{ padding: "14px 0", borderTop: "1px solid #e2e8f0" }}>
        <strong>Employee #{request.employeeId} · {request.requestType}</strong>
        <p style={{ margin: "6px 0", color: "#475569", fontSize: 13 }}>{request.currentWorkMode || "Unassigned"} → {request.proposedWorkMode} · Effective {request.effectiveFrom}</p>
        <p style={{ margin: "6px 0 12px", color: "#64748b", fontSize: 13 }}>{request.reason}</p>
        <div style={{ display: "flex", gap: 8 }}><button disabled={busy} style={buttonStyle} onClick={() => decideRequest(request.id, true)}>Approve</button><button disabled={busy} style={{ ...buttonStyle, background: "#dc2626" }} onClick={() => decideRequest(request.id, false)}>Reject</button></div>
      </div>)}
    </section>}

    {activeTab === "settings" && isSuperAdmin && <section style={sectionStyle}>
      <h2 style={{ marginTop: 0, fontSize: 18 }}>Admin Permissions</h2>
      <p style={{ color: "#64748b", fontSize: 13 }}>Grant Work Arrangement And Office Management Access Only To The Company Admins Who Need It.</p>
      {admins.length === 0 ? <p style={{ color: "#64748b", fontSize: 13 }}>No Company Admin Accounts Are Available.</p> : admins.map((admin) => <label key={admin.id} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, padding: "12px 0", borderTop: "1px solid #e2e8f0" }}><span><strong>{admin.name}</strong><small style={{ display: "block", color: "#64748b" }}>{admin.email}</small></span><span><input type="checkbox" checked={admin.canManageWorkArrangements} disabled={busy} onChange={(event) => run(() => api.put(`/api/work-arrangements/admin-permissions/${admin.id}`, { canManageWorkArrangements: event.target.checked }), "Admin Permission Updated.")} /> Can Manage Work Arrangements</span></label>)}
    </section>}

    {editorPanel === "office" && <EditorPanel title={officeId ? "Edit Office" : "Add Office"} onClose={() => setEditorPanel(null)}><form onSubmit={saveOffice} style={{ display: "grid", gap: 14 }}>
      {field("Office Name", office.officeName, (v) => setOffice({ ...office, officeName: v }))}
      {field("Address", office.address, (v) => setOffice({ ...office, address: v }))}
      {field("Latitude", office.latitude, (v) => setOffice({ ...office, latitude: v }), "number", false)}
      {field("Longitude", office.longitude, (v) => setOffice({ ...office, longitude: v }), "number", false)}
      <button type="button" onClick={getCurrentLocation} style={{ ...buttonStyle, justifySelf: "start", background: "#475569" }}>Get Current Location</button>
      <label style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" disabled={office.latitude === "" || office.latitude == null || office.longitude === "" || office.longitude == null} checked={office.geofenceEnabled !== false && office.latitude !== "" && office.latitude != null && office.longitude !== "" && office.longitude != null} onChange={(event) => setOffice({ ...office, geofenceEnabled: event.target.checked })} />Enable Geo-Fencing At This Office</label>
      <label style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={!!office.geofenceRadiusOverride} onChange={(event) => setOffice({ ...office, geofenceRadiusOverride: event.target.checked })} />Use Office-Specific Radius</label>
      {office.geofenceRadiusOverride && field("Geo-Fence Radius (Metres)", office.geofenceRadiusMeters, (v) => setOffice({ ...office, geofenceRadiusMeters: v }), "number")}
      <label style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={!!office.active} onChange={(event) => setOffice({ ...office, active: event.target.checked })} />Active</label>
      <div style={{ display: "flex", justifyContent: "flex-end", gap: 8, paddingTop: 10, borderTop: "1px solid #e5e7eb" }}><button type="button" onClick={() => setEditorPanel(null)} style={{ ...buttonStyle, background: "#f1f5f9", color: "#334155" }}>Cancel</button><button type="submit" disabled={busy} style={buttonStyle}>{busy ? "Saving…" : officeId ? "Update Office" : "Add Office"}</button></div>
    </form></EditorPanel>}

    {editorPanel === "shift" && <EditorPanel title={shiftId ? "Edit Shift" : "Add Shift"} onClose={() => setEditorPanel(null)}><form onSubmit={saveShift} style={{ display: "grid", gap: 14 }}>
      {field("Shift Name", shift.shiftName, (v) => setShift({ ...shift, shiftName: v }))}
      {field("Shift Code", shift.shiftCode, (v) => setShift({ ...shift, shiftCode: v }))}
      {field("Start Time", shift.startTime, (v) => setShift({ ...shift, startTime: v }), "time")}
      {field("End Time", shift.endTime, (v) => setShift({ ...shift, endTime: v }), "time")}
      {field("Break (Minutes)", shift.breakDurationMinutes, (v) => setShift({ ...shift, breakDurationMinutes: v }), "number")}
      {field("Grace Period (Minutes)", shift.gracePeriodMinutes, (v) => setShift({ ...shift, gracePeriodMinutes: v }), "number")}
      {field("Weekly Off Days", shift.weeklyOffDays, (v) => setShift({ ...shift, weeklyOffDays: v }), "text", false)}
      {field("Applicable Modes (Comma Separated)", shift.applicableWorkModes, (v) => setShift({ ...shift, applicableWorkModes: v }), "text", false)}
      {field("Effective From", shift.effectiveFrom, (v) => setShift({ ...shift, effectiveFrom: v }), "date", false)}
      {field("Effective To", shift.effectiveTo, (v) => setShift({ ...shift, effectiveTo: v }), "date", false)}
      <label style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={!!shift.active} onChange={(event) => setShift({ ...shift, active: event.target.checked })} />Active</label>
      <div style={{ display: "flex", justifyContent: "flex-end", gap: 8, paddingTop: 10, borderTop: "1px solid #e5e7eb" }}><button type="button" onClick={() => setEditorPanel(null)} style={{ ...buttonStyle, background: "#f1f5f9", color: "#334155" }}>Cancel</button><button type="submit" disabled={busy} style={buttonStyle}>{busy ? "Saving…" : shiftId ? "Update Shift" : "Add Shift"}</button></div>
    </form></EditorPanel>}

    {editorPanel === "holiday" && <EditorPanel title={holidayId ? "Edit Holiday" : "Add Holiday"} onClose={() => setEditorPanel(null)}><form onSubmit={saveHoliday} style={{ display: "grid", gap: 14 }}>
      {field("Holiday Name", holiday.name, (v) => setHoliday({ ...holiday, name: v }))}
      {field("Date", holiday.holidayDate, (v) => setHoliday({ ...holiday, holidayDate: v }), "date")}
      <label style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={!!holiday.repeatsAnnually} onChange={(event) => setHoliday({ ...holiday, repeatsAnnually: event.target.checked })} />Repeats Annually</label>
      <label style={{ display: "flex", alignItems: "center", gap: 8 }}><input type="checkbox" checked={!!holiday.active} onChange={(event) => setHoliday({ ...holiday, active: event.target.checked })} />Active</label>
      <div style={{ display: "flex", justifyContent: "flex-end", gap: 8, paddingTop: 10, borderTop: "1px solid #e5e7eb" }}><button type="button" onClick={() => setEditorPanel(null)} style={{ ...buttonStyle, background: "#f1f5f9", color: "#334155" }}>Cancel</button><button type="submit" disabled={busy} style={buttonStyle}>{busy ? "Saving…" : holidayId ? "Update Holiday" : "Add Holiday"}</button></div>
    </form></EditorPanel>}
  </main>;
}
