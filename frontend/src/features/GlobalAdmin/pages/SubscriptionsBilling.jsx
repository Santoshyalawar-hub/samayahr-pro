import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Activity, AlertCircle, Building2, CheckCircle, CreditCard, Download, Loader2, RefreshCw, Search, Users } from "lucide-react";
import api from "@/lib/apiClient";
import { CompanyCardSelector, useGlobalAdminCompany } from "../companyWorkspace.jsx";

const palette = { navy: "#0D1F2D", orange: "#FF6B35", teal: "#00C2A8", border: "#E8ECF2", muted: "#64748B" };
const card = { minWidth: 0, background: "#fff", border: `1px solid ${palette.border}`, borderRadius: 14, boxShadow: "0 1px 3px rgba(13,31,45,.04)" };
const control = { minHeight: 38, padding: "8px 11px", border: `1px solid ${palette.border}`, borderRadius: 9, background: "#fff", color: palette.navy, font: "inherit", fontSize: 13 };
const statusTone = value => ({ ACTIVE: ["#ECFDF5", "#047857"], PAST_DUE: ["#FFF7ED", "#C2410C"], CANCELLED: ["#F1F5F9", "#475569"], EXPIRED: ["#FEF2F2", "#B91C1C"], TRIAL: ["#EFF6FF", "#1D4ED8"] }[(value || "").toUpperCase()] || ["#F1F5F9", "#475569"]);
const statusLabel = value => (value || "UNKNOWN").replaceAll("_", " ").toLowerCase().replace(/\b\w/g, letter => letter.toUpperCase());

function exportCSV(companies) {
  const rows = [["Company", "Plan", "Employees", "Employee limit", "Company status", "Subscription status", "Renewal status", "Billing cycle", "Expiry date"]];
  companies.forEach(company => rows.push([
    company.displayName || "", company.plan || "", company.employees ?? 0,
    company.employeeLimit ?? "", company.status || "", company.subscriptionStatus || "",
    company.renewalStatus || "", company.billingCycle || "", company.expiryDate || "",
  ].map(value => `"${String(value).replaceAll('"', '""')}"`)));
  const blob = new Blob([rows.map(row => row.join(",")).join("\n")], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = `subscriptions-${new Date().toISOString().slice(0, 10)}.csv`;
  anchor.click();
  URL.revokeObjectURL(url);
}

function Metric({ label, value, icon: Icon, tone }) {
  return <article style={{ ...card, padding: "17px 18px", display: "flex", alignItems: "center", gap: 13 }}>
    <span style={{ width: 42, height: 42, flexShrink: 0, display: "grid", placeItems: "center", borderRadius: 12, color: tone, background: `${tone}14` }}><Icon size={19} /></span>
    <div><p style={{ margin: 0, color: palette.muted, fontSize: 11, fontWeight: 700, textTransform: "uppercase", letterSpacing: ".06em" }}>{label}</p><p style={{ margin: "3px 0 0", color: palette.navy, fontSize: 24, fontWeight: 800, fontVariantNumeric: "tabular-nums" }}>{value}</p></div>
  </article>;
}

export default function SubscriptionsBilling() {
  const { selectedCompany } = useGlobalAdminCompany();
  const [companies, setCompanies] = useState([]);
  const [plans, setPlans] = useState([]);
  const [loading, setLoading] = useState(true);
  const [savingId, setSavingId] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [tab, setTab] = useState("overview");
  const [search, setSearch] = useState("");
  const [planFilter, setPlanFilter] = useState("all");
  const [statusFilter, setStatusFilter] = useState("all");
  const [page, setPage] = useState(0);
  const [extensionCompany, setExtensionCompany] = useState(null);
  const [extensionDays, setExtensionDays] = useState("30");
  const [extensionTrial, setExtensionTrial] = useState(false);
  const pageSize = 12;

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [companiesResponse, plansResponse] = await Promise.all([
        api.get("/api/global-admin/companies"),
        api.get("/api/global-admin/plans"),
      ]);
      setCompanies(Array.isArray(companiesResponse.data?.data) ? companiesResponse.data.data : []);
      setPlans(Array.isArray(plansResponse.data?.data) ? plansResponse.data.data : []);
    } catch (requestError) {
      setError(requestError.response?.data?.message || "Subscription data could not be loaded.");
    } finally { setLoading(false); }
  }, []);

  useEffect(() => { fetchData(); }, [fetchData]);

  const scopedCompanies = selectedCompany ? companies.filter(company => String(company.id) === String(selectedCompany.id)) : companies;
  const active = scopedCompanies.filter(company => (company.subscriptionStatus || "").toUpperCase() === "ACTIVE");
  const trial = scopedCompanies.filter(company => (company.subscriptionStatus || "").toUpperCase() === "TRIAL");
  const employees = scopedCompanies.reduce((sum, company) => sum + (Number(company.employees) || 0), 0);
  const planCounts = scopedCompanies.reduce((counts, company) => {
    const name = company.plan || "Unassigned";
    counts[name] = (counts[name] || 0) + 1;
    return counts;
  }, {});

  const filtered = useMemo(() => {
    const query = search.trim().toLowerCase();
    return scopedCompanies.filter(company => {
      const matchesQuery = !query || [company.displayName, company.adminEmail, company.tenantCode].some(value => String(value || "").toLowerCase().includes(query));
      const matchesPlan = planFilter === "all" || company.plan === planFilter;
      const matchesStatus = statusFilter === "all" || (company.subscriptionStatus || "UNKNOWN").toUpperCase() === statusFilter;
      return matchesQuery && matchesPlan && matchesStatus;
    });
  }, [scopedCompanies, planFilter, search, statusFilter]);
  const pageCount = Math.ceil(filtered.length / pageSize);
  const visible = filtered.slice(page * pageSize, (page + 1) * pageSize);

  const updateCompany = async (company, changes, confirmation) => {
    if (confirmation && !window.confirm(confirmation)) return;
    setSavingId(company.id);
    setError("");
    setNotice("");
    try {
      const response = await api.put(`/api/global-admin/companies/${company.id}`, changes);
      const updated = response.data?.data;
      setCompanies(current => current.map(item => item.id === company.id ? { ...item, ...(updated || changes) } : item));
      setNotice(`${company.displayName || "Company"} subscription updated.`);
    } catch (requestError) {
      setError(requestError.response?.data?.message || "The subscription change could not be saved.");
    } finally { setSavingId(null); }
  };

  const updateExpiry = (company, expiryDate) => {
    if (!expiryDate) return;
    updateCompany(company, { expiryDate });
  };

  const updateStatus = async (company, status) => {
    setSavingId(company.id); setError(""); setNotice("");
    try {
      const response = await api.patch(`/api/global-admin/companies/${company.id}/subscription/status`, { status });
      setCompanies(current => current.map(item => item.id === company.id ? { ...item, ...(response.data?.data || {}), subscriptionStatus: status } : item));
      setNotice(`${company.displayName || "Company"} subscription status updated.`);
    } catch (requestError) { setError(requestError.response?.data?.message || "Subscription status could not be changed."); }
    finally { setSavingId(null); }
  };

  const updatePlan = async (company, plan) => {
    if (!window.confirm(`Change ${company.displayName}'s plan to ${plan.name}? The server will refresh tenant entitlements.`)) return;
    setSavingId(company.id); setError(""); setNotice("");
    try {
      const response = await api.patch(`/api/global-admin/companies/${company.id}/subscription`, { planKey: plan.key, billingCycle: company.billingCycle || "MONTHLY", renew: false });
      setCompanies(current => current.map(item => item.id === company.id ? { ...item, ...(response.data?.data || {}), plan: plan.name } : item));
      setNotice(`${company.displayName || "Company"} plan assignment updated.`);
    } catch (requestError) { setError(requestError.response?.data?.message || "Plan assignment could not be changed."); }
    finally { setSavingId(null); }
  };

  const renewCompany = async company => {
    const plan = plans.find(item => item.name === company.plan && item.active !== false);
    if (!plan) { setError("Choose An Active Plan Before Renewing This Subscription."); return; }
    if (!window.confirm(`Renew ${company.displayName}'s ${plan.name} subscription for the next billing term? This records a subscription renewal; it does not record or charge a payment.`)) return;
    setSavingId(company.id); setError(""); setNotice("");
    try {
      const response = await api.patch(`/api/global-admin/companies/${company.id}/subscription`, { planKey: plan.key, billingCycle: company.billingCycle || "MONTHLY", renew: true });
      setCompanies(current => current.map(item => item.id === company.id ? { ...item, ...(response.data?.data || {}), plan: plan.name, renewalStatus: "RENEWED" } : item));
      setNotice(`${company.displayName || "Company"} renewed. Create the applicable invoice separately in Billing & Invoices.`);
    } catch (requestError) { setError(requestError.response?.data?.message || "Subscription renewal failed."); }
    finally { setSavingId(null); }
  };

  const saveExtension = async event => {
    event.preventDefault(); if (!extensionCompany) return;
    setSavingId(extensionCompany.id); setError(""); setNotice("");
    try {
      const response = await api.post(`/api/global-admin/companies/${extensionCompany.id}/subscription/extend`, { days: Number(extensionDays), trial: extensionTrial });
      setCompanies(current => current.map(item => item.id === extensionCompany.id ? { ...item, ...(response.data?.data || {}) } : item));
      setNotice(`${extensionCompany.displayName || "Company"} subscription extended.`); setExtensionCompany(null);
    } catch (requestError) { setError(requestError.response?.data?.message || "Subscription could not be extended."); }
    finally { setSavingId(null); }
  };

  const tabs = [{ id: "overview", label: "Overview" }, { id: "companies", label: `Company subscriptions (${scopedCompanies.length})` }, { id: "plans", label: "Plan entitlements" }];

  return <section style={{ color: palette.navy, paddingBottom: 32 }}>
    <header style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 16, marginBottom: 20 }}>
      <div><p style={{ margin: "0 0 5px", color: palette.teal, fontSize: 11, fontWeight: 800, textTransform: "uppercase", letterSpacing: ".1em" }}>Platform Revenue Operations</p><h1 style={{ margin: 0, fontSize: 26, fontWeight: 800 }}>Subscriptions</h1><p style={{ margin: "5px 0 0", color: palette.muted, fontSize: 13 }}>Manage Tenant Plans, Subscription Lifecycle, And Renewals. Payment Processing Is Not Configured Here.</p></div>
      <div style={{ display: "flex", gap: 8, flexShrink: 0 }}><button onClick={fetchData} disabled={loading} style={{ ...control, display: "inline-flex", alignItems: "center", gap: 7, cursor: "pointer" }}>{loading ? <Loader2 size={15} /> : <RefreshCw size={15} />}Refresh</button><button onClick={() => exportCSV(filtered)} disabled={!filtered.length} style={{ ...control, display: "inline-flex", alignItems: "center", gap: 7, cursor: filtered.length ? "pointer" : "not-allowed" }}><Download size={15} />Export</button></div>
    </header>

    <CompanyCardSelector title="Subscription Scope" description="Select a company to inspect and manage its subscription lifecycle." allowPlatform={false} />

    {error && <div role="alert" style={{ marginBottom: 12, padding: "11px 14px", borderRadius: 10, border: "1px solid #FECACA", background: "#FEF2F2", color: "#B91C1C", fontSize: 13 }}><AlertCircle size={15} style={{ verticalAlign: "-3px", marginRight: 7 }} />{error}</div>}
    {notice && <div role="status" style={{ marginBottom: 12, padding: "11px 14px", borderRadius: 10, border: "1px solid #A7F3D0", background: "#ECFDF5", color: "#047857", fontSize: 13 }}>{notice}</div>}

    <div className="subscription-metrics" style={{ display: "grid", gridTemplateColumns: "repeat(4,minmax(0,1fr))", gap: 12, marginBottom: 18 }}>
      <Metric label={selectedCompany ? "Selected company" : "Companies"} value={scopedCompanies.length} icon={Building2} tone={palette.orange} />
      <Metric label="Active Subscriptions" value={active.length} icon={CheckCircle} tone="#059669" />
      <Metric label="Trials" value={trial.length} icon={Activity} tone="#2563EB" />
      <Metric label="Employees On Platform" value={employees} icon={Users} tone="#7C3AED" />
    </div>

    <nav aria-label="Subscription Views" style={{ display: "flex", gap: 4, overflowX: "auto", borderBottom: `1px solid ${palette.border}`, marginBottom: 16 }}>{tabs.map(item => <button key={item.id} onClick={() => { setTab(item.id); setPage(0); }} style={{ minHeight: 42, padding: "0 14px", border: 0, borderBottom: tab === item.id ? `2px solid ${palette.orange}` : "2px solid transparent", color: tab === item.id ? palette.navy : palette.muted, background: "transparent", fontWeight: 700, whiteSpace: "nowrap", cursor: "pointer" }}>{item.label}</button>)}</nav>

    {tab === "overview" && <div style={{ display: "grid", gridTemplateColumns: "minmax(0,1.1fr) minmax(280px,.9fr)", gap: 14 }}>
      <article style={{ ...card, padding: 20 }}><h2 style={{ margin: "0 0 15px", fontSize: 16 }}>Plan Distribution</h2>{Object.keys(planCounts).length ? <div style={{ display: "grid", gap: 14 }}>{Object.entries(planCounts).sort((a, b) => b[1] - a[1]).map(([name, count]) => <div key={name}><div style={{ display: "flex", justifyContent: "space-between", gap: 12, marginBottom: 6, fontSize: 13 }}><span style={{ fontWeight: 700 }}>{name}</span><span style={{ color: palette.muted }}>{count} {count === 1 ? "company" : "companies"} · {Math.round(count * 100 / scopedCompanies.length)}%</span></div><div style={{ height: 7, background: "#F1F5F9", borderRadius: 9, overflow: "hidden" }}><div style={{ height: "100%", width: `${count * 100 / scopedCompanies.length}%`, background: palette.orange, borderRadius: 9 }} /></div></div>)}</div> : <p style={{ color: palette.muted, fontSize: 13 }}>No Company Plan Assignments Yet.</p>}</article>
      <article style={{ ...card, padding: 20 }}><h2 style={{ margin: "0 0 15px", fontSize: 16 }}>Subscription Status</h2>{["ACTIVE", "TRIAL", "PAST_DUE", "EXPIRED", "CANCELLED"].map(status => { const count = scopedCompanies.filter(company => (company.subscriptionStatus || "").toUpperCase() === status).length; const [bg, color] = statusTone(status); return <div key={status} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", padding: "9px 0", borderBottom: `1px solid ${palette.border}` }}><span style={{ padding: "3px 9px", borderRadius: 20, background: bg, color, fontSize: 11, fontWeight: 700 }}>{statusLabel(status)}</span><b>{count}</b></div>; })}<p style={{ margin: "13px 0 0", color: palette.muted, fontSize: 12, lineHeight: 1.5 }}>Invoices And Manual Payment Records Are Managed In Billing &Amp; Invoices. No Online Payment Is Charged From This Subscription Workspace.</p></article>
    </div>}

    {tab === "companies" && (selectedCompany ? <>
      <div style={{ ...card, display: "flex", flexWrap: "wrap", gap: 9, padding: 12, marginBottom: 12 }}>
        <label style={{ position: "relative", flex: "1 1 220px" }}><Search size={15} style={{ position: "absolute", left: 11, top: 11, color: "#94A3B8" }} /><input value={search} onChange={event => { setSearch(event.target.value); setPage(0); }} placeholder="Search Company, Tenant, Or Admin Email" style={{ ...control, width: "100%", paddingLeft: 34 }} /></label>
        <select value={planFilter} onChange={event => { setPlanFilter(event.target.value); setPage(0); }} style={control} aria-label="Filter By Plan"><option value="all">All Plans</option>{[...new Set(companies.map(company => company.plan).filter(Boolean))].sort().map(plan => <option key={plan} value={plan}>{plan}</option>)}</select>
        <select value={statusFilter} onChange={event => { setStatusFilter(event.target.value); setPage(0); }} style={control} aria-label="Filter By Subscription Status"><option value="all">All Subscription Statuses</option>{["ACTIVE", "TRIAL", "PAST_DUE", "CANCELLED", "EXPIRED"].map(status => <option key={status} value={status}>{statusLabel(status)}</option>)}</select>
      </div>
      <div style={{ ...card, overflow: "hidden" }}><div style={{ overflowX: "auto" }}><table style={{ width: "100%", minWidth: 1250, borderCollapse: "collapse", textAlign: "left" }}><thead><tr style={{ background: "#F5F7FB" }}>{["Company", "Plan", "Employees", "Subscription", "Renewal", "Billing cycle", "Expires", "Change plan", "Term"].map(label => <th key={label} style={{ padding: "11px 13px", color: palette.muted, fontSize: 10, textTransform: "uppercase", letterSpacing: ".06em" }}>{label}</th>)}</tr></thead><tbody>{visible.map(company => { const [bg, color] = statusTone(company.subscriptionStatus); const planOptions = plans.filter(plan => plan.active !== false); const selectedPlanExists = planOptions.some(plan => plan.name === company.plan); return <tr key={company.id} style={{ borderTop: `1px solid ${palette.border}` }}><td style={{ padding: "12px 13px" }}><b style={{ display: "block", fontSize: 13 }}>{company.displayName || "Unnamed company"}</b></td><td style={{ padding: "12px 13px", fontSize: 12 }}>{company.plan || "Unassigned"}</td><td style={{ padding: "12px 13px", fontSize: 12, whiteSpace: "nowrap" }}>{company.employees ?? 0} / {company.employeeLimit ?? "—"}</td><td style={{ padding: "12px 13px" }}><select aria-label={`Subscription status for ${company.displayName}`} value={(company.subscriptionStatus || "ACTIVE").toUpperCase()} disabled={savingId === company.id} onChange={event => updateStatus(company, event.target.value)} style={{ ...control, minHeight: 33, padding: "5px 8px", fontSize: 11, background: bg, color }}><option value="ACTIVE">Active</option><option value="TRIAL">Trial</option><option value="PAST_DUE">Past Due</option><option value="SUSPENDED">Suspended</option><option value="CANCELLED">Cancelled</option><option value="EXPIRED">Expired</option></select></td><td style={{ padding: "12px 13px" }}><select aria-label={`Renewal status for ${company.displayName}`} value={(company.renewalStatus || "NOT_STARTED").toUpperCase()} disabled={savingId === company.id} onChange={event => updateCompany(company, { renewalStatus: event.target.value })} style={{ ...control, minHeight: 33, padding: "5px 8px", fontSize: 11 }}><option value="NOT_STARTED">Not Started</option><option value="IN_PROGRESS">In Progress</option><option value="RENEWED">Renewed</option></select></td><td style={{ padding: "12px 13px", fontSize: 12 }}>{company.billingCycle || "—"}</td><td style={{ padding: "12px 13px" }}><input type="date" aria-label={`Expiry date for ${company.displayName}`} value={company.expiryDate || ""} onChange={event => updateExpiry(company, event.target.value)} disabled={savingId === company.id} style={{ ...control, minHeight: 33, padding: "5px 7px", fontSize: 11 }} /></td><td style={{ padding: "12px 13px" }}><div style={{ display: "flex", gap: 6, alignItems: "center" }}><select aria-label={`Change plan for ${company.displayName}`} value={selectedPlanExists ? company.plan : ""} disabled={savingId === company.id || !planOptions.length} onChange={event => { const nextPlan = planOptions.find(plan => plan.name === event.target.value); if (nextPlan) updatePlan(company, nextPlan); }} style={{ ...control, minHeight: 33, padding: "5px 8px", fontSize: 11 }}><option value="" disabled>{company.plan || "Select plan"}</option>{planOptions.map(plan => <option key={plan.key} value={plan.name}>{plan.name}</option>)}</select>{savingId === company.id && <Loader2 size={14} style={{ animation: "spin .8s linear infinite" }} />}</div></td><td style={{ padding: "12px 13px" }}><div style={{ display: "flex", gap: 5 }}><button type="button" disabled={!selectedPlanExists || savingId === company.id} onClick={() => renewCompany(company)} style={{ ...control, minHeight: 31, padding: "4px 8px", fontSize: 11, cursor: "pointer" }}>Renew</button><button type="button" disabled={savingId === company.id} onClick={() => { setExtensionCompany(company); setExtensionDays("30"); setExtensionTrial((company.subscriptionStatus || "").toUpperCase() === "TRIAL"); }} style={{ ...control, minHeight: 31, padding: "4px 8px", fontSize: 11, cursor: "pointer" }}>Extend</button></div></td></tr>; })}</tbody></table></div>
        {!loading && visible.length === 0 && <div style={{ padding: 30, textAlign: "center", color: palette.muted, fontSize: 13 }}>No Subscriptions Match These Filters.</div>}
        {pageCount > 1 && <footer style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 12, padding: "11px 14px", borderTop: `1px solid ${palette.border}` }}><span style={{ color: palette.muted, fontSize: 12 }}>Showing {page * pageSize + 1}–{Math.min((page + 1) * pageSize, filtered.length)} of {filtered.length}</span><div style={{ display: "flex", gap: 6 }}><button disabled={!page} onClick={() => setPage(current => current - 1)} style={control}>Previous</button><button disabled={page >= pageCount - 1} onClick={() => setPage(current => current + 1)} style={control}>Next</button></div></footer>}</div>
      <p style={{ margin: "10px 2px 0", color: palette.muted, fontSize: 12 }}>Plan, Renewal, And Expiry Changes Are Manual Platform Administration. No Payment Is Charged From This Screen.</p>
    </> : <div style={{ ...card, padding: 30, textAlign: "center", color: palette.muted, fontSize: 13 }}>Select A Company Card Above To Open And Manage Its Subscription.</div>)}

    {tab === "plans" && <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(235px,1fr))", gap: 12 }}>{plans.map(plan => <article key={plan.key} style={{ ...card, padding: 18 }}><div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 10 }}><div style={{ display: "flex", gap: 10, alignItems: "center" }}><span style={{ width: 38, height: 38, borderRadius: 11, display: "grid", placeItems: "center", color: palette.orange, background: "#FFF1EA" }}><CreditCard size={18} /></span><h2 style={{ margin: 0, fontSize: 15 }}>{plan.name}</h2></div><span style={{ color: plan.active ? "#047857" : "#64748B", fontSize: 11, fontWeight: 700 }}>{plan.active ? "Active" : "Inactive"}</span></div><div style={{ display: "flex", justifyContent: "space-between", marginTop: 18, paddingTop: 13, borderTop: `1px solid ${palette.border}`, color: palette.muted, fontSize: 12 }}><span>Companies Assigned</span><b style={{ color: palette.navy }}>{planCounts[plan.name] || 0}</b></div><div style={{ display: "flex", justifyContent: "space-between", marginTop: 8, color: palette.muted, fontSize: 12 }}><span>Enabled Features</span><b style={{ color: palette.navy }}>{plan.enabledCount ?? "—"} / {plan.availableCount ?? "—"}</b></div></article>)}{!plans.length && <article style={{ ...card, padding: 20, color: palette.muted, fontSize: 13 }}>No Subscription Plans Are Configured.</article>}</div>}

    {extensionCompany && <div role="presentation" onMouseDown={event => { if (event.target === event.currentTarget) setExtensionCompany(null); }} style={{ position: "fixed", inset: 0, zIndex: 1000, display: "grid", placeItems: "center", padding: 16, background: "rgba(13,31,45,.55)" }}><form role="dialog" aria-modal="true" aria-labelledby="subscription-extension-title" onSubmit={saveExtension} style={{ width: "min(430px,100%)", padding: 22, borderRadius: 15, background: "#fff", boxShadow: "0 24px 70px rgba(0,0,0,.22)" }}><h2 id="subscription-extension-title" style={{ margin: "0 0 5px", fontSize: 17 }}>Extend Subscription</h2><p style={{ margin: "0 0 15px", color: palette.muted, fontSize: 12 }}>{extensionCompany.displayName} · current expiry {extensionCompany.expiryDate || "not set"}</p><label style={{ display: "grid", gap: 6, color: palette.navy, fontSize: 12, fontWeight: 700 }}>Extension Days<input required type="number" min="1" max="3650" value={extensionDays} onChange={event => setExtensionDays(event.target.value)} style={{ ...control, width: "100%", boxSizing: "border-box" }}/></label><label style={{ display: "flex", gap: 8, alignItems: "center", margin: "13px 0", color: palette.navy, fontSize: 12 }}><input type="checkbox" checked={extensionTrial} onChange={event => setExtensionTrial(event.target.checked)} disabled={(extensionCompany.subscriptionStatus || "").toUpperCase() !== "TRIAL"}/> Extend Trial Term</label><div style={{ display: "flex", justifyContent: "flex-end", gap: 8 }}><button type="button" onClick={() => setExtensionCompany(null)} style={control}>Cancel</button><button disabled={savingId === extensionCompany.id} style={{ ...control, color: "#fff", background: palette.orange, borderColor: palette.orange }}>{savingId === extensionCompany.id ? "Saving…" : "Save extension"}</button></div></form></div>}
    {loading && <div role="status" style={{ marginTop: 14, color: palette.muted, fontSize: 12 }}><Loader2 size={13} style={{ verticalAlign: "-2px", marginRight: 6 }} />Loading Platform Subscription Data…</div>}
    <style>{"@keyframes spin{to{transform:rotate(360deg)}}@media(max-width:760px){.subscription-metrics{grid-template-columns:repeat(2,minmax(0,1fr))!important}}"}</style>
  </section>;
}
