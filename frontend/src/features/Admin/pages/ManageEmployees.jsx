import React, { useState, useEffect, useCallback, useMemo } from "react";
import api from "@/lib/apiClient";
import { Button, PageHeader, Tabs } from "@/components/ui/DesignSystem";
import EmployeeWorkArrangementEditor from "@/features/shared/EmployeeWorkArrangementEditor";
import FinancePagination from "@/features/Admin/components/FinancePagination";
import {
  Search, Edit2, Eye, Trash2, RefreshCw, ChevronDown,
  User, Mail, Phone, Briefcase, Building2, Calendar,
  Shield, AlertCircle, X, Check,
} from "lucide-react";

/* ── Design tokens ── */
const T = {
  navy: "#0D1F2D", navyMid: "#1E3448", coral: "#FF6B35", teal: "#00C2A8",
  bg: "#F5F7FB", border: "#E8ECF2",
};

const DEPARTMENTS = [
  "Engineering", "Product", "Design", "Sales", "Marketing",
  "Finance", "HR", "Operations", "Customer Success", "Legal", "Other",
];
const ROLES = ["EMPLOYEE", "ADMIN"];
const STATUSES = ["ACTIVE", "INACTIVE", "SUSPENDED"];

const CSS = `
@import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600&display=swap');
.me { font-family:'DM Sans',sans-serif; background:${T.bg}; min-height:100vh; }
.me .fd { font-family:'Sora',sans-serif; }
.me-card { background:#fff; border:1.5px solid ${T.border}; border-radius:18px; box-shadow:0 2px 14px rgba(13,31,45,.05); overflow:hidden; }
.me-input { width:100%; border:1.5px solid ${T.border}; border-radius:10px; padding:9px 14px; font-size:13px; font-family:'DM Sans',sans-serif; color:${T.navy}; outline:none; transition:border-color .2s,box-shadow .2s; background:#fff; }
.me-input:focus { border-color:${T.coral}; box-shadow:0 0 0 3px rgba(255,107,53,.1); }
.me-select { appearance:none; width:100%; border:1.5px solid ${T.border}; border-radius:10px; padding:9px 34px 9px 14px; font-size:13px; font-family:'DM Sans',sans-serif; color:${T.navy}; outline:none; background:#fff url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='12' viewBox='0 0 24 24' fill='none' stroke='%2394a3b8' stroke-width='2.5'%3E%3Cpath d='m6 9 6 6 6-6'/%3E%3C/svg%3E") no-repeat right 12px center; transition:border-color .2s; }
.me-select:focus { border-color:${T.coral}; box-shadow:0 0 0 3px rgba(255,107,53,.1); }
.me-row { background:#fff; border-bottom:1px solid ${T.border}; transition:background .15s; }
.me-row:last-child { border-bottom:none; }
.me-row:hover { background:#FAFBFF; }
.me-btn { display:inline-flex; align-items:center; gap:6px; padding:7px 14px; border-radius:9px; border:1.5px solid; font-size:11px; font-weight:700; cursor:pointer; transition:all .15s; font-family:'DM Sans',sans-serif; }
.me-badge { display:inline-flex; align-items:center; padding:3px 9px; border-radius:999px; font-size:10px; font-weight:700; }
.me-filter-grid { display:grid; grid-template-columns:minmax(220px,1fr) repeat(3,minmax(110px,auto)); gap:12px; align-items:center; }
.me-modal-backdrop { overflow-y:auto; }
.me-modal { width:min(100%, 700px) !important; max-width:calc(100vw - 32px) !important; max-height:calc(100dvh - 32px) !important; overflow:auto; }
@media(max-width:900px) { .me-filter-grid { grid-template-columns:repeat(2,minmax(0,1fr)); } .me-filter-grid > :first-child { grid-column:1/-1; } }
@media(max-width:600px) { .me-filter-grid { grid-template-columns:minmax(0,1fr); } .me-filter-grid > :first-child { grid-column:auto; } .me-card { border-radius:14px; } }
@keyframes meUp { from{opacity:0;transform:translateY(7px)} to{opacity:1;transform:translateY(0)} }
.me-in { animation:meUp .35s ease both; }
@keyframes spin { to{transform:rotate(360deg)} }
`;

/* ── Status badge ── */
function StatusBadge({ status }) {
  const map = {
    ACTIVE:    { bg: "rgba(16,185,129,.1)",  color: "#10b981", border: "rgba(16,185,129,.3)",  label: "Active"    },
    INACTIVE:  { bg: "rgba(148,163,184,.1)", color: "#94a3b8", border: "rgba(148,163,184,.3)", label: "Inactive"  },
    SUSPENDED: { bg: "rgba(239,68,68,.1)",   color: "#EF4444", border: "rgba(239,68,68,.3)",   label: "Suspended" },
  };
  const s = map[status] || map.INACTIVE;
  return (
    <span className="me-badge" style={{ background: s.bg, color: s.color, border: `1px solid ${s.border}` }}>
      {s.label}
    </span>
  );
}

/* ── Role badge ── */
function RoleBadge({ role }) {
  const isAdmin = role === "ADMIN";
  return (
    <span className="me-badge" style={{
      background: isAdmin ? "rgba(129,140,248,.1)" : "rgba(0,194,168,.1)",
      color:      isAdmin ? "#818cf8" : T.teal,
      border:     isAdmin ? "1px solid rgba(129,140,248,.3)" : "1px solid rgba(0,194,168,.3)",
    }}>
      {isAdmin ? <Shield size={9} style={{ marginRight: 4 }} /> : null}
      {role}
    </span>
  );
}

/* ── Avatar ── */
function Avatar({ name = "?", photoUrl }) {
  const initials = name.split(" ").map(w => w[0]).join("").slice(0, 2).toUpperCase();
  if (photoUrl) return <img src={photoUrl} alt={name} style={{ width: 36, height: 36, borderRadius: "50%", objectFit: "cover", border: "2px solid rgba(255,107,53,.2)" }} />;
  return (
    <div style={{ width: 36, height: 36, borderRadius: "50%", background: `linear-gradient(135deg,${T.coral},${T.teal})`, display: "flex", alignItems: "center", justifyContent: "center", color: "#fff", fontSize: 12, fontWeight: 800, flexShrink: 0, fontFamily: "sora,sans-serif" }}>
      {initials}
    </div>
  );
}

/* ═══════════════════════════════════════════════════════════════════ */
export default function ManageEmployees({ navigateTo }) {
  const [employees,   setEmployees]   = useState([]);
  const [loading,     setLoading]     = useState(true);
  const [error,       setError]       = useState(null);
  const [search,      setSearch]      = useState("");
  const [filterDept,  setFilterDept]  = useState("All");
  const [filterRole,  setFilterRole]  = useState("All");
  const [filterStatus,setFilterStatus]= useState("All");
  const [viewEmp,     setViewEmp]     = useState(null);
  const [editEmp,     setEditEmp]     = useState(null);
  const [editForm,    setEditForm]    = useState({});
  const [saving,      setSaving]      = useState(false);
  const [deleting,    setDeleting]    = useState(null);
  const [successMsg,  setSuccessMsg]  = useState(null);
  const [userTypeTab, setUserTypeTab] = useState("ALL"); // "ALL" | "EMPLOYEE" | "ADMIN"
  const [page, setPage] = useState(1);
  const pageSize = 10;
  const canCreateAdmin = ["GLOBAL_ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"].includes((localStorage.getItem("role") || "").toUpperCase().replace(/^ROLE_/, ""));

  /* ── Fetch employees ── */
  const fetchEmployees = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res  = await api.get("/api/users/tenant");
      const raw  = res.data?.data || res.data || [];
      setEmployees(Array.isArray(raw) ? raw : []);
    } catch (err) {
      console.error("ManageEmployees fetch error:", err);
      setError("Failed To Load Employees. Please Try Again.");
    } finally { setLoading(false); }
  }, []);

  useEffect(() => { fetchEmployees(); }, [fetchEmployees]);

  /* ── Filter ── */
  const filtered = useMemo(() => {
    const q = search.toLowerCase();
    return employees.filter(e => {
      if (q && !`${e.fullName} ${e.email} ${e.employeeId} ${e.department} ${e.position}`.toLowerCase().includes(q)) return false;
      if (filterDept   !== "All" && e.department !== filterDept)   return false;
      if (filterRole   !== "All" && e.role       !== filterRole)   return false;
      if (filterStatus !== "All" && e.status      !== filterStatus) return false;
      if (userTypeTab === "EMPLOYEE" && e.role !== "EMPLOYEE") return false;
      if (userTypeTab === "ADMIN"    && e.role === "EMPLOYEE") return false;
      return true;
    });
  }, [employees, search, filterDept, filterRole, filterStatus, userTypeTab]);

  /* ── Open edit modal ── */
  const openEdit = (emp) => {
    setEditEmp(emp);
    setEditForm({
      fullName:   emp.fullName   || "",
      email:      emp.email      || "",
      mobile:     emp.mobile     || "",
      position:   emp.position   || "",
      department: emp.department || "",
      role:       emp.role       || "EMPLOYEE",
      status:     emp.status     || "ACTIVE",
      employeeId: emp.employeeId || "",
      joiningDate:emp.joiningDate|| "",
    });
  };

  /* ── Save edit ── */
  const saveEdit = async () => {
    if (!editEmp) return;
    setSaving(true);
    try {
      await api.put(`/api/users/tenant/${editEmp.id}`, editForm);
      setSuccessMsg("Employee updated successfully.");
      setTimeout(() => setSuccessMsg(null), 3000);
      setEditEmp(null);
      await fetchEmployees();
    } catch (err) {
      console.error("Update employee error:", err);
      setError(err.response?.data?.message || "Failed To Update Employee.");
    } finally { setSaving(false); }
  };

  /* ── Delete employee ── */
  const deleteEmployee = async (emp) => {
    if (!window.confirm(`Remove ${emp.fullName} from the system?`)) return;
    setDeleting(emp.id);
    try {
      await api.delete(`/api/users/tenant/${emp.id}`);
      setSuccessMsg(`${emp.fullName} removed successfully.`);
      setTimeout(() => setSuccessMsg(null), 3000);
      await fetchEmployees();
    } catch (err) {
      console.error("Delete error:", err);
      setError("Failed To Delete Employee.");
    } finally { setDeleting(null); }
  };

  /* ── Unique departments ── */
  const departments = useMemo(() => {
    const set = new Set(employees.map(e => e.department).filter(Boolean));
    return ["All", ...set];
  }, [employees]);

  return (
    <div className="me" style={{ padding: "0 0 56px" }}>
      <style>{CSS}</style>

      {/* ── HERO ── */}
      <PageHeader title="Manage Employees" actions={<><Tabs label="Employee Type" items={[{value:"ALL",label:"All"},{value:"EMPLOYEE",label:"Employees"},{value:"ADMIN",label:"Admins"}]} value={userTypeTab} onChange={value => { setUserTypeTab(value); setPage(1); }} /><Button onClick={() => navigateTo?.("ad_onboard")}>Add Employee</Button>{canCreateAdmin && <Button variant="secondary" onClick={() => navigateTo?.("ad_mgmt")}>Add Admin</Button>}<Button variant="secondary" onClick={fetchEmployees}><RefreshCw size={13}/> Refresh</Button></>} />
      

      <div style={{ padding: 0 }}>

        {/* ── ALERTS ── */}
        {error && (
          <div className="me-in" style={{ background: "#fef2f2", border: "1.5px solid #fecaca", borderRadius: 12, padding: "12px 16px", display: "flex", alignItems: "center", gap: 10, marginBottom: 16 }}>
            <AlertCircle size={16} color="#EF4444" />
            <p style={{ fontSize: 13, color: "#991b1b", fontWeight: 600, flex: 1 }}>{error}</p>
            <button onClick={() => setError(null)} style={{ background: "none", border: "none", cursor: "pointer" }}><X size={14} color="#991B1B" /></button>
          </div>
        )}
        {successMsg && (
          <div className="me-in" style={{ background: "#f0fdf4", border: "1.5px solid #86efac", borderRadius: 12, padding: "12px 16px", display: "flex", alignItems: "center", gap: 10, marginBottom: 16 }}>
            <Check size={16} color="#16A34A" />
            <p style={{ fontSize: 13, color: "#166534", fontWeight: 600 }}>{successMsg}</p>
          </div>
        )}

        {/* ── FILTERS ── */}
        <div className="me-card" style={{ marginBottom: 18, padding: "16px 18px" }}>
          <div className="me-filter-grid">
            <div style={{ position: "relative" }}>
              <Search size={14} color="#94a3b8" style={{ position: "absolute", left: 12, top: "50%", transform: "translatey(-50%)" }} />
              <input className="me-input" style={{ paddingLeft: 36 }} placeholder="Search By Name, Email, Department…" value={search} onChange={e => { setSearch(e.target.value); setPage(1); }} />
            </div>
            <div style={{ position: "relative", minWidth: 140 }}>
              <select className="me-select" value={filterDept} onChange={e => { setFilterDept(e.target.value); setPage(1); }}>
                {departments.map(d => <option key={d}>{d}</option>)}
              </select>
            </div>
            <div style={{ position: "relative", minWidth: 120 }}>
              <select className="me-select" value={filterRole} onChange={e => { setFilterRole(e.target.value); setPage(1); }}>
                {["All", ...ROLES].map(r => <option key={r}>{r}</option>)}
              </select>
            </div>
            <div style={{ position: "relative", minWidth: 130 }}>
              <select className="me-select" value={filterStatus} onChange={e => { setFilterStatus(e.target.value); setPage(1); }}>
                {["All", ...STATUSES].map(s => <option key={s}>{s}</option>)}
              </select>
            </div>
          </div>
          <p style={{ fontSize: 11, color: "#94a3b8", marginTop: 10 }}>
            Showing {filtered.length} of {employees.length} employees
          </p>
        </div>

        {/* ── TABLE ── */}
        <div className="me-card">
          {loading ? (
            <div style={{ padding: "48px 0", textAlign: "center" }}>
              <div style={{ width: 36, height: 36, border: `3px solid ${T.coral}`, borderTopColor: "transparent", borderRadius: "50%", animation: "spin .9s linear infinite", margin: "0 auto 12px" }} />
              <p style={{ fontSize: 13, color: "#64748b" }}>Loading Employees…</p>
            </div>
          ) : filtered.length === 0 ? (
            <div style={{ padding: "48px 24px", textAlign: "center" }}>
              <span style={{ fontSize: 40, display: "block", marginBottom: 12 }}>👥</span>
              <p className="fd" style={{ fontSize: 15, fontWeight: 800, color: T.navy, marginBottom: 6 }}>No Employees Found</p>
              <p style={{ fontSize: 13, color: "#94a3b8" }}>{search ? "Try Adjusting Your Search Or Filters." : "No Employees Have Been Added Yet."}</p>
            </div>
          ) : (
            <div style={{ overflowX: "auto" }}>
              <table style={{ width: "100%", borderCollapse: "collapse" }}>
                <thead>
                  <tr style={{ background: "#f8faff", borderBottom: `1.5px solid ${T.border}` }}>
                    {["Employee", "Department / Role", "Contact", "Joined", "Status", "Actions"].map(h => (
                      <th key={h} style={{ padding: "12px 16px", textAlign: "left", fontSize: 10, fontWeight: 800, color: "#94a3b8", textTransform: "uppercase", letterSpacing: ".08em", whiteSpace: "nowrap" }}>{h}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {filtered.slice((page - 1) * pageSize, page * pageSize).map((emp, i) => (
                    <tr key={emp.id} className="me-row" style={{ animationDelay: `${i * 0.04}s` }}>
                      {/* Employee */}
                      <td style={{ padding: "12px 16px" }}>
                        <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
                          <Avatar name={emp.fullName} photoUrl={emp.photoUrl} />
                          <div>
                            <p style={{ fontSize: 13, fontWeight: 700, color: T.navy }}>{emp.fullName || "—"}</p>
                            <p style={{ fontSize: 11, color: "#64748b" }}>{emp.employeeId || ""}</p>
                          </div>
                        </div>
                      </td>
                      {/* Dept / Role */}
                      <td style={{ padding: "12px 16px" }}>
                        <p style={{ fontSize: 13, fontWeight: 600, color: T.navy }}>{emp.position || "—"}</p>
                        <div style={{ display: "flex", alignItems: "center", gap: 6, marginTop: 4 }}>
                          <Building2 size={10} color="#94A3B8" />
                          <p style={{ fontSize: 11, color: "#64748b" }}>{emp.department || "—"}</p>
                          <RoleBadge role={emp.role} />
                        </div>
                      </td>
                      {/* Contact */}
                      <td style={{ padding: "12px 16px" }}>
                        <div style={{ display: "flex", alignItems: "center", gap: 6, marginBottom: 3 }}>
                          <Mail size={10} color="#94A3B8" />
                          <p style={{ fontSize: 12, color: "#475569", overflow: "hidden", textOverflow: "ellipsis", maxWidth: 180 }}>{emp.email}</p>
                        </div>
                        {emp.mobile && (
                          <div style={{ display: "flex", alignItems: "center", gap: 6 }}>
                            <Phone size={10} color="#94A3B8" />
                            <p style={{ fontSize: 12, color: "#475569" }}>{emp.mobile}</p>
                          </div>
                        )}
                      </td>
                      {/* Joined */}
                      <td style={{ padding: "12px 16px" }}>
                        <p style={{ fontSize: 12, color: "#475569" }}>
                          {emp.joiningDate
                            ? new Date(emp.joiningDate).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" })
                            : "—"}
                        </p>
                      </td>
                      {/* Status */}
                      <td style={{ padding: "12px 16px" }}>
                        <StatusBadge status={emp.status} />
                      </td>
                      {/* Actions */}
                      <td style={{ padding: "12px 16px" }}>
                        <div style={{ display: "flex", gap: 6 }}>
                          <button className="me-btn" onClick={() => setViewEmp(emp)}
                            style={{ borderColor: "rgba(0,194,168,.3)", background: "rgba(0,194,168,.08)", color: T.teal }}>
                            <Eye size={11} />
                          </button>
                          <button className="me-btn" onClick={() => openEdit(emp)}
                            style={{ borderColor: "rgba(99,102,241,.3)", background: "rgba(99,102,241,.08)", color: "#6366f1" }}>
                            <Edit2 size={11} />
                          </button>
                          <button className="me-btn" onClick={() => deleteEmployee(emp)} disabled={deleting === emp.id}
                            style={{ borderColor: "rgba(239,68,68,.25)", background: "rgba(239,68,68,.06)", color: "#ef4444", opacity: deleting === emp.id ? .6 : 1 }}>
                            {deleting === emp.id ? "…" : <Trash2 size={11} />}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <FinancePagination page={page} total={filtered.length} pageSize={pageSize} onPageChange={setPage} />
        </div>
      </div>

      {/* ── VIEW MODAL ── */}
      {viewEmp && (
        <Modal title={viewEmp.fullName} onClose={() => setViewEmp(null)}>
          <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 16 }}>
            {[
              ["Employee ID",  viewEmp.employeeId || "—"],
              ["Email",        viewEmp.email],
              ["Mobile",       viewEmp.mobile     || "—"],
              ["Position",     viewEmp.position   || "—"],
              ["Department",   viewEmp.department || "—"],
              ["Role",         viewEmp.role],
              ["Status",       viewEmp.status],
              ["Joined",       viewEmp.joiningDate
                ? new Date(viewEmp.joiningDate).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" })
                : "—"],
            ].map(([l, v]) => (
              <div key={l} style={{ padding: "10px 14px", background: "#f8faff", borderRadius: 10, border: `1px solid ${T.border}` }}>
                <p style={{ fontSize: 10, fontWeight: 700, color: "#94a3b8", textTransform: "uppercase", letterSpacing: ".07em", marginBottom: 4 }}>{l}</p>
                <p style={{ fontSize: 13, fontWeight: 600, color: T.navy }}>{v}</p>
              </div>
            ))}
          </div>
        </Modal>
      )}

      {/* ── EDIT MODAL ── */}
      {editEmp && (
        <Modal title={`Edit — ${editEmp.fullName}`} onClose={() => setEditEmp(null)} wide>
          <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 14 }}>
            {[
              { label: "Full Name",   key: "Fullname",   type: "text" },
              { label: "Employee ID", key: "Employeeid", type: "text" },
              { label: "Email",       key: "email",      type: "email" },
              { label: "Mobile",      key: "mobile",     type: "tel" },
              { label: "Position",    key: "position",   type: "text" },
              { label: "Joining Date",key: "Joiningdate",type: "date" },
            ].map(({ label, key, type }) => (
              <div key={key}>
                <label style={{ fontSize: 11, fontWeight: 700, color: "#64748b", textTransform: "uppercase", letterSpacing: ".06em", display: "block", marginBottom: 6 }}>{label}</label>
                <input className="me-input" type={type} value={editForm[key] || ""} onChange={e => setEditForm(f => ({ ...f, [key]: e.target.value }))} />
              </div>
            ))}
            <div>
              <label style={{ fontSize: 11, fontWeight: 700, color: "#64748b", textTransform: "uppercase", letterSpacing: ".06em", display: "block", marginBottom: 6 }}>Department</label>
              <select className="me-select" value={editForm.department} onChange={e => setEditForm(f => ({ ...f, department: e.target.value }))}>
                {DEPARTMENTS.map(d => <option key={d}>{d}</option>)}
              </select>
            </div>
            <div>
              <label style={{ fontSize: 11, fontWeight: 700, color: "#64748b", textTransform: "uppercase", letterSpacing: ".06em", display: "block", marginBottom: 6 }}>Role</label>
              <select className="me-select" value={editForm.role} onChange={e => setEditForm(f => ({ ...f, role: e.target.value }))}>
                {ROLES.map(r => <option key={r}>{r}</option>)}
              </select>
            </div>
            <div>
              <label style={{ fontSize: 11, fontWeight: 700, color: "#64748b", textTransform: "uppercase", letterSpacing: ".06em", display: "block", marginBottom: 6 }}>Status</label>
              <select className="me-select" value={editForm.status} onChange={e => setEditForm(f => ({ ...f, status: e.target.value }))}>
                {STATUSES.map(s => <option key={s}>{s}</option>)}
              </select>
            </div>
          </div>
          {editEmp.role === "EMPLOYEE" && <EmployeeWorkArrangementEditor key={editEmp.id} employeeId={editEmp.id} />}
          <div style={{ display: "flex", gap: 10, justifyContent: "flex-end", marginTop: 20 }}>
            <button onClick={() => setEditEmp(null)} className="me-btn" style={{ borderColor: T.border, background: "#fff", color: T.navy }}>Cancel</button>
            <button onClick={saveEdit} disabled={saving}
              style={{ display: "inline-flex", alignItems: "center", gap: 7, padding: "10px 20px", borderRadius: 11, background: `linear-gradient(135deg,${T.coral},#ff5722)`, color: "#fff", fontSize: 13, fontWeight: 800, border: "none", cursor: saving ? "not-allowed" : "pointer", opacity: saving ? .7 : 1, fontFamily: "dm sans" }}>
              {saving ? "Saving…" : "Save Changes"}
            </button>
          </div>
        </Modal>
      )}
    </div>
  );
}

/* ── Reusable Modal ── */
function Modal({ title, onClose, children, wide = false }) {
  return (
    <div className="me-modal-backdrop" style={{ position: "fixed", inset: 0, background: "rgba(13,31,45,.55)", display: "flex", alignItems: "center", justifyContent: "center", zIndex: 1000, padding: 16 }}>
      <div className="me-in me-modal" style={{ background: "#fff", borderRadius: 20, width: "100%", maxWidth: wide ? 700 : 520, maxHeight: "90vh", overflow: "auto", boxShadow: "0 24px 64px rgba(13,31,45,.2)" }}>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", padding: "18px 22px", borderBottom: `1.5px solid #E8ECF2` }}>
          <p style={{ fontSize: 16, fontWeight: 800, color: "#0d1f2d", fontFamily: "sora,sans-serif" }}>{title}</p>
          <button onClick={onClose} style={{ background: "none", border: "none", cursor: "pointer", padding: 4 }}><X size={18} color="#94a3b8" /></button>
        </div>
        <div style={{ padding: "20px 22px" }}>{children}</div>
      </div>
    </div>
  );
}
