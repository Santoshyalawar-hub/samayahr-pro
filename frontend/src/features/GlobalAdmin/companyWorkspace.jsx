import React, { createContext, useContext, useEffect, useMemo, useState } from "react";
import { Building2, CheckCircle2, ChevronLeft, ChevronRight, Search } from "lucide-react";
import api from "@/lib/apiClient";

const CompanyContext = createContext(null);
const STORAGE_KEY = "samayahr.global-admin.selected-company";

export function GlobalAdminCompanyProvider({ children }) {
  const [companies, setCompanies] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [selectedId, setSelectedId] = useState(() => {
    try { return localStorage.getItem(STORAGE_KEY) || ""; } catch { return ""; }
  });

  useEffect(() => {
    let active = true;
    api.get("/api/global-admin/companies")
      .then(({ data }) => {
        if (!active) return;
        const rows = Array.isArray(data?.data) ? data.data : [];
        setCompanies(rows);
        setSelectedId(current => rows.some(company => String(company.id) === current) ? current : "");
      })
      .catch(error => { if (active) setError(error?.response?.data?.message || "Company Portfolio Could Not Be Loaded."); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  const selectCompany = id => {
    const next = id ? String(id) : "";
    setSelectedId(next);
    try { if (next) localStorage.setItem(STORAGE_KEY, next); else localStorage.removeItem(STORAGE_KEY); } catch { /* storage is optional */ }
  };
  const selectedCompany = useMemo(() => companies.find(company => String(company.id) === selectedId) || null, [companies, selectedId]);
  const value = useMemo(() => ({ companies, loading, error, selectedCompany, selectedId, selectCompany, refreshCompanies: () => {
    setLoading(true); setError("");
    return api.get("/api/global-admin/companies").then(({ data }) => setCompanies(Array.isArray(data?.data) ? data.data : []))
      .catch(error => setError(error?.response?.data?.message || "Company Portfolio Could Not Be Loaded."))
      .finally(() => setLoading(false));
  } }), [companies, error, loading, selectedCompany, selectedId]);
  return <CompanyContext.Provider value={value}>{children}</CompanyContext.Provider>;
}

export function useGlobalAdminCompany() {
  const value = useContext(CompanyContext);
  if (!value) throw new Error("useGlobalAdminCompany must be used inside GlobalAdminCompanyProvider");
  return value;
}

function CompanyMark({ company }) {
  const [failed, setFailed] = useState(false);
  const name = company.displayName || company.legalName || "Company";
  if (company.logoUrl && !failed) return <img src={company.logoUrl} alt="" onError={() => setFailed(true)} style={{ width: 40, height: 40, objectFit: "contain", borderRadius: 10, border: "1px solid #e8ecf2", background: "white" }} />;
  return <span aria-hidden="true" style={{ width: 40, height: 40, display: "grid", placeItems: "center", borderRadius: 10, background: "#fff1eb", color: "#c84b20", fontSize: 13, fontWeight: 800 }}>{name.trim().split(/\s+/).slice(0, 2).map(part => part[0]).join("").toUpperCase()}</span>;
}

export function CompanyCardSelector({ title = "Company scope", description = "Select one company to focus this workspace.", allowPlatform = true }) {
  const { companies, loading, error, selectedId, selectCompany } = useGlobalAdminCompany();
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("ALL");
  const [pageSize, setPageSize] = useState(8);
  const [page, setPage] = useState(1);
  const filtered = useMemo(() => {
    const normalized = query.trim().toLowerCase();
    return companies.filter(company => {
      const matchesQuery = !normalized || [company.displayName, company.legalName, company.tenantCode, company.adminEmail]
        .some(value => String(value || "").toLowerCase().includes(normalized));
      const matchesStatus = status === "ALL" || String(company.status || "").toUpperCase() === status;
      return matchesQuery && matchesStatus;
    });
  }, [companies, query, status]);
  const pageCount = Math.max(1, Math.ceil(filtered.length / pageSize));
  const visible = filtered.slice((Math.min(page, pageCount) - 1) * pageSize, Math.min(page, pageCount) * pageSize);
  useEffect(() => { setPage(1); }, [query, status, pageSize]);
  return <section aria-label={title} style={{ margin: "0 0 18px", padding: 16, border: "1px solid #e8ecf2", borderRadius: 14, background: "#fff" }}>
    <header style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline", gap: 12, marginBottom: 12, flexWrap: "wrap" }}>
      <div><h2 style={{ margin: 0, color: "#0d1f2d", fontSize: 15 }}>{title}</h2><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 12 }}>{description}</p></div>
      <span style={{ color: "#64748b", fontSize: 11 }}>{selectedId ? "Company Selected" : "Platform-Wide"}</span>
    </header>
    {error && <p role="alert" style={{ color: "#b91c1c", fontSize: 12 }}>{error}</p>}
    {!loading && companies.length > 0 && <div style={{ display: "flex", gap: 8, flexWrap: "wrap", marginBottom: 12 }}>
      <label style={{ minWidth: 220, flex: "1 1 260px", position: "relative" }}><Search size={14} style={{ position: "absolute", left: 10, top: 10, color: "#94a3b8" }}/><input aria-label="Search Companies" value={query} onChange={event => setQuery(event.target.value)} placeholder="Search Companies" style={{ width: "100%", minHeight: 34, padding: "7px 10px 7px 30px", border: "1px solid #e8ecf2", borderRadius: 9, fontSize: 12, boxSizing: "border-box" }}/></label>
      <select aria-label="Filter Companies By Status" value={status} onChange={event => setStatus(event.target.value)} style={{ minHeight: 34, padding: "6px 10px", border: "1px solid #e8ecf2", borderRadius: 9, color: "#334155", background: "white", fontSize: 12 }}><option value="ALL">All Statuses</option><option value="ACTIVE">Active</option><option value="SUSPENDED">Suspended</option><option value="INACTIVE">Inactive</option></select>
    </div>}
    {loading ? <p style={{ color: "#64748b", fontSize: 12 }}>Loading Companies…</p> : <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fill,minmax(210px,1fr))", gap: 9 }}>
      {allowPlatform && <button type="button" aria-pressed={!selectedId} onClick={() => selectCompany("")} style={{ minWidth: 0, display: "flex", gap: 10, alignItems: "center", textAlign: "left", padding: 10, borderRadius: 11, border: !selectedId ? "2px solid #ff6b35" : "1px solid #e8ecf2", background: !selectedId ? "#fff8f5" : "#fff", cursor: "pointer" }}><span style={{ width: 40, height: 40, display: "grid", placeItems: "center", background: "#f5f7fb", color: "#0d1f2d", borderRadius: 10 }}><Building2 size={18}/></span><span style={{ minWidth: 0, flex: 1 }}><strong style={{ display: "block", fontSize: 12, color: "#0d1f2d" }}>All Companies</strong><small style={{ color: "#64748b" }}>Platform View</small></span>{!selectedId && <CheckCircle2 size={15} color="#FF6B35"/>}</button>}
      {visible.map(company => { const active = selectedId === String(company.id); return <button type="button" key={company.id} aria-pressed={active} onClick={() => selectCompany(company.id)} style={{ minWidth: 0, display: "flex", gap: 10, alignItems: "center", textAlign: "left", padding: 10, borderRadius: 11, border: active ? "2px solid #ff6b35" : "1px solid #e8ecf2", background: active ? "#fff8f5" : "#fff", cursor: "pointer" }}><CompanyMark company={company}/><span style={{ minWidth: 0, flex: 1 }}><strong style={{ display: "block", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap", fontSize: 12, color: "#0d1f2d" }}>{company.displayName || company.legalName || "Unnamed Company"}</strong><small style={{ display: "block", marginTop: 3, color: "#64748b" }}>Company {company.status || "Status Unavailable"}{company.subscriptionStatus ? ` · Subscription ${company.subscriptionStatus}` : ""}</small><small style={{ display: "block", marginTop: 2, color: "#64748b" }}>{company.plan || "No Plan"}{company.employees != null ? ` · ${company.employees} employees` : ""}</small></span>{active && <CheckCircle2 size={15} color="#FF6B35"/>}</button>; })}
      {!filtered.length && companies.length > 0 && <p style={{ color: "#64748b", fontSize: 12 }}>No Companies Match These Filters.</p>}
      {!companies.length && !error && <p style={{ color: "#64748b", fontSize: 12 }}>No Companies Have Been Registered.</p>}
    </div>}
    {!loading && filtered.length > 0 && <footer style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 10, flexWrap: "wrap", marginTop: 12, paddingTop: 10, borderTop: "1px solid #f1f5f9" }}><span style={{ color: "#64748b", fontSize: 11 }}>Showing {Math.min((page - 1) * pageSize + 1, filtered.length)}–{Math.min(page * pageSize, filtered.length)} of {filtered.length} companies</span><div style={{ display: "flex", alignItems: "center", gap: 6 }}><label htmlFor="company-scope-page-size" style={{ color: "#64748b", fontSize: 11 }}>Per Page</label><select id="company-scope-page-size" value={pageSize} onChange={event => setPageSize(Number(event.target.value))} style={{ minHeight: 29, border: "1px solid #e8ecf2", borderRadius: 7, background: "white", fontSize: 11 }}><option value={4}>4</option><option value={8}>8</option><option value={12}>12</option><option value={24}>24</option></select><button type="button" aria-label="Previous Company Page" disabled={page <= 1} onClick={() => setPage(current => Math.max(1, current - 1))} style={{ ...scopePageButton, opacity: page <= 1 ? .45 : 1 }}><ChevronLeft size={14}/></button><span style={{ minWidth: 38, textAlign: "center", fontSize: 11, color: "#334155" }}>{Math.min(page, pageCount)} / {pageCount}</span><button type="button" aria-label="Next Company Page" disabled={page >= pageCount} onClick={() => setPage(current => Math.min(pageCount, current + 1))} style={{ ...scopePageButton, opacity: page >= pageCount ? .45 : 1 }}><ChevronRight size={14}/></button></div></footer>}
  </section>;
}

const scopePageButton = { width: 29, height: 29, display: "grid", placeItems: "center", border: "1px solid #E8ECF2", borderRadius: 7, color: "#334155", background: "#fff", cursor: "pointer" };
