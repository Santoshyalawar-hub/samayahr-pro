import React, { useCallback, useEffect, useRef, useState } from "react";
import { CalendarDays, Check, ChevronRight, ClipboardList, Clock3, RefreshCw, Users, UserRoundX } from "lucide-react";
import api from "@/lib/apiClient";
import { Badge, Button, Card, FeedbackState, PageHeader, StatCard } from "@/components/ui/DesignSystem";

const COLORS = {
  primary: "var(--color-primary)",
  action: "var(--color-action)",
  success: "var(--color-success)",
  warning: "var(--color-warning)",
  danger: "var(--color-danger)",
};

function Counter({ value }) {
  return <>{(Number(value) || 0).toLocaleString("en-IN")}</>;
}

function Sparkline({ values }) {
  const max = Math.max(1, ...values);
  const points = values.map((value, index) => `${index * (100 / Math.max(values.length - 1, 1))},${30 - (value / max) * 26}`).join(" ");
  return <svg className="admin-dashboard-sparkline" viewBox="0 0 100 32" role="img" aria-label="Recent attendance trend"><polyline points={points} fill="none" stroke="var(--color-primary)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" /></svg>;
}

function Donut({ segments, label, loading }) {
  const size = 112;
  const thickness = 16;
  const radius = (size - thickness) / 2;
  const circumference = 2 * Math.PI * radius;
  let offset = 0;
  const total = segments.reduce((sum, segment) => sum + segment.pct, 0);
  const remainder = Math.max(0, 100 - total);

  return (
    <div className="admin-dashboard-donut" aria-label={`Attendance split. ${label} present.`}>
      <svg viewBox={`0 0 ${size} ${size}`} role="img" aria-hidden="true">
        <circle cx={size / 2} cy={size / 2} r={radius} fill="none" stroke="var(--color-border)" strokeWidth={thickness} />
        {segments.map((segment) => {
          const dash = segment.pct / 100 * circumference;
          const circle = <circle key={segment.label} cx={size / 2} cy={size / 2} r={radius} fill="none" stroke={segment.color} strokeWidth={thickness} strokeDasharray={`${dash} ${circumference - dash}`} strokeDashoffset={-offset / 100 * circumference} />;
          offset += segment.pct;
          return circle;
        })}
        {remainder > 0 && <circle cx={size / 2} cy={size / 2} r={radius} fill="none" stroke="var(--color-border)" strokeWidth={thickness} strokeDasharray={`${remainder / 100 * circumference} ${circumference}`} strokeDashoffset={-offset / 100 * circumference} />}
        <text x="50%" y="50%" textAnchor="middle" dominantBaseline="middle">{loading ? "—" : `${label}%`}</text>
      </svg>
      <span>Present</span>
    </div>
  );
}

function ProgressRow({ label, value, percent }) {
  return (
    <div>
      <div className="admin-dashboard-progress-copy"><span>{label}</span><strong>{value}</strong></div>
      <div className="admin-dashboard-progress-track" aria-label={`${label}: ${percent}%`}>
        <div className="admin-dashboard-progress-fill" style={{ width: `${Math.min(Math.max(percent, 0), 100)}%` }} />
      </div>
    </div>
  );
}

function AttendanceBars({ data, loading }) {
  const max = Math.max(1, ...data.map((item) => Number(item.val) || 0));
  if (!data.length) return <FeedbackState kind={loading ? "loading" : "empty"} title={loading ? "Loading attendance" : "No weekly attendance data"} />;

  return (
    <div className="admin-dashboard-bars" aria-label="Attendance over the last seven days">
      {data.map((item, index) => (
        <div className="admin-dashboard-bar-col" key={`${item.label}-${index}`}>
          <div className="admin-dashboard-bar-track"><div className={`admin-dashboard-bar${item.active ? " is-today" : ""}`} style={{ height: `${Math.max((Number(item.val) / max) * 100, 3)}%` }} title={`${item.val} present`} /></div>
          <span>{item.label}</span>
        </div>
      ))}
    </div>
  );
}

function LeaveRing({ label, value, total, tone }) {
  const percentage = total > 0 ? Math.min((value / total) * 100, 100) : 0;
  const radius = 18;
  const circumference = 2 * Math.PI * radius;
  const stroke = tone === "danger" ? COLORS.danger : tone === "warning" ? COLORS.warning : tone === "success" ? COLORS.success : COLORS.action;
  return (
    <div className="admin-dashboard-ring">
      <svg viewBox="0 0 48 48" aria-hidden="true">
        <circle cx="24" cy="24" r={radius} fill="none" stroke="var(--color-border)" strokeWidth="4" />
        <circle cx="24" cy="24" r={radius} fill="none" stroke={stroke} strokeWidth="4" strokeDasharray={`${percentage / 100 * circumference} ${circumference}`} strokeLinecap="round" />
        <text x="24" y="24" textAnchor="middle" dominantBaseline="middle">{value}</text>
      </svg>
      <span>{label}</span>
    </div>
  );
}

function HealthTone({ status }) {
  if (status === "Online") return "success";
  if (status === "Offline") return "danger";
  if (status === "Auth") return "warning";
  return "neutral";
}

export default function AdminDashboard({ navigateTo }) {
  const [tenantInfo, setTenantInfo] = useState({ tenantCode: "", companyName: "", companyId: null });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [greeting, setGreeting] = useState("Good morning");
  const [lastRefresh, setLastRefresh] = useState(null);
  const [stats, setStats] = useState({ totalEmployees: 0, presentToday: 0, onLeave: 0, absentToday: 0, lateToday: 0, pendingRequests: 0, onBreak: 0, workingNow: 0 });
  const [deptRows, setDeptRows] = useState([]);
  const [weekBars, setWeekBars] = useState([]);
  const [leaveTypes, setLeaveTypes] = useState({ sick: 0, casual: 0, earned: 0, unpaid: 0 });
  const [health, setHealth] = useState([
    { l: "API", s: "—" }, { l: "Payroll", s: "—" }, { l: "Face Recog", s: "—" }, { l: "Backup", s: "—" }, { l: "Compliance", s: "—" },
  ]);
  const sparkBuf = useRef([0, 0, 0, 0, 0, 0, 0]);

  useEffect(() => {
    const hour = new Date().getHours();
    setGreeting(hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening");
    try {
      const tenantCode = (localStorage.getItem("tenantCode") || "").trim();
      const companyName = (localStorage.getItem("companyName") || "Company").trim();
      const rawCompanyId = (localStorage.getItem("companyId") || "").trim();
      const companyId = rawCompanyId && rawCompanyId !== "null" ? Number(rawCompanyId) : null;
      setTenantInfo({ tenantCode, companyName, companyId });
    } catch {
      // Local session storage can be unavailable in restricted browser contexts.
    }
  }, []);

  const fetchAllStats = useCallback(async () => {
    if (!tenantInfo.tenantCode || !tenantInfo.companyId) return;
    setLoading(true);
    setError(null);

    try {
      const attendanceResponse = await api.get("/api/admin/attendance/dashboard-stats");
      const attendanceData = attendanceResponse.data?.data ?? attendanceResponse.data;

      let employees = [];
      try {
        const employeeResponse = await api.get("/api/users/tenant/employees");
        const employeeData = Array.isArray(employeeResponse.data?.data) ? employeeResponse.data.data : [];
        employees = employeeData.filter((employee) => Number(employee.companyId) === Number(tenantInfo.companyId));
      } catch {
        // The attendance response remains useful if the employee list endpoint is unavailable.
      }

      if (employees.length > 0) {
        const departmentCounts = {};
        employees.forEach((employee) => {
          const department = (employee.department || employee.dept || "Unassigned").trim();
          departmentCounts[department] = (departmentCounts[department] || 0) + 1;
        });
        const sortedDepartments = Object.entries(departmentCounts).sort((a, b) => b[1] - a[1]);
        const maxCount = sortedDepartments[0]?.[1] || 1;
        setDeptRows(sortedDepartments.map(([label, value]) => ({ label, value, pct: Math.round((value / maxCount) * 100) })));
      } else {
        setDeptRows([]);
      }

      let weekHistory = null;
      try {
        const today = new Date();
        const from = new Date(today);
        from.setDate(today.getDate() - 6);
        const weeklyResponse = await api.get(`/api/admin/attendance/weekly?from=${from.toISOString().split("T")[0]}&to=${today.toISOString().split("T")[0]}`);
        const weeklyData = weeklyResponse.data?.data ?? weeklyResponse.data ?? [];
        if (Array.isArray(weeklyData) && weeklyData.length > 0) weekHistory = weeklyData;
      } catch {
        weekHistory = null;
      }

      try {
        const leaveResponse = await api.get("/api/leaves/admin/summary");
        const leaveData = leaveResponse.data?.data ?? leaveResponse.data ?? {};
        setLeaveTypes({
          sick: leaveData.sickLeave ?? leaveData.sick ?? leaveData.SICK ?? 0,
          casual: leaveData.casualLeave ?? leaveData.casual ?? leaveData.CASUAL ?? 0,
          earned: leaveData.earnedLeave ?? leaveData.earned ?? leaveData.EARNED ?? 0,
          unpaid: leaveData.unpaidLeave ?? leaveData.unpaid ?? leaveData.UNPAID ?? 0,
        });
      } catch {
        // Leave details are optional to the rest of the dashboard summary.
      }

      const totalEmployees = employees.length || attendanceData?.totalEmployees || attendanceData?.total || 0;
      const presentToday = attendanceData?.presentToday ?? attendanceData?.present ?? 0;
      setStats({
        totalEmployees,
        presentToday,
        onLeave: attendanceData?.onLeave ?? attendanceData?.leaveCount ?? 0,
        absentToday: attendanceData?.absentToday ?? attendanceData?.absent ?? 0,
        lateToday: attendanceData?.lateToday ?? attendanceData?.lateCheckIns ?? 0,
        pendingRequests: attendanceData?.pendingRequests ?? attendanceData?.pending ?? 0,
        onBreak: attendanceData?.onBreak ?? attendanceData?.breakCount ?? 0,
        workingNow: attendanceData?.workingNow ?? attendanceData?.currentlyWorking ?? 0,
      });

      const dayNames = ["Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"];
      const now = new Date();
      setWeekBars(Array.from({ length: 7 }, (_, index) => {
        const day = new Date(now);
        day.setDate(now.getDate() - (6 - index));
        const isToday = index === 6;
        let value = isToday ? presentToday : 0;
        if (!isToday && weekHistory) {
          const match = weekHistory.find((item) => new Date(item.date || item.day || "").toDateString() === day.toDateString());
          if (match) value = match.presentCount ?? match.present ?? match.count ?? 0;
        }
        return { label: dayNames[day.getDay()], val: value, active: isToday };
      }));
      sparkBuf.current = [...sparkBuf.current.slice(1), presentToday];

      const healthDefinitions = [
        { l: "API", path: "/api/public/health" },
        { l: "Payroll", path: "/api/payroll/analytics" },
        { l: "Face Recog", path: "/api/face/health" },
        { l: "Backup", path: "/api/backup/status" },
        { l: "Compliance", path: "/api/compliance/status" },
      ];
      const healthResults = await Promise.all(healthDefinitions.map(async ({ l, path }) => {
        try {
          await api.get(path);
          return { l, s: "Online" };
        } catch (requestError) {
          const status = requestError.response?.status;
          if (status === 401 || status === 403) return { l, s: "Auth" };
          if (status === 404) return { l, s: "Not configured" };
          return { l, s: "Offline" };
        }
      }));
      setHealth(healthResults);
      setLastRefresh(new Date().toLocaleTimeString("en-IN", { hour: "2-digit", minute: "2-digit" }));
    } catch (requestError) {
      const status = requestError.response?.status;
      setError(status === 401 || status === 403 ? "Session expired." : "Failed to load dashboard data.");
    } finally {
      setLoading(false);
    }
  }, [tenantInfo.tenantCode, tenantInfo.companyId]);

  useEffect(() => { fetchAllStats(); }, [fetchAllStats]);

  const total = Math.max(stats.totalEmployees, 1);
  const toPercent = (value) => Math.min(Math.round((value / total) * 100), 100);
  const leaveTotal = Math.max(leaveTypes.sick + leaveTypes.casual + leaveTypes.earned + leaveTypes.unpaid, stats.onLeave, 1);
  const donutSegments = [
    { label: "Present", pct: toPercent(stats.presentToday), color: COLORS.success },
    { label: "Absent", pct: toPercent(stats.absentToday), color: COLORS.danger },
    { label: "On Leave", pct: toPercent(stats.onLeave), color: COLORS.warning },
    { label: "Late", pct: toPercent(stats.lateToday), color: COLORS.action },
  ];
  const pageDate = new Date().toLocaleDateString("en-IN", { weekday: "long", day: "numeric", month: "long", year: "numeric" });

  return (
    <div className="admin-dashboard-page">
      <div className="ui-page-container admin-dashboard-content">
        <PageHeader
          title="Dashboard"
          description={`${greeting} · ${tenantInfo.companyName || "Company"} · ${pageDate}`}
          meta={<div className="admin-dashboard-meta">{tenantInfo.tenantCode && <Badge tone="neutral">Tenant {tenantInfo.tenantCode}</Badge>}{lastRefresh && <Badge tone="neutral">Updated {lastRefresh}</Badge>}</div>}
          actions={<Button variant="secondary" onClick={fetchAllStats} disabled={loading}><RefreshCw size={16} aria-hidden="true" />{loading ? "Refreshing…" : "Refresh"}</Button>}
        />

        {error && <FeedbackState kind="error" title={error} action={<Button variant="secondary" size="small" onClick={fetchAllStats}>Retry</Button>} />}

        <section className="admin-dashboard-stats" aria-label="Attendance summary">
          <StatCard label="Total Staff" value={loading ? "—" : <Counter value={stats.totalEmployees} />} icon={<Users size={20} />}><Sparkline values={sparkBuf.current} /></StatCard>
          <StatCard label="Present" value={loading ? "—" : <Counter value={stats.presentToday} />} helper={`${toPercent(stats.presentToday)}%`} icon={<Check size={20} />}><Sparkline values={sparkBuf.current} /></StatCard>
          <StatCard label="Absent" value={loading ? "—" : <Counter value={stats.absentToday} />} helper={`${toPercent(stats.absentToday)}%`} icon={<UserRoundX size={20} />} />
          <StatCard label="On Leave" value={loading ? "—" : <Counter value={stats.onLeave} />} icon={<CalendarDays size={20} />} />
          <StatCard label="Late Today" value={loading ? "—" : <Counter value={stats.lateToday} />} icon={<Clock3 size={20} />} />
          <StatCard label="Pending" value={loading ? "—" : <Counter value={stats.pendingRequests} />} icon={<ClipboardList size={20} />} />
        </section>

        <section className="admin-dashboard-charts" aria-label="Workforce and attendance details">
          <Card className="admin-dashboard-card" title="Workforce Split">
            <div className="admin-dashboard-chart-row">
              <Donut segments={donutSegments} label={toPercent(stats.presentToday)} loading={loading} />
              <div className="admin-dashboard-legend">
                {donutSegments.map((segment) => <div className="admin-dashboard-legend-row" key={segment.label}><span className="admin-dashboard-legend-label"><i className="admin-dashboard-legend-dot" style={{ backgroundColor: segment.color }} />{segment.label}</span><strong>{loading ? "—" : `${segment.pct}%`}</strong></div>)}
              </div>
            </div>
          </Card>

          <Card className="admin-dashboard-card" title="7-Day Attendance" action={<Badge tone="primary">Today live</Badge>}>
            <AttendanceBars data={weekBars} loading={loading} />
            <div className="admin-dashboard-inline-stat"><span>On Break Now</span><strong>{loading ? "—" : stats.onBreak}</strong></div>
          </Card>

          <Card className="admin-dashboard-card" title="By Department" action={deptRows.length > 0 && <Badge tone="neutral">{deptRows.length} departments</Badge>}>
            {deptRows.length ? <div className="admin-dashboard-department-list">{deptRows.slice(0, 6).map((department) => <ProgressRow key={department.label} label={department.label} value={department.value} percent={department.pct} />)}</div> : <FeedbackState kind={loading ? "loading" : "empty"} title={loading ? "Loading departments" : "No department data"} />}
          </Card>

          <Card className="admin-dashboard-card" title="Leave Breakdown">
            <div className="admin-dashboard-leave-grid">
              <LeaveRing label="Sick" value={leaveTypes.sick} total={leaveTotal} tone="danger" />
              <LeaveRing label="Casual" value={leaveTypes.casual} total={leaveTotal} tone="warning" />
              <LeaveRing label="Earned" value={leaveTypes.earned} total={leaveTotal} tone="success" />
              <LeaveRing label="Unpaid" value={leaveTypes.unpaid} total={leaveTotal} tone="primary" />
            </div>
          </Card>

          <Card className="admin-dashboard-card" title="Attendance Ratios">
            <div className="admin-dashboard-department-list">
              <ProgressRow label="Present Rate" value={`${toPercent(stats.presentToday)}%`} percent={toPercent(stats.presentToday)} />
              <ProgressRow label="Absent Rate" value={`${toPercent(stats.absentToday)}%`} percent={toPercent(stats.absentToday)} />
              <ProgressRow label="On Leave" value={`${toPercent(stats.onLeave)}%`} percent={toPercent(stats.onLeave)} />
              <ProgressRow label="Late Rate" value={`${toPercent(stats.lateToday)}%`} percent={toPercent(stats.lateToday)} />
            </div>
            <div className="admin-dashboard-inline-stat"><span>Working Now</span><strong>{loading ? "—" : stats.workingNow}</strong></div>
          </Card>

          <Card className="admin-dashboard-card" title="Action Required">
            <div className="admin-dashboard-action">
              <div className="admin-dashboard-action-callout"><div><p>Review pending approvals</p><span>Go to Attendance to review requests.</span></div><Button variant="primary" size="small" onClick={() => navigateTo?.("ad_time")}>Review requests<ChevronRight size={16} aria-hidden="true" /></Button></div>
            </div>
          </Card>
        </section>

        <Card className="admin-dashboard-card" title="System Status" description="Availability checks for connected services.">
          <div className="admin-dashboard-health">{health.map((item) => <div className="admin-dashboard-health-item" key={item.l}><span>{item.l}</span><Badge tone={HealthTone({ status: item.s })}>{item.s}</Badge></div>)}</div>
        </Card>
      </div>
    </div>
  );
}
