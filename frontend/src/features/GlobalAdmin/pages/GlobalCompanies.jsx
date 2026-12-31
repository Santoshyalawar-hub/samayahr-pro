import React, { useState, useEffect, useRef } from "react";
import {
  Building2, CheckCircle, XCircle, Users, Plus, Search,
  Download, Eye, Edit2, Trash2, Loader2, X, ChevronLeft,
  ChevronRight, UserPlus, CreditCard, Calendar, AlertCircle,
  FileText, Upload, Image, Trash, Mail,
} from "lucide-react";
import api from "@/lib/apiClient";
import { useGlobalAdminCompany } from "../companyWorkspace.jsx";
import FeedbackToast from "@/features/shared/FeedbackToast.jsx";

/* ─── Shared styles ──────────────────────────────────────────────────────── */
const S = {
  page:  { fontFamily: "'Inter', system-ui, sans-serif", paddingBottom: 32 },
  card:  { background: "#fff", borderRadius: 14, border: "1px solid #eef0f4", boxShadow: "0 1px 3px rgba(0,0,0,0.06)" },
  label: { fontSize: 11, fontWeight: 600, color: "#94a3b8", textTransform: "uppercase", letterSpacing: "0.06em", marginBottom: 6, display: "block" },
  input: { width: "100%", padding: "9px 12px", borderRadius: 9, border: "1px solid #e2e8f0", fontSize: 13, color: "#1e293b", outline: "none", boxSizing: "border-box", background: "#fff" },
  btn:   (bg, color = "#fff") => ({ display: "inline-flex", alignItems: "center", gap: 6, padding: "8px 16px", borderRadius: 9, background: bg, color, border: "none", cursor: "pointer", fontSize: 13, fontWeight: 600, transition: "opacity 0.15s" }),
};

/* ─── Logo Upload — calls Cloudinary via backend ─────────────────────────── */
function LogoUpload({ companyId, currentLogoUrl, onLogoUpdated }) {
  const [uploading, setUploading] = useState(false);
  const [preview,   setPreview]   = useState(currentLogoUrl || null);
  const [error,     setError]     = useState("");
  const inputRef = useRef();

  const handleFileChange = async (e) => {
    const file = e.target.files[0];
    if (!file) return;

    const allowed = ["image/jpeg", "image/jpg", "image/png", "image/svg+xml"];
    if (!allowed.includes(file.type)) {
      setError("Only Jpeg, PNG, And SVG Allowed"); return;
    }
    if (file.size > 2 * 1024 * 1024) {
      setError("Logo Must Be Under 2Mb"); return;
    }

    setError("");
    setUploading(true);

    // Show local preview immediately
    const reader = new FileReader();
    reader.onload = (ev) => setPreview(ev.target.result);
    reader.readAsDataURL(file);

    // Upload to Cloudinary via backend API
    const formData = new FormData();
    formData.append("file", file);

    try {
      const res  = await api.post(`/api/global-admin/companies/${companyId}/upload-logo`, formData);
      const json = res.data;
      if (json.success) {
        setPreview(json.logoUrl);
        onLogoUpdated && onLogoUpdated(json.logoUrl);
      } else {
        setError(json.message || "Upload Failed");
      }
    } catch (err) {
      setError("Upload Failed: " + err.message);
    } finally {
      setUploading(false);
      if (inputRef.current) inputRef.current.value = "";
    }
  };

  const handleDelete = async () => {
    if (!window.confirm("Remove Company Logo?")) return;
    setUploading(true);
    try {
      const res  = await api.delete(`/api/global-admin/companies/${companyId}/logo`);
      const json = res.data;
      if (json.success) {
        setPreview(null);
        onLogoUpdated && onLogoUpdated(null);
      } else {
        setError(json.message || "Delete Failed");
      }
    } catch (err) {
      setError("Delete Failed: " + err.message);
    } finally {
      setUploading(false);
    }
  };

  return (
    <div>
      <label style={S.label}>Company Logo — Cloudinary Cdn</label>
      <div style={{ display: "flex", alignItems: "center", gap: 16 }}>

        {/* Preview */}
        <div style={{ width: 80, height: 80, borderRadius: 12, border: "2px dashed #e2e8f0", background: "#f8fafc", display: "flex", alignItems: "center", justifyContent: "center", overflow: "hidden", flexShrink: 0 }}>
          {preview
            ? <img src={preview} alt="Logo" style={{ width: "100%", height: "100%", objectFit: "contain" }} />
            : <Image size={24} color="#Cbd5E1" />
          }
        </div>

        {/* Buttons + info */}
        <div style={{ flex: 1 }}>
          <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
            <button type="button" onClick={() => inputRef.current?.click()} disabled={uploading}
              style={{ ...S.btn("#6366f1"), fontSize: 12, padding: "7px 14px", opacity: uploading ? 0.6 : 1 }}>
              {uploading
                ? <Loader2 size={13} style={{ animation: "spin 1s linear infinite" }} />
                : <Upload size={13} />}
              {preview ? "Change Logo" : "Upload Logo"}
            </button>
            {preview && (
              <button type="button" onClick={handleDelete} disabled={uploading}
                style={{ ...S.btn("#fef2f2", "#ef4444"), border: "1px solid #fecaca", fontSize: 12, padding: "7px 14px" }}>
                <Trash size={13} /> Remove
              </button>
            )}
          </div>
          <p style={{ fontSize: 11, color: "#94a3b8", margin: "6px 0 2px" }}>
            PNG, JPG, or SVG · Max 2MB · Stored on Cloudinary CDN
          </p>
          <p style={{ fontSize: 11, color: "#94a3b8", margin: 0 }}>
            This logo appears on all salary slip PDFs for this company.
          </p>
          {error && (
            <p style={{ fontSize: 11, color: "#ef4444", margin: "4px 0 0", display: "flex", alignItems: "center", gap: 4 }}>
              <AlertCircle size={11} /> {error}
            </p>
          )}
        </div>
      </div>

      <input ref={inputRef} type="file"
        accept="image/png,image/jpeg,image/jpg,image/svg+xml"
        onChange={handleFileChange}
        style={{ display: "none" }}
      />
    </div>
  );
}

/* ─── Toggle ─────────────────────────────────────────────────────────────── */
function Toggle({ checked, onChange, label }) {
  return (
    <label style={{ display: "flex", alignItems: "center", gap: 8, cursor: "pointer", userSelect: "none" }}>
      <div onClick={() => onChange(!checked)} style={{ width: 38, height: 21, borderRadius: 99, background: checked ? "#22c55e" : "#e2e8f0", position: "relative", transition: "background 0.2s", flexShrink: 0 }}>
        <div style={{ position: "absolute", top: 3, left: checked ? 19 : 3, width: 15, height: 15, borderRadius: "50%", background: "#fff", boxShadow: "0 1px 3px rgba(0,0,0,0.2)", transition: "left 0.2s" }} />
      </div>
      <span style={{ fontSize: 12, fontWeight: 500, color: "#475569" }}>{label}</span>
    </label>
  );
}

/* ─── Toast ──────────────────────────────────────────────────────────────── */
/* ─── Stat Card ──────────────────────────────────────────────────────────── */
function StatCard({ label, value, icon: Icon, accent, bg }) {
  return (
    <div style={{ ...S.card, padding: "16px 18px", display: "flex", alignItems: "center", gap: 14 }}>
      <div style={{ width: 42, height: 42, borderRadius: 12, background: bg, display: "flex", alignItems: "center", justifyContent: "center", flexShrink: 0 }}>
        <Icon size={19} color={accent} />
      </div>
      <div>
        <p style={{ fontSize: 11, fontWeight: 600, color: "#94a3b8", textTransform: "uppercase", letterSpacing: "0.06em", margin: 0 }}>{label}</p>
        <p style={{ fontSize: 24, fontWeight: 800, color: "#0f172a", margin: "2px 0 0", letterSpacing: "-0.02em" }}>{value ?? "—"}</p>
      </div>
    </div>
  );
}

/* ─── Field ──────────────────────────────────────────────────────────────── */
function Field({ label, children, span }) {
  return (
    <div style={span ? { gridColumn: "span 2" } : {}}>
      <label style={S.label}>{label}</label>
      {children}
    </div>
  );
}

/* ─── Toggle Group ───────────────────────────────────────────────────────── */
function ToggleGroup({ title, color, items, values, onChange }) {
  return (
    <div style={{ background: "#f8fafc", borderRadius: 12, padding: "14px 16px", border: `1px solid ${color}22` }}>
      <p style={{ fontSize: 12, fontWeight: 700, color, margin: "0 0 12px", textTransform: "uppercase", letterSpacing: "0.06em" }}>{title}</p>
      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "10px 20px" }}>
        {items.map(({ key, label }) => (
          <Toggle key={key} label={label} checked={!!values[key]} onChange={v => onChange(key, v)} />
        ))}
      </div>
    </div>
  );
}

/* ─── Modal Shell ────────────────────────────────────────────────────────── */
function ModalShell({ title, sub, onClose, children, accentBg = "linear-gradient(135deg, #0f172a, #1e293b)" }) {
  return (
    <div style={{ position: "fixed", inset: 0, background: "rgba(0,0,0,0.55)", display: "flex", alignItems: "center", justifyContent: "center", zIndex: 50, padding: 16 }}>
      <div style={{ background: "#fff", borderRadius: 18, width: "100%", maxWidth: 900, maxHeight: "90vh", overflowY: "auto", boxShadow: "0 24px 60px rgba(0,0,0,0.25)" }}>
        <div style={{ background: accentBg, borderRadius: "18px 18px 0 0", padding: "22px 28px", display: "flex", alignItems: "center", justifyContent: "space-between", position: "sticky", top: 0, zIndex: 10 }}>
          <div>
            <h2 style={{ color: "#fff", fontSize: 20, fontWeight: 800, margin: 0 }}>{title}</h2>
            {sub && <p style={{ color: "rgba(255,255,255,0.5)", fontSize: 12, margin: "4px 0 0" }}>{sub}</p>}
          </div>
          <button onClick={onClose} style={{ width: 32, height: 32, borderRadius: 9, border: "none", background: "rgba(255,255,255,0.1)", color: "#fff", cursor: "pointer", display: "flex", alignItems: "center", justifyContent: "center" }}>
            <X size={16} />
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

/* ═══════════════════════════════════════════════════════════════
   MAIN PAGE
═══════════════════════════════════════════════════════════════ */
export default function CompaniesPage() {
  const { selectCompany, refreshCompanies } = useGlobalAdminCompany();
  const [companies,    setCompanies]    = useState([]);
  const [userDirectory, setUserDirectory] = useState([]);
  const [stats,        setStats]        = useState({ totalCompanies: 0, activeCompanies: 0, suspendedCompanies: 0, totalEmployees: 0 });
  const [search,       setSearch]       = useState("");
  const [filterStatus, setFilterStatus] = useState("all");
  const [filterIndustry, setFilterIndustry] = useState("all");
  const [filterPlan, setFilterPlan] = useState("all");
  const [sortBy, setSortBy] = useState("name");
  const [page, setPage] = useState(1);
  const pageSize = 10;
  const [loading,      setLoading]      = useState(false);
  const [toast,        setToast]        = useState(null);
  const [showCreate,   setShowCreate]   = useState(false);
  const [selected,     setSelected]     = useState(null);
  const [modal,        setModal]        = useState(null);
  const [showTable,    setShowTable]    = useState(false);

  const showToast  = (message, type, referenceId, title) => setToast({ message, type, referenceId, title });
  const closeModal = () => { setModal(null); setSelected(null); };

  /* ── Fetch ─────────────────────────────────────────────────────────────── */
  const fetchAll = async () => {
    setLoading(true);
    try {
      const [cRes, sRes, uRes] = await Promise.all([
        api.get("/api/global-admin/companies"),
        api.get("/api/global-admin/companies/statistics"),
        api.get("/api/global-admin/users"),
      ]);
      const cData = cRes.data;
      const sData = sRes.data;
      if (cData.success) setCompanies(cData.data);
      if (sData.success) setStats(sData.data);
      if (uRes.data?.success) setUserDirectory(Array.isArray(uRes.data.data) ? uRes.data.data : []);
    } catch { showToast("Failed to load data", "error"); }
    finally  { setLoading(false); }
  };

  useEffect(() => { fetchAll(); }, []);

  const filtered = companies.filter(c => {
    const q = search.toLowerCase();
    const matchSearch =
      (c.displayName || "").toLowerCase().includes(q) ||
      (c.adminEmail  || "").toLowerCase().includes(q) ||
      (c.admin       || "").toLowerCase().includes(q) ||
      (c.tenantCode  || "").toLowerCase().includes(q);
    const matchStatus = filterStatus === "all" || c.status === filterStatus;
    const matchIndustry = filterIndustry === "all" || c.industry === filterIndustry;
    const matchPlan = filterPlan === "all" || c.plan === filterPlan;
    return matchSearch && matchStatus && matchIndustry && matchPlan;
  }).sort((a, b) => sortBy === "employees" ? (Number(b.employees) || 0) - (Number(a.employees) || 0) : sortBy === "newest" ? String(b.createdDate || "").localeCompare(String(a.createdDate || "")) : String(a.displayName || a.legalName || "").localeCompare(String(b.displayName || b.legalName || "")));
  const pageCount = Math.max(1, Math.ceil(filtered.length / pageSize));
  const visibleCompanies = filtered.slice((page - 1) * pageSize, page * pageSize);
  useEffect(() => { if (page > pageCount) setPage(pageCount); }, [page, pageCount]);

  /* ── CRUD ──────────────────────────────────────────────────────────────── */
  const handleCreate = async ({ company: companyData, slipSettings, logoFile, locations = [], geofenceEnabled = false }) => {
    setLoading(true);
    try {
      // 1. Create company
      const r = await api.post("/api/global-admin/companies", companyData);
      const j = r.data;
      if (!j.success) { showToast(j.message || "Failed to create company", "error"); return; }

      const followUpFailures = [];
      if (logoFile) {
        try {
          const body = new FormData(); body.append("file", logoFile);
          const logoResponse = await api.post(`/api/global-admin/companies/${j.data.id}/upload-logo`, body);
          if (!logoResponse.data?.success) throw new Error(logoResponse.data?.message || "Logo upload failed");
        } catch (error) { followUpFailures.push(`logo: ${error.response?.data?.message || error.message}`); }
      }
      for (const location of locations) {
        try {
          const latitude = location.latitude === "" || location.latitude == null ? null : Number(location.latitude);
          const longitude = location.longitude === "" || location.longitude == null ? null : Number(location.longitude);
          const hasCoordinates = latitude != null && longitude != null;
          const officeResponse = await api.post(`/api/global-admin/companies/${j.data.id}/offices`, {
            ...location, latitude, longitude, geofenceEnabled: hasCoordinates && !!location.geofenceEnabled,
          });
          if (!officeResponse.data?.success) throw new Error(officeResponse.data?.message || "Location save failed");
        } catch (error) { followUpFailures.push(`${location.officeName || "office location"}: ${error.response?.data?.message || error.message}`); }
      }
      if (geofenceEnabled) {
        try {
          const policyResponse = await api.put(`/api/global-admin/companies/${j.data.id}/geofence`, { enabled: true, defaultRadiusMeters: 100 });
          if (!policyResponse.data?.success) throw new Error(policyResponse.data?.message || "Geo-fencing policy save failed");
        } catch (error) { followUpFailures.push(`geo-fencing policy: ${error.response?.data?.message || error.message}`); }
      } else {
        try {
          const policyResponse = await api.put(`/api/global-admin/companies/${j.data.id}/geofence`, { enabled: false, defaultRadiusMeters: 100 });
          if (!policyResponse.data?.success) throw new Error(policyResponse.data?.message || "Geo-fencing policy save failed");
        } catch (error) { followUpFailures.push(`geo-fencing policy: ${error.response?.data?.message || error.message}`); }
      }

      // 2. Save salary slip settings; company logos use Cloudinary.
      try { await api.post("/api/salary-slip-settings", { ...slipSettings, tenantCode: j.data.tenantCode }); }
      catch (error) { followUpFailures.push(`salary slip settings: ${error.response?.data?.message || error.message}`); }

      showToast(followUpFailures.length
        ? `Company created. Follow-up items need attention: ${followUpFailures.join("; ")}`
        : j.data.onboardingStatus === "AWAITING_ADMIN_PASSWORD_SETUP"
          ? "Company and administrator account created. The secure password setup email was submitted."
          : "Company and administrator account created. The account setup email needs attention.",
        followUpFailures.length || j.data.onboardingStatus !== "AWAITING_ADMIN_PASSWORD_SETUP" ? "error" : "success");
      setShowCreate(false);
      await fetchAll(); await refreshCompanies();
    } catch (error) {
      const message = error.response?.data?.message || error.response?.data?.error || error.message;
      const safeMessage = /database constraint/i.test(message || "")
        ? "We couldn't finish setting up this company. Your form is still open. Please try again; if it happens again, contact support with the reference below."
        : message || "We couldn't finish setting up this company. Your form is still open. Please review the details and try again.";
      showToast(safeMessage, "error", error.response?.headers?.["x-correlation-id"], "Company setup needs attention");
    }
    finally  { setLoading(false); }
  };

  const handleUpdate = async (id, data) => {
    setLoading(true);
    try {
      const r = await api.put(`/api/global-admin/companies/${id}`, data);
      const j = r.data;
      if (j.success) { showToast("Updated!", "success"); closeModal(); await fetchAll(); await refreshCompanies(); }
      else showToast(j.message || "Failed", "error");
    } catch { showToast("Error updating", "error"); }
    finally  { setLoading(false); }
  };

  const handleDelete = async (id) => {
    if (!window.confirm("Delete This Company? This Cannot Be Undone.")) return;
    setLoading(true);
    try {
      const r = await api.delete(`/api/global-admin/companies/${id}`);
      const j = r.data;
      if (j.success) { showToast("Deleted!", "success"); await fetchAll(); await refreshCompanies(); }
      else showToast(j.message || "Failed", "error");
    } catch { showToast("Error deleting", "error"); }
    finally  { setLoading(false); }
  };

  const toggleStatus = async (id) => {
    const company = companies.find((item) => item.id === id);
    const nextAction = company?.status === "active" ? "suspend" : "reactivate";
    if (!window.confirm(`Are you sure you want to ${nextAction} ${company?.displayName || "this company"}?`)) return;
    setLoading(true);
    try {
      const r = await api.patch(`/api/global-admin/companies/${id}/toggle-status`);
      const j = r.data;
      if (j.success) { showToast("Status updated!", "success"); await fetchAll(); await refreshCompanies(); }
      else showToast(j.message || "Failed", "error");
    } catch { showToast("Error", "error"); }
    finally  { setLoading(false); }
  };

  const handleSendCredentials = async (company) => {
    const wasSent = company.invitationEmailStatus === "SUBMITTED";
    if (!window.confirm(`${wasSent ? "Resend the official secure onboarding invitation" : "Send the official secure onboarding invitation"} to ${company.adminEmail || "the designated Super Admin"}?`)) return;
    setLoading(true);
    try {
      const r = await api.post(`/api/global-admin/companies/${company.id}/send-credentials${wasSent ? "?resend=true" : ""}`);
      const j = r.data;
      if (j.success) { showToast(j.message || "Invitation submitted", "success"); fetchAll(); }
      else showToast(j.message || "Failed to send invitation", "error");
    } catch (e) { showToast(e.response?.data?.message || "Error sending invitation", "error"); }
    finally { setLoading(false); }
  };

  const handleLogoUpdated = (companyId, url) => {
    // Update the company in local state so table logo updates immediately
    setCompanies(prev =>
      prev.map(c => c.id === companyId ? { ...c, logoUrl: url } : c)
    );
    if (selected && selected.id === companyId) {
      setSelected(prev => ({ ...prev, logoUrl: url }));
    }
    refreshCompanies();
  };

  /* ── Render ────────────────────────────────────────────────────────────── */
  return (
    <div style={S.page}>
      {toast && <FeedbackToast {...toast} onClose={() => setToast(null)} />}

      {/* Hero */}
      <div style={{ background: "linear-gradient(135deg, #0f172a 0%, #1e293b 60%, #0f172a 100%)", borderRadius: 18, padding: "24px 28px", marginBottom: 20, position: "relative", overflow: "hidden" }}>
        <div style={{ position: "absolute", top: -30, right: 60, width: 140, height: 140, borderRadius: "50%", background: "rgba(255,107,53,0.1)", pointerEvents: "none" }} />
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", position: "relative" }}>
          <div>
            <p style={{ color: "rgba(255,255,255,0.4)", fontSize: 11, fontWeight: 600, textTransform: "uppercase", letterSpacing: "0.1em", margin: "0 0 6px" }}>SamayaHR · Global Admin</p>
            <h1 style={{ color: "#fff", fontSize: 24, fontWeight: 800, margin: 0, letterSpacing: "-0.02em" }}>Company Management</h1>
            <p style={{ color: "rgba(255,255,255,0.4)", fontSize: 13, margin: "6px 0 0" }}>
              {companies.length} companies · {stats.totalEmployees} total employees
            </p>
          </div>
          <button onClick={() => setShowCreate(true)}
            style={{ ...S.btn("#ff6b35"), padding: "10px 20px", fontSize: 13, borderRadius: 11, boxShadow: "0 4px 14px rgba(255,107,53,0.35)" }}>
            <Plus size={16} /> Add Company
          </button>
        </div>
      </div>

      {/* Stats */}
      <div style={{ display: "grid", gridTemplateColumns: "repeat(4, 1fr)", gap: 14, marginBottom: 20 }}>
        <StatCard label="Total"     value={stats.totalCompanies}     icon={Building2}   accent="#ff6b35" bg="#fff4ef" />
        <StatCard label="Active"    value={stats.activeCompanies}    icon={CheckCircle} accent="#22c55e" bg="#f0fdf4" />
        <StatCard label="Suspended" value={stats.suspendedCompanies} icon={XCircle}     accent="#ef4444" bg="#fef2f2" />
        <StatCard label="Employees" value={stats.totalEmployees}     icon={Users}       accent="#8b5cf6" bg="#f5f3ff" />
      </div>

      {/* Filters */}
      <div style={{ ...S.card, padding: "14px 18px", marginBottom: 16, display: "flex", gap: 12, alignItems: "center" }}>
        <div style={{ position: "relative", flex: 1 }}>
          <Search style={{ position: "absolute", left: 10, top: "50%", transform: "translatey(-50%)", width: 15, height: 15, color: "#94a3b8" }} />
          <input value={search} onChange={e => { setSearch(e.target.value); setPage(1); }}
            placeholder="Search By Company Name, Admin, Or Email…"
            style={{ ...S.input, paddingLeft: 32 }} />
        </div>
        <select value={filterStatus} onChange={e => { setFilterStatus(e.target.value); setPage(1); }}
          style={{ ...S.input, width: "auto" }}>
          <option value="all">All Status</option>
          <option value="active">Active</option>
          <option value="suspended">Suspended</option>
        </select>
        <select aria-label="Filter By Industry" value={filterIndustry} onChange={e => { setFilterIndustry(e.target.value); setPage(1); }} style={{ ...S.input, width: "auto" }}><option value="all">All Industries</option>{[...new Set(companies.map(company => company.industry).filter(Boolean))].sort().map(industry => <option key={industry} value={industry}>{industry}</option>)}</select>
        <select aria-label="Filter By Plan" value={filterPlan} onChange={e => { setFilterPlan(e.target.value); setPage(1); }} style={{ ...S.input, width: "auto" }}><option value="all">All Plans</option>{[...new Set(companies.map(company => company.plan).filter(Boolean))].sort().map(plan => <option key={plan} value={plan}>{plan}</option>)}</select>
        <select aria-label="Sort Companies" value={sortBy} onChange={e => { setSortBy(e.target.value); setPage(1); }} style={{ ...S.input, width: "auto" }}><option value="name">Name A–Z</option><option value="newest">Newest</option><option value="employees">Most Employees</option></select>
        <button type="button" onClick={() => setShowTable(value => !value)} style={{ ...S.btn("#f5f7fb", "#0d1f2d"), border: "1px solid #e8ecf2", whiteSpace: "nowrap" }}>{showTable ? "Hide Table" : "Table View"}</button>
      </div>

      {/* Tenant portfolio cards are the primary company entry point. */}
      {loading ? <div style={{ ...S.card, padding: 32, textAlign: "center", color: "#64748b" }}><Loader2 size={18} /> Loading Companies…</div> : filtered.length === 0 ? <div style={{ ...S.card, padding: 32, textAlign: "center", color: "#64748b" }}>No Companies Found For This Search.</div> : <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fill,minmax(280px,1fr))", gap: 14, marginBottom: 16 }}>
        {visibleCompanies.map(company => {
          const active = (company.status || "").toLowerCase() === "active";
          const used = Number(company.employees) || 0;
          const limit = Number(company.employeeLimit) || 0;
          const percent = limit ? Math.min(100, Math.round(used * 100 / limit)) : 0;
          return <article key={company.id} style={{ ...S.card, padding: 16, minWidth: 0 }}>
            <button type="button" onClick={() => { selectCompany(company.id); setSelected(company); setModal("view"); }} style={{ display: "flex", width: "100%", gap: 11, alignItems: "center", padding: 0, textAlign: "left", border: 0, background: "transparent", cursor: "pointer" }}>
              {company.logoUrl ? <img src={company.logoUrl} alt="" style={{ width: 46, height: 46, borderRadius: 12, objectFit: "contain", border: "1px solid #e8ecf2", background: "#fff" }} /> : <span style={{ width: 46, height: 46, borderRadius: 12, display: "grid", placeItems: "center", background: "#fff1eb", color: "#c84b20", fontWeight: 800 }}>{(company.displayName || company.legalName || "?").slice(0, 1).toUpperCase()}</span>}
              <span style={{ minWidth: 0, flex: 1 }}><strong style={{ display: "block", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap", color: "#0d1f2d", fontSize: 14 }}>{company.displayName || company.legalName || "Unnamed Company"}</strong></span>
              <Eye size={16} color="#64748B" />
            </button>
            <p style={{ margin: "11px 0 10px", fontSize: 12, color: "#64748b" }}>{company.legalName || "Legal Name Not Provided"}</p>
            <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 8, fontSize: 11 }}>
              <span><small style={{ display: "block", color: "#94a3b8" }}>Industry</small><b>{company.industry || "Not Specified"}</b></span>
              <span><small style={{ display: "block", color: "#94a3b8" }}>Plan</small><b>{company.plan || "Unassigned"}</b></span>
              <span><small style={{ display: "block", color: "#94a3b8" }}>Employees</small><b>{used}{limit ? ` / ${limit}` : ""}</b></span>
              <span><small style={{ display: "block", color: "#94a3b8" }}>Company Admins</small><b>{userDirectory.filter(user => String(user.companyId) === String(company.id) && ["ADMIN", "COMPANY_ADMIN", "SUPER_ADMIN"].includes((user.role || "").toUpperCase())).length}</b></span>
            </div>
            {limit > 0 && <div style={{ height: 5, background: "#e8ecf2", borderRadius: 5, overflow: "hidden", marginTop: 10 }}><div style={{ width: `${percent}%`, height: "100%", background: percent > 85 ? "#dc2626" : "#00a991" }} /></div>}
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, marginTop: 12, paddingTop: 10, borderTop: "1px solid #e8ecf2" }}>
              <span style={{ color: active ? "#047857" : "#b91c1c", background: active ? "#ecfdf5" : "#fef2f2", borderRadius: 20, padding: "4px 8px", fontSize: 10, fontWeight: 800 }}>{active ? "ACTIVE" : "SUSPENDED"}</span>
              <span style={{ color: "#64748b", fontSize: 10 }}>Registered {company.createdDate || "Date Unavailable"}</span>
              <button type="button" onClick={event => { event.stopPropagation(); selectCompany(company.id); setSelected(company); setModal("view"); }} style={{ border: 0, background: "transparent", color: "#c84b20", cursor: "pointer", fontSize: 11, fontWeight: 700 }}>Open Workspace</button>
              <button type="button" onClick={() => toggleStatus(company.id)} style={{ border: 0, background: "transparent", color: active ? "#b91c1c" : "#047857", cursor: "pointer", fontSize: 11, fontWeight: 700 }}>{active ? "Suspend" : "Reactivate"}</button>
            </div>
          </article>;
        })}
      </div>}
      {!loading && filtered.length > 0 && <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, padding: "10px 4px 14px", color: "#64748b", fontSize: 12 }}><span>Showing {(page - 1) * pageSize + 1}–{Math.min(page * pageSize, filtered.length)} of {filtered.length} companies</span><div style={{ display: "flex", alignItems: "center", gap: 8 }}><button type="button" disabled={page <= 1} onClick={() => setPage(current => Math.max(1, current - 1))} style={{ ...S.btn("#f5f7fb", "#334155"), padding: "6px 10px", opacity: page <= 1 ? .5 : 1 }}>Previous</button><span>Page {page} of {pageCount}</span><button type="button" disabled={page >= pageCount} onClick={() => setPage(current => Math.min(pageCount, current + 1))} style={{ ...S.btn("#f5f7fb", "#334155"), padding: "6px 10px", opacity: page >= pageCount ? .5 : 1 }}>Next</button></div></div>}

      {/* Optional dense table for operators who need a compact portfolio view. */}
      {showTable && <>
      <div style={{ ...S.card, overflow: "hidden" }}>
        {loading ? (
          <div style={{ padding: "48px 0", textAlign: "center", color: "#94a3b8", display: "flex", alignItems: "center", justifyContent: "center", gap: 10 }}>
            <Loader2 size={20} style={{ animation: "spin 1s linear infinite" }} /> Loading…
          </div>
        ) : filtered.length === 0 ? (
          <div style={{ padding: "48px 0", textAlign: "center", color: "#94a3b8", fontSize: 13 }}>No Companies Found.</div>
        ) : (
          <div style={{ overflowX: "auto" }}>
            <table style={{ width: "100%", borderCollapse: "collapse", fontSize: 13 }}>
              <thead>
                <tr style={{ background: "#0f172a" }}>
                  {["Company", "Admin", "Employees", "Plan", "Status", "Email Status", "Actions"].map(h => (
                    <th key={h} style={{ textAlign: "left", padding: "12px 18px", fontSize: 11, fontWeight: 700, color: "rgba(255,255,255,0.7)", textTransform: "uppercase", letterSpacing: "0.07em" }}>{h}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {visibleCompanies.map((c) => {
                  const pct = c.employeeLimit ? Math.min((c.employees / c.employeeLimit) * 100, 100) : 0;
                  const planColors = {
                    Enterprise:   { bg: "#F5F3Ff", color: "#7C3Aed" },
                    Professional: { bg: "#Fff4Ef", color: "#Ea6B35" },
                    Basic:        { bg: "#F0Fdf4", color: "#16A34A" },
                  };
                  const pc = planColors[c.plan] || planColors.Basic;
                  const isActive = (c.status || "").toLowerCase() === "active";

                  return (
                    <tr key={c.id} style={{ borderBottom: "1px solid #f1f5f9" }}
                      onMouseEnter={e => e.currentTarget.style.background = "#Fafbfc"}
                      onMouseLeave={e => e.currentTarget.style.background = "transparent"}>

                      {/* Company — shows Cloudinary logo if available */}
                      <td style={{ padding: "13px 18px" }}>
                        <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
                          {c.logoUrl ? (
                            <img src={c.logoUrl} alt={c.displayName}
                              style={{ width: 36, height: 36, borderRadius: 10, objectFit: "contain", border: "1px solid #e2e8f0", background: "#fff", flexShrink: 0 }} />
                          ) : (
                            <div style={{ width: 36, height: 36, borderRadius: 10, background: "linear-gradient(135deg, #ff6b35, #8b5cf6)", display: "flex", alignItems: "center", justifyContent: "center", color: "#fff", fontWeight: 800, fontSize: 14, flexShrink: 0 }}>
                              {(c.displayName || "?").charAt(0).toUpperCase()}
                            </div>
                          )}
                          <div>
                            <p style={{ fontWeight: 700, color: "#1e293b", margin: 0 }}>{c.displayName || "—"}</p>
                          </div>
                        </div>
                      </td>

                      <td style={{ padding: "13px 18px" }}>
                        <p style={{ fontWeight: 600, color: "#334155", margin: 0 }}>{c.admin || "—"}</p>
                        <p style={{ fontSize: 11, color: "#94a3b8", margin: "2px 0 0" }}>{c.adminEmail || ""}</p>
                      </td>

                      <td style={{ padding: "13px 18px" }}>
                        <p style={{ fontWeight: 600, color: "#334155", margin: "0 0 4px" }}>{c.employees ?? 0} / {c.employeeLimit ?? "∞"}</p>
                        <div style={{ width: 80, height: 4, borderRadius: 4, background: "#e2e8f0" }}>
                          <div style={{ width: `${pct}%`, height: "100%", borderRadius: 4, background: pct > 80 ? "#ef4444" : "#ff6b35" }} />
                        </div>
                      </td>

                      <td style={{ padding: "13px 18px" }}>
                        <span style={{ padding: "3px 10px", borderRadius: 20, fontSize: 11, fontWeight: 700, background: pc.bg, color: pc.color }}>
                          {c.plan || "—"}
                        </span>
                      </td>

                      <td style={{ padding: "13px 18px" }}>
                        <button onClick={() => toggleStatus(c.id)} disabled={loading}
                          style={{ display: "inline-flex", alignItems: "center", gap: 5, padding: "4px 10px", borderRadius: 20, fontSize: 11, fontWeight: 700, border: "none", cursor: "pointer", background: isActive ? "#dcfce7" : "#fee2e2", color: isActive ? "#16a34a" : "#dc2626" }}>
                          {isActive ? <CheckCircle size={12} /> : <XCircle size={12} />}
                          {isActive ? "Active" : "Suspended"}
                        </button>
                      </td>

                      <td style={{ padding: "13px 18px", fontSize: 11, color: "#64748b", whiteSpace: "nowrap" }}>
                        <div>Welcome: <b>{c.welcomeEmailStatus || "NOT_SENT"}</b></div>
                        <div>Invitation: <b>{c.invitationEmailStatus || "NOT_SENT"}</b></div>
                      </td>

                      <td style={{ padding: "13px 18px" }}>
                        <div style={{ display: "flex", gap: 4 }}>
                          {[
                            { icon: Eye,    color: "#6366F1", bg: "#Eef2Ff", action: () => { setSelected(c); setModal("view"); },   title: "View" },
                            { icon: Edit2,  color: "#0Ea5E9", bg: "#F0F9Ff", action: () => { setSelected(c); setModal("edit"); },   title: "Edit" },
                            { icon: Mail,   color: "#22C55E", bg: "#F0Fdf4", action: () => handleSendCredentials(c),               title: c.invitationEmailStatus === "SUBMITTED" ? "Resend Invitation" : "Send Invitation" },
                            { icon: Trash2, color: "#Ef4444", bg: "#Fef2F2", action: () => handleDelete(c.id),                     title: "Delete" },
                          ].map(({ icon: Icon, color, bg, action, title }, idx) => (
                            <button key={idx} onClick={action} disabled={loading} title={title}
                              style={{ width: 30, height: 30, borderRadius: 8, border: "none", cursor: "pointer", background: bg, color, display: "flex", alignItems: "center", justifyContent: "center" }}>
                              <Icon size={14} />
                            </button>
                          ))}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        {!loading && filtered.length > 0 && <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, padding: "12px 16px", borderTop: "1px solid #eef0f4", color: "#64748b", fontSize: 12 }}>
          <span>Showing {(page - 1) * pageSize + 1}–{Math.min(page * pageSize, filtered.length)} of {filtered.length} companies</span>
          <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <button type="button" disabled={page <= 1} onClick={() => setPage(current => Math.max(1, current - 1))} style={{ ...S.btn("#f1f5f9", "#334155"), padding: "6px 10px", opacity: page <= 1 ? 0.5 : 1 }}>Previous</button>
            <span>Page {page} of {pageCount}</span>
            <button type="button" disabled={page >= pageCount} onClick={() => setPage(current => Math.min(pageCount, current + 1))} style={{ ...S.btn("#f1f5f9", "#334155"), padding: "6px 10px", opacity: page >= pageCount ? 0.5 : 1 }}>Next</button>
          </div>
        </div>}
      </div>
      </>}

      {/* Modals */}
      {showCreate       && <CreateModal onClose={() => setShowCreate(false)} onSubmit={handleCreate} loading={loading} />}
      {modal === "view" && selected && <ViewModal company={selected} onClose={closeModal} onLogoUpdated={(url) => handleLogoUpdated(selected.id, url)} onCompanyUpdated={async saved => { await fetchAll(); await refreshCompanies(); setSelected(current => current?.id === selected.id ? { ...current, ...saved } : current); }} />}
      {modal === "edit" && selected && <EditModal  company={selected} onClose={closeModal} loading={loading} onSubmit={d => handleUpdate(selected.id, d)} onLogoUpdated={(url) => handleLogoUpdated(selected.id, url)} />}
    </div>
  );
}

/* ─── Create Modal ───────────────────────────────────────────────────────── */
function CreateModal({ onClose, onSubmit, loading }) {
  const [step, setStep] = useState(1);
  const [hasChanges, setHasChanges] = useState(false);
  const [plans, setPlans] = useState([]);
  const [plansLoading, setPlansLoading] = useState(true);
  const [plansError, setPlansError] = useState("");
  const [logoFile, setLogoFile] = useState(null);
  const [logoPreview, setLogoPreview] = useState("");
  const [locations, setLocations] = useState([]);
  const [geofenceEnabled, setGeofenceEnabled] = useState(false);
  const [form, setForm] = useState({
    legalName: "", displayName: "", tenantCode: "", organizationType: "", industry: "",
    admin: "", adminEmail: "", mobileNumber: "", role: "COMPANY_ADMIN",
    address: "", city: "", state: "", country: "", pincode: "", officialEmail: "", phoneNumber: "", website: "",
    plan: "", employees: 0, employeeLimit: 50, storageLimit: "10 GB", billingCycle: "monthly",
    startDate: new Date().toISOString().split("T")[0],
    expiryDate: "",
  });
  const set = (k, v) => { setHasChanges(true); setForm(p => ({ ...p, [k]: v })); };
  const handleClose = () => {
    if (hasChanges && !window.confirm("Discard The Company Registration Details Entered So Far?")) return;
    onClose();
  };

  const loadPlans = async () => {
    setPlansLoading(true);
    setPlansError("");
    try {
      const { data } = await api.get("/api/global-admin/plans");
      const rows = Array.isArray(data?.data) ? data.data.filter(plan => plan.active !== false) : [];
      setPlans(rows);
      setForm(current => ({
        ...current,
        plan: rows.some(plan => plan.name === current.plan) ? current.plan : (rows[0]?.name || ""),
      }));
      if (!rows.length) setPlansError("No active subscription plans are available. Create or activate a plan before registering a company.");
    } catch {
      setPlansError("Subscription plans could not be loaded. Retry before continuing.");
    } finally {
      setPlansLoading(false);
    }
  };

  useEffect(() => { loadPlans(); }, []);

  const [slip, setSlip] = useState({
    slipTitle: "SALARY SLIP",
    footerNote: "This is a computer-generated salary slip and does not require a signature.",
    companyLogoBase64: null, logoMediaType: null,
    showEmployeeId: true,    showDepartment: true,    showDesignation: true,
    showDateOfJoining: true, showPanNumber: false,    showUanNumber: true,
    showPfNumber: true,      showEsiNumber: false,    showBankName: true,
    showAccountNumber: true, showLoanNumber: false,
    showBasicSalary: true,   showHra: true,           showSpecialAllowance: true,
    showTransportAllowance: false, showMedicalAllowance: false, showOtherAllowances: false,
    showPfDeduction: true,   showEsiDeduction: false, showProfessionalTax: true,
    showTds: false,          showLoanDeduction: false, showOtherDeductions: false,
  });
  const setS = (k, v) => { setHasChanges(true); setSlip(p => ({ ...p, [k]: v })); };

  useEffect(() => {
    api.get("/api/salary-slip-settings/global-defaults")
      .then(({ data }) => {
        if (data?.success && data.data) {
          const { id, tenantCode, ...defaults } = data.data;
          setSlip(current => ({ ...current, ...defaults }));
        }
      })
      .catch(() => {});
  }, []);

  const handleLogoUpload = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) { window.alert("Choose A Company Logo Under 2 Mb."); e.target.value = ""; return; }
    setLogoFile(file);
    setLogoPreview(URL.createObjectURL(file));
    setHasChanges(true);
  };
  const setLocationCoordinates = (index) => {
    if (!navigator.geolocation) { window.alert("This Browser Does Not Provide Location Services."); return; }
    navigator.geolocation.getCurrentPosition(({ coords }) => setLocations(current => current.map((item, itemIndex) => itemIndex === index ? { ...item, latitude: coords.latitude.toFixed(7), longitude: coords.longitude.toFixed(7) } : item)), error => window.alert(error.code === error.PERMISSION_DENIED ? "Location permission was denied." : "Current location is unavailable. Enter coordinates manually."), { enableHighAccuracy: true, timeout: 12000, maximumAge: 0 });
  };

  const steps = [
    { n: 1, label: "Company Info"  },
    { n: 2, label: "Admin"         },
    { n: 3, label: "Contact"       },
    { n: 4, label: "Subscription"  },
    { n: 5, label: "Slip Settings" },
  ];

  const handleSubmit = (e) => {
    e.preventDefault();
    if (step < 5) { setStep(s => s + 1); return; }
    onSubmit({ company: form, slipSettings: { ...slip, companyLogoBase64: null, logoMediaType: null }, logoFile, locations, geofenceEnabled });
  };

  return (
    <ModalShell title="Create Company" sub={`Step ${step} of 5 — ${steps[step - 1].label}`} onClose={handleClose}>
      {/* Stepper */}
      <div style={{ background: "#f8fafc", padding: "16px 28px", display: "flex", alignItems: "center", borderBottom: "1px solid #eef0f4" }}>
        {steps.map((s, i) => (
          <React.Fragment key={s.n}>
            <div style={{ display: "flex", flexDirection: "column", alignItems: "center", flex: 1 }}>
              <div style={{ width: 34, height: 34, borderRadius: "50%", display: "flex", alignItems: "center", justifyContent: "center", fontWeight: 800, fontSize: 12, background: step > s.n ? "#22c55e" : step === s.n ? "#ff6b35" : "#e2e8f0", color: step >= s.n ? "#fff" : "#94a3b8", transition: "all 0.2s" }}>
                {step > S.N ? <CheckCircle size={16} /> : s.n}
              </div>
              <span style={{ fontSize: 10, fontWeight: 600, marginTop: 4, whiteSpace: "nowrap", color: step === s.n ? "#ff6b35" : "#94a3b8" }}>{s.label}</span>
            </div>
            {i < steps.length - 1 && (
              <div style={{ height: 2, flex: 1, background: step > s.n ? "#22c55e" : "#e2e8f0", borderRadius: 2, margin: "0 4px", marginBottom: 16 }} />
            )}
          </React.Fragment>
        ))}
      </div>

      <form onSubmit={handleSubmit} style={{ padding: "24px 28px" }}>
        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 16 }}>

          {/* Step 1 */}
          {step === 1 && <>
            <Field label="Legal Name *"><input required style={S.input} value={form.legalName} onChange={e => set("Legalname", e.target.value)} placeholder="Acme Pvt Ltd" /></Field>
            <Field label="Display Name *"><input required style={S.input} value={form.displayName} onChange={e => set("Displayname", e.target.value)} placeholder="Acme" /></Field>
            <Field label="Company Access Key *">
              <input required type="password" autoComplete="new-password" style={S.input} value={form.tenantCode}
                onChange={e => set("Tenantcode", e.target.value.toUpperCase().replace(/\s/g, ""))}
                placeholder="Enter Company Access Key" />
            </Field>
            <Field label="Organization Type *">
              <select required style={S.input} value={form.organizationType} onChange={e => set("Organizationtype", e.target.value)}>
                <option value="">Select Type</option>
                {["Private Limited","Public Limited","Partnership","Sole Proprietorship","LLP"].map(o => <option key={o} value={o}>{o}</option>)}
              </select>
            </Field>
            <Field label="Industry *" span>
              <select required style={S.input} value={form.industry} onChange={e => set("industry", e.target.value)}>
                <option value="">Select Industry</option>
                {["Technology","Healthcare","Finance","Manufacturing","Retail","Education","Other"].map(o => <option key={o} value={o}>{o}</option>)}
              </select>
            </Field>
          </>}

          {/* Step 2 */}
          {step === 2 && <>
            <Field label="Admin Full Name *"><input required style={S.input} value={form.admin} onChange={e => set("admin", e.target.value)} placeholder="John Doe" /></Field>
            <Field label="Admin Email *"><input required type="email" style={S.input} value={form.adminEmail} onChange={e => set("Adminemail", e.target.value)} placeholder="Admin@Company.Com" /></Field>
            <Field label="Mobile Number *"><input required style={S.input} value={form.mobileNumber} onChange={e => set("Mobilenumber", e.target.value)} placeholder="+91 9876543210" /></Field>
            <Field label="Role"><input disabled style={{ ...S.input, background: "#f8fafc", color: "#94a3b8" }} value={form.role} /></Field>
          </>}

          {/* Step 3 */}
          {step === 3 && <>
            <Field label="Address *" span><textarea required style={{ ...S.input, resize: "none" }} rows={2} value={form.address} onChange={e => set("address", e.target.value)} placeholder="Full Address" /></Field>
            <Field label="Official Email *"><input required type="email" style={S.input} value={form.officialEmail} onChange={e => set("Officialemail", e.target.value)} placeholder="Info@Company.Com" /></Field>
            <Field label="Phone Number *"><input required style={S.input} value={form.phoneNumber} onChange={e => set("Phonenumber", e.target.value)} placeholder="+91 22 12345678" /></Field>
            <Field label="City *"><input required style={S.input} value={form.city} onChange={e => set("city", e.target.value)} placeholder="Mumbai" /></Field>
            <Field label="State *"><input required style={S.input} value={form.state} onChange={e => set("state", e.target.value)} placeholder="Maharashtra" /></Field>
            <Field label="Country *"><input required style={S.input} value={form.country} onChange={e => set("country", e.target.value)} placeholder="India" /></Field>
            <Field label="Pincode *"><input required style={S.input} value={form.pincode} onChange={e => set("pincode", e.target.value)} placeholder="400001" /></Field>
            <Field label="Website"><input style={S.input} value={form.website} onChange={e => set("website", e.target.value)} placeholder="Https://Company.Com" /></Field>
          </>}

          {/* Step 4 */}
          {step === 4 && <>
            <Field label="Plan *">
              <select required style={S.input} value={form.plan} onChange={e => {
                const limits = { Basic: { employeeLimit: 50, storageLimit: "10 GB" }, Professional: { employeeLimit: 100, storageLimit: "20 GB" }, Enterprise: { employeeLimit: 500, storageLimit: "50 GB" } };
                setForm(p => ({ ...p, plan: e.target.value, ...(limits[e.target.value] || {}) }));
              }} disabled={plansLoading || !plans.length}>
                <option value="">{plansLoading ? "Loading Plans…" : "Select An Active Plan"}</option>
                {plans.map(plan => <option key={plan.key} value={plan.name}>{plan.name}</option>)}
              </select>
              {plansError && <div role="alert" style={{ marginTop: 7, color: "#b91c1c", fontSize: 12 }}>
                {plansError} {plans.length === 0 && <button type="button" onClick={loadPlans} disabled={plansLoading} style={{ border: 0, padding: 0, marginLeft: 4, color: "#c2410c", background: "transparent", fontWeight: 700, cursor: "pointer" }}>Retry</button>}
              </div>}
            </Field>
            <Field label="Employee Limit *"><input required type="number" min={1} style={S.input} value={form.employeeLimit} onChange={e => set("Employeelimit", parseInt(e.target.value))} /></Field>
            <Field label="Current Employees"><input type="number" min={0} style={S.input} value={form.employees} onChange={e => set("employees", Number(e.target.value))} /></Field>
            <Field label="Billing Cycle *">
              <select required style={S.input} value={form.billingCycle} onChange={e => set("Billingcycle", e.target.value)}>
                <option value="monthly">Monthly</option>
                <option value="quarterly">Quarterly</option>
                <option value="yearly">Yearly</option>
              </select>
            </Field>
            <Field label="Start Date *"><input required type="date" style={S.input} value={form.startDate} onChange={e => set("Startdate", e.target.value)} /></Field>
            <Field label="Subscription Expiry Date"><input type="date" style={S.input} value={form.expiryDate} onChange={e => set("Expirydate", e.target.value)} /></Field>
          </>}

          {/* Step 5 — Slip Settings */}
          {step === 5 && (
            <div style={{ gridColumn: "span 2", display: "flex", flexDirection: "column", gap: 16 }}>

              <div style={{ padding: "13px 15px", borderRadius: 11, border: "1px solid #e8ecf2", background: "#f5f7fb" }}>
                <p style={{ margin: "0 0 8px", fontSize: 11, fontWeight: 800, color: "#64748b", textTransform: "uppercase", letterSpacing: ".06em" }}>Registration Review</p>
                <p style={{ margin: 0, fontSize: 13, fontWeight: 700, color: "#0d1f2d" }}>{form.displayName || form.legalName || "Company Name Not Entered"}</p>
                <p style={{ margin: "4px 0 0", fontSize: 12, color: "#64748b" }}>Admin {form.admin || "Not Entered"} · {form.adminEmail || "Email Not Entered"} · {form.plan || "No Active Plan Selected"} plan · {form.billingCycle} billing</p>
              </div>

              <section style={{ padding: 14, border: "1px solid #e8ecf2", borderRadius: 11 }}>
                <label style={{ display: "flex", alignItems: "center", gap: 7, marginBottom: 12, fontSize: 12, fontWeight: 700 }}><input type="checkbox" checked={geofenceEnabled} onChange={event => { setGeofenceEnabled(event.target.checked); setHasChanges(true); }} />Enable Office Geo-Fencing On Wfo Days</label>
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8 }}><div><b style={{ fontSize: 13, color: "#0d1f2d" }}>Office Locations &Amp; Geo-Fencing</b><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 11 }}>Optional. You Can Manage Locations Later From The Company Details Panel.</p></div><button type="button" onClick={() => { setLocations(current => [...current, { officeName: "", address: "", latitude: "", longitude: "", geofenceEnabled: true, geofenceRadiusMeters: 100, geofenceRadiusOverride: true, active: true }]); setHasChanges(true); }} style={S.btn("#0d1f2d")}>+ Add Location</button></div>
                {locations.map((location, index) => <div key={index} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(150px,1fr))", gap: 10, marginTop: 12, paddingTop: 12, borderTop: "1px solid #e8ecf2" }}>
                    {[["Office Name", "Officename"], ["Address", "address"], ["Latitude", "latitude"], ["Longitude", "longitude"], ["Radius (M)", "Geofenceradiusmeters"]].map(([label, key]) => <label key={key} style={S.label}>{label}<input required={key !== "latitude" && key !== "longitude"} style={S.input} type={key === "latitude" || key === "longitude" || key === "Geofenceradiusmeters" ? "number" : "text"} step={key === "latitude" || key === "longitude" ? "any" : undefined} min={key === "Geofenceradiusmeters" ? 1 : key === "latitude" ? -90 : key === "longitude" ? -180 : undefined} max={key === "latitude" ? 90 : key === "longitude" ? 180 : undefined} value={location[key]} onChange={event => setLocations(current => current.map((item, itemIndex) => itemIndex === index ? { ...item, [key]: event.target.value } : item))} /></label>)}
                    <button type="button" onClick={() => setLocationCoordinates(index)} style={{ ...S.btn("#475569"), alignSelf: "end" }}>Get Current Location</button>
                  <label style={{ display: "flex", alignItems: "center", gap: 6, fontSize: 11 }}><input type="checkbox" checked={location.geofenceEnabled} onChange={event => setLocations(current => current.map((item, itemIndex) => itemIndex === index ? { ...item, geofenceEnabled: event.target.checked } : item))} />Geo-Fencing Enabled</label>
                  <button type="button" onClick={() => setLocations(current => current.filter((_, itemIndex) => itemIndex !== index))} style={{ ...S.btn("#fff", "#b91c1c"), border: "1px solid #fecaca", alignSelf: "end" }}>Remove</button>
                </div>)}
              </section>

              <div style={{ background: "#eff6ff", border: "1px solid #bfdbfe", borderRadius: 10, padding: "10px 14px" }}>
                <p style={{ margin: 0, fontSize: 12, fontWeight: 700, color: "#1d4ed8" }}>Company Branding</p>
                <p style={{ margin: "3px 0 0", fontSize: 11, color: "#3b82f6" }}>The Selected Logo Will Be Uploaded To Cloudinary And Attached To The Company During Registration.</p>
              </div>

              {/* Branding */}
              <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 16 }}>
                <div>
                  <label style={S.label}>Company Logo — Cloudinary Upload</label>
                  <label style={{ display: "flex", alignItems: "center", gap: 10, padding: "10px 14px", borderRadius: 9, border: "1.5px dashed #e2e8f0", cursor: "pointer", background: "#f8fafc" }}>
                    {logoPreview ? <img src={logoPreview} alt="Company Logo Preview" style={{ height: 36, width: 72, objectFit: "contain", borderRadius: 6 }} /> : <><Upload size={15} color="#94A3B8" /><span style={{ fontSize: 12, color: "#94a3b8" }}>{logoFile?.name || "Choose PNG, JPG, Or SVG (Max 2 Mb)"}</span></>}
                    <input type="file" accept="image/png,image/jpeg,image/svg+xml" onChange={handleLogoUpload} style={{ display: "none" }} />
                  </label>
                </div>
                <div>
                  <label style={S.label}>Slip Title</label>
                  <input style={S.input} value={slip.slipTitle} onChange={e => setS("Sliptitle", e.target.value)} placeholder="Salary Slip" />
                  <label style={{ ...S.label, marginTop: 12 }}>Footer Note</label>
                  <input style={S.input} value={slip.footerNote} onChange={e => setS("Footernote", e.target.value)} />
                </div>
              </div>

              <ToggleGroup title="Employee Information Fields" color="#6366F1" values={slip} onChange={setS}
                items={[
                  { key: "Showemployeeid",    label: "Employee ID"     },
                  { key: "Showdepartment",    label: "Department"      },
                  { key: "Showdesignation",   label: "Designation"     },
                  { key: "Showdateofjoining", label: "Date Of Joining" },
                  { key: "Showpannumber",     label: "PAN Number"      },
                  { key: "Showuannumber",     label: "Uan Number"      },
                  { key: "Showpfnumber",      label: "PF Number"       },
                  { key: "Showesinumber",     label: "ESI Number"      },
                  { key: "Showbankname",      label: "Bank Name"       },
                  { key: "Showaccountnumber", label: "Account Number"  },
                  { key: "Showloannumber",    label: "Loan Number"     },
                ]}
              />
              <ToggleGroup title="Earnings Components" color="#22C55E" values={slip} onChange={setS}
                items={[
                  { key: "Showbasicsalary",        label: "Basic Salary"        },
                  { key: "Showhra",                label: "HRA"                 },
                  { key: "Showspecialallowance",   label: "Special Allowance"   },
                  { key: "Showtransportallowance", label: "Transport Allowance" },
                  { key: "Showmedicalallowance",   label: "Medical Allowance"   },
                  { key: "Showotherallowances",    label: "Other Allowances"    },
                ]}
              />
              <ToggleGroup title="Deduction Components" color="#Ef4444" values={slip} onChange={setS}
                items={[
                  { key: "Showpfdeduction",     label: "PF Deduction"     },
                  { key: "Showesideduction",    label: "ESI Deduction"    },
                  { key: "Showprofessionaltax", label: "Professional Tax" },
                  { key: "Showtds",             label: "TDS"              },
                  { key: "Showloandeduction",   label: "Loan Deduction"   },
                  { key: "Showotherdeductions", label: "Other Deductions" },
                ]}
              />
            </div>
          )}
        </div>

        {/* Footer */}
        <div style={{ display: "flex", justifyContent: "space-between", marginTop: 24, paddingTop: 20, borderTop: "1px solid #f1f5f9" }}>
          <button type="button" onClick={() => setStep(s => s - 1)} disabled={step === 1}
            style={{ ...S.btn("#f1f5f9", "#475569"), opacity: step === 1 ? 0.3 : 1 }}>
            <ChevronLeft size={15} /> Back
          </button>
          <div style={{ display: "flex", gap: 8 }}>
            <button type="button" onClick={handleClose} style={S.btn("#f1f5f9", "#475569")}>Cancel</button>
            {step < 5
              ? <button type="submit" style={{ ...S.btn("#ff6b35"), boxShadow: "0 4px 12px rgba(255,107,53,0.3)" }}>
                  Next <ChevronRight size={15} />
                </button>
              : <button type="submit" disabled={loading} style={{ ...S.btn("#22c55e"), boxShadow: "0 4px 12px rgba(34,197,94,0.3)", opacity: loading ? 0.7 : 1 }}>
                  {loading && <Loader2 size={14} style={{ animation: "spin 1s linear infinite" }} />}
                  <CheckCircle size={15} /> Create Company
                </button>
            }
          </div>
        </div>
      </form>
    </ModalShell>
  );
}

/* ─── View Modal ─────────────────────────────────────────────────────────── */
function SubscriptionWorkspace({ company, onUpdated }) {
  const [plans, setPlans] = useState([]);
  const [planKey, setPlanKey] = useState("");
  const [billingCycle, setBillingCycle] = useState(company.billingCycle || "MONTHLY");
  const [renew, setRenew] = useState(false);
  const [history, setHistory] = useState([]);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const load = useCallback(async () => {
    try {
      const [planResponse, activityResponse] = await Promise.all([
        api.get("/api/global-admin/plans"),
        api.get("/api/global-admin/activity", { params: { companyId: company.id, limit: 100 } }),
      ]);
      const rows = planResponse.data?.data || [];
      setPlans(rows); setPlanKey(rows.find(row => row.name === company.plan || row.key === company.plan)?.key || rows.find(row => row.active)?.key || "");
      const events = Array.isArray(activityResponse.data) ? activityResponse.data : activityResponse.data?.data || [];
      setHistory(events.filter(row => /SUBSCRIPTION_(PLAN_ASSIGNED|RENEWED)/.test(row.eventType || "")));
    } catch (requestError) { setError(requestError.response?.data?.message || "Subscription Records Could Not Be Loaded."); }
  }, [company.id, company.plan]);
  useEffect(() => { load(); }, [load]);
  const save = async event => {
    event.preventDefault(); setBusy(true); setError(""); setMessage("");
    try {
      const response = await api.patch(`/api/global-admin/companies/${company.id}/subscription`, { planKey, billingCycle, renew });
      const saved = response.data?.data || {};
      setMessage(`Subscription ${renew ? "renewed" : "updated"}. New expiry: ${saved.expiryDate || "saved"}.`);
      setRenew(false); await onUpdated?.(saved); await load();
    } catch (requestError) { setError(requestError.response?.data?.message || "Subscription Could Not Be Saved."); }
    finally { setBusy(false); }
  };
  return <div style={{ display: "grid", gap: 14, marginTop: 15 }}>
    <form onSubmit={save} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(170px,1fr))", gap: 10, alignItems: "end", padding: 14, border: "1px solid #e8ecf2", borderRadius: 11, background: "#fff" }}>
      <label style={workspaceLabel}>Plan<select required value={planKey} onChange={event => setPlanKey(event.target.value)} style={workspaceInput}>{plans.filter(plan => plan.active).map(plan => <option key={plan.key} value={plan.key}>{plan.name}</option>)}</select></label>
      <label style={workspaceLabel}>Billing Cycle<select value={billingCycle} onChange={event => setBillingCycle(event.target.value)} style={workspaceInput}>{["MONTHLY", "QUARTERLY", "YEARLY", "CUSTOM"].map(value => <option key={value}>{value}</option>)}</select></label>
      <label style={{ ...workspaceLabel, display: "flex", alignItems: "center", gap: 7 }}><input type="checkbox" checked={renew} onChange={event => setRenew(event.target.checked)} />Renew After Current Term</label>
      <button disabled={busy || !planKey} style={{ ...workspaceInput, border: 0, background: "#ff6b35", color: "white", fontWeight: 750, cursor: "pointer" }}>{busy ? "Saving…" : "Save Subscription"}</button>
    </form>
    {error && <div role="alert" style={{ color: "#b91c1c", fontSize: 12 }}>{error}</div>}{message && <div role="status" style={{ color: "#047857", fontSize: 12 }}>{message}</div>}
    <section style={{ padding: 14, border: "1px solid #e8ecf2", borderRadius: 11, background: "#fff" }}><h3 style={{ margin: "0 0 10px", fontSize: 13 }}>Subscription History</h3>{history.length ? history.map(row => <div key={row.id} style={{ padding: "9px 0", borderTop: "1px solid #e8ecf2", fontSize: 12 }}><b>{row.message}</b><span style={{ float: "right", color: "#64748b" }}>{row.createdAt ? new Date(row.createdAt).toLocaleString() : ""}</span></div>) : <p style={{ margin: 0, color: "#64748b", fontSize: 12 }}>No Plan Assignment Or Renewal Events Have Been Recorded Yet.</p>}</section>
  </div>;
}

function DepartmentsWorkspace({ company, employees, onSaved }) {
  const [departmentByUser, setDepartmentByUser] = useState({});
  const [savingUser, setSavingUser] = useState(null);
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  const departments = [...new Set(employees.map(user => user.department).filter(Boolean))].sort();
  const save = async user => {
    const department = departmentByUser[user.id] ?? user.department ?? "";
    setSavingUser(user.id); setNotice(""); setError("");
    try {
      await api.patch(`/api/global-admin/companies/${company.id}/employees/${user.id}/department`, { department });
      setNotice(`Department updated for ${user.name}.`); await onSaved?.();
    } catch (requestError) { setError(requestError.response?.data?.message || "Department Could Not Be Updated."); }
    finally { setSavingUser(null); }
  };
  return <div style={{ display: "grid", gap: 14 }}>
    {notice && <div role="status" style={{ color: "#047857", fontSize: 12 }}>{notice}</div>}{error && <div role="alert" style={{ color: "#b91c1c", fontSize: 12 }}>{error}</div>}
    <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fill,minmax(170px,1fr))", gap: 9 }}>{departments.map(department => <div key={department} style={{ padding: 13, border: "1px solid #e8ecf2", borderRadius: 10, background: "#f8fafc" }}><b>{department}</b><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 11 }}>{employees.filter(user => user.department === department).length} employees</p></div>)}{!departments.length && <p style={{ color: "#64748b", fontSize: 12 }}>No Departments Are Recorded Yet. Assign Departments To Employee Accounts Below.</p>}</div>
    {employees.length > 0 && <div style={{ overflowX: "auto", border: "1px solid #e8ecf2", borderRadius: 11 }}><table style={{ width: "100%", minWidth: 620, borderCollapse: "collapse", textAlign: "left" }}><thead><tr style={{ background: "#f5f7fb" }}>{["Employee", "Email", "Department", "Update"].map(label => <th key={label} style={{ padding: 10, fontSize: 10, color: "#64748b", textTransform: "uppercase" }}>{label}</th>)}</tr></thead><tbody>{employees.map(user => <tr key={user.id} style={{ borderTop: "1px solid #e8ecf2" }}><td style={{ padding: 9, fontSize: 12, fontWeight: 700 }}>{user.name || "—"}</td><td style={{ padding: 9, fontSize: 12 }}>{user.email}</td><td style={{ padding: 9 }}><input aria-label={`Department for ${user.name}`} value={departmentByUser[user.id] ?? user.department ?? ""} onChange={event => setDepartmentByUser(current => ({ ...current, [user.id]: event.target.value }))} maxLength={100} style={workspaceInput} /></td><td style={{ padding: 9 }}><button type="button" disabled={savingUser === user.id || (departmentByUser[user.id] ?? user.department ?? "") === (user.department ?? "")} onClick={() => save(user)} style={{ ...workspaceInput, width: "auto", cursor: "pointer" }}>{savingUser === user.id ? "Saving…" : "Save"}</button></td></tr>)}</tbody></table></div>}
  </div>;
}

const workspaceLabel = { display: "grid", gap: 5, fontSize: 11, fontWeight: 700, color: "#1E3448" };
const workspaceInput = { width: "100%", boxSizing: "border-box", minHeight: 38, padding: "8px 10px", border: "1px solid #E5EAF0", borderRadius: 8, background: "white", color: "#0D1F2D", fontSize: 12 };
const smallAction = { padding: "6px 9px", border: "1px solid #E5EAF0", borderRadius: 7, background: "white", color: "#1E3448", fontSize: 11, fontWeight: 700, cursor: "pointer" };

function ViewModal({ company: c, onClose, onLogoUpdated, onCompanyUpdated }) {
  const { selectCompany, refreshCompanies } = useGlobalAdminCompany();
  const [tab, setTab] = useState("overview");
  const [employees, setEmployees] = useState([]);
  const [platformUsers, setPlatformUsers] = useState([]);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState("");
  const [workspaceData, setWorkspaceData] = useState(null);
  const [workspaceNotice, setWorkspaceNotice] = useState("");
  const sections = [
    { title: "Basic Info",   icon: Building2,  color: "#ff6b35", rows: [["Legal Name", c.legalName], ["Industry", c.industry], ["Org Type", c.organizationType]] },
    { title: "Admin",        icon: UserPlus,   color: "#6366f1", rows: [["Name", c.admin], ["Email", c.adminEmail], ["Mobile", c.mobileNumber]] },
    { title: "Subscription & Onboarding", icon: CreditCard, color: "#0ea5e9", rows: [["Plan", c.plan], ["Billing", c.billingCycle], ["Start Date", c.startDate], ["Expiry Date", c.expiryDate || "Not set"], ["Onboarding", c.onboardingStatus || "REGISTERED"], ["Welcome Email", c.welcomeEmailStatus || "NOT_SENT"], ["Invitation Email", c.invitationEmailStatus || "NOT_SENT"]] },
    { title: "Contact",      icon: Building2,  color: "#10b981", rows: [["Phone", c.phoneNumber], ["Website", c.website || "N/A"], ["City/State", [c.city, c.state].filter(Boolean).join(", ")], ["Country", c.country]] },
  ];

  useEffect(() => {
    if (tab === "overview" || tab === "subscription" || tab === "branding") return undefined;
    let active = true;
    setDetailLoading(true);
    setDetailError("");
    const requests = {
      employees: () => api.get(`/api/global-admin/companies/${c.id}/employees`),
      admins: () => api.get("/api/global-admin/users", { params: { companyId: c.id } }),
      security: () => api.get("/api/global-admin/users", { params: { companyId: c.id } }),
      departments: () => api.get(`/api/global-admin/companies/${c.id}/employees`),
      hierarchy: () => api.get("/api/hierarchy/root", { headers: { "X-Tenant-Code": c.tenantCode } }),
      salary: () => api.get(`/api/salary-slip-settings/${encodeURIComponent(c.tenantCode)}`),
      support: () => api.get("/api/global-admin/tickets", { params: { companyId: c.id } }),
      activity: () => api.get("/api/global-admin/activity", { params: { companyId: c.id, limit: 100 } }),
      entitlements: () => c.plan ? api.get(`/api/global-admin/plans/${encodeURIComponent(c.plan)}/features`) : Promise.resolve({ data: { data: [] } }),
    };
    if (!requests[tab]) return undefined;
    const request = requests[tab]();
    request.then(response => {
      if (!active) return;
      const rows = Array.isArray(response.data?.data) ? response.data.data : [];
      if (tab === "employees" || tab === "departments") setEmployees(rows);
      if (tab === "admins" || tab === "security") setPlatformUsers(rows.filter(user => Number(user.companyId) === Number(c.id) && ["ADMIN", "COMPANY_ADMIN", "SUPER_ADMIN"].includes((user.role || "").toUpperCase())));
      if (!["employees", "admins", "departments", "security"].includes(tab)) setWorkspaceData(response.data?.data ?? response.data);
    }).catch(error => {
      if (active) setDetailError(error.response?.data?.message || "Company details could not be loaded.");
    }).finally(() => { if (active) setDetailLoading(false); });
    return () => { active = false; };
  }, [c.id, c.plan, c.tenantCode, tab]);

  useEffect(() => { selectCompany(c.id); }, [c.id, selectCompany]);

  const mutateHierarchy = async (method, path, body) => {
    setDetailLoading(true); setDetailError(""); setWorkspaceNotice("");
    try {
      const config = { headers: { "X-Tenant-Code": c.tenantCode } };
      if (method === "delete") await api.delete(path, config);
      else await api[method](path, body, config);
      const response = await api.get("/api/hierarchy/root", { headers: { "X-Tenant-Code": c.tenantCode } });
      setWorkspaceData(response.data?.data ?? null);
      setWorkspaceNotice("Company hierarchy saved.");
    } catch (error) { setDetailError(error.response?.data?.message || "The hierarchy change could not be saved."); }
    finally { setDetailLoading(false); }
  };

  const detailTabs = [
    { key: "overview", label: "Overview" },
    { key: "employees", label: `Employees (${c.employees ?? 0})` },
    { key: "admins", label: "Company Administrators" },
    { key: "departments", label: "Departments" },
    { key: "hierarchy", label: "Hierarchy" },
    { key: "subscription", label: "Subscription" },
    { key: "entitlements", label: "Plans & Features" },
    { key: "salary", label: "Salary Slip" },
    { key: "support", label: "Support" },
    { key: "activity", label: "Activity" },
    { key: "configuration", label: "Company Configuration" },
    { key: "branding", label: "Branding" },
    { key: "locations", label: "Office Locations" },
    { key: "security", label: "Security & Access" },
  ];

  return (
    <ModalShell title={c.displayName || "Company"} onClose={onClose}>
      <div style={{ display: "flex", gap: 4, overflowX: "auto", padding: "0 24px", borderBottom: "1px solid #e8ecf2" }}>
        {detailTabs.map(item => <button key={item.key} type="button" onClick={() => setTab(item.key)} style={{ padding: "12px 10px", border: 0, borderBottom: tab === item.key ? "2px solid #ff6b35" : "2px solid transparent", background: "transparent", color: tab === item.key ? "#0d1f2d" : "#64748b", fontSize: 12, fontWeight: 700, whiteSpace: "nowrap", cursor: "pointer" }}>{item.label}</button>)}
      </div>
      <div style={{ padding: 24 }}>
        {tab === "overview" ? <>

        {/* ── Cloudinary Logo Upload ── */}
        <div style={{ marginBottom: 20, padding: "16px 18px", background: "#f8fafc", borderRadius: 12, border: "1px solid #e2e8f0" }}>
          <LogoUpload companyId={c.id} currentLogoUrl={c.logoUrl} onLogoUpdated={onLogoUpdated} />
        </div>

        {/* Employee usage bar */}
        <div style={{ background: "#f8fafc", borderRadius: 12, padding: "14px 18px", marginBottom: 20, display: "flex", alignItems: "center", gap: 16 }}>
          <Users size={18} color="#8B5Cf6" style={{ flexShrink: 0 }} />
          <div style={{ flex: 1 }}>
            <div style={{ display: "flex", justifyContent: "space-between", marginBottom: 6 }}>
              <span style={{ fontSize: 12, fontWeight: 600, color: "#475569" }}>Employee Usage</span>
              <span style={{ fontSize: 12, fontWeight: 700, color: "#1e293b" }}>{c.employees} / {c.employeeLimit}</span>
            </div>
            <div style={{ height: 6, borderRadius: 6, background: "#e2e8f0" }}>
              <div style={{ height: "100%", borderRadius: 6, background: "#8b5cf6", width: `${Math.min((c.employees / c.employeeLimit) * 100, 100)}%` }} />
            </div>
          </div>
        </div>

        {/* Detail sections */}
        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 14 }}>
          {sections.filter(section => section.title !== "Subscription & Onboarding").map(({ title, icon: Icon, color, rows }) => (
            <div key={title} style={{ background: "#f8fafc", borderRadius: 12, padding: "14px 16px" }}>
              <div style={{ display: "flex", alignItems: "center", gap: 7, marginBottom: 10 }}>
                <Icon size={15} color={color} />
                <span style={{ fontSize: 12, fontWeight: 700, color: "#334155" }}>{title}</span>
              </div>
              {rows.map(([k, v]) => (
                <div key={k} style={{ marginBottom: 8 }}>
                  <p style={{ fontSize: 10, color: "#94a3b8", margin: 0, textTransform: "uppercase", letterSpacing: "0.06em" }}>{k}</p>
                  <p style={{ fontSize: 13, fontWeight: 600, color: "#1e293b", margin: "2px 0 0" }}>{v || "—"}</p>
                </div>
              ))}
            </div>
          ))}
        </div>
        </> : Tab === "Subscription" ? <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(190px,1fr))", gap: 12 }}>{[["Plan", c.plan], ["Subscription", c.subscriptionStatus], ["Start Date", c.startDate], ["Expiry Date", c.expiryDate], ["Renewal", c.renewalStatus], ["Billing Cycle", c.billingCycle], ["Employee Limit", c.employeeLimit], ["Current Employees", c.employees]].map(([label, value]) => <div key={label} style={{ padding: 14, border: "1px solid #e8ecf2", borderRadius: 11, background: "#f8fafc" }}><small style={{ display: "block", color: "#64748b", fontSize: 10, textTransform: "uppercase", fontWeight: 800 }}>{label}</small><b style={{ display: "block", marginTop: 6, color: "#0d1f2d", fontSize: 14 }}>{value ?? "Not Configured"}</b></div>)}<div style={{ gridColumn: "1 / -1" }}><SubscriptionWorkspace company={c} onUpdated={onCompanyUpdated} /></div></div> : Tab === "Branding" ? <div style={{ display: "grid", gap: 16 }}><LogoUpload companyId={c.id} currentLogoUrl={c.logoUrl} onLogoUpdated={onLogoUpdated}/><div style={{ padding: 14, border: "1px solid #e8ecf2", borderRadius: 11 }}><b>{c.displayName || c.legalName}</b><p style={{ margin: "5px 0 0", color: "#64748b", fontSize: 12 }}>{c.legalName}</p></div></div> : Tab === "Configuration" ? <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(250px,1fr))", gap: 12 }}>{sections.map(section => <section key={section.title} style={{ padding: 14, border: "1px solid #e8ecf2", borderRadius: 11, background: "#f8fafc" }}><h3 style={{ margin: "0 0 10px", fontSize: 13 }}>{section.title}</h3>{section.rows.map(([label, value]) => <div key={label} style={{ padding: "6px 0", borderTop: "1px solid #e8ecf2" }}><small style={{ color: "#64748b", fontSize: 10, textTransform: "uppercase" }}>{label}</small><b style={{ display: "block", marginTop: 2, fontSize: 12 }}>{value || "Not Configured"}</b></div>)}</section>)}</div> : <>
          {detailError && <div role="alert" style={{ marginBottom: 12, padding: 11, borderRadius: 9, background: "#fef2f2", color: "#b91c1c", fontSize: 12 }}>{detailError}</div>}
          {detailLoading ? <div style={{ padding: 35, textAlign: "center", color: "#64748b", fontSize: 13 }}><Loader2 size={16} style={{ verticalAlign: "-3px", marginRight: 7 }} />Loading Company Records…</div> : (() => {
            if (tab === "locations") return <GlobalCompanyLocations company={c} />;
            if (tab === "entitlements") {
              const rows = Array.isArray(workspaceData) ? workspaceData : [];
              return <div><p style={{ color: "#64748b", fontSize: 12 }}>Effective feature configuration for {c.plan || "The Unassigned Plan"}. Backend entitlements remain authoritative.</p>{rows.length ? <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fill,minmax(220px,1fr))", gap: 9 }}>{rows.map(feature => <div key={feature.key} style={{ padding: 11, border: "1px solid #e8ecf2", borderRadius: 10 }}><b style={{ fontSize: 12 }}>{feature.name}</b><span style={{ float: "right", color: feature.enabled ? "#047857" : "#64748b", fontSize: 10, fontWeight: 800 }}>{feature.enabled ? "ENABLED" : "DISABLED"}</span><p style={{ margin: "5px 0 0", color: "#64748b", fontSize: 11 }}>{feature.description}</p></div>)}</div> : <p>No Active Plan Entitlements Are Available.</p>}</div>;
            }
            if (tab === "hierarchy") {
              const addChild = parentId => {
                const name = window.prompt("Position Or Employee Name"); if (!name?.trim()) return;
                const role = window.prompt("Role", "Employee") || "Employee";
                const designation = window.prompt("Designation", role) || role;
                mutateHierarchy("post", `/api/hierarchy/${parentId}/children`, { name: name.trim(), role, designation });
              };
              const renderNode = node => Node && <li key={node.id} style={{ margin: "8px 0", listStyle: "none" }}><div style={{ display: "flex", alignItems: "center", gap: 8, flexWrap: "wrap", padding: "9px 12px", border: "1px solid #e8ecf2", borderRadius: 9, background: "#fff" }}><span style={{ flex: 1 }}><b>{node.name || "Unnamed Node"}</b><span style={{ marginLeft: 8, color: "#64748b", fontSize: 11 }}>{node.designation || node.role || ""}</span></span><button type="button" onClick={() => addChild(node.id)} style={smallAction}>Add Report</button><button type="button" onClick={() => { const name = window.prompt("Name", node.name || ""); if (name == null) return; const designation = window.prompt("Designation", node.designation || ""); if (designation == null) return; mutateHierarchy("put", `/api/hierarchy/${node.id}`, { name: name.trim(), designation, photo: node.photo || "" }); }} style={smallAction}>Edit</button><button type="button" onClick={() => window.confirm(`Delete ${node.name} and its descendants?`) && mutateHierarchy("delete", `/api/hierarchy/${node.id}`)} style={{ ...smallAction, color: "#b91c1c" }}>Delete</button></div>{node.children?.length > 0 && <ul style={{ margin: "0 0 0 14px", paddingLeft: 14, borderLeft: "1px solid #cbd5e1" }}>{node.children.map(renderNode)}</ul>}</li>;
              return <div>{workspaceNotice && <p role="status" style={{ color: "#047857", fontSize: 12 }}>{workspaceNotice}</p>}{workspaceData ? <ul style={{ margin: 0, padding: 0 }}>{renderNode(workspaceData)}</ul> : <div style={{ display: "flex", alignItems: "center", gap: 12, color: "#64748b", fontSize: 13 }}>No Hierarchy Has Been Configured For This Company.<button type="button" onClick={() => { const name = window.prompt("Root Position Or Employee Name"); if (name?.trim()) mutateHierarchy("post", "/api/hierarchy/root", { name: name.trim(), role: "CEO", designation: "Chief Executive Officer" }); }} style={smallAction}>Create Root</button></div>}</div>;
            }
            if (tab === "salary") {
              const rows = workspaceData && typeof workspaceData === "object" ? Object.entries(workspaceData).filter(([key]) => key.startsWith("show") || ["Sliptitle", "Footernote"].includes(key)) : [];
              return rows.length ? <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fill,minmax(220px,1fr))", gap: 9 }}>{rows.map(([key, value]) => <div key={key} style={{ padding: 11, border: "1px solid #e8ecf2", borderRadius: 9 }}><small style={{ color: "#64748b" }}>{key}</small><b style={{ display: "block", marginTop: 3 }}>{typeof value === "boolean" ? (value ? "Enabled" : "Hidden") : String(value || "Not Set")}</b></div>)}</div> : <p style={{ color: "#64748b", fontSize: 13 }}>No Tenant Salary Slip Configuration Is Saved.</p>;
            }
            if (tab === "support" || tab === "activity") {
              const rows = Array.isArray(workspaceData) ? workspaceData : [];
              return rows.length ? <div style={{ display: "grid", gap: 8 }}>{rows.map((row, index) => <article key={row.id || index} style={{ padding: 12, border: "1px solid #e8ecf2", borderRadius: 9 }}><b style={{ fontSize: 12 }}>{tab === "support" ? row.subject || row.title || `Ticket ${row.id}` : row.message || row.eventType || "Activity"}</b><div style={{ marginTop: 4, color: "#64748b", fontSize: 11 }}>{row.status || row.severity || ""} · {row.createdAt ? new Date(row.createdAt).toLocaleString() : "Date Unavailable"}</div>{tab === "support" && row.description && <p style={{ margin: "7px 0 0", color: "#475569", fontSize: 12 }}>{row.description}</p>}</article>)}</div> : <p style={{ color: "#64748b", fontSize: 13 }}>No {tab} records were returned for this company.</p>;
            }
            const rows = tab === "employees" || tab === "departments" ? employees : tab === "security" ? platformUsers : platformUsers;
            if (tab === "departments") {
              return <DepartmentsWorkspace company={c} employees={rows} onSaved={async () => {
                const response = await api.get(`/api/global-admin/companies/${c.id}/employees`);
                setEmployees(Array.isArray(response.data?.data) ? response.data.data : []);
              }} />;
              const departments = [...new Set(rows.map(user => user.department).filter(Boolean))].sort();
              return departments.length ? <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fill,minmax(180px,1fr))", gap: 9 }}>{departments.map(department => <div key={department} style={{ padding: 14, border: "1px solid #e8ecf2", borderRadius: 10 }}><b>{department}</b><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 11 }}>{rows.filter(user => user.department === department).length} employees</p></div>)}</div> : <p style={{ color: "#64748b", fontSize: 13 }}>No Department Values Are Recorded On This Company's Employee Accounts.</p>;
            }
            return rows.length ? <div style={{ overflowX: "auto", border: "1px solid #e8ecf2", borderRadius: 11 }}><table style={{ width: "100%", minWidth: 590, borderCollapse: "collapse", textAlign: "left" }}><thead><tr style={{ background: "#f5f7fb" }}>{["Name", "Email", "Department", "Role / Position", "Status"].map(label => <th key={label} style={{ padding: "10px 12px", color: "#64748b", fontSize: 10, textTransform: "uppercase", letterSpacing: ".05em" }}>{label}</th>)}</tr></thead><tbody>{rows.map(user => <tr key={user.id} style={{ borderTop: "1px solid #e8ecf2" }}><td style={{ padding: "10px 12px", fontSize: 12, fontWeight: 700 }}>{user.name || "—"}</td><td style={{ padding: "10px 12px", fontSize: 12 }}>{user.email || "—"}</td><td style={{ padding: "10px 12px", fontSize: 12 }}>{user.department || "—"}</td><td style={{ padding: "10px 12px", fontSize: 12 }}>{tab === "employees" ? user.position || "Employee" : (user.role || "Administrator").replaceAll("_", " ")}</td><td style={{ padding: "10px 12px", fontSize: 11 }}>{user.status || "—"}</td></tr>)}</tbody></table></div> : <div style={{ padding: 30, textAlign: "center", color: "#64748b", fontSize: 13 }}>{tab === "employees" ? "No Employee Records Are Associated With This Company." : "No Company Administrator Accounts Were Found."}</div>;
          })()}
        </>}

        <div style={{ display: "flex", justifyContent: "flex-end", marginTop: 20 }}>
          <button onClick={onClose} style={{ ...S.btn("#0f172a"), padding: "9px 20px" }}>Close</button>
        </div>
      </div>
    </ModalShell>
  );
}

/* ─── Edit Modal ─────────────────────────────────────────────────────────── */
function GlobalCompanyLocations({ company }) {
  const empty = { officeName: "", address: "", latitude: "", longitude: "", geofenceEnabled: true, geofenceRadiusMeters: 100, geofenceRadiusOverride: true, active: true };
  const [locations, setLocations] = useState([]);
  const [form, setForm] = useState(empty);
  const [geofence, setGeofence] = useState({ enabled: false, defaultRadiusMeters: 100 });
  const [workModes, setWorkModes] = useState({ wfhEnabled: false, hybridEnabled: false });
  const [editingId, setEditingId] = useState(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const load = async () => {
    const [officeResponse, policyResponse, workModesResponse] = await Promise.all([
      api.get(`/api/global-admin/companies/${company.id}/offices`),
      api.get(`/api/global-admin/companies/${company.id}/geofence`),
      api.get(`/api/global-admin/companies/${company.id}/work-modes`),
    ]);
    setLocations(officeResponse.data?.data || []);
    setGeofence(policyResponse.data?.data || { enabled: false, defaultRadiusMeters: 100 });
    setWorkModes(workModesResponse.data?.data || { wfhEnabled: false, hybridEnabled: false });
  };
  useEffect(() => { load().catch(error => setNotice(error.response?.data?.message || "Could Not Load Office Locations.")); }, [company.id]);
  const update = (key, value) => setForm(current => ({ ...current, [key]: value }));
  const edit = row => { setEditingId(row.id); setForm({ officeName: row.officeName, address: row.address, latitude: row.latitude, longitude: row.longitude, geofenceEnabled: row.geofenceEnabled !== false, geofenceRadiusMeters: row.geofenceRadiusMeters, geofenceRadiusOverride: !!row.geofenceRadiusOverride, active: !!row.active }); };
  const save = async event => {
    event.preventDefault();
    const hasLatitude = form.latitude !== "" && form.latitude != null;
    const hasLongitude = form.longitude !== "" && form.longitude != null;
    if (hasLatitude !== hasLongitude) { setNotice("Enter Both Office Latitude And Longitude, Or Leave Both Blank."); return; }
    const latitude = hasLatitude ? Number(form.latitude) : null, longitude = hasLongitude ? Number(form.longitude) : null, radius = Number(form.geofenceRadiusMeters);
    if (hasLatitude && (!Number.isFinite(latitude) || latitude < -90 || latitude > 90 || !Number.isFinite(longitude) || longitude < -180 || longitude > 180)) { setNotice("Latitude Must Be From -90 To 90 And Longitude From -180 To 180."); return; }
    if (form.geofenceRadiusOverride && (!Number.isFinite(radius) || radius <= 0)) { setNotice("Radius Must Be A Positive Number Of Metres."); return; }
    setBusy(true); setNotice("");
    try {
      const payload = { ...form, latitude, longitude, geofenceEnabled: hasLatitude && hasLongitude && form.geofenceEnabled, geofenceRadiusMeters: radius };
      const url = `/api/global-admin/companies/${company.id}/offices${editingId ? `/${editingId}` : ""}`;
      await (editingId ? api.put(url, payload) : api.post(url, payload));
      setForm(empty); setEditingId(null); await load(); setNotice("Office Location Saved.");
    } catch (error) { setNotice(error.response?.data?.message || "Could Not Save The Office Location."); }
    finally { setBusy(false); }
  };
  const remove = async row => {
    if (!window.confirm(`Remove ${row.officeName}?`)) return;
    setBusy(true); setNotice("");
    try { await api.delete(`/api/global-admin/companies/${company.id}/offices/${row.id}`); await load(); setNotice("Office Location Removed."); }
    catch (error) { setNotice(error.response?.data?.message || "Could Not Remove The Office Location."); }
    finally { setBusy(false); }
  };
  const saveGeofence = async event => {
    event.preventDefault();
    setBusy(true); setNotice("");
    try {
      await api.put(`/api/global-admin/companies/${company.id}/geofence`, geofence);
      setNotice("Company Geo-Fencing Policy Saved.");
    } catch (error) { setNotice(error.response?.data?.message || "Could Not Save The Company Geo-Fencing Policy."); }
    finally { setBusy(false); }
  };
  const saveWorkModes = async event => {
    event.preventDefault();
    setBusy(true); setNotice("");
    try {
      const response = await api.put(`/api/global-admin/companies/${company.id}/work-modes`, workModes);
      setWorkModes(response.data?.data || workModes);
      setNotice("Company WFH And Hybrid Policies Saved.");
    } catch (error) { setNotice(error.response?.data?.message || "Could Not Save Company Work Mode Policies."); }
    finally { setBusy(false); }
  };
  const current = () => {
    if (!navigator.geolocation) { setNotice("This Browser Does Not Provide Location Services."); return; }
    navigator.geolocation.getCurrentPosition(({ coords }) => setForm(value => ({ ...value, latitude: coords.latitude.toFixed(7), longitude: coords.longitude.toFixed(7) })), error => setNotice(error.code === error.PERMISSION_DENIED ? "Location Permission Was Denied." : "Current Location Is Unavailable."), { enableHighAccuracy: true, timeout: 12000 });
  };
  return <div style={{ display: "grid", gap: 14 }}>
    {notice && <div role="status" style={{ padding: 10, borderRadius: 8, background: "#eff6ff", color: "#1d4ed8", fontSize: 12 }}>{notice}</div>}
    <form onSubmit={saveGeofence} style={{ display: "flex", alignItems: "end", gap: 12, flexWrap: "wrap", padding: 14, border: "1px solid #e8ecf2", borderRadius: 11 }}>
      <label style={{ display: "flex", alignItems: "center", gap: 7, fontSize: 12, fontWeight: 700 }}><input type="checkbox" checked={!!geofence.enabled} onChange={event => setGeofence(value => ({ ...value, enabled: event.target.checked }))} />Require Office Geo-Fencing On Wfo Days</label>
      <label style={S.label}>Default Radius (Metres)<input style={S.input} type="number" min="1" value={geofence.defaultRadiusMeters} onChange={event => setGeofence(value => ({ ...value, defaultRadiusMeters: Number(event.target.value) }))} /></label>
      <button type="submit" disabled={busy} style={S.btn("#0d1f2d")}>Save Company Policy</button>
    </form>
    <form onSubmit={saveWorkModes} style={{ display: "flex", alignItems: "center", gap: 14, flexWrap: "wrap", padding: 14, border: "1px solid #e8ecf2", borderRadius: 11 }}>
      <div style={{ flex: "1 1 100%" }}><b style={{ fontSize: 13 }}>Work Mode Availability</b><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 11 }}>These switches apply only to {company.legalName || company.name || "This Company"}. Turning a mode off prevents new assignments and employee requests; existing attendance assignments remain usable.</p></div>
      <label style={{ display: "flex", alignItems: "center", gap: 7, fontSize: 12, fontWeight: 700 }}><input type="checkbox" checked={!!workModes.wfhEnabled} onChange={event => setWorkModes(value => ({ ...value, wfhEnabled: event.target.checked }))} />Enable WFH</label>
      <label style={{ display: "flex", alignItems: "center", gap: 7, fontSize: 12, fontWeight: 700 }}><input type="checkbox" checked={!!workModes.hybridEnabled} onChange={event => setWorkModes(value => ({ ...value, hybridEnabled: event.target.checked }))} />Enable Hybrid</label>
      <button type="submit" disabled={busy} style={S.btn("#0d1f2d")}>Save Work Modes</button>
    </form>
    {locations.length ? locations.map(row => <article key={row.id} style={{ padding: 13, border: "1px solid #e8ecf2", borderRadius: 10, background: "#f8fafc" }}><div style={{ display: "flex", justifyContent: "space-between", gap: 12, alignItems: "start" }}><div><b>{row.officeName}</b><p style={{ margin: "4px 0", color: "#475569", fontSize: 12 }}>{row.address}</p><small style={{ color: "#64748b" }}>Lat {row.latitude} · Long {row.longitude} · {row.geofenceEnabled ? `${row.geofenceRadiusMeters} m${row.geofenceRadiusOverride ? " Office Radius" : " Radius Value"}` : "Geo-Fencing Disabled"} · {row.active ? "Active" : "Inactive"}</small></div><div style={{ display: "flex", gap: 6 }}><button type="button" disabled={busy} onClick={() => edit(row)} style={S.btn("#0d1f2d")}>Edit</button><button type="button" disabled={busy} onClick={() => remove(row)} style={S.btn("#b91c1c")}>Remove</button></div></div></article>) : <p style={{ color: "#64748b", fontSize: 13 }}>No Office Locations Configured For This Company.</p>}
    <form onSubmit={save} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 10, padding: 14, border: "1px solid #e8ecf2", borderRadius: 11 }}>
      <div style={{ gridColumn: "1 / -1" }}><b>{editingId ? "Edit Office Location" : "Add Office Location"}</b></div>
      {[ ["Office Name", "Officename", "text"], ["Address", "address", "text"], ["Latitude", "latitude", "number"], ["Longitude", "longitude", "number"], ["Radius (Metres)", "Geofenceradiusmeters", "number"] ].map(([label, key, type]) => <label key={key} style={S.label}>{label}<input style={S.input} required={key !== "latitude" && key !== "longitude"} type={type} step={type === "number" ? "any" : undefined} value={form[key]} onChange={event => update(key, event.target.value)} /></label>)}
      <label style={{ display: "flex", gap: 7, alignItems: "center", fontSize: 12 }}><input type="checkbox" checked={!!form.geofenceEnabled} onChange={event => update("geofenceEnabled", event.target.checked)} />Geo-Fencing Enabled</label>
      <label style={{ display: "flex", gap: 7, alignItems: "center", fontSize: 12 }}><input type="checkbox" checked={!!form.geofenceRadiusOverride} onChange={event => update("geofenceRadiusOverride", event.target.checked)} />Use Office Radius Override</label>
      <label style={{ display: "flex", gap: 7, alignItems: "center", fontSize: 12 }}><input type="checkbox" checked={!!form.active} onChange={event => update("active", event.target.checked)} />Active</label>
      <div style={{ display: "flex", gap: 7, alignItems: "end", flexWrap: "wrap" }}><button type="button" disabled={busy} onClick={current} style={S.btn("#475569")}>Get Current Location</button><button type="submit" disabled={busy} style={S.btn("#0d1f2d")}>{editingId ? "Save Location" : "Add Location"}</button>{editingId && <button type="button" onClick={() => { setEditingId(null); setForm(empty); }} style={S.btn("#e2e8f0", "#334155")}>Cancel</button>}</div>
    </form>
  </div>;
}

function EditModal({ company, onClose, onSubmit, loading, onLogoUpdated }) {
  const [form, setForm] = useState({
    legalName:     company.legalName     || "",
    displayName:   company.displayName   || "",
    admin:         company.admin         || "",
    adminEmail:    company.adminEmail    || "",
    plan:          company.plan          || "Basic",
    employeeLimit: company.employeeLimit || 50,
    billingCycle:  company.billingCycle  || "monthly",
    status:        company.status        || "active",
    industry:      company.industry      || "",
    city:          company.city          || "",
    state:         company.state         || "",
    country:       company.country       || "",
    pincode:       company.pincode       || "",
    phoneNumber:   company.phoneNumber   || "",
    website:       company.website       || "",
    address:       company.address       || "",
    officialEmail: company.officialEmail || "",
  });

  const fields = [
    ["Legal Name",     "legalName",     "text"],
    ["Display Name",   "displayName",   "text"],
    ["Admin Name",     "admin",         "text"],
    ["Admin Email",    "adminEmail",    "email"],
    ["Official Email", "officialEmail", "email"],
    ["Industry",       "industry",      "text"],
    ["Address",        "address",       "text"],
    ["City",           "city",          "text"],
    ["State",          "state",         "text"],
    ["Country",        "country",       "text"],
    ["Pincode",        "pincode",       "text"],
    ["Phone",          "phoneNumber",   "text"],
    ["Website",        "website",       "text"],
  ];

  return (
    <ModalShell title="Edit Company" onClose={onClose}
      accentBg="linear-gradient(135deg, #0ea5e9, #0284c7)">
      <div style={{ padding: "24px 28px" }}>

        {/* ── Cloudinary Logo Upload ── */}
        <div style={{ marginBottom: 24, padding: "16px 18px", background: "#f8fafc", borderRadius: 12, border: "1px solid #e2e8f0" }}>
          <LogoUpload companyId={company.id} currentLogoUrl={company.logoUrl} onLogoUpdated={onLogoUpdated} />
        </div>

        <form onSubmit={e => { e.preventDefault(); onSubmit(form); }}>
          <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 16 }}>
            {fields.map(([label, key, type]) => (
              <Field key={key} label={label}>
                <input type={type} style={S.input} value={form[key]}
                  onChange={e => setForm(p => ({ ...p, [key]: e.target.value }))} />
              </Field>
            ))}
            <Field label="Plan">
              <select style={S.input} value={form.plan} onChange={e => setForm(p => ({ ...p, plan: e.target.value }))}>
                {["Basic","Professional","Enterprise"].map(o => <option key={o} value={o}>{o}</option>)}
              </select>
            </Field>
            <Field label="Employee Limit">
              <input type="number" style={S.input} value={form.employeeLimit}
                onChange={e => setForm(p => ({ ...p, employeeLimit: parseInt(e.target.value) }))} />
            </Field>
            <Field label="Billing Cycle">
              <select style={S.input} value={form.billingCycle} onChange={e => setForm(p => ({ ...p, billingCycle: e.target.value }))}>
                {["monthly","quarterly","yearly"].map(o => <option key={o} value={o}>{o.charAt(0).toUpperCase() + o.slice(1)}</option>)}
              </select>
            </Field>
            <Field label="Status">
              <select style={S.input} value={form.status} onChange={e => setForm(p => ({ ...p, status: e.target.value }))}>
                <option value="active">Active</option>
                <option value="suspended">Suspended</option>
              </select>
            </Field>
          </div>

          <div style={{ display: "flex", justifyContent: "flex-end", gap: 8, marginTop: 24, paddingTop: 20, borderTop: "1px solid #f1f5f9" }}>
            <button type="button" onClick={onClose} disabled={loading} style={S.btn("#f1f5f9", "#475569")}>Cancel</button>
            <button type="submit" disabled={loading}
              style={{ ...S.btn("#0ea5e9"), boxShadow: "0 4px 12px rgba(14,165,233,0.3)", opacity: loading ? 0.7 : 1 }}>
              {loading && <Loader2 size={13} style={{ animation: "spin 1s linear infinite" }} />}
              Save Changes
            </button>
          </div>
        </form>
      </div>
    </ModalShell>
  );
}
