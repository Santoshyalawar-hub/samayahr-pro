import React, { useCallback, useEffect, useState } from "react";
import { AlertCircle, CheckCircle2, Mail, RefreshCw, Send, Settings2, X } from "lucide-react";
import api from "@/lib/apiClient";
import CommunicationHistory from "./CommunicationHistory.jsx";
import PageShell from "@/components/ui/PageShell";
import { Button } from "@/components/ui/DesignSystem";

const tabs = [["compose", "Compose"], ["templates", "Templates"], ["history", "Email history"], ["settings", "Email settings"]];
const routes = { sa_home: "Company account", sa_company: "Complete setup or view subscription", sa_support: "Contact support", sa_email: "Email management" };
const emptyTemplate = { id: null, name: "", subject: "", bodyHtml: "", category: "PLATFORM_UPDATE", enabled: true };
const unwrap = response => response?.data?.data ?? response?.data ?? [];
const inputStyle = { width: "100%", boxSizing: "border-box", border: "1px solid #E5EAF0", borderRadius: 9, padding: "10px 11px", color: "#0D1F2D", fontSize: 13 };

export default function PlatformEmailManagement() {
  const [tab, setTab] = useState("compose"); const [companies, setCompanies] = useState([]); const [templates, setTemplates] = useState([]); const [settings, setSettings] = useState(null);
  const [companyId, setCompanyId] = useState(""); const [to, setTo] = useState(""); const [subject, setSubject] = useState(""); const [bodyHtml, setBodyHtml] = useState("");
  const [category, setCategory] = useState("PLATFORM_UPDATE"); const [pageKey, setPageKey] = useState("sa_home");
  const [template, setTemplate] = useState(emptyTemplate); const [notice, setNotice] = useState(null); const [loading, setLoading] = useState(false); const [saving, setSaving] = useState(false);
  const refresh = useCallback(async () => {
    setLoading(true); setNotice(null);
    try { const [c, t, s] = await Promise.all([api.get("/api/global-admin/email/companies"), api.get("/api/global-admin/email/templates"), api.get("/api/global-admin/email/settings")]);
      setCompanies(unwrap(c)); setTemplates(unwrap(t)); setSettings(unwrap(s));
    } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Platform email data could not be loaded." }); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { refresh(); }, [refresh]);
  const chooseCompany = value => { setCompanyId(value); const company = companies.find(c => String(c.id) === value); if (company?.email) setTo(company.email); };
  const chooseTemplate = value => { const item = templates.find(t => String(t.id) === value); if (!item) return; setSubject(item.subject); setBodyHtml(item.bodyHtml); setCategory(item.category); };
  const insertLink = () => { const label = routes[pageKey]; const link = `${window.location.origin}/?page=${pageKey}`; setBodyHtml(value => `${value}<p><a href="${link}">${label}</a></p>`); };
  const send = async event => {
    event.preventDefault(); const recipients = [...new Set(to.split(/[;,\n]+/).map(v => v.trim()).filter(Boolean))];
    if (recipients.length > 1 && !window.confirm(`Send this platform email to ${recipients.length} recipients?`)) return;
    setSaving(true); setNotice(null);
    try { const response = await api.post("/api/global-admin/email/send", { companyId: companyId ? Number(companyId) : null, to: recipients, subject, bodyHtml, category, pageKey });
      const result = unwrap(response); const statuses = result.results || []; const failed = statuses.filter(item => item.status !== "SUBMITTED").length;
      setNotice({ type: failed ? "error" : "success", text: failed ? `${failed} of ${statuses.length} provider submissions failed. Check platform email history.` : `Provider submission confirmed for ${statuses.length} recipient${statuses.length === 1 ? "" : "s"}.` });
      setTab("history");
    } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Platform email could not be submitted." }); }
    finally { setSaving(false); }
  };
  const saveTemplate = async event => {
    event.preventDefault(); setSaving(true); setNotice(null);
    try { const body = { name: template.name, subject: template.subject, bodyHtml: template.bodyHtml, category: template.category, enabled: template.enabled };
      if (template.id) await api.put(`/api/global-admin/email/templates/${template.id}`, body); else await api.post("/api/global-admin/email/templates", body);
      setTemplate(emptyTemplate); setNotice({ type: "success", text: "Platform template saved." }); await refresh();
    } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Platform template could not be saved." }); }
    finally { setSaving(false); }
  };
  const delTemplate = async item => { if (!window.confirm(`Delete “${item.name}”?`)) return; try { await api.delete(`/api/global-admin/email/templates/${item.id}`); setNotice({ type: "success", text: "Platform template deleted." }); await refresh(); } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Template could not be deleted." }); } };

  return <PageShell title="Email communications" subtitle="Send SamayaHR platform messages and review provider submission history." actions={<Button variant="secondary" onClick={refresh} disabled={loading}><RefreshCw size={14} />{loading ? "Refreshing…" : "Refresh"}</Button>}>
    {notice && <div role="status" style={{ display: "flex", gap: 8, alignItems: "center", padding: 11, marginBottom: 14, borderRadius: 10, color: notice.type === "success" ? "#047857" : "#B42318", background: notice.type === "success" ? "#ECFDF5" : "#FEF2F2" }}>{notice.type === "success" ? <CheckCircle2 size={16} /> : <AlertCircle size={16} />}{notice.text}<button onClick={() => setNotice(null)} style={{ marginLeft: "auto", border: 0, background: "transparent", color: "inherit", cursor: "pointer" }}><X size={14} /></button></div>}
    <nav style={{ display: "flex", gap: 5, padding: 5, overflowX: "auto", marginBottom: 15, border: "1px solid #E5EAF0", borderRadius: 12, background: "#fff" }}>{tabs.map(([id, label]) => <button key={id} onClick={() => setTab(id)} style={{ border: 0, borderRadius: 8, padding: "9px 12px", background: tab === id ? "#0D1F2D" : "transparent", color: tab === id ? "white" : "#64748B", fontSize: 12, fontWeight: 750, whiteSpace: "nowrap", cursor: "pointer" }}>{label}</button>)}</nav>

    {tab === "compose" && <section style={cardStyle}><h2 style={h2}>Compose platform email</h2><p style={description}>Messages send through SamayaHR’s configured platform mail transport.</p><form onSubmit={send} style={{ display: "grid", gap: 12, maxWidth: 900 }}>
      <label style={labelStyle}>Registered company (optional)<select value={companyId} onChange={e => chooseCompany(e.target.value)} style={inputStyle}><option value="">Choose company or enter recipients</option>{companies.map(company => <option key={company.id} value={company.id}>{company.name} · {company.email || "No registration email"}</option>)}</select></label>
      <label style={labelStyle}>Recipients<textarea rows={2} value={to} onChange={e => setTo(e.target.value)} style={inputStyle} placeholder="recipient@company.com; second@example.com" required /></label>
      <div style={{ display: "grid", gridTemplateColumns: "minmax(160px,240px) minmax(0,1fr)", gap: 10 }}><label style={labelStyle}>Category<select value={category} onChange={e => setCategory(e.target.value)} style={inputStyle}>{["COMPANY_WELCOME", "ACCOUNT_ACTIVATION", "SUBSCRIPTION", "BILLING", "ANNOUNCEMENT", "MAINTENANCE", "PLATFORM_UPDATE"].map(c => <option key={c}>{c}</option>)}</select></label><label style={labelStyle}>Template<select defaultValue="" onChange={e => chooseTemplate(e.target.value)} style={inputStyle}><option value="">Choose platform template</option>{templates.filter(t => t.enabled).map(t => <option value={t.id} key={t.id}>{t.name}</option>)}</select></label></div>
      <label style={labelStyle}>Subject<input maxLength={255} value={subject} onChange={e => setSubject(e.target.value)} style={inputStyle} required /></label>
      <label style={labelStyle}>Message (HTML supported)<textarea rows={12} value={bodyHtml} onChange={e => setBodyHtml(e.target.value)} style={{ ...inputStyle, lineHeight: 1.5 }} required /></label>
      <div style={{ display: "flex", alignItems: "end", gap: 10, flexWrap: "wrap" }}><label style={labelStyle}>SamayaHR destination<select value={pageKey} onChange={e => setPageKey(e.target.value)} style={inputStyle}>{Object.entries(routes).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></label><button type="button" onClick={insertLink} style={buttonStyle}>Insert destination link</button><button type="submit" disabled={saving || !settings?.senderConfigured} style={{ ...buttonStyle, color: "white", background: "#FF6B35", borderColor: "#FF6B35" }}><Send size={14} />{saving ? "Submitting…" : "Send platform email"}</button></div>
      {!settings?.senderConfigured && <p style={{ color: "#B42318", fontSize: 12 }}>Platform sender SMTP is not configured. Set SMTP_USERNAME and SMTP_PASSWORD before sending.</p>}
    </form></section>}

    {tab === "templates" && <div style={{ display: "grid", gridTemplateColumns: "minmax(0,1fr) minmax(280px,380px)", gap: 14, alignItems: "start" }} className="platform-email-grid"><section style={cardStyle}><h2 style={h2}>Platform templates</h2>{templates.length ? templates.map(item => <div key={item.id} style={{ display: "flex", justifyContent: "space-between", gap: 10, border: "1px solid #E5EAF0", borderRadius: 10, padding: 11, marginTop: 8 }}><div><b>{item.name}</b><div style={{ color: "#64748B", fontSize: 12 }}>{item.category} · {item.subject}</div></div><div style={{ display: "flex", gap: 5 }}><button onClick={() => setTemplate(item)} style={buttonStyle}>Edit</button><button onClick={() => delTemplate(item)} style={buttonStyle}>Delete</button></div></div>) : <p style={{ color: "#64748B" }}>No platform templates have been created yet.</p>}</section>
      <section style={cardStyle}><h2 style={h2}>{template.id ? "Edit template" : "Create template"}</h2><form onSubmit={saveTemplate} style={{ display: "grid", gap: 9 }}><label style={labelStyle}>Name<input value={template.name} onChange={e => setTemplate({ ...template, name: e.target.value })} style={inputStyle} required /></label><label style={labelStyle}>Category<input value={template.category} onChange={e => setTemplate({ ...template, category: e.target.value })} style={inputStyle} required /></label><label style={labelStyle}>Subject<input value={template.subject} onChange={e => setTemplate({ ...template, subject: e.target.value })} style={inputStyle} required /></label><label style={labelStyle}>HTML body<textarea rows={9} value={template.bodyHtml} onChange={e => setTemplate({ ...template, bodyHtml: e.target.value })} style={inputStyle} required /></label><p style={{ color: "#64748B", fontSize: 11, margin: 0 }}>Placeholders: {'{{Company Name}}'} and {'{{Application Link}}'}.</p><div style={{ display: "flex", gap: 7 }}><button type="submit" style={buttonStyle} disabled={saving}>{saving ? "Saving…" : "Save template"}</button>{template.id && <button type="button" style={buttonStyle} onClick={() => setTemplate(emptyTemplate)}>Cancel</button>}</div></form></section></div>}
    {tab === "history" && <CommunicationHistory />}
    {tab === "settings" && <section style={cardStyle}><h2 style={h2}><Settings2 size={17} style={{ verticalAlign: "-3px", marginRight: 6 }} />Platform email settings</h2><p style={description}>Platform email settings are separate from company sender accounts.</p><div style={{ display: "grid", gap: 9, maxWidth: 650 }}><div style={statusRow}><span>Platform SMTP sender</span><b style={{ color: settings?.senderConfigured ? "#047857" : "#B42318" }}>{settings?.senderConfigured ? settings.senderAddress : "Not configured"}</b></div><div style={statusRow}><span>Google OAuth client</span><b>{settings?.googleOAuthConfigured ? "Configured" : "Not configured"}</b></div><div style={statusRow}><span>Application base URL</span><b style={{ overflowWrap: "anywhere" }}>{settings?.baseUrl || "Unavailable"}</b></div></div><p style={{ color: "#64748B", fontSize: 12, marginTop: 14 }}>Set SMTP_USERNAME and SMTP_PASSWORD for SamayaHR-owned platform sending. Company Gmail OAuth settings are used only by company email accounts.</p></section>}
    <style>{`@media(max-width:760px){.platform-email-grid{grid-template-columns:minmax(0,1fr)!important}}`}</style>
  </PageShell>;
}

const cardStyle = { background: "#fff", border: "1px solid #E5EAF0", borderRadius: 15, padding: "17px 19px", boxShadow: "0 3px 14px rgba(13,31,45,.035)" };
const h2 = { margin: 0, color: "#0D1F2D", fontSize: 16 };
const description = { margin: "5px 0 14px", color: "#64748B", fontSize: 12 };
const labelStyle = { display: "grid", gap: 5, color: "#1E3448", fontSize: 12, fontWeight: 700, minWidth: 0 };
const buttonStyle = { display: "inline-flex", alignItems: "center", justifyContent: "center", gap: 7, minHeight: 38, padding: "8px 12px", border: "1px solid #E5EAF0", borderRadius: 9, background: "#fff", color: "#1E3448", fontSize: 12, fontWeight: 750, cursor: "pointer", whiteSpace: "nowrap" };
const statusRow = { display: "flex", justifyContent: "space-between", gap: 15, flexWrap: "wrap", border: "1px solid #E5EAF0", borderRadius: 9, padding: 11, fontSize: 12 };
