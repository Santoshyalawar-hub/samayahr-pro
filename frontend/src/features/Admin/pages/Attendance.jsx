import React, { useState, useEffect, useCallback, useMemo, useRef } from "react";
import ReactDOM from "react-dom";
import api from "@/lib/apiClient";
import { Button } from "@/components/ui/DesignSystem";

// ─── Design tokens ───────────────────────────────────────────────────────────
const C = {
  coral:  "#FF6B35", teal:   "#00C2A8", navy:   "#0D1F2D",
  navy2:  "#162639", muted:  "#64748b", border: "#E8EDF3",
  bg:     "#F4F6F9", white:  "#FFFFFF", green:  "#10b981",
  amber:  "#f59e0b", red:    "#ef4444", indigo: "#6366f1", purple: "#8b5cf6",
};

// ─── Helpers ──────────────────────────────────────────────────────────────────
const fmtDate = (iso) => {
  if (!iso) return "—";
  const d = new Date(iso);
  return isNaN(d) ? "—" : d.toLocaleDateString("en-IN", { day:"2-digit", month:"short", year:"numeric" });
};

const fmtTime = (iso) => {
  if (!iso || iso === "-" || iso === "—") return "—";
  const d = new Date(iso);
  return isNaN(d) ? "—" : d.toLocaleTimeString("en-IN", { hour:"2-digit", minute:"2-digit", hour12:true });
};

const fmtDuration = (val) => {
  if (!val || val === "-" || val === "—") return "—";
  // Already formatted like "08:30:00"
  if (typeof val === "string" && val.includes(":")) return val.slice(0, 5);
  // Seconds number
  const s = parseInt(val) || 0;
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  return `${String(h).padStart(2,"0")}h ${String(m).padStart(2,"0")}m`;
};

const pad = (n) => String(n).padStart(2,"0");
const today = () => new Date().toISOString().slice(0,10);
const localDateToday = () => { const d=new Date(); return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}`; };

// ─── Tenant context helpers ────────────────────────────────────────────────────
const tenantCtx = () => ({
  tenantCode: localStorage.getItem("tenantCode") || "",
  companyId:  localStorage.getItem("companyId")  || "",
});

// ─── Download helpers ─────────────────────────────────────────────────────────
const downloadCSV = (rows, filename) => {
  if (!rows?.length) return;
  const headers = Object.keys(rows[0]);
  const csv = [
    headers.join(","),
    ...rows.map(r => headers.map(h => `"${String(r[h]??"").replace(/"/g,'""')}"`).join(","))
  ].join("\n");
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([csv], { type:"text/csv" }));
  a.download = filename;
  a.click();
};

const downloadPDF = (title, rows, filename) => {
  const headers = rows?.length ? Object.keys(rows[0]) : [];
  const tRows = (rows||[]).map(r =>
    `<tr>${headers.map(h => `<td>${r[h]??""}</td>`).join("")}</tr>`
  ).join("");
  const html = `<html><head><meta charset="utf-8">
    <style>
      body{font-family:'Segoe UI',sans-serif;padding:32px;color:#0D1F2D;}
      h1{font-size:22px;font-weight:900;border-bottom:3px solid #FF6B35;padding-bottom:10px;margin-bottom:20px;}
      .meta{font-size:11px;color:#64748b;margin-bottom:24px;}
      table{width:100%;border-collapse:collapse;font-size:12px;}
      th{background:#0D1F2D;color:#fff;padding:9px 12px;text-align:left;font-weight:700;font-size:10px;text-transform:uppercase;letter-spacing:.06em;}
      td{padding:8px 12px;border-bottom:1px solid #E8EDF3;color:#334155;}
      tr:nth-child(even) td{background:#F4F6F9;}
      .footer{margin-top:30px;font-size:10px;color:#94a3b8;text-align:center;}
    </style></head>
    <body>
      <h1>${title}</h1>
      <div class="meta">Generated: ${new Date().toLocaleString("en-IN")} | Records: ${rows?.length||0}</div>
      <table><thead><tr>${headers.map(h=>`<th>${h}</th>`).join("")}</tr></thead>
      <tbody>${tRows}</tbody></table>
      <div class="footer">SamayaHR Attendance Report © ${new Date().getFullYear()}</div>
    </body></html>`;
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([html], { type:"text/html" }));
  a.download = filename;
  a.click();
};

// ─── Mini Components ──────────────────────────────────────────────────────────
const Ic = ({ d, size=16, sw=1.8, color="currentColor" }) => (
  <svg width={size} height={size} fill="none" stroke={color}
    strokeWidth={sw} strokeLinecap="round" strokeLinejoin="round" viewBox="0 0 24 24">
    {Array.isArray(d) ? d.map((p,i) => <path key={i} d={p}/>) : <path d={d}/>}
  </svg>
);

const Badge = ({ label, color="#64748b", bg="#f1f5f9" }) => (
  <span style={{ display:"inline-flex", alignItems:"center", gap:4,
    fontSize:10, fontWeight:800, textTransform:"uppercase", letterSpacing:".06em",
    color, background:bg, padding:"3px 9px", borderRadius:999, whiteSpace:"nowrap" }}>
    {label}
  </span>
);

const statusBadge = (status="") => {
  const s = String(status).toLowerCase();
  if (s.includes("present")||s.includes("working")||s.includes("completed"))
    return <Badge label="Present" color={C.teal}   bg="rgba(0,194,168,.12)"/>;
  if (s.includes("absent"))
    return <Badge label="Absent"  color={C.red}    bg="rgba(239,68,68,.1)"/>;
  if (s.includes("leave"))
    return <Badge label="Leave"   color={C.amber}  bg="rgba(245,158,11,.12)"/>;
  if (s.includes("break")||s.includes("on_break"))
    return <Badge label="On Break" color={C.indigo} bg="rgba(99,102,241,.1)"/>;
  if (s.includes("late"))
    return <Badge label="Late"    color={C.coral}  bg="rgba(255,107,53,.1)"/>;
  if (s.includes("half"))
    return <Badge label="Half Day" color={C.purple} bg="rgba(139,92,246,.1)"/>;
  if (s.includes("partial"))
    return <Badge label="Partial" color={C.amber}  bg="rgba(245,158,11,.1)"/>;
  return <Badge label={status||"—"}/>;
};

const ProgressBar = ({ pct, color=C.teal, height=6 }) => (
  <div style={{ width:"100%", height, background:C.border, borderRadius:999, overflow:"hidden" }}>
    <div style={{ width:`${Math.min(pct,100)}%`, height:"100%", background:color, borderRadius:999, transition:"width .6s ease" }}/>
  </div>
);

const PAGE_SIZE = 10;
const Pagination = ({ page, total, onPageChange }) => {
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const first = total === 0 ? 0 : (page - 1) * PAGE_SIZE + 1;
  const last = Math.min(page * PAGE_SIZE, total);
  return <div style={{ display:"flex", alignItems:"center", justifyContent:"flex-end", gap:10, flexWrap:"wrap", color:C.muted, fontSize:11 }}>
    <span>Showing {first}–{last} of {total}</span>
    <button type="button" className="btn-ghost" disabled={page <= 1} onClick={() => onPageChange(page - 1)} aria-label="Previous page">Previous</button>
    <span style={{ minWidth:58, textAlign:"center", fontWeight:700, color:C.navy }}>Page {page} / {pageCount}</span>
    <button type="button" className="btn-ghost" disabled={page >= pageCount} onClick={() => onPageChange(page + 1)} aria-label="Next page">Next</button>
  </div>;
};

const Donut = ({ segments, size=88, stroke=14, label, sublabel }) => {
  const r = (size - stroke) / 2;
  const circ = 2 * Math.PI * r;
  let offset = 0;
  const total = segments.reduce((a,s) => a + s.value, 0) || 1;
  return (
    <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`}>
      <circle cx={size/2} cy={size/2} r={r} fill="none" stroke={C.border} strokeWidth={stroke}/>
      {segments.map((seg, i) => {
        const dash = (seg.value / total) * circ;
        const el = (
          <circle key={i} cx={size/2} cy={size/2} r={r} fill="none"
            stroke={seg.color} strokeWidth={stroke}
            strokeDasharray={`${dash} ${circ - dash}`}
            strokeDashoffset={-offset} strokeLinecap="round"
            style={{ transform:"Rotate(-90Deg)", transformOrigin:"50% 50%", transition:"Stroke-Dasharray .6S Ease" }}/>
        );
        offset += dash;
        return el;
      })}
      <text x={size/2} y={size/2-4} textAnchor="middle"
        fontSize={14} fontWeight={900} fill={C.navy} fontFamily="Sora,sans-serif">{label}</text>
      <text x={size/2} y={size/2+11} textAnchor="middle"
        fontSize={7} fill={C.muted} fontFamily="DM Sans,sans-serif">{sublabel}</text>
    </svg>
  );
};

const Sparkline = ({ data=[], color=C.teal, height=36 }) => {
  if (data.length < 2) return null;
  const max = Math.max(...data, 1), min = Math.min(...data, 0), range = max - min || 1;
  const pts = data.map((v,i) => {
    const x = (i / (data.length - 1)) * 100;
    const y = height - ((v - min) / range) * (height - 6) - 3;
    return `${x},${y}`;
  }).join(" ");
  return (
    <svg viewBox={`0 0 100 ${height}`} preserveAspectRatio="none"
      style={{ width:"100%", height, display:"block" }}>
      <polyline points={pts} fill="none" stroke={color} strokeWidth="2" strokeLinejoin="round"/>
    </svg>
  );
};

// ─── CSS ──────────────────────────────────────────────────────────────────────
const CSS = `
@import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600;700&display=swap');
.adm-att *{box-sizing:border-box;font-family:'DM Sans',sans-serif;}
.adm-att{background:${C.bg};min-height:100vh;padding:24px;}
@keyframes fadeUp{from{opacity:0;transform:translateY(14px)}to{opacity:1;transform:translateY(0)}}
@keyframes pulse{0%,100%{opacity:1;transform:scale(1)}50%{opacity:.4;transform:scale(1.7)}}
@keyframes spin{to{transform:rotate(360deg)}}
.fade-up{animation:fadeUp .35s ease both;}
.fade-up2{animation:fadeUp .35s .08s ease both;}
.fade-up3{animation:fadeUp .35s .16s ease both;}

.stat-card{
  background:#fff;border-radius:16px;border:1.5px solid ${C.border};
  padding:18px 20px;position:relative;overflow:hidden;
  box-shadow:0 2px 10px rgba(13,31,45,.05);transition:transform .2s,box-shadow .2s;
}
.stat-card:hover{transform:translateY(-2px);box-shadow:0 8px 28px rgba(13,31,45,.1);}

.main-card{
  background:#fff;border-radius:18px;border:1.5px solid ${C.border};
  box-shadow:0 2px 12px rgba(13,31,45,.06);overflow:hidden;
}

.adm-table{width:100%;border-collapse:collapse;}
.adm-table thead tr{background:${C.bg};}
.adm-table thead th{
  padding:11px 14px;text-align:left;font-size:10px;font-weight:800;
  text-transform:uppercase;letter-spacing:.08em;color:${C.muted};
  white-space:nowrap;border-bottom:2px solid ${C.border};
}
.adm-table tbody tr{border-bottom:1px solid #F0F4F8;transition:background .15s;}
.adm-table tbody tr:hover{background:#fafcff;}
.adm-table tbody td{padding:10px 14px;font-size:13px;color:${C.navy};}

.tab-pill{
  display:flex;align-items:center;gap:6px;padding:8px 16px;border-radius:10px;
  font-size:12px;font-weight:700;cursor:pointer;transition:all .2s;
  border:1.5px solid ${C.border};background:#fff;color:${C.muted};white-space:nowrap;
}
.tab-pill.active{background:${C.navy};color:#fff;border-color:${C.navy};box-shadow:0 4px 14px rgba(13,31,45,.18);}
.tab-pill:hover:not(.active){background:#f8fafc;border-color:#d1d5db;}

.btn-coral{
  display:inline-flex;align-items:center;gap:6px;
  background:linear-gradient(135deg,${C.coral},#FF5722);color:#fff;border:none;
  border-radius:10px;padding:9px 18px;font-size:12px;font-weight:800;cursor:pointer;
  font-family:'DM Sans',sans-serif;transition:all .2s;box-shadow:0 4px 12px rgba(255,107,53,.25);
}
.btn-coral:hover{transform:translateY(-1px);filter:brightness(1.05);}
.btn-coral:disabled{opacity:.55;cursor:not-allowed;transform:none;}
.btn-ghost{
  display:inline-flex;align-items:center;gap:6px;background:#fff;color:${C.navy};
  border:1.5px solid ${C.border};border-radius:10px;padding:8px 14px;
  font-size:12px;font-weight:700;cursor:pointer;transition:all .15s;
}
.btn-ghost:hover{background:#f8fafc;border-color:#d1d5db;}

.adm-input{
  padding:9px 13px;border-radius:10px;border:1.5px solid ${C.border};
  background:#fff;font-size:12px;outline:none;color:${C.navy};
  font-family:'DM Sans',sans-serif;transition:border-color .15s;
}
.adm-input:focus{border-color:${C.coral};}
.adm-select{
  padding:9px 13px;border-radius:10px;border:1.5px solid ${C.border};
  background:#fff;font-size:12px;color:${C.navy};outline:none;cursor:pointer;
  font-family:'DM Sans',sans-serif;appearance:none;
}

.modal-overlay{
  position:fixed;inset:0;background:rgba(13,31,45,.55);backdrop-filter:blur(7px);
  display:flex;align-items:center;justify-content:center;z-index:500;padding:16px;
}
.modal-box{
  background:#fff;border-radius:20px;width:100%;max-width:520px;max-height:90vh;
  overflow:hidden;display:flex;flex-direction:column;
  box-shadow:0 28px 60px rgba(13,31,45,.22);border:1.5px solid ${C.border};
}
.modal-hdr{background:linear-gradient(135deg,${C.navy},${C.navy2});padding:20px 24px;}
.modal-body{padding:24px;overflow-y:auto;flex:1;}
.modal-label{font-size:10px;font-weight:800;text-transform:uppercase;letter-spacing:.08em;color:${C.muted};display:block;margin-bottom:6px;}

.dept-chip{font-size:10px;font-weight:700;color:${C.teal};background:rgba(0,194,168,.1);padding:2px 8px;border-radius:999px;}
.dl-strip{display:flex;gap:8px;align-items:center;flex-wrap:wrap;}
.adm-att ::-webkit-scrollbar{width:5px;height:5px;}
.adm-att ::-webkit-scrollbar-track{background:#f1f5f9;}
.adm-att ::-webkit-scrollbar-thumb{background:#cbd5e1;border-radius:999px;}
`;

// ═════════════════════════════════════════════════════════════════════════════
//  MAIN COMPONENT
// ═════════════════════════════════════════════════════════════════════════════
export default function AdminAttendance() {

  const TABS = [
    { id:"live",      label:"Live View",   icon:"M15 12a3 3 0 11-6 0 3 3 0 016 0zM2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z" },
    { id:"monthly",   label:"Monthly",     icon:"M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z" },
    { id:"timesheet", label:"Timesheets",  icon:"M9 17v-2m3 2v-4m3 4v-6m2 10H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" },
    { id:"assign",    label:"Assign",      icon:"M12 4v16m8-8H4" },
    { id:"reports",   label:"Reports",     icon:"M11 3.055A9.001 9.001 0 1020.945 13H11V3.055z" },
  ];

  // ── State ──────────────────────────────────────────────────────────────────
  const [activeTab,    setActiveTab]    = useState("live");
  const [stats,        setStats]        = useState({});
  const [employees,    setEmployees]    = useState([]);
  const [timesheets,   setTimesheets]   = useState([]);
  const [timesheetSearch, setTimesheetSearch] = useState("");
  const [timesheetDepartment, setTimesheetDepartment] = useState("All");
  const [timesheetDate, setTimesheetDate] = useState("");
  const [livePage, setLivePage] = useState(1);
  const [timesheetPage, setTimesheetPage] = useState(1);
  const [assignPage, setAssignPage] = useState(1);
  const [assignSearch, setAssignSearch] = useState("");
  const [assignDepartment, setAssignDepartment] = useState("All");
  const [assignDate, setAssignDate] = useState(localDateToday());
  const [loading,      setLoading]      = useState({ stats:false, emp:false, ts:false, monthly:false });
  const [searchQ,      setSearchQ]      = useState("");
  const [deptFilter,   setDeptFilter]   = useState("All");
  const [statusFilter, setStatusFilter] = useState("All");

  // Monthly
  const [monthYear,   setMonthYear]   = useState({ year: new Date().getFullYear(), month: new Date().getMonth() + 1 });
  const [monthlyAll,  setMonthlyAll]  = useState([]);
  const [companyHolidays, setCompanyHolidays] = useState([]);
  const [calendarMode, setCalendarMode] = useState("month");
  const [selectedCalendarDate, setSelectedCalendarDate] = useState(localDateToday());
  const [monthlyDept, setMonthlyDept] = useState(null);
  const [monthlyView, setMonthlyView] = useState("all");
  const [selEmpId,    setSelEmpId]    = useState("");
  const [payrollData, setPayrollData] = useState(null);
  const [empSearch,   setEmpSearch]   = useState("");
  const [showEmpDrop, setShowEmpDrop] = useState(false);
  const [empSearchMode, setEmpSearchMode] = useState("name"); // "name" | "id"
  const [dropPos,     setDropPos]     = useState({ top:0, left:0, width:280 });
  const [allEmployees, setAllEmployees] = useState([]);
  const empInputRef = useRef(null);

  // Modals
  const [assignModal, setAssignModal] = useState(null);
  const [assignForm,  setAssignForm]  = useState({ status:"Present", startDate:today(), endDate:today(), reason:"" });
  const [saving,      setSaving]      = useState(false);

  // ── Loaders ────────────────────────────────────────────────────────────────
  const load = (key, fn) => {
    setLoading(p => ({ ...p, [key]:true }));
    return fn().finally(() => setLoading(p => ({ ...p, [key]:false })));
  };

  const fetchStats = useCallback(() => load("stats", async () => {
    try {
      const r = await api.get("/api/admin/attendance/dashboard-stats");
      setStats(r.data?.data ?? r.data ?? {});
    } catch { setStats({}); }
  }), []);

  const fetchEmployees = useCallback(() => load("emp", async () => {
    try {
      const r = await api.get("/api/admin/attendance/live-employees");
      const raw = r.data?.data ?? r.data ?? [];
      const list = Array.isArray(raw) ? raw
                 : Array.isArray(raw.employees) ? raw.employees : [];

      setEmployees(list.map(e => ({
        id:           e.id         ?? e.userId       ?? "",
        employeeId:   e.employeeCode || "",
        name:         e.name       ?? e.employeeName ?? e.fullName     ?? "",
        email:        e.email      ?? e.mailId       ?? "",
        department:   e.department ?? e.dept         ?? "Not Assigned",
        status:       e.status     ?? e.attendanceStatus ?? "Unknown",

        // ── Clock-in ──────────────────────────────────────────────────────
        punchIn:  e.startTime   ?? e.punchIn   ?? e.inTime     ?? e.checkIn    ?? null,

        // ── Clock-out — backend sends endTime / checkOut ──────────────────
        punchOut: e.endTime     ?? e.punchOut  ?? e.outTime    ?? e.checkOut   ?? null,

        // ── Duration ──────────────────────────────────────────────────────
        hours:       e.workDuration ?? e.hours ?? e.totalHours ?? null,
        breakTime:   e.breakDuration ?? e.breaks ?? null,
        workSecs:    e.totalSeconds  ?? e.workSeconds ?? 0,
      })));
    } catch { setEmployees([]); }
  }), []);

  const fetchTimesheets = useCallback(() => load("ts", async () => {
    try {
      const r = await api.get("/api/admin/attendance/timesheets");
      const raw = r.data?.data ?? r.data ?? [];
      setTimesheets(Array.isArray(raw) ? raw : []);
    } catch { setTimesheets([]); }
  }), []);

  // Monthly — use admin endpoint with tenant context
  const fetchMonthlyAll = useCallback(() => load("monthly", async () => {
    const { tenantCode, companyId } = tenantCtx();
    try {
      const r = await api.get("/api/admin/attendance/monthly/all", {
        params: { year:monthYear.year, month:monthYear.month, tenantCode, companyId },
      });
      setMonthlyAll(r.data?.data ?? r.data ?? []);
    } catch { setMonthlyAll([]); }
  }), [monthYear]);

  const fetchMonthlyDept = useCallback(() => load("monthly", async () => {
    const { tenantCode, companyId } = tenantCtx();
    try {
      const r = await api.get("/api/admin/attendance/monthly/department", {
        params: { year:monthYear.year, month:monthYear.month, tenantCode, companyId },
      });
      setMonthlyDept(r.data?.data ?? r.data ?? {});
    } catch { setMonthlyDept(null); }
  }), [monthYear]);

  const fetchCompanyHolidays = useCallback(async () => {
    try {
      const response = await api.get("/api/work-arrangements/holidays");
      const raw = response.data?.data ?? response.data ?? [];
      setCompanyHolidays(Array.isArray(raw) ? raw.filter(item => item.active !== false) : []);
    } catch {
      setCompanyHolidays([]);
    }
  }, []);

  const fetchPayroll = useCallback(async (empId) => {
    if (!empId) return;
    const { tenantCode } = tenantCtx();
    try {
      const r = await api.get(`/api/admin/attendance/payroll/employee/${empId}`, {
        params: { year:monthYear.year, month:monthYear.month, tenantCode },
      });
      setPayrollData(r.data?.data ?? r.data ?? {});
    } catch { setPayrollData(null); }
  }, [monthYear]);

  // Initial load + auto-refresh every 30s
  useEffect(() => {
    fetchStats(); fetchEmployees(); fetchTimesheets();
    fetchCompanyHolidays();
    const id = setInterval(() => { fetchStats(); fetchEmployees(); }, 30000);
    return () => clearInterval(id);
  }, [fetchCompanyHolidays]);

  // Load all tenant employees for Single Employee search dropdown
  useEffect(() => {
    api.get("/api/users/tenant/employees")
      .then(res => {
        const raw = res.data?.data ?? res.data;
        const list = Array.isArray(raw) ? raw : [];
        setAllEmployees(list.map(e => ({
          id:         String(e.id ?? ""),
          employeeId: e.employeeId ?? e.employeeCode ?? "",
          name:       e.fullName   ?? e.name ?? e.employeeName ?? "",
          department: e.department ?? "—",
        })).filter(e => e.id && e.name));
      })
      .catch(() => {
        // Fallback: try all tenant users
        api.get("/api/users/tenant")
          .then(res => {
            const raw = res.data?.data ?? res.data;
            const list = Array.isArray(raw) ? raw : [];
            setAllEmployees(list
              .filter(e => (e.role || "").toUpperCase() !== "ADMIN")
              .map(e => ({
                id:         String(e.id ?? ""),
                employeeId: e.employeeId ?? e.employeeCode ?? "",
                name:       e.fullName   ?? e.name ?? e.employeeName ?? "",
                department: e.department ?? "—",
              })).filter(e => e.id && e.name));
          })
          .catch(() => {});
      });
  }, []);

  useEffect(() => {
    if (activeTab === "monthly") {
      if (monthlyView === "all")      fetchMonthlyAll();
      if (monthlyView === "dept")     fetchMonthlyDept();
      if (monthlyView === "employee" && selEmpId) fetchPayroll(selEmpId);
    }
  }, [activeTab, monthlyView, monthYear, selEmpId]);

  useEffect(() => {
    const [year, month] = selectedCalendarDate.split("-").map(Number);
    if (year !== monthYear.year || month !== monthYear.month)
      setSelectedCalendarDate(`${monthYear.year}-${pad(monthYear.month)}-01`);
  }, [monthYear]);

  // ── Derived stats ──────────────────────────────────────────────────────────
  const filteredEmps = useMemo(() => employees.filter(e => {
    const q = searchQ.toLowerCase();
    const mq = !q || e.name.toLowerCase().includes(q) || e.email.toLowerCase().includes(q) || String(e.id).includes(q);
    const md = deptFilter === "All" || e.department === deptFilter;
    const ms = statusFilter === "All" || e.status?.toLowerCase().includes(statusFilter.toLowerCase());
    return mq && md && ms;
  }), [employees, searchQ, deptFilter, statusFilter]);

  const departments = useMemo(() =>
    ["All", ...new Set(employees.map(e => e.department).filter(Boolean))],
    [employees]
  );

  const liveEmployeesPage = filteredEmps.slice((livePage - 1) * PAGE_SIZE, livePage * PAGE_SIZE);
  useEffect(() => { setLivePage(1); }, [searchQ, deptFilter, statusFilter]);
  useEffect(() => { setTimesheetPage(1); }, [timesheetSearch, timesheetDepartment, timesheetDate]);
  useEffect(() => { setAssignPage(1); }, [assignSearch, assignDepartment]);

  const liveStats = useMemo(() => ({
    total:   stats.totalEmployees ?? employees.length,
    present: stats.presentToday   ?? employees.filter(e => /working|present|completed/i.test(e.status)).length,
    absent:  stats.absentToday    ?? employees.filter(e => /absent/i.test(e.status)).length,
    onBreak: stats.onBreak        ?? employees.filter(e => /break/i.test(e.status)).length,
    onLeave: stats.onLeave        ?? employees.filter(e => /leave/i.test(e.status)).length,
    late:    stats.lateToday      ?? employees.filter(e => /late/i.test(e.status)).length,
    pending: stats.pendingRequests ?? 0,
    working: stats.workingNow     ?? employees.filter(e => /working/i.test(e.status)).length,
  }), [stats, employees]);

  const presentPct = liveStats.total ? Math.round((liveStats.present / liveStats.total) * 100) : 0;

  // ── Actions ────────────────────────────────────────────────────────────────
  const handleAssign = async () => {
    if (!assignModal) return;
    if (!assignModal.id) {
      alert("Could Not Identify This Employee. Refresh The Attendance List And Try Again.");
      return;
    }
    if (!assignForm.startDate || !assignForm.endDate) {
      alert("Please Select Both A Start Date And An End Date.");
      return;
    }
    if (assignForm.startDate > assignForm.endDate) {
      alert("Start Date Cannot Be After End Date.");
      return;
    }
    setSaving(true);
    try {
      await api.post(
        `/api/admin/attendance/apply-manual-attendance/${assignModal.id}`,
        {
          leaveType: assignForm.status.toUpperCase().replace(/ /g,"_"),
          startDate: assignForm.startDate,
          endDate:   assignForm.endDate || assignForm.startDate,
          reason:    assignForm.reason || "Marked manually by admin",
        }
      );
      alert("Attendance Assigned Successfully!");
      setAssignModal(null); fetchEmployees(); fetchStats();
    } catch (error) {
      const message = error?.response?.data?.message || error?.message || "Failed to assign attendance. Please try again.";
      alert(message);
    } finally {
      setSaving(false);
    }
  };

  // ── Export helpers ─────────────────────────────────────────────────────────
  /*
    Live export now includes Clock-In AND Clock-Out columns.
  */
  const exportLiveCSV = () => {
    const rows = filteredEmps.map(e => ({
      "Employee ID":   e.employeeId || e.id,
      "Name":          e.name,
      "Email":         e.email,
      "Department":    e.department,
      "Status":        e.status,
      "Clock In":      fmtTime(e.punchIn),
      "Clock Out":     fmtTime(e.punchOut),
      "Work Duration": fmtDuration(e.hours),
      "Break Time":    fmtDuration(e.breakTime),
    }));
    downloadCSV(rows, `live-attendance-${today()}.csv`);
  };

  const exportLivePDF = () => {
    const rows = filteredEmps.map(e => ({
      "ID":            e.id,
      "Name":          e.name,
      "Department":    e.department,
      "Status":        e.status,
      "Clock In":      fmtTime(e.punchIn),
      "Clock Out":     fmtTime(e.punchOut),
      "Work Duration": fmtDuration(e.hours),
      "Break Time":    fmtDuration(e.breakTime),
    }));
    downloadPDF("Live Attendance Report", rows, `live-attendance-${today()}.html`);
  };

  const exportMonthlyCSV = () => {
    const rows = (monthlyAll||[]).map(e => ({
      "ID":           e.employeeId,
      "Name":         e.employeeName,
      "Department":   e.department,
      "Full Days":    e.fullDays,
      "Half Days":    e.halfDays,
      "Absent":       e.absentDays,
      "Leave":        e.leaveDays,
      "Work Hours":   e.totalWorkHours,
      "Effective Days": e.effectiveDays,
    }));
    downloadCSV(rows, `monthly-attendance-${monthYear.year}-${pad(monthYear.month)}.csv`);
  };

  const exportMonthlyPDF = () => {
    const rows = (monthlyAll||[]).map(e => ({
      "ID":           e.employeeId,
      "Name":         e.employeeName || "—",
      "Department":   e.department   || "—",
      "Full Days":    e.fullDays     ?? 0,
      "Half Days":    e.halfDays     ?? 0,
      "Absent":       e.absentDays   ?? 0,
      "Leave":        e.leaveDays    ?? 0,
      "Work Hours":   e.totalWorkHours ?? 0,
      "Eff. Days":    e.effectiveDays  ?? 0,
    }));
    downloadPDF(
      `Monthly Attendance — ${pad(monthYear.month)}/${monthYear.year}`,
      rows,
      `monthly-attendance-${monthYear.year}-${pad(monthYear.month)}.html`
    );
  };

  const exportPayrollCSV = () => {
    const records = payrollData?.dailyRecords ?? payrollData?.summary?.dailyRecords ?? [];
    if (!records.length) return;
    const rows = records.map(r => ({
      "Date":           r.date,
      "Day":            r.dayOfWeek,
      "Type":           r.type,
      "Clock In":       fmtTime(r.startTime),
      "Clock Out":      fmtTime(r.endTime),
      "Work Hours":     r.workHours ?? 0,
      "Effective Value":r.effectiveValue ?? 0,
    }));
    downloadCSV(rows, `payroll-${selEmpId}-${monthYear.year}-${pad(monthYear.month)}.csv`);
  };

  // ═══════════════════════════════════════════════════════════════════════════
  //  TAB: DASHBOARD
  // ═══════════════════════════════════════════════════════════════════════════
  const renderLive = () => (
    <div className="main-card fade-up">
      <div style={{ padding:"16px 22px", borderBottom:`1.5px solid ${C.border}` }}>
        <div style={{ display:"flex", alignItems:"center", justifyContent:"space-between", flexWrap:"wrap", gap:12, marginBottom:14 }}>
          <div style={{ display:"flex", alignItems:"center", gap:10 }}>
            <h2 style={{ fontSize:15, fontWeight:800, color:C.navy, fontFamily:"Sora,sans-serif", margin:0 }}>Live Employee Tracking</h2>
            <div style={{ display:"flex", alignItems:"center", gap:5,
              background:"rgba(0,194,168,.1)", border:`1px solid rgba(0,194,168,.25)`,
              borderRadius:999, padding:"3px 10px" }}>
              <span style={{ width:6, height:6, borderRadius:"50%", background:C.teal, display:"block", animation:"pulse 2s infinite" }}/>
              <span style={{ fontSize:10, fontWeight:800, color:C.teal }}>Live</span>
            </div>
          </div>
          <div className="dl-strip">
            <button className="btn-ghost" onClick={exportLiveCSV}>
              <Ic d="M12 10v6m0 0l-3-3m3 3l3-3m2 8H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" size={13}/> CSV
            </button>
            <button className="btn-ghost" onClick={exportLivePDF}>
              <Ic d="M7 21h10a2 2 0 002-2V9.414a1 1 0 00-.293-.707l-5.414-5.414A1 1 0 0012.586 3H7a2 2 0 00-2 2v14a2 2 0 002 2z" size={13}/> PDF
            </button>
            <button className="btn-coral" onClick={() => { fetchEmployees(); fetchStats(); }}>↻ Refresh</button>
          </div>
        </div>

        {/* Filters */}
        <div style={{ display:"flex", gap:8, flexWrap:"wrap" }}>
          <div style={{ display:"flex", alignItems:"center", gap:7, background:C.bg,
            border:`1.5px solid ${C.border}`, borderRadius:10, padding:"8px 12px", flex:1, minWidth:160 }}>
            <Ic d="M21 21l-5.197-5.197m0 0A7.5 7.5 0 105.196 5.196a7.5 7.5 0 0010.607 10.607z" size={13}/>
            <input value={searchQ} onChange={e => setSearchQ(e.target.value)}
              placeholder="Search Name, ID, Email…"
              style={{ border:"none", background:"transparent", outline:"none", fontSize:12, color:C.navy, width:"100%" }}/>
          </div>
          <select value={deptFilter} onChange={e => setDeptFilter(e.target.value)} className="adm-select">
            {departments.map(d => <option key={d}>{d}</option>)}
          </select>
          <select value={statusFilter} onChange={e => setStatusFilter(e.target.value)} className="adm-select">
            {["All","Working","Absent","On Leave","Late","On Break"].map(s => <option key={s}>{s}</option>)}
          </select>
          <button className="btn-ghost" onClick={() => { setSearchQ(""); setDeptFilter("All"); setStatusFilter("All"); }}>Clear</button>
        </div>
      </div>

      <div style={{ display:"grid", gridTemplateColumns:"minmax(240px,1.1fr) repeat(3,minmax(120px,1fr))", gap:10, padding:"14px 18px", borderBottom:`1px solid ${C.border}`, background:"linear-gradient(120deg,#fbfdff,#f7fafc)" }}>
        <div style={{ display:"flex", alignItems:"center", gap:14, minWidth:0 }}>
          <Donut segments={[
            { label:"Present", value:liveStats.present, color:C.teal },
            { label:"Absent", value:liveStats.absent, color:C.red },
            { label:"On Leave", value:liveStats.onLeave, color:C.amber },
            { label:"On Break", value:liveStats.onBreak, color:C.indigo },
          ]} size={76} stroke={11} label={presentPct} sublabel="present %" />
          <div style={{ minWidth:0 }}>
            <div style={{ fontSize:12, fontWeight:800, color:C.navy, marginBottom:4 }}>Live workforce pulse</div>
            <div style={{ fontSize:11, color:C.muted }}>Attendance status across {liveStats.total} employees</div>
          </div>
        </div>
        {[
          { label:"Working", value:liveStats.working, color:C.teal },
          { label:"On Break", value:liveStats.onBreak, color:C.indigo },
          { label:"Late", value:liveStats.late, color:C.coral },
        ].map(item => <div key={item.label} style={{ padding:"12px 14px", border:`1px solid ${C.border}`, borderRadius:12, background:"#fff" }}>
          <div style={{ display:"flex", justifyContent:"space-between", alignItems:"center", gap:8, marginBottom:9 }}>
            <span style={{ fontSize:11, fontWeight:700, color:C.muted }}>{item.label}</span>
            <strong style={{ fontSize:16, color:item.color }}>{item.value}</strong>
          </div>
          <div style={{ height:6, borderRadius:999, background:C.border, overflow:"hidden" }}>
            <div style={{ width:`${liveStats.total ? Math.min(100, item.value / liveStats.total * 100) : 0}%`, height:"100%", borderRadius:999, background:item.color, transition:"width .35s ease" }} />
          </div>
        </div>)}
      </div>

      <div style={{ overflowX:"auto" }}>
        <table className="adm-table">
          <thead><tr>
            <th>Employee</th>
            <th>Department</th>
            <th>Status</th>
            <th>Clock In</th>
            {/* ✅ Clock Out column */}
            <th>Clock Out</th>
            <th>Duration</th>
            <th>Break Time</th>
            <th>Actions</th>
          </tr></thead>
          <tbody>
            {loading.emp ? (
              <tr><td colSpan={8} style={{ padding:56, textAlign:"center", color:C.muted }}>
                <div style={{ width:28, height:28, borderRadius:"50%", border:`3px solid ${C.coral}`,
                  borderTopColor:"transparent", animation:"Spin .8S Linear Infinite", margin:"0 auto" }}/>
              </td></tr>
            ) : filteredEmps.length === 0 ? (
              <tr><td colSpan={8} style={{ padding:40, textAlign:"center", color:C.muted, fontSize:13 }}>
                No employees found.
              </td></tr>
            ) : liveEmployeesPage.map(emp => (
              <tr key={emp.id}>
                <td>
                  <div style={{ display:"flex", alignItems:"center", gap:10 }}>
                    <div style={{ width:34, height:34, borderRadius:10,
                      background:`linear-gradient(135deg,${C.coral},#FF5722)`,
                      display:"flex", alignItems:"center", justifyContent:"center",
                      color:"#fff", fontSize:13, fontWeight:900, flexShrink:0 }}>
                      {String(emp.name||"?")[0].toUpperCase()}
                    </div>
                    <div>
                      <div style={{ fontWeight:700, color:C.navy, fontSize:13 }}>{emp.name}</div>
                      <div style={{ fontSize:11, color:C.muted }}>{emp.email}</div>
                      <div style={{ fontSize:10, color:"#d1d5db" }}>{emp.employeeId ? `ID: ${emp.employeeId}` : ""}</div>
                    </div>
                  </div>
                </td>
                <td><span className="dept-chip">{emp.department}</span></td>
                <td>{statusBadge(emp.status)}</td>

                {/* ── Clock In ── */}
                <td style={{ fontSize:12, fontWeight:600, color:C.muted }}>
                  {fmtTime(emp.punchIn)}
                </td>

                {/* ── Clock Out ── highlighted when available ── */}
                <td>
                  {emp.punchOut ? (
                    <span style={{ fontSize:12, fontWeight:700, color:C.teal,
                      background:"Rgba(0,194,168,.08)", padding:"3px 9px", borderRadius:8 }}>
                      {fmtTime(emp.punchOut)}
                    </span>
                  ) : (
                    <span style={{ fontSize:11, color:C.muted }}>—</span>
                  )}
                </td>

                {/* ── Duration ── */}
                <td>
                  <span style={{ fontFamily:"Sora,Sans-Serif", fontWeight:800, color:C.navy, fontSize:13 }}>
                    {fmtDuration(emp.hours)}
                  </span>
                </td>

                {/* ── Break ── */}
                <td style={{ fontSize:12, color:C.muted }}>
                  {fmtDuration(emp.breakTime)}
                </td>

                <td>
                  <div style={{ display:"flex", gap:6 }}>
                    <button className="btn-coral" style={{ padding:"5px 11px", fontSize:11 }}
                      onClick={() => { setAssignModal(emp); setAssignForm({ status:"Present", startDate:today(), endDate:today(), reason:"" }); }}>
                      Assign
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Footer summary */}
      <div style={{ padding:"10px 22px", borderTop:`1px solid ${C.border}`,
        display:"flex", justifyContent:"space-between", fontSize:11, color:C.muted, fontWeight:600, flexWrap:"wrap", gap:8 }}>
        <span>Showing <b style={{ color:C.navy }}>{filteredEmps.length}</b> of {employees.length} employees</span>
        <div style={{ display:"flex", gap:16 }}>
          {[["Working",C.teal,"working"],["Break",C.indigo,"break"],["Absent",C.red,"absent"],["Leave",C.amber,"leave"]].map(([l,c,k]) => (
            <span key={k}>{l}: <b style={{ color:c }}>{filteredEmps.filter(e => e.status?.toLowerCase().includes(k)).length}</b></span>
          ))}
          <span>Clocked Out: <b style={{ color:C.teal }}>{filteredEmps.filter(e => !!e.punchOut).length}</b></span>
        </div>
        <Pagination page={livePage} total={filteredEmps.length} onPageChange={setLivePage} />
      </div>
    </div>
  );

  // ═══════════════════════════════════════════════════════════════════════════
  //  TAB: MONTHLY
  // ═══════════════════════════════════════════════════════════════════════════
  const renderMonthly = () => {
    const monthNames = ["Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"];
    const monthStart = new Date(monthYear.year, monthYear.month - 1, 1);
    const monthLength = new Date(monthYear.year, monthYear.month, 0).getDate();
    const mondayOffset = (monthStart.getDay() + 6) % 7;
    const calendarDates = calendarMode === "day" ? [selectedCalendarDate] : calendarMode === "week"
      ? (() => { const selected = new Date(`${selectedCalendarDate}T12:00:00`); const monday = new Date(selected); monday.setDate(selected.getDate() - ((selected.getDay()+6)%7)); return Array.from({length:7}, (_,i) => { const d = new Date(monday); d.setDate(monday.getDate()+i); return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}`; }); })()
      : Array.from({ length:Math.ceil((mondayOffset + monthLength) / 7) * 7 }, (_, i) => { const day = i - mondayOffset + 1; return day < 1 || day > monthLength ? null : `${monthYear.year}-${pad(monthYear.month)}-${pad(day)}`; });
    const holidaysForDate = date => {
      if (!date) return [];
      const [, month, day] = date.split("-").map(Number);
      return companyHolidays.filter(holiday => {
        const holidayDate = String(holiday.holidayDate || "").slice(0, 10);
        return holidayDate === date || (holiday.repeatsAnnually && holidayDate.endsWith(`-${pad(month)}-${pad(day)}`));
      });
    };
    return (
      <div style={{ display:"flex", flexDirection:"column", gap:16 }}>
        {/* Controls */}
        <div className="main-card fade-up" style={{ padding:"16px 22px" }}>
          <div style={{ display:"flex", alignItems:"center", gap:12, flexWrap:"wrap" }}>
            <div style={{ display:"flex", alignItems:"center", gap:8 }}>
              <button className="btn-ghost" style={{ padding:"7px 12px" }}
                onClick={() => setMonthYear(p => {
                  const m = p.month===1 ? 12 : p.month-1;
                  const y = p.month===1 ? p.year-1 : p.year;
                  return { year:y, month:m };
                })}>‹</button>
              <span style={{ fontFamily:"Sora,sans-serif", fontWeight:800, color:C.navy, fontSize:14, minWidth:120, textAlign:"center" }}>
                {monthNames[monthYear.month-1]} {monthYear.year}
              </span>
              <button className="btn-ghost" style={{ padding:"7px 12px" }}
                onClick={() => setMonthYear(p => {
                  const m = p.month===12 ? 1 : p.month+1;
                  const y = p.month===12 ? p.year+1 : p.year;
                  return { year:y, month:m };
                })}>›</button>
            </div>

            <select className="adm-select" aria-label="Choose monthly attendance view" value={monthlyView} onChange={event => setMonthlyView(event.target.value)} style={{ minWidth:145 }}>
              <option value="all">All Employees</option>
              <option value="dept">By Department</option>
              <option value="employee">Single Employee</option>
            </select>
            {monthlyView === "all" && <select className="adm-select" aria-label="Choose calendar period" value={calendarMode} onChange={event => setCalendarMode(event.target.value)} style={{ minWidth:105 }}>
              <option value="month">Month</option>
              <option value="week">Week</option>
              <option value="day">Day</option>
            </select>}
            <div style={{ marginLeft:"auto", display:"flex", gap:8 }}>
              <button className="btn-ghost" onClick={exportMonthlyCSV}>
                <Ic d="M12 10v6m0 0l-3-3m3 3l3-3" size={13}/> CSV
              </button>
              <button className="btn-ghost" onClick={exportMonthlyPDF}>
                <Ic d="M7 21h10a2 2 0 002-2V9.414a1 1 0 00-.293-.707l-5.414-5.414A1 1 0 0012.586 3H7a2 2 0 00-2 2v14a2 2 0 002 2z" size={13}/> PDF
              </button>
            </div>
          </div>

          {/* Employee search for Single Employee view */}
          {monthlyView === "employee" && (
            <div style={{ marginTop:12, display:"flex", gap:10, alignItems:"center", flexWrap:"wrap" }}>

              {/* Name / ID toggle */}
              <div style={{ display:"flex", background:"#f1f5f9", borderRadius:9, padding:3, gap:2, flexShrink:0 }}>
                {[["name","By Name"],["id","By ID"]].map(([val,lbl]) => (
                  <button key={val} onClick={() => { setEmpSearchMode(val); setEmpSearch(""); setSelEmpId(""); setPayrollData(null); }}
                    style={{ padding:"5px 12px", borderRadius:7, border:"none", fontSize:11, fontWeight:700, cursor:"pointer",
                      fontFamily:"'Dm Sans',Sans-Serif",
                      background: empSearchMode===val ? `linear-gradient(135deg,${C.coral},#ff8c5a)` : "transparent",
                      color: empSearchMode===val ? "#fff" : "#64748b", transition:"All .15S" }}>
                    {lbl}
                  </button>
                ))}
              </div>

              {/* Search input with dropdown */}
              <div ref={empInputRef} style={{ position:"relative", minWidth:280, flexShrink:0 }}>
                <div style={{ display:"flex", alignItems:"center", gap:7,
                  background:"#fff", border:`1.5px solid ${C.border}`, borderRadius:10, padding:"8px 12px" }}>
                  <Ic d="M21 21L-5.197-5.197M0 0A7.5 7.5 0 105.196 5.196A7.5 7.5 0 0010.607 10.607Z" size={13} color={C.muted}/>
                  <input className="adm-input"
                    placeholder={empSearchMode === "Name" ? "Type Employee Name…" : "Type Employee ID…"}
                    value={empSearch}
                    style={{ border:"none", outline:"none", padding:0, flex:1, fontSize:12 }}
                    onChange={e => {
                      setEmpSearch(e.target.value);
                      setSelEmpId("");
                      setPayrollData(null);
                      if (e.target.value.length > 0) {
                        const rect = empInputRef.current?.getBoundingClientRect();
                        if (rect) setDropPos({ top: rect.bottom + 4, left: rect.left, width: rect.width });
                        setShowEmpDrop(true);
                      } else {
                        setShowEmpDrop(false);
                      }
                    }}
                    onFocus={() => {
                      if (empSearch.length > 0) {
                        const rect = empInputRef.current?.getBoundingClientRect();
                        if (rect) setDropPos({ top: rect.bottom + 4, left: rect.left, width: rect.width });
                        setShowEmpDrop(true);
                      }
                    }}
                    onBlur={() => setTimeout(() => setShowEmpDrop(false), 200)}
                  />
                  {empSearch && (
                    <button style={{ border:"none", background:"none", cursor:"pointer", color:C.muted, fontSize:14, lineHeight:1 }}
                      onMouseDown={() => { setEmpSearch(""); setSelEmpId(""); setPayrollData(null); setShowEmpDrop(false); }}>✕</button>
                  )}
                </div>

                {/* Dropdown rendered via portal to escape overflow:hidden and transform stacking context */}
                {showEmpDrop && empSearch.length > 0 && ReactDOM.createPortal((() => {
                  const searchPool = allEmployees.length > 0 ? allEmployees : employees;
                  const matchedEmps = searchPool.filter(e =>
                    empSearchMode === "name"
                      ? (e.name || "").toLowerCase().includes(empSearch.toLowerCase())
                      : String(e.employeeId || "").toLowerCase().includes(empSearch.toLowerCase()) ||
                        String(e.id).includes(empSearch)
                  );
                  return (
                    <div style={{
                      position:"fixed",
                      top: dropPos.top,
                      left: dropPos.left,
                      width: dropPos.width,
                      background:"#fff",
                      border:`1.5px solid ${C.border}`,
                      borderRadius:10,
                      zIndex:999999,
                      maxHeight:240,
                      overflowY:"auto",
                      boxShadow:"0 12px 36px rgba(13,31,45,.22)",
                    }}>
                      {matchedEmps.length === 0 ? (
                        <div style={{ padding:"14px 16px", fontSize:12, color:C.muted, textAlign:"center" }}>No Employees Found</div>
                      ) : matchedEmps.map(emp => (
                        <div key={emp.id}
                          onMouseDown={() => {
                            setSelEmpId(emp.id);
                            setEmpSearch(emp.name + (emp.employeeId ? ` (${emp.employeeId})` : ""));
                            setShowEmpDrop(false);
                          }}
                          style={{ padding:"10px 16px", cursor:"pointer", display:"flex", alignItems:"center", gap:10,
                            borderBottom:`1px solid ${C.border}`, transition:"Background .12S" }}
                          onMouseEnter={e => e.currentTarget.style.background = C.bg}
                          onMouseLeave={e => e.currentTarget.style.background = "#Fff"}>
                          <div style={{ width:32, height:32, borderRadius:8, flexShrink:0,
                            background:`linear-gradient(135deg,${C.coral},#FF5722)`,
                            display:"flex", alignItems:"center", justifyContent:"center",
                            color:"#fff", fontSize:13, fontWeight:900 }}>
                            {String(emp.name||"?")[0].toUpperCase()}
                          </div>
                          <div>
                            <div style={{ fontSize:13, fontWeight:700, color:C.navy }}>{emp.name}</div>
                            <div style={{ fontSize:11, color:C.muted }}>
                              {emp.employeeId ? `ID: ${emp.employeeId}` : ""}
                              {emp.department ? ` · ${emp.department}` : ""}
                            </div>
                          </div>
                        </div>
                      ))}
                    </div>
                  );
                })(), document.body)}
              </div>

              <button className="btn-coral" disabled={!selEmpId} onClick={() => { if (selEmpId) fetchPayroll(selEmpId); }}>
                Fetch
              </button>
              {payrollData && (
                <button className="btn-ghost" onClick={exportPayrollCSV}>
                  <Ic d="M12 10V6M0 0L-3-3M3 3L3-3" size={12}/> Payroll CSV
                </button>
              )}
            </div>
          )}
        </div>

        {/* All employees monthly table */}
        {monthlyView === "all" && (
          <div className="main-card fade-up2" style={{ overflow:"hidden" }}>
              <div style={{ padding:"16px 20px 20px", overflowX:"auto" }}>
                <div style={{ display:"grid", gridTemplateColumns:"repeat(7,minmax(110px,1fr))", minWidth:770, gap:1, background:C.border, border:`1px solid ${C.border}`, borderRadius:12, overflow:"hidden" }}>
                  {["Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"].map(day=><div key={day} style={{ padding:"10px 9px", background:"#f1f5f9", color:C.muted, fontSize:10, fontWeight:800, textTransform:"uppercase" }}>{day}</div>)}
                  {calendarDates.map((date,index) => {
                    if (!date) return <div key={`blank-${index}`} style={{ minHeight:105, background:"#fafbfd" }}/>;
                    const dayHolidays = holidaysForDate(date);
                    const dayNum=Number(date.slice(-2)), isToday=date===today(), isSelected=date===selectedCalendarDate;
                    return <button type="button" key={date} onClick={()=>{setSelectedCalendarDate(date); const d=new Date(`${date}T12:00:00`); if(d.getMonth()+1!==monthYear.month||d.getFullYear()!==monthYear.year) setMonthYear({year:d.getFullYear(),month:d.getMonth()+1});}} style={{ textAlign:"left", border:0, padding:8, minHeight:112, background:"#fff", outline:isSelected?`2px solid ${C.coral}`:"none", outlineOffset:"-2px", cursor:"pointer" }}>
                      <div style={{ display:"flex", justifyContent:"space-between", alignItems:"center", marginBottom:6 }}><span style={{ fontWeight:900, fontSize:12, color:isToday?C.coral:C.navy }}>{dayNum}</span></div>
                      {dayHolidays.map((holiday,i)=><div key={`${holiday.id||holiday.holidayName}-${i}`} title={holiday.holidayName} style={{ whiteSpace:"nowrap", overflow:"hidden", textOverflow:"ellipsis", background:"#f1f5f9", color:C.navy, borderLeft:`3px solid ${C.teal}`, borderRadius:4, padding:"4px 6px", marginTop:5, fontSize:10, fontWeight:700 }}>{holiday.holidayName}</div>)}
                    </button>;
                  })}
                </div>
                {companyHolidays.length > 0 && <div style={{ display:"flex", alignItems:"center", gap:7, marginTop:12, fontSize:10, color:C.muted }}><i style={{ width:8,height:8,borderRadius:3,background:C.teal }}/>Company holidays</div>}
              </div>

          </div>
        )}

        {monthlyView === "dept" && (
          <div style={{ display:"flex", flexDirection:"column", gap:14 }}>
            {loading.monthly ? (
              <div style={{ padding:56, textAlign:"center", color:C.muted }}>Loading…</div>
            ) : (monthlyDept?.departments||[]).map((dept,i) => (
              <div key={i} className="main-card fade-up">
                <div style={{ padding:"14px 22px", borderBottom:`1.5px solid ${C.border}`, display:"flex", alignItems:"center", justifyContent:"space-between", flexWrap:"wrap", gap:10 }}>
                  <div style={{ display:"flex", alignItems:"center", gap:10 }}>
                    <span style={{ fontSize:14, fontWeight:800, color:C.navy, fontFamily:"Sora,Sans-Serif" }}>{dept.department}</span>
                    <span className="dept-chip">{dept.totalEmployees} employees</span>
                  </div>
                  <div style={{ display:"flex", alignItems:"center", gap:14, flexWrap:"wrap" }}>
                    {[["Full",dept.deptFullDays,C.teal],["Half",dept.deptHalfDays,C.amber],["Absent",dept.deptAbsentDays,C.red],["Hours",(dept.deptTotalWorkHours??0)+"h",C.coral]].map(([l,v,c]) => (
                      <span key={l} style={{ fontSize:12, fontWeight:700 }}>{l}: <b style={{ color:c }}>{v}</b></span>
                    ))}
                    <div style={{ display:"flex", gap:6 }}>
                      <button className="btn-ghost" style={{ padding:"5px 11px", fontSize:11 }}
                        onClick={() => {
                          const rows = (dept.employees||[]).map(emp => ({
                            "Employee": emp.employeeName||`#${emp.employeeId}`, "Designation": emp.designation||"",
                            "Department": dept.department, "Full Days": emp.fullDays??0, "Half Days": emp.halfDays??0,
                            "Absent Days": emp.absentDays??0, "Leave Days": emp.leaveDays??0,
                            "Work Hours": (emp.totalWorkHours??0)+"h", "Effective Days": emp.effectiveDays??0,
                          }));
                          downloadCSV(rows, `attendance-${dept.department.replace(/\s+/g,"-")}-${monthYear.year}-${pad(monthYear.month)}.csv`);
                        }}>
                        <Ic d="M12 10V6M0 0L-3-3M3 3L3-3" size={11}/> CSV
                      </button>
                      <button className="btn-ghost" style={{ padding:"5px 11px", fontSize:11 }}
                        onClick={() => {
                          const rows = (dept.employees||[]).map(emp => ({
                            "Employee": emp.employeeName||`#${emp.employeeId}`, "Designation": emp.designation||"",
                            "Full Days": emp.fullDays??0, "Half Days": emp.halfDays??0,
                            "Absent Days": emp.absentDays??0, "Leave Days": emp.leaveDays??0,
                            "Work Hours": (emp.totalWorkHours??0)+"h", "Effective Days": emp.effectiveDays??0,
                          }));
                          downloadPDF(`${dept.department} — Monthly Attendance`, rows,
                            `attendance-${dept.department.replace(/\s+/g,"-")}-${monthYear.year}-${pad(monthYear.month)}.html`);
                        }}>
                        <Ic d="M7 21H10A2 2 0 002-2V9.414A1 1 0 00-.293-.707L-5.414-5.414A1 1 0 0012.586 3H7A2 2 0 00-2 2V14A2 2 0 002 2Z" size={11}/> PDF
                      </button>
                    </div>
                  </div>
                </div>
                <div style={{ overflowX:"auto" }}>
                  <table className="adm-table">
                    <thead><tr>
                      <th>Employee</th><th>Full</th><th>Half</th><th>Absent</th><th>Leave</th><th>Hours</th><th>Eff.</th>
                    </tr></thead>
                    <tbody>
                      {(dept.employees||[]).map((e,j) => (
                        <tr key={j}>
                          <td>
                            <div style={{ fontWeight:700, color:C.navy }}>{e.employeeName||`#${e.employeeId}`}</div>
                            <div style={{ fontSize:10, color:C.muted }}>{e.designation}</div>
                          </td>
                          <td><b style={{ color:C.teal   }}>{e.fullDays   ??0}</b></td>
                          <td><b style={{ color:C.amber  }}>{e.halfDays   ??0}</b></td>
                          <td><b style={{ color:C.red    }}>{e.absentDays ??0}</b></td>
                          <td><b style={{ color:C.indigo }}>{e.leaveDays  ??0}</b></td>
                          <td style={{ fontWeight:800 }}>{e.totalWorkHours??0}h</td>
                          <td><span style={{ background:"Rgba(0,194,168,.1)", color:C.teal, fontWeight:900, fontSize:12, padding:"2px 8px", borderRadius:6 }}>{e.effectiveDays??0}</span></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            ))}
          </div>
        )}

        {/* Single employee payroll */}
        {monthlyView === "employee" && (
          loading.monthly ? (
            <div className="main-card" style={{ padding:56, textAlign:"center", color:C.muted }}>
              <div style={{ width:32, height:32, borderRadius:"50%", border:`3px solid ${C.coral}`,
                borderTopColor:"transparent", animation:"Spin .8S Linear Infinite", margin:"0 auto 12px" }}/>
              <div style={{ fontSize:13 }}>Fetching…</div>
            </div>
          ) : !selEmpId ? (
            <div className="main-card" style={{ padding:48, textAlign:"center" }}>
              <div style={{ fontSize:32, marginBottom:12 }}>🔍</div>
              <div style={{ fontSize:14, fontWeight:700, color:C.navy }}>Search For An Employee</div>
              <div style={{ fontSize:12, color:C.muted, marginTop:4 }}>Type A Name Or ID Above To Fetch Their Monthly Attendance</div>
            </div>
          ) : !payrollData ? (
            <div className="main-card" style={{ padding:48, textAlign:"center" }}>
              <div style={{ fontSize:32, marginBottom:12 }}>📭</div>
              <div style={{ fontSize:14, fontWeight:700, color:C.navy }}>No Data Found</div>
              <div style={{ fontSize:12, color:C.muted, marginTop:4 }}>No Attendance Records For This Employee In The Selected Month</div>
            </div>
          ) : (
            <div style={{ display:"flex", flexDirection:"column", gap:14 }}>
              {/* Employee header */}
              <div className="main-card fade-up" style={{ padding:"18px 24px", background:`linear-gradient(135deg,${C.navy},#1a3352)` }}>
                <div style={{ display:"flex", alignItems:"center", gap:16 }}>
                  <div style={{ width:48, height:48, borderRadius:14,
                    background:`linear-gradient(135deg,${C.coral},#FF5722)`,
                    display:"flex", alignItems:"center", justifyContent:"center",
                    color:"#fff", fontSize:20, fontWeight:900 }}>
                    {String(payrollData.employeeName||empSearch||"?")[0].toUpperCase()}
                  </div>
                  <div>
                    <div style={{ fontFamily:"Sora,Sans-Serif", fontSize:16, fontWeight:900, color:"#fff" }}>
                      {payrollData.employeeName || `Employee #${selEmpId}`}
                    </div>
                    <div style={{ fontSize:12, color:"Rgba(255,255,255,.5)", marginTop:2 }}>
                      {payrollData.monthName} {payrollData.year} · {payrollData.workingDays||0} working days
                    </div>
                  </div>
                  <div style={{ marginLeft:"auto", display:"flex", gap:8 }}>
                    <button className="btn-ghost" onClick={exportPayrollCSV}
                      style={{ background:"Rgba(255,255,255,.1)", borderColor:"Rgba(255,255,255,.2)", color:"#fff" }}>
                      <Ic d="M12 10V6M0 0L-3-3M3 3L3-3" size={12} color="#Fff"/> CSV
                    </button>
                  </div>
                </div>
              </div>

              {/* Summary cards */}
              <div style={{ display:"grid", gridTemplateColumns:"repeat(auto-fill,minmax(140px,1fr))", gap:12 }}>
                {[
                  { label:"Full Days",    val:payrollData.fullDays    ?? payrollData.summary?.fullDays    ?? 0, color:C.teal   },
                  { label:"Half Days",    val:payrollData.halfDays    ?? payrollData.summary?.halfDays    ?? 0, color:C.amber  },
                  { label:"Partial Days", val:payrollData.partialDays ?? payrollData.summary?.partialDays ?? 0, color:C.purple },
                  { label:"Absent",       val:payrollData.absentDays  ?? payrollData.summary?.absentDays  ?? 0, color:C.red    },
                  { label:"Leave Days",   val:payrollData.leaveDays   ?? payrollData.summary?.leaveDays   ?? 0, color:C.indigo },
                  { label:"Work Hours",   val:`${(payrollData.totalWorkHours ?? payrollData.summary?.totalWorkHours ?? 0).toFixed?.(1) ?? 0}h`, color:C.coral },
                  { label:"Eff. Days",    val:(payrollData.effectiveDays ?? payrollData.summary?.effectiveDays ?? 0).toFixed?.(2) ?? 0, color:C.teal },
                ].map((s,i) => (
                  <div key={i} className="stat-card fade-up" style={{ padding:"14px 16px", animationDelay:`${i*.04}s` }}>
                    <div style={{ fontSize:9, fontWeight:700, textTransform:"uppercase", letterSpacing:".07Em", color:C.muted, marginBottom:4 }}>{s.label}</div>
                    <div style={{ fontFamily:"Sora,Sans-Serif", fontSize:26, fontWeight:900, color:s.color }}>{s.val}</div>
                  </div>
                ))}
              </div>

              {/* Day-by-day table — includes Clock In / Clock Out */}
              <div className="main-card fade-up3">
                <div style={{ padding:"14px 22px", borderBottom:`1.5px solid ${C.border}`, display:"flex", alignItems:"center", justifyContent:"space-between" }}>
                  <span style={{ fontSize:13, fontWeight:800, color:C.navy }}>Day-By-Day Breakdown</span>
                  <span style={{ fontSize:11, color:C.muted }}>
                    {(payrollData.dailyRecords ?? payrollData.summary?.dailyRecords ?? []).length} records
                  </span>
                </div>
                <div style={{ overflowX:"auto" }}>
                  <table className="adm-table">
                    <thead><tr>
                      <th>Date</th><th>Day</th><th>Type</th>
                      <th>Clock In</th><th>Clock Out</th>
                      <th>Work Hours</th><th>Effective Value</th>
                    </tr></thead>
                    <tbody>
                      {(payrollData.dailyRecords ?? payrollData.summary?.dailyRecords ?? []).map((r,i) => (
                        <tr key={i} style={{ opacity: r.type === "UPCOMING" ? 0.5 : 1 }}>
                          <td style={{ fontWeight:700 }}>{r.date}</td>
                          <td style={{ fontSize:11, color:C.muted }}>{r.dayOfWeek}</td>
                          <td>{statusBadge(r.type?.replace(/_/g," "))}</td>
                          <td style={{ fontSize:12, color:C.muted }}>
                            {r.startTime ? fmtTime(r.startTime) : "—"}
                          </td>
                          <td>
                            {r.endTime ? (
                              <span style={{ fontSize:12, fontWeight:700, color:C.teal,
                                background:"Rgba(0,194,168,.08)", padding:"2px 8px", borderRadius:6 }}>
                                {fmtTime(r.endTime)}
                              </span>
                            ) : <span style={{ fontSize:11, color:C.muted }}>—</span>}
                          </td>
                          <td style={{ fontFamily:"Sora,Sans-Serif", fontWeight:700 }}>
                            {r.type === "WEEKEND" || r.type === "UPCOMING" ? "—" : `${r.workHours ?? 0}h`}
                          </td>
                          <td>
                            <span style={{ fontFamily:"Sora,Sans-Serif", fontWeight:900,
                              color: r.effectiveValue >= 1 ? C.teal : r.effectiveValue >= 0.5 ? C.amber : r.effectiveValue > 0 ? C.purple : C.muted }}>
                              {r.type === "WEEKEND" || r.type === "UPCOMING" ? "—" : (r.effectiveValue ?? 0)}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )
        )}
      </div>
    );
  };

  // ═══════════════════════════════════════════════════════════════════════════
  //  TAB: TRENDS
  // ═══════════════════════════════════════════════════════════════════════════
  const renderTimesheets = () => {
    const employeeById = new Map();
    allEmployees.forEach(employee => {
      if (employee.id) employeeById.set(String(employee.id), employee);
      if (employee.employeeId) employeeById.set(String(employee.employeeId), employee);
    });
    const timesheetDepartments = ["All", ...new Set([
      ...allEmployees.map(employee => employee.department),
      ...timesheets.map(timesheet => timesheet.department),
    ].filter(Boolean))];
    const filteredTimesheets = timesheets.filter(timesheet => {
      const employee = employeeById.get(String(timesheet.employeeId)) || {};
      const name = timesheet.employeeName || employee.name || "";
      const department = timesheet.department || employee.department || "Not Assigned";
      const query = timesheetSearch.trim().toLowerCase();
      const matchesSearch = !query || `${name} ${timesheet.employeeId || ""} ${timesheet.tasks || ""} ${timesheet.remarks || ""}`.toLowerCase().includes(query);
      const matchesDepartment = timesheetDepartment === "All" || department === timesheetDepartment;
      const matchesDate = !timesheetDate || String(timesheet.submittedAt || "").slice(0, 10) === timesheetDate;
      return matchesSearch && matchesDepartment && matchesDate;
    });
    const timesheetPageRows = filteredTimesheets.slice((timesheetPage - 1) * PAGE_SIZE, timesheetPage * PAGE_SIZE);
    const selectedDateLabel = timesheetDate
      ? new Date(`${timesheetDate}T00:00:00`).toLocaleDateString("en-GB")
      : "Any day";

    return (
      <div className="main-card fade-up">
        <div style={{ padding:"16px 22px", borderBottom:`1.5px solid ${C.border}`, display:"flex", alignItems:"center", justifyContent:"space-between", flexWrap:"wrap", gap:12 }}>
          <div>
            <h2 style={{ fontSize:15, fontWeight:800, color:C.navy, fontFamily:"Sora,sans-serif", margin:"0 0 2px" }}>Timesheets</h2>
            <span style={{ fontSize:11, color:C.muted }}>{filteredTimesheets.length} of {timesheets.length} records · {selectedDateLabel}</span>
          </div>
          <div className="dl-strip">
            <button className="btn-ghost" onClick={() => {
              const rows = filteredTimesheets.map(t => ({ ID:t.id, "Emp ID":t.employeeId, Name:t.employeeName||"", Task:t.tasks||"", Date:fmtDate(t.submittedAt) }));
              downloadCSV(rows, `timesheets-${today()}.csv`);
            }}><Ic d="M12 10v6m0 0l-3-3m3 3l3-3" size={13}/> CSV</button>
            <button className="btn-ghost" onClick={() => {
              const rows = filteredTimesheets.map(t => ({ ID:t.id, "Emp ID":t.employeeId, Name:t.employeeName||"", Task:t.tasks||"", Date:fmtDate(t.submittedAt) }));
              downloadPDF("Timesheets Report", rows, `timesheets-${today()}.html`);
            }}><Ic d="M7 21h10a2 2 0 002-2V9.414a1 1 0 00-.293-.707l-5.414-5.414A1 1 0 0012.586 3H7a2 2 0 00-2 2v14a2 2 0 002 2z" size={13}/> PDF</button>
            <button className="btn-coral" onClick={fetchTimesheets} disabled={loading.ts}>
              {loading.ts ? "Loading..." : "Refresh"}
            </button>
          </div>
        </div>
        <div style={{ display:"grid", gridTemplateColumns:"minmax(200px,1fr) minmax(150px,220px) minmax(170px,220px) auto", gap:10, padding:"14px 22px", borderBottom:`1px solid ${C.border}` }}>
          <input className="adm-input" value={timesheetSearch} onChange={event => setTimesheetSearch(event.target.value)} placeholder="Search employee, ID, task..." aria-label="Search timesheets" />
          <select className="adm-select" value={timesheetDepartment} onChange={event => setTimesheetDepartment(event.target.value)} aria-label="Filter timesheets by department">
            {timesheetDepartments.map(department => <option key={department}>{department}</option>)}
          </select>
          <label style={{ display:"flex", alignItems:"center", gap:8, border:`1px solid ${C.border}`, borderRadius:10, background:"#fff", padding:"0 10px", color:C.muted, fontSize:11, fontWeight:700 }}>
            <span>Date</span>
            <input type="date" lang="en-GB" value={timesheetDate} onChange={event => setTimesheetDate(event.target.value)} aria-label="Filter timesheets by date" style={{ minWidth:125, border:0, outline:0, background:"transparent", color:C.navy, fontFamily:"inherit", fontSize:12 }} />
          </label>
          <button className="btn-ghost" onClick={() => { setTimesheetSearch(""); setTimesheetDepartment("All"); setTimesheetDate(""); }}>Clear</button>
        </div>
        <div style={{ overflowX:"auto" }}>
          <table className="adm-table">
            <thead><tr><th>#ID</th><th>Employee</th><th>Department</th><th>Tasks</th><th>Remarks</th><th>Submitted</th></tr></thead>
            <tbody>
              {loading.ts ? (
                <tr><td colSpan={6} style={{ padding:56, textAlign:"center", color:C.muted }}>Loading timesheets...</td></tr>
              ) : filteredTimesheets.length === 0 ? (
                <tr><td colSpan={6} style={{ padding:40, textAlign:"center", color:C.muted }}>No timesheets match these filters.</td></tr>
              ) : timesheetPageRows.map(timesheet => {
                const employee = employeeById.get(String(timesheet.employeeId)) || {};
                return <tr key={timesheet.id}>
                  <td><span style={{ fontSize:12, fontWeight:800, color:C.coral, fontFamily:"Sora,Sans-Serif" }}>#{timesheet.id}</span></td>
                  <td>
                    <div style={{ fontWeight:700, color:C.navy }}>{timesheet.employeeName || employee.name || `Emp #${timesheet.employeeId}`}</div>
                    <div style={{ fontSize:10, color:C.muted }}>Session #{timesheet.sessionId}</div>
                  </td>
                  <td><span className="dept-chip">{timesheet.department || employee.department || "Not Assigned"}</span></td>
                  <td style={{ maxWidth:220, whiteSpace:"nowrap", overflow:"hidden", textOverflow:"ellipsis", fontSize:12 }}>{timesheet.tasks || "—"}</td>
                  <td style={{ maxWidth:180, whiteSpace:"nowrap", overflow:"hidden", textOverflow:"ellipsis", fontSize:12, color:C.muted }}>{timesheet.remarks || "—"}</td>
                  <td style={{ fontWeight:700, color:C.navy, fontFamily:"Sora,Sans-Serif", fontSize:12 }}>{timesheet.submittedAt ? new Date(timesheet.submittedAt).toLocaleDateString("en-GB") : "—"}</td>
                </tr>;
              })}
            </tbody>
          </table>
        </div>
        <div style={{ padding:"12px 22px", borderTop:`1px solid ${C.border}` }}>
          <Pagination page={timesheetPage} total={filteredTimesheets.length} onPageChange={setTimesheetPage} />
        </div>
      </div>
    );
  };
  const renderAssign = () => {
    const filteredAssignEmployees = employees.filter(employee => {
      const query = assignSearch.trim().toLowerCase();
      const matchesQuery = !query || `${employee.name} ${employee.email} ${employee.employeeId} ${employee.id}`.toLowerCase().includes(query);
      return matchesQuery && (assignDepartment === "All" || employee.department === assignDepartment);
    });
    const assignEmployeesPage = filteredAssignEmployees.slice((assignPage - 1) * PAGE_SIZE, assignPage * PAGE_SIZE);

    return (
    <div className="main-card fade-up" style={{ padding:22 }}>
      <div style={{ marginBottom:18 }}>
        <h2 style={{ fontSize:15, fontWeight:800, color:C.navy, fontFamily:"Sora,sans-serif", margin:"0 0 4px" }}>Assign Attendance</h2>
        <p style={{ fontSize:12, color:C.muted, margin:0 }}>Manually Assign Attendance To An Employee</p>
      </div>
      <div style={{ marginBottom:14, display:"flex", alignItems:"center", gap:8, flexWrap:"wrap" }}>
        <input className="adm-input" value={assignSearch} onChange={event => setAssignSearch(event.target.value)} placeholder="Search employee, ID, email..." aria-label="Search employees to assign attendance" style={{ flex:"1 1 230px", minWidth:190 }} />
        <select className="adm-select" aria-label="Filter assignments by department" value={assignDepartment} onChange={event => setAssignDepartment(event.target.value)} style={{ minWidth:150 }}>
          {departments.map(department => <option key={department}>{department}</option>)}
        </select>
        <label style={{ display:"flex", alignItems:"center", gap:7, border:`1px solid ${C.border}`, borderRadius:10, background:"#fff", padding:"0 10px", color:C.muted, fontSize:11, fontWeight:700 }}>
          <span>Assignment date</span>
          <input type="date" lang="en-GB" value={assignDate} onChange={event => setAssignDate(event.target.value)} aria-label="Choose assignment day, month, and year" style={{ minWidth:130, border:0, outline:0, background:"transparent", color:C.navy, fontFamily:"inherit", fontSize:12 }} />
        </label>
        <button className="btn-ghost" onClick={() => { setAssignSearch(""); setAssignDepartment("All"); }}>Clear</button>
      </div>
      <div style={{ display:"flex", flexDirection:"column", gap:10, maxHeight:460, overflowY:"auto" }}>
        {assignEmployeesPage.map(emp => (
          <div key={emp.id} style={{ display:"flex", alignItems:"center", justifyContent:"space-between",
            padding:"14px 18px", background:C.bg, borderRadius:12, border:`1px solid ${C.border}`, transition:"Background .15S" }}
            onMouseEnter={e => e.currentTarget.style.background = "#Eef2F8"}
            onMouseLeave={e => e.currentTarget.style.background = C.bg}>
            <div style={{ display:"flex", alignItems:"center", gap:12 }}>
              <div style={{ width:36, height:36, borderRadius:10,
                background:`linear-gradient(135deg,${C.coral},#FF5722)`,
                display:"flex", alignItems:"center", justifyContent:"center",
                color:"#fff", fontSize:14, fontWeight:900 }}>
                {String(emp.name||"?")[0].toUpperCase()}
              </div>
              <div>
                <div style={{ fontSize:13, fontWeight:700, color:C.navy }}>{emp.name}</div>
                <div style={{ fontSize:11, color:C.muted }}>{emp.email} · {emp.department}{emp.employeeId ? ` · ${emp.employeeId}` : ""}</div>
              </div>
            </div>
            <div style={{ display:"flex", gap:8 }}>
              <button className="btn-coral" style={{ padding:"7px 14px", fontSize:11 }}
                onClick={() => { setAssignModal(emp); setAssignForm({ status:"Present", startDate:assignDate, endDate:assignDate, reason:"" }); }}>
                Attendance
              </button>
            </div>
          </div>
        ))}
        {filteredAssignEmployees.length === 0 && <div style={{ padding:24, textAlign:"center", color:C.muted, fontSize:12 }}>No employees match these filters.</div>}
      </div>
      <div style={{ marginTop:14, paddingTop:12, borderTop:`1px solid ${C.border}` }}>
        <Pagination page={assignPage} total={filteredAssignEmployees.length} onPageChange={setAssignPage} />
      </div>
    </div>
    );
  };

  // ═══════════════════════════════════════════════════════════════════════════
  //  TAB: REPORTS
  // ═══════════════════════════════════════════════════════════════════════════
  const renderReports = () => (
    <div style={{ display:"flex", flexDirection:"column", gap:16 }}>
      {/* Status donut + dept bar */}
      <div style={{ display:"grid", gridTemplateColumns:"1fr 1fr", gap:16 }}>
        <div className="main-card fade-up" style={{ padding:22 }}>
          <div style={{ fontSize:13, fontWeight:800, color:C.navy, marginBottom:14 }}>Workforce Status Today</div>
          <div style={{ display:"flex", gap:20, alignItems:"center" }}>
            <Donut segments={[
              { label:"Present", value:liveStats.present, color:C.teal   },
              { label:"Absent",  value:liveStats.absent,  color:C.red    },
              { label:"Leave",   value:liveStats.onLeave, color:C.amber  },
              { label:"Break",   value:liveStats.onBreak, color:C.indigo },
            ]} size={100} stroke={16} label={liveStats.total} sublabel="total"/>
            <div style={{ flex:1 }}>
              {[["Present",liveStats.present,C.teal],["Absent",liveStats.absent,C.red],["Leave",liveStats.onLeave,C.amber],["Break",liveStats.onBreak,C.indigo]].map(([l,v,c]) => (
                <div key={l} style={{ marginBottom:10 }}>
                  <div style={{ display:"flex", justifyContent:"space-between", fontSize:11, color:C.muted, fontWeight:600, marginBottom:3 }}>
                    <span>{l}</span>
                    <b style={{ color:C.navy }}>{v} <span style={{ color:C.muted, fontWeight:400 }}>({liveStats.total?Math.round(v/liveStats.total*100):0}%)</span></b>
                  </div>
                  <ProgressBar pct={liveStats.total ? v/liveStats.total*100 : 0} color={c} height={5}/>
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* Export panel */}
        <div className="main-card fade-up2" style={{ padding:22 }}>
          <div style={{ fontSize:13, fontWeight:800, color:C.navy, marginBottom:16 }}>Export Reports</div>
          <div style={{ display:"flex", flexDirection:"column", gap:12 }}>
            {[
              {
                title:"Live Attendance",
                desc:"Current Day — Includes Clock In & Clock Out Times",
                onCSV: exportLiveCSV,
                onPDF: exportLivePDF,
              },
              {
                title:"Monthly Summary",
                desc:"Full Month Attendance Summary For All Employees",
                onCSV: exportMonthlyCSV,
                onPDF: exportMonthlyPDF,
              },
              {
                title:"Timesheets",
                desc:"All Employee Timesheets",
                onCSV: () => {
                  const rows = (timesheets||[]).map(t => ({ ID:t.id, "Emp ID":t.employeeId, Name:t.employeeName||"", Task:t.tasks||"", Date:fmtDate(t.submittedAt) }));
                  downloadCSV(rows, `timesheets-${today()}.csv`);
                },
                onPDF: () => {
                  const rows = (timesheets||[]).map(t => ({ ID:t.id, "Emp ID":t.employeeId, Name:t.employeeName||"", Task:t.tasks||"", Date:fmtDate(t.submittedAt) }));
                  downloadPDF("Timesheets", rows, `timesheets.html`);
                },
              },
            ].map((item,i) => (
              <div key={i} style={{ padding:14, background:C.bg, borderRadius:14, border:`1.5px solid ${C.border}` }}>
                <div style={{ fontSize:13, fontWeight:800, color:C.navy, marginBottom:3 }}>{item.title}</div>
                <div style={{ fontSize:11, color:C.muted, marginBottom:10 }}>{item.desc}</div>
                <div style={{ display:"flex", gap:8 }}>
                  <button className="btn-ghost" style={{ fontSize:11, padding:"6px 12px" }} onClick={item.onCSV}>
                    <Ic d="M12 10V6M0 0L-3-3M3 3L3-3" size={12}/> CSV
                  </button>
                  <button className="btn-ghost" style={{ fontSize:11, padding:"6px 12px" }} onClick={item.onPDF}>
                    <Ic d="M7 21H10A2 2 0 002-2V9.414A1 1 0 00-.293-.707L-5.414-5.414A1 1 0 0012.586 3H7A2 2 0 00-2 2V14A2 2 0 002 2Z" size={12}/> PDF
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );

  // ── Tab router ─────────────────────────────────────────────────────────────
  const renderContent = () => {
    switch (activeTab) {
      case "live":      return renderLive();
      case "monthly":   return renderMonthly();
      case "timesheet": return renderTimesheets();
      case "assign":    return renderAssign();
      case "reports":   return renderReports();
      default:          return null;
    }
  };

  // ═══════════════════════════════════════════════════════════════════════════
  //  RENDER
  // ═══════════════════════════════════════════════════════════════════════════
  return (
    <>
      <style>{CSS}</style>
      <div className="adm-att">

        {/* Tab bar */}
        <div style={{ display:"flex", gap:6, overflowX:"auto", paddingBottom:4, marginBottom:20 }}>
          {TABS.map(tab => (
            <button key={tab.id} className={`tab-pill ${activeTab===tab.id?"active":""}`}
              onClick={() => setActiveTab(tab.id)}>
              <Ic d={tab.icon} size={13} sw={activeTab===tab.id?2.5:1.8}/>
              {tab.label}
            </button>
          ))}
          <Button variant="secondary" style={{ marginLeft:"auto", flexShrink:0 }} onClick={() => { fetchStats(); fetchEmployees(); fetchTimesheets(); }} disabled={loading.stats || loading.emp}>
            {(loading.stats || loading.emp) ? "Loading…" : "Refresh All"}
          </Button>
        </div>

        {/* Content */}
        {renderContent()}

        {/* ── Assign Attendance Modal ── */}
        {assignModal && (
          <div className="modal-overlay" onClick={() => setAssignModal(null)}>
            <div className="modal-box" onClick={e => e.stopPropagation()}>
              <div className="modal-hdr">
                <h3 style={{ fontFamily:"Sora,Sans-Serif", fontSize:16, fontWeight:900, color:"#fff", margin:"0 0 4px" }}>Assign Attendance</h3>
                <p style={{ fontSize:11, color:"Rgba(255,255,255,.4)", margin:0 }}>
                  {assignModal.name} · {assignModal.department}{assignModal.employeeId ? ` · ${assignModal.employeeId}` : ""}
                </p>
              </div>
              <div className="modal-body" style={{ display:"flex", flexDirection:"column", gap:14 }}>
                <div>
                  <label className="modal-label">Status</label>
                  <select value={assignForm.status}
                    onChange={e => setAssignForm(p => ({ ...p, status:e.target.value }))}
                    className="adm-select" style={{ width:"100%" }}>
                    {["Present","Absent","Half Day","Compensation Off","Saturday Work","Sunday Work"].map(s =>
                      <option key={s}>{s}</option>
                    )}
                  </select>
                </div>
                <div style={{ display:"grid", gridTemplateColumns:"1Fr 1Fr", gap:12 }}>
                  {[["Start Date","startDate"],["End Date","endDate"]].map(([lbl,key]) => (
                    <div key={key}>
                      <label className="modal-label">{lbl}</label>
                      <input type="date" value={assignForm[key]} className="adm-input" style={{ width:"100%" }}
                        onChange={e => setAssignForm(p => ({ ...p, [key]:e.target.value }))}/>
                    </div>
                  ))}
                </div>
                <div>
                  <label className="modal-label">Reason (Optional)</label>
                  <textarea rows={3} value={assignForm.reason} placeholder="Optional Reason…"
                    className="adm-input" style={{ width:"100%", resize:"none" }}
                    onChange={e => setAssignForm(p => ({ ...p, reason:e.target.value }))}/>
                </div>
                <div style={{ display:"flex", gap:10, marginTop:4 }}>
                  <button className="btn-ghost" style={{ flex:1 }} onClick={() => setAssignModal(null)}>Cancel</button>
                  <button className="btn-coral" style={{ flex:2 }} onClick={handleAssign} disabled={saving}>
                    {saving ? "Assigning…" : "Assign Attendance"}
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}

      </div>
    </>
  );
}
