import React, { useCallback, useEffect, useState } from "react";
import { AlertCircle, CheckCircle2, FileText, Mail, Paperclip, RefreshCw, Send, Settings2, X } from "lucide-react";
import api from "@/lib/apiClient";
import CommunicationHistory from "./CommunicationHistory.jsx";
import PageShell from "@/components/ui/PageShell";
import { Button } from "@/components/ui/DesignSystem";
import { CompanyCardSelector, useGlobalAdminCompany } from "../companyWorkspace.jsx";

const tabs = [["compose", "Compose"], ["templates", "Templates"], ["history", "Email history"], ["settings", "Email settings"]];
const routes = { sa_home: "Company account", sa_company: "Complete setup or view subscription", sa_support: "Contact support", sa_email: "Email management" };
const emptyTemplate = { id: null, name: "", subject: "", bodyHtml: "", category: "PLATFORM_UPDATE", enabled: true };
const unwrap = response => response?.data?.data ?? response?.data ?? [];
const inputStyle = { width: "100%", boxSizing: "border-box", border: "1px solid #E5EAF0", borderRadius: 9, padding: "10px 11px", color: "#0D1F2D", fontSize: 13 };
const splitEmails = value => [...new Set(String(value || "").split(/[;,\n]+/).map(item => item.trim()).filter(Boolean))];
const htmlToText = value => { const node = document.createElement("div"); node.innerHTML = value || ""; return node.textContent || ""; };

export default function PlatformEmailManagement() {
  const { selectedCompany } = useGlobalAdminCompany();
  const [tab, setTab] = useState("compose"); const [companies, setCompanies] = useState([]); const [templates, setTemplates] = useState([]); const [settings, setSettings] = useState(null);
  const [companyId, setCompanyId] = useState(""); const [to, setTo] = useState(""); const [cc, setCc] = useState(""); const [bcc, setBcc] = useState(""); const [subject, setSubject] = useState(""); const [bodyHtml, setBodyHtml] = useState(""); const [files, setFiles] = useState([]);
  const [category, setCategory] = useState("PLATFORM_UPDATE"); const [pageKey, setPageKey] = useState("sa_home");
  const [template, setTemplate] = useState(emptyTemplate); const [notice, setNotice] = useState(null); const [loading, setLoading] = useState(false); const [saving, setSaving] = useState(false);
  const [showCc, setShowCc] = useState(false); const [showBcc, setShowBcc] = useState(false); const [preview, setPreview] = useState(false); const editorRef = React.useRef(null); const fileInput = React.useRef(null);
  const refresh = useCallback(async () => {
    setLoading(true); setNotice(null);
    try { const [c, t, s] = await Promise.all([api.get("/api/global-admin/email/companies"), api.get("/api/global-admin/email/templates"), api.get("/api/global-admin/email/settings")]);
      setCompanies(unwrap(c)); setTemplates(unwrap(t)); setSettings(unwrap(s));
    } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Platform Email Data Could Not Be Loaded." }); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => { setCompanyId(selectedCompany ? String(selectedCompany.id) : ""); }, [selectedCompany]);
  useEffect(() => { if (editorRef.current && tab === "compose") editorRef.current.innerHTML = bodyHtml || ""; }, [tab]);
  const chooseCompany = value => { setCompanyId(value); const company = companies.find(c => String(c.id) === value); if (company?.email) setTo(company.email); };
  const chooseTemplate = value => { const item = templates.find(t => String(t.id) === value); if (!item) return; setSubject(item.subject); setBodyHtml(item.bodyHtml); setCategory(item.category); if (editorRef.current) editorRef.current.innerHTML = item.bodyHtml || ""; };
  const insertLink = () => { const label = routes[pageKey]; const link = `${window.location.origin}/?page=${pageKey}`; const next = `${editorRef.current?.innerHTML || bodyHtml}<p><a href="${link}">${label}</a></p>`; setBodyHtml(next); if (editorRef.current) editorRef.current.innerHTML = next; };
  const editorCommand = command => { editorRef.current?.focus(); document.execCommand(command, false); setBodyHtml(editorRef.current?.innerHTML || ""); };
  const openInGmail = () => {
    const recipients = splitEmails(to);
    if (!recipients.length || !subject.trim()) { setNotice({ type: "error", text: "Add A Recipient And Subject Before Opening Gmail." }); return; }
    const params = new URLSearchParams({ view: "cm", fs: "1", to: recipients.join(","), su: subject, body: htmlToText(bodyHtml) });
    if (splitEmails(cc).length) params.set("cc", splitEmails(cc).join(","));
    if (splitEmails(bcc).length) params.set("bcc", splitEmails(bcc).join(","));
    window.open(`https://mail.google.com/mail/?${params.toString()}`, "_blank", "noopener,noreferrer");
    setNotice({ type: "success", text: files.length ? "Gmail Opened With The Message Details. Add The Selected Files In Gmail; This Action Does Not Send The Message." : "Gmail Opened With The Message Details. Review And Send It There; SamayaHR Has Not Marked It As Sent." });
  };
  const send = async event => {
    event.preventDefault(); const recipients = splitEmails(to);
    if (recipients.length > 1 && !window.confirm(`Send this platform email to ${recipients.length} recipients?`)) return;
    setSaving(true); setNotice(null);
    try { const form = new FormData();
      form.append("message", new Blob([JSON.stringify({ companyId: companyId ? Number(companyId) : null, to: recipients, cc: splitEmails(cc), bcc: splitEmails(bcc), subject, bodyHtml, category, pageKey })], { type: "application/json" }));
      files.forEach(file => form.append("files", file));
      const response = await api.post("/api/global-admin/email/send/with-attachments", form, { headers: { "Content-Type": "multipart/form-data" } });
      const result = unwrap(response); const statuses = result.results || []; const failed = statuses.filter(item => item.status !== "SUBMITTED").length;
      setNotice({ type: failed ? "error" : "success", text: failed ? `${failed} of ${statuses.length} provider submissions failed. Check platform email history.` : `Provider submission confirmed for ${statuses.length} recipient${statuses.length === 1 ? "" : "s"}.` });
      setFiles([]); setTo(""); setCc(""); setBcc(""); setSubject(""); setBodyHtml(""); if (editorRef.current) editorRef.current.innerHTML = "";
      setTab("history");
    } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Platform Email Could Not Be Submitted." }); }
    finally { setSaving(false); }
  };
  const saveTemplate = async event => {
    event.preventDefault(); setSaving(true); setNotice(null);
    try { const body = { name: template.name, subject: template.subject, bodyHtml: template.bodyHtml, category: template.category, enabled: template.enabled };
      if (template.id) await api.put(`/api/global-admin/email/templates/${template.id}`, body); else await api.post("/api/global-admin/email/templates", body);
      setTemplate(emptyTemplate); setNotice({ type: "success", text: "Platform Template Saved." }); await refresh();
    } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Platform Template Could Not Be Saved." }); }
    finally { setSaving(false); }
  };
  const delTemplate = async item => { if (!window.confirm(`Delete “${item.name}”?`)) return; try { await api.delete(`/api/global-admin/email/templates/${item.id}`); setNotice({ type: "success", text: "Platform Template Deleted." }); await refresh(); } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Template Could Not Be Deleted." }); } };

  return <PageShell title="Email Communications" subtitle="Send SamayaHR platform messages and review provider submission history." actions={<Button variant="secondary" onClick={refresh} disabled={loading}><RefreshCw size={14} />{loading ? "Refreshing…" : "Refresh"}</Button>}>
    <CompanyCardSelector title="Email Company Context" description="Scope a platform message to a tenant or choose all companies for a platform-wide communication." />
    {notice && <div role="status" style={{ display: "flex", gap: 8, alignItems: "center", padding: 11, marginBottom: 14, borderRadius: 10, color: notice.type === "success" ? "#047857" : "#b42318", background: notice.type === "success" ? "#ecfdf5" : "#fef2f2" }}>{notice.type === "success" ? <CheckCircle2 size={16} /> : <AlertCircle size={16} />}{notice.text}<button onClick={() => setNotice(null)} style={{ marginLeft: "auto", border: 0, background: "transparent", color: "inherit", cursor: "pointer" }}><X size={14} /></button></div>}
    <nav style={{ display: "flex", gap: 5, padding: 5, overflowX: "auto", marginBottom: 15, border: "1px solid #e5eaf0", borderRadius: 12, background: "#fff" }}>{tabs.map(([id, label]) => <button key={id} onClick={() => setTab(id)} style={{ border: 0, borderRadius: 8, padding: "9px 12px", background: tab === id ? "#0d1f2d" : "transparent", color: tab === id ? "white" : "#64748b", fontSize: 12, fontWeight: 750, whiteSpace: "nowrap", cursor: "pointer" }}>{label}</button>)}</nav>

    {tab === "compose" && <section style={cardStyle}><h2 style={h2}>Compose Platform Email</h2><p style={description}>Messages Send Through SamayaHR’S Configured Platform Mail Transport.</p><form onSubmit={send} style={{ display: "grid", gap: 12, maxWidth: 900 }}>
      <label style={labelStyle}>Registered Company (Optional)<select value={companyId} onChange={e => chooseCompany(e.target.value)} style={inputStyle}><option value="">Choose Company Or Enter Recipients</option>{companies.map(company => <option key={company.id} value={company.id}>{company.name} · {company.email || "No Registration Email"}</option>)}</select></label>
      <label style={labelStyle}>Recipients<textarea rows={2} value={to} onChange={e => setTo(e.target.value)} style={inputStyle} placeholder="Recipient@Company.Com; Second@Example.Com" required /></label>
      <div style={{ display: "flex", gap: 14 }}><button type="button" onClick={() => setShowCc(value => !value)} style={linkButton}>{showCc ? "Hide Cc" : "Add Cc"}</button><button type="button" onClick={() => setShowBcc(value => !value)} style={linkButton}>{showBcc ? "Hide Bcc" : "Add Bcc"}</button></div>
      {showCc && <label style={labelStyle}>Cc<textarea rows={2} value={cc} onChange={e => setCc(e.target.value)} style={inputStyle} placeholder="Copy@Example.Com" /></label>}
      {showBcc && <label style={labelStyle}>Bcc<textarea rows={2} value={bcc} onChange={e => setBcc(e.target.value)} style={inputStyle} placeholder="Hidden-Copy@Example.Com" /></label>}
      <div style={{ display: "grid", gridTemplateColumns: "minmax(160px,240px) minmax(0,1fr)", gap: 10 }}><label style={labelStyle}>Category<select value={category} onChange={e => setCategory(e.target.value)} style={inputStyle}>{["COMPANY_WELCOME", "ACCOUNT_ACTIVATION", "SUBSCRIPTION", "BILLING", "ANNOUNCEMENT", "MAINTENANCE", "PLATFORM_UPDATE"].map(c => <option key={c}>{c}</option>)}</select></label><label style={labelStyle}>Template<select defaultValue="" onChange={e => chooseTemplate(e.target.value)} style={inputStyle}><option value="">Choose Platform Template</option>{templates.filter(t => t.enabled).map(t => <option value={t.id} key={t.id}>{t.name}</option>)}</select></label></div>
      <label style={labelStyle}>Subject<input maxLength={255} value={subject} onChange={e => setSubject(e.target.value)} style={inputStyle} required /></label>
      <div><label style={labelStyle}>Message</label><div style={{ marginTop: 5, border: "1px solid #e5eaf0", borderRadius: 10, overflow: "hidden" }}><div style={{ display: "flex", gap: 6, flexWrap: "wrap", padding: 8, background: "#f8fafc", borderBottom: "1px solid #e5eaf0" }}>{[["bold", "Bold"], ["italic", "Italic"], ["Insertunorderedlist", "Bullets"]].map(([command, label]) => <button type="button" key={command} onClick={() => editorCommand(command)} style={buttonStyle}>{label}</button>)}<button type="button" onClick={insertLink} style={buttonStyle}>Insert Destination Link</button></div><div ref={editorRef} contentEditable suppressContentEditableWarning role="textbox" aria-label="Platform Email Message" aria-multiline="true" onInput={event => setBodyHtml(event.currentTarget.innerHTML)} style={{ minHeight: 210, padding: 13, outlineColor: "#ff6b35", lineHeight: 1.6 }} /></div></div>
      <div style={{ border: "1px dashed #cbd5e1", borderRadius: 12, padding: 12, display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, flexWrap: "wrap" }}><div><b style={{ fontSize: 13 }}><Paperclip size={14} style={{ verticalAlign: "-2px", marginRight: 5 }} />Attachments</b><div style={{ color: "#64748b", fontSize: 11, marginTop: 3 }}>PDF, Doc, Docx, Xls, Xlsx, JPG, PNG · Up To 10 Files, 10 Mb Each And 20 Mb Total</div></div><button type="button" onClick={() => fileInput.current?.click()} style={buttonStyle}>Browse Files</button><input ref={fileInput} type="file" multiple accept=".Pdf,.Doc,.Docx,.Xls,.Xlsx,.Jpg,.Jpeg,.Png" onChange={event => { setFiles(current => [...current, ...Array.from(event.target.files || [])]); event.target.value = ""; }} hidden /></div>
      {files.length > 0 && <div style={{ display: "grid", gap: 6 }}>{files.map((file, index) => <div key={`${file.name}-${index}`} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, border: "1px solid #e5eaf0", borderRadius: 9, padding: "8px 10px", fontSize: 12 }}><span><FileText size={14} style={{ marginRight: 6, verticalAlign: "-2px" }} />{file.name} · {(file.size / 1024 / 1024).toFixed(2)} MB</span><button type="button" onClick={() => setFiles(current => current.filter((_, fileIndex) => fileIndex !== index))} aria-label={`Remove ${file.name}`} style={linkButton}><X size={15} /></button></div>)}</div>}
      <div style={{ display: "flex", justifyContent: "flex-end", gap: 8, flexWrap: "wrap" }}><button type="button" onClick={() => setPreview(true)} style={buttonStyle}>Preview</button><button type="button" onClick={openInGmail} style={buttonStyle}>Open In Gmail</button></div>
      <div style={{ display: "flex", alignItems: "end", gap: 10, flexWrap: "wrap" }}><label style={labelStyle}>SamayaHR Destination<select value={pageKey} onChange={e => setPageKey(e.target.value)} style={inputStyle}>{Object.entries(routes).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></label><button type="button" onClick={insertLink} style={buttonStyle}>Insert Destination Link</button><button type="submit" disabled={saving || !settings?.senderConfigured} style={{ ...buttonStyle, color: "white", background: "#ff6b35", borderColor: "#ff6b35" }}><Send size={14} />{saving ? "Submitting…" : "Send Platform Email"}</button></div>
      {!settings?.senderConfigured && <p style={{ color: "#b42318", fontSize: 12 }}>Zoho Platform Email Is Not Configured. Set Zoho_Smtp_Host, Zoho_Smtp_Port, Zoho_Email_Username, And Zoho_Email_Password Before Sending.</p>}
    </form></section>}

    {tab === "templates" && <div style={{ display: "grid", gridTemplateColumns: "minmax(0,1fr) minmax(280px,380px)", gap: 14, alignItems: "start" }} className="platform-email-grid"><section style={cardStyle}><h2 style={h2}>Platform Templates</h2>{templates.length ? templates.map(item => <div key={item.id} style={{ display: "flex", justifyContent: "space-between", gap: 10, border: "1px solid #e5eaf0", borderRadius: 10, padding: 11, marginTop: 8 }}><div><b>{item.name}</b><div style={{ color: "#64748b", fontSize: 12 }}>{item.category} · {item.subject}</div></div><div style={{ display: "flex", gap: 5 }}><button onClick={() => setTemplate(item)} style={buttonStyle}>Edit</button><button onClick={() => delTemplate(item)} style={buttonStyle}>Delete</button></div></div>) : <p style={{ color: "#64748b" }}>No Platform Templates Have Been Created Yet.</p>}</section>
      <section style={cardStyle}><h2 style={h2}>{template.id ? "Edit Template" : "Create Template"}</h2><form onSubmit={saveTemplate} style={{ display: "grid", gap: 9 }}><label style={labelStyle}>Name<input value={template.name} onChange={e => setTemplate({ ...template, name: e.target.value })} style={inputStyle} required /></label><label style={labelStyle}>Category<input value={template.category} onChange={e => setTemplate({ ...template, category: e.target.value })} style={inputStyle} required /></label><label style={labelStyle}>Subject<input value={template.subject} onChange={e => setTemplate({ ...template, subject: e.target.value })} style={inputStyle} required /></label><label style={labelStyle}>Html Body<textarea rows={9} value={template.bodyHtml} onChange={e => setTemplate({ ...template, bodyHtml: e.target.value })} style={inputStyle} required /></label><p style={{ color: "#64748b", fontSize: 11, margin: 0 }}>Placeholders: {'{{Company Name}}'} and {'{{Application Link}}'}.</p><div style={{ display: "flex", gap: 7 }}><button type="submit" style={buttonStyle} disabled={saving}>{saving ? "Saving…" : "Save Template"}</button>{template.id && <button type="button" style={buttonStyle} onClick={() => setTemplate(emptyTemplate)}>Cancel</button>}</div></form></section></div>}
    {tab === "history" && <CommunicationHistory companyId={companyId ? Number(companyId) : null} />}
    {preview && <div role="dialog" aria-modal="true" aria-label="Platform Email Preview" onClick={() => setPreview(false)} style={{ position: "fixed", inset: 0, zIndex: 1100, background: "rgba(13,31,45,.56)", display: "grid", placeItems: "center", padding: 16 }}><section onClick={event => event.stopPropagation()} style={{ width: "min(720px,100%)", maxHeight: "88vh", overflow: "auto", background: "#fff", borderRadius: 16, padding: 20 }}><header style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}><h2 style={{ margin: 0, fontSize: 17, color: "#0d1f2d" }}>Email Preview</h2><button type="button" onClick={() => setPreview(false)} style={linkButton} aria-label="Close Preview"><X size={17} /></button></header><p><b>From:</b> {settings?.senderAddress || "SamayaHR Platform Sender"}</p><p><b>To:</b> {splitEmails(to).join(", ") || "No Recipients"}</p>{cc && <p><b>Cc:</b> {splitEmails(cc).join(", ")}</p>}{bcc && <p><b>Bcc:</b> {splitEmails(bcc).join(", ")}</p>}<p><b>Subject:</b> {subject || "No Subject"}</p><div style={{ borderTop: "1px solid #e5eaf0", paddingTop: 14 }} dangerouslySetInnerHTML={{ __html: bodyHtml }} />{files.length > 0 && <p style={{ color: "#64748b", fontSize: 12 }}><Paperclip size={13} /> {files.length} attachment{files.length === 1 ? "" : "s"}</p>}</section></div>}
    {tab === "settings" && <section style={cardStyle}><h2 style={h2}><Settings2 size={17} style={{ verticalAlign: "-3px", marginRight: 6 }} />Platform Email Settings</h2><p style={description}>Platform Email Settings Are Separate From Company Sender Accounts.</p><div style={{ display: "grid", gap: 9, maxWidth: 650 }}><div style={statusRow}><span>Platform Zoho Sender</span><b style={{ color: settings?.senderConfigured ? "#047857" : "#b42318" }}>{settings?.senderConfigured ? settings.senderAddress : "Not Configured"}</b></div><div style={statusRow}><span>Google OAuth Client</span><b>{settings?.googleOAuthConfigured ? "Configured" : "Not Configured"}</b></div><div style={statusRow}><span>Application Base URL</span><b style={{ overflowWrap: "anywhere" }}>{settings?.baseUrl || "Unavailable"}</b></div></div><p style={{ color: "#64748b", fontSize: 12, marginTop: 14 }}>Set Zoho_Smtp_Host, Zoho_Smtp_Port, Zoho_Email_Username, And Zoho_Email_Password For SamayaHR-Owned Platform Sending. Company Gmail OAuth Settings Are Used Only By Company Email Accounts.</p></section>}
    <style>{`@media(max-width:760px){.platform-email-grid{grid-template-columns:minmax(0,1fr)!important}}`}</style>
  </PageShell>;
}

const cardStyle = { background: "#fff", border: "1px solid #E5EAF0", borderRadius: 15, padding: "17px 19px", boxShadow: "0 3px 14px rgba(13,31,45,.035)" };
const h2 = { margin: 0, color: "#0D1F2D", fontSize: 16 };
const description = { margin: "5px 0 14px", color: "#64748B", fontSize: 12 };
const labelStyle = { display: "grid", gap: 5, color: "#1E3448", fontSize: 12, fontWeight: 700, minWidth: 0 };
const buttonStyle = { display: "inline-flex", alignItems: "center", justifyContent: "center", gap: 7, minHeight: 38, padding: "8px 12px", border: "1px solid #E5EAF0", borderRadius: 9, background: "#fff", color: "#1E3448", fontSize: 12, fontWeight: 750, cursor: "pointer", whiteSpace: "nowrap" };
const linkButton = { display: "inline-flex", alignItems: "center", gap: 5, padding: 0, border: 0, background: "transparent", color: "#3754DB", fontSize: 12, fontWeight: 750, cursor: "pointer" };
const statusRow = { display: "flex", justifyContent: "space-between", gap: 15, flexWrap: "wrap", border: "1px solid #E5EAF0", borderRadius: 9, padding: 11, fontSize: 12 };
