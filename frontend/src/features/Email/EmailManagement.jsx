import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { AlertCircle, CheckCircle2, ChevronRight, FileText, Mail, Paperclip, Pencil, RefreshCw, Send, Settings2, ShieldCheck, Users, X } from "lucide-react";
import api from "@/lib/apiClient";

const C = { navy: "#0D1F2D", slate: "#1E3448", coral: "#FF6B35", teal: "#00C2A8", page: "#F5F7FB", border: "#E5EAF0", muted: "#64748B", white: "#fff" };
const TABS = [
  ["dashboard", "Dashboard"], ["compose", "Compose"], ["senders", "Email accounts"],
  ["templates", "Templates"], ["history", "Email history"], ["permissions", "Permissions"],
];
const categoryChoices = ["GENERAL", "ANNOUNCEMENT", "OFFER", "ONBOARDING", "LEAVE", "ATTENDANCE", "PAYROLL", "SALARY_SLIP"];
const unwrap = response => response?.data?.data ?? response?.data ?? [];
const splitEmails = value => [...new Set(String(value || "").split(/[;,\n]+/).map(v => v.trim()).filter(Boolean))];
const htmlToText = value => {
  const node = document.createElement("div"); node.innerHTML = value || "";
  node.querySelectorAll("a[href]").forEach(link => { if (link.href && !link.textContent.includes(link.href)) link.append(` (${link.href})`); });
  return node.textContent || "";
};
const safeHtml = value => {
  const doc = new DOMParser().parseFromString(value || "", "text/html");
  doc.querySelectorAll("script,style,iframe,object,embed").forEach(node => node.remove());
  doc.body.querySelectorAll("*").forEach(node => [...node.attributes].forEach(attr => {
    if (/^on/i.test(attr.name)) node.removeAttribute(attr.name);
    if (["href", "src"].includes(attr.name.toLowerCase()) && /^\s*javascript:/i.test(attr.value)) node.removeAttribute(attr.name);
  }));
  return doc.body.innerHTML;
};
const dateText = value => value ? new Date(value).toLocaleString() : "—";

function Notice({ notice, clear }) {
  if (!notice) return null;
  const good = notice.type === "success";
  return <div role="status" style={{ display: "flex", alignItems: "flex-start", gap: 9, padding: "12px 14px", marginBottom: 16, color: good ? "#047857" : "#B42318", border: `1px solid ${good ? "#A7F3D0" : "#FECACA"}`, background: good ? "#ECFDF5" : "#FEF2F2", borderRadius: 12 }}>
    {good ? <CheckCircle2 size={17} /> : <AlertCircle size={17} />}<span style={{ flex: 1 }}>{notice.text}</span>
    <button onClick={clear} aria-label="Dismiss" style={{ border: 0, background: "transparent", color: "inherit", cursor: "pointer" }}><X size={15} /></button>
  </div>;
}

function Field({ label, children, hint }) {
  return <label style={{ display: "grid", gap: 6, minWidth: 0, color: C.slate, fontSize: 12, fontWeight: 700 }}>
    <span>{label}</span>{children}{hint && <small style={{ color: C.muted, fontWeight: 500 }}>{hint}</small>}
  </label>;
}

function Button({ children, onClick, disabled, kind = "secondary", type = "button" }) {
  const primary = kind === "primary";
  return <button type={type} disabled={disabled} onClick={onClick} style={{ display: "inline-flex", justifyContent: "center", alignItems: "center", gap: 8, minHeight: 40, padding: "9px 14px", borderRadius: 10, border: `1px solid ${primary ? C.coral : C.border}`, color: primary ? "#fff" : C.slate, background: primary ? C.coral : "#fff", fontWeight: 750, fontSize: 13, cursor: disabled ? "wait" : "pointer", opacity: disabled ? .58 : 1, whiteSpace: "nowrap" }}>{children}</button>;
}

function Card({ title, description, action, children }) {
  return <section style={{ background: C.white, border: `1px solid ${C.border}`, borderRadius: 16, padding: "18px 20px", boxShadow: "0 3px 14px rgba(13,31,45,.035)", minWidth: 0 }}>
    {(title || action) && <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 12, marginBottom: 16 }}><div>{title && <h2 style={{ color: C.navy, margin: 0, fontSize: 16 }}>{title}</h2>}{description && <p style={{ color: C.muted, margin: "5px 0 0", fontSize: 12 }}>{description}</p>}</div>{action}</div>}{children}
  </section>;
}

export default function EmailManagement({ currentPage }) {
  const role = String(localStorage.getItem("role") || "").toUpperCase();
  const canManage = ["SUPER_ADMIN", "SUPERADMIN", "COMPANY_ADMIN", "COMPANYADMIN"].includes(role);
  const canSend = canManage || role === "ADMIN";
  const [tab, setTab] = useState(currentPage === "ad_email" ? "compose" : "dashboard");
  const [accounts, setAccounts] = useState([]); const [templates, setTemplates] = useState([]);
  const [history, setHistory] = useState([]); const [drafts, setDrafts] = useState([]); const [employees, setEmployees] = useState([]); const [permissions, setPermissions] = useState([]);
  const [loading, setLoading] = useState(false); const [notice, setNotice] = useState(null);
  const [smtp, setSmtp] = useState({ displayName: "Company", senderEmail: "", replyToEmail: "", signatureHtml: "", host: "", port: "587", username: "", password: "" });
  const [editingAccount, setEditingAccount] = useState(null);
  const [templateForm, setTemplateForm] = useState({ id: null, name: "", subject: "", bodyHtml: "", category: "GENERAL", enabled: true });
  const [compose, setCompose] = useState({ senderAccountId: "", to: "", cc: "", bcc: "", subject: "", bodyHtml: "", category: "GENERAL" });
  const [activeDraftId, setActiveDraftId] = useState(null);
  const [files, setFiles] = useState([]); const [savedAttachments, setSavedAttachments] = useState([]); const [selectedEmployees, setSelectedEmployees] = useState([]);
  const [showPreview, setShowPreview] = useState(false); const [showCc, setShowCc] = useState(false); const [showBcc, setShowBcc] = useState(false);
  const [saving, setSaving] = useState(false); const [uploadProgress, setUploadProgress] = useState(0); const [busyId, setBusyId] = useState(null); const editor = useRef(null); const fileInput = useRef(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    const jobs = [api.get("/api/email/accounts"), api.get("/api/email/templates"), api.get("/api/email/history")];
    if (canSend) jobs.push(api.get("/api/email/employees"), api.get("/api/email/drafts"));
    if (canManage) jobs.push(api.get("/api/email/permissions"));
    try {
      const results = await Promise.all(jobs);
      setAccounts(unwrap(results[0])); setTemplates(unwrap(results[1])); setHistory(unwrap(results[2]));
      if (canSend) { setEmployees(unwrap(results[3])); setDrafts(unwrap(results[4])); }
      if (canManage) setPermissions(unwrap(results[5]));
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Could not load email management data. Check your connection and access." }); }
    finally { setLoading(false); }
  }, [canManage, canSend]);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => {
    const params = new URLSearchParams(window.location.search); const result = params.get("email_connect");
    if (!result) return;
    setNotice(result === "success" ? { type: "success", text: "Google confirmed the company Gmail connection." } : { type: "error", text: "Google connection did not complete. Please retry and approve the requested permission." });
    params.delete("email_connect"); const query = params.toString(); window.history.replaceState({}, "", `${window.location.pathname}${query ? `?${query}` : ""}`);
  }, []);
  useEffect(() => { if (editor.current && tab === "compose") editor.current.innerHTML = safeHtml(compose.bodyHtml); }, [tab]);

  const defaultAccount = useMemo(() => accounts.find(a => a.defaultSender) || accounts.find(a => a.status === "CONNECTED"), [accounts]);
  useEffect(() => { if (!compose.senderAccountId && defaultAccount) setCompose(c => ({ ...c, senderAccountId: String(defaultAccount.id) })); }, [defaultAccount, compose.senderAccountId]);
  const updateCompose = (key, value) => setCompose(c => ({ ...c, [key]: value }));
  const formDataFor = (state = compose, selectedFiles = files) => {
    const data = new FormData();
    const message = { senderAccountId: state.senderAccountId ? Number(state.senderAccountId) : null, to: splitEmails(state.to), cc: splitEmails(state.cc), bcc: splitEmails(state.bcc), subject: state.subject, bodyHtml: state.bodyHtml, category: state.category };
    data.append("message", new Blob([JSON.stringify(message)], { type: "application/json" }));
    selectedFiles.forEach(file => data.append("files", file));
    return data;
  };
  const saveDraft = async (quiet = false) => {
    setSaving(true);
    try {
      const path = activeDraftId ? `/api/email/drafts/${activeDraftId}` : "/api/email/drafts";
      const config = { headers: { "Content-Type": "multipart/form-data" }, onUploadProgress: event => setUploadProgress(event.total ? Math.round((event.loaded * 100) / event.total) : 0) };
      const response = activeDraftId
        ? await api.put(path, formDataFor(), config)
        : await api.post(path, formDataFor(), config);
      const saved = unwrap(response); setActiveDraftId(saved.id || activeDraftId); setSavedAttachments(saved.attachments || []); setUploadProgress(0);
      if (!quiet) setNotice({ type: "success", text: "Draft saved. You can continue editing it here." });
      await refresh(); return unwrap(response);
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Draft could not be saved." }); return null; }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const sendEmail = async () => {
    setSaving(true); setNotice(null);
    try {
      const path = activeDraftId ? `/api/email/drafts/${activeDraftId}/send` : "/api/email/send";
      const response = await api.post(path, formDataFor(), { headers: { "Content-Type": "multipart/form-data" }, onUploadProgress: event => setUploadProgress(event.total ? Math.round((event.loaded * 100) / event.total) : 0) });
      const sent = unwrap(response);
      if (sent.status === "SENT") { setNotice({ type: "success", text: "The provider accepted the email for submission. This does not confirm inbox delivery." }); setCompose({ senderAccountId: defaultAccount ? String(defaultAccount.id) : "", to: "", cc: "", bcc: "", subject: "", bodyHtml: "", category: "GENERAL" }); setFiles([]); setSavedAttachments([]); setSelectedEmployees([]); setActiveDraftId(null); if (editor.current) editor.current.innerHTML = ""; }
      else { setActiveDraftId(null); setSavedAttachments([]); setNotice({ type: "error", text: sent.failureReason || "The provider did not confirm submission. Your message remains in history as failed; retrying will create a new attempt." }); }
      await refresh();
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Email could not be sent. Your draft is still available." }); }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const openInGmail = async () => {
    if (!splitEmails(compose.to).length || !compose.subject.trim()) { setNotice({ type: "error", text: "Add a recipient and subject before opening Gmail." }); return; }
    const saved = await saveDraft(true); if (!saved) return;
    const currentSender = accounts.find(account => String(account.id) === String(compose.senderAccountId));
    const plainBody = htmlToText(`${compose.bodyHtml}${currentSender?.signatureHtml ? `<br><br>${currentSender.signatureHtml}` : ""}`);
    if (plainBody.length > 8000) { setNotice({ type: "error", text: "This message is too long to prefill safely in Gmail. Use direct sending or copy the saved draft from SamayaHR." }); return; }
    const params = new URLSearchParams({ view: "cm", fs: "1", to: splitEmails(compose.to).join(","), su: compose.subject, body: plainBody });
    if (splitEmails(compose.cc).length) params.set("cc", splitEmails(compose.cc).join(","));
    if (splitEmails(compose.bcc).length) params.set("bcc", splitEmails(compose.bcc).join(","));
    window.open(`https://mail.google.com/mail/?${params.toString()}`, "_blank", "noopener,noreferrer");
    setNotice({ type: "success", text: files.length || savedAttachments.length ? "Gmail opened with your draft. Attach the selected files in Gmail; opening Gmail does not send the message." : "Gmail opened with your draft. Review it there before sending; SamayaHR has not marked it as sent." });
  };
  const selectTemplate = id => {
    const value = templates.find(t => String(t.id) === id); if (!value) return;
    setCompose(c => ({ ...c, subject: value.subject, bodyHtml: safeHtml(value.bodyHtml), category: value.category || "GENERAL" }));
    if (editor.current) editor.current.innerHTML = safeHtml(value.bodyHtml);
  };
  const openDraft = draft => {
    setActiveDraftId(draft.id); setSavedAttachments(draft.attachments || []); setFiles([]); setCompose({ senderAccountId: String(draft.senderAccountId || defaultAccount?.id || ""), to: (draft.to || []).join(", "), cc: (draft.cc || []).join(", "), bcc: (draft.bcc || []).join(", "), subject: draft.subject || "", bodyHtml: safeHtml(draft.bodyHtml || ""), category: draft.category || "GENERAL" });
    if (editor.current) editor.current.innerHTML = safeHtml(draft.bodyHtml || ""); setTab("compose");
  };
  const connectGmail = async () => {
    try { const response = await api.get("/api/email/oauth/google/start", { params: { displayName: localStorage.getItem("companyName") || "Company Gmail" } }); window.location.assign(unwrap(response).authorizationUrl); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Google connection could not start. Check OAuth setup." }); }
  };
  const testSmtp = async () => {
    setSaving(true); setNotice(null);
    try { await api.post("/api/email/accounts/smtp/test", { ...smtp, port: Number(smtp.port) }); setNotice({ type: "success", text: "SMTP connection verified. Save the sender, then verify it in the account list." }); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "SMTP connection failed. Review the host, port, and credentials." }); }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const saveSmtp = async event => {
    event.preventDefault(); setSaving(true); setNotice(null);
    try { await api.post("/api/email/accounts/smtp", { ...smtp, port: Number(smtp.port) }); setSmtp(s => ({ ...s, password: "" })); setNotice({ type: "success", text: "SMTP sender saved. Verify the saved connection before selecting it to send." }); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "SMTP sender could not be saved." }); }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const accountAction = async (id, action) => {
    setBusyId(id); setNotice(null);
    try { if (action === "disconnect") await api.delete(`/api/email/accounts/${id}`); else await api.post(`/api/email/accounts/${id}/${action}`); setNotice({ type: "success", text: action === "verify" ? "Sender connection verified." : action === "default" ? "Default sender updated." : "Sender disconnected." }); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Sender account action failed." }); }
    finally { setBusyId(null); }
  };
  const saveAccountProfile = async event => {
    event.preventDefault(); if (!editingAccount) return; setSaving(true); setNotice(null);
    try { await api.put(`/api/email/accounts/${editingAccount.id}/profile`, { displayName: editingAccount.displayName, replyToEmail: editingAccount.replyToEmail, signatureHtml: editingAccount.signatureHtml }); setNotice({ type: "success", text: "Sender display name, reply-to address, and signature updated." }); setEditingAccount(null); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Sender profile could not be updated." }); }
    finally { setSaving(false); }
  };
  const saveTemplate = async event => {
    event.preventDefault(); setSaving(true); setNotice(null);
    try { const payload = { name: templateForm.name, subject: templateForm.subject, bodyHtml: templateForm.bodyHtml, category: templateForm.category, enabled: templateForm.enabled };
      if (templateForm.id) await api.put(`/api/email/templates/${templateForm.id}`, payload); else await api.post("/api/email/templates", payload);
      setTemplateForm({ id: null, name: "", subject: "", bodyHtml: "", category: "GENERAL", enabled: true }); setNotice({ type: "success", text: "Template saved." }); await refresh();
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Template could not be saved." }); }
    finally { setSaving(false); }
  };
  const savePermission = async permission => {
    setBusyId(permission.role); setNotice(null);
    try { await api.put("/api/email/permissions", permission); setNotice({ type: "success", text: `${permission.role} email permissions updated.` }); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Permission update failed." }); }
    finally { setBusyId(null); }
  };
  const downloadAttachment = async (messageId, attachment) => {
    try { const response = await api.get(`/api/email/messages/${messageId}/attachments/${attachment.id}`, { responseType: "blob" }); const url = URL.createObjectURL(response.data); const link = document.createElement("a"); link.href = url; link.download = attachment.fileName; link.click(); URL.revokeObjectURL(url); }
    catch { setNotice({ type: "error", text: "This attachment is unavailable or your access has changed." }); }
  };
  const addSelectedEmployees = () => {
    const chosen = employees.filter(e => selectedEmployees.includes(e.id)).map(e => e.email);
    updateCompose("to", [...new Set([...splitEmails(compose.to), ...chosen])].join(", ")); setSelectedEmployees([]);
  };
  const selectDepartment = department => {
    const chosen = employees.filter(e => e.department === department).map(e => e.id);
    setSelectedEmployees(current => [...new Set([...current, ...chosen])]);
  };
  const deleteDraft = async id => {
    try { await api.delete(`/api/email/drafts/${id}`); if (activeDraftId === id) { setActiveDraftId(null); setSavedAttachments([]); }
      setNotice({ type: "success", text: "Draft deleted." }); await refresh();
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Draft could not be deleted." }); }
  };
  const removeFile = index => setFiles(current => current.filter((_, i) => i !== index));
  const removeSavedAttachment = async attachment => {
    if (!activeDraftId) return;
    try { await api.delete(`/api/email/drafts/${activeDraftId}/attachments/${attachment.id}`); setSavedAttachments(current => current.filter(file => file.id !== attachment.id)); setNotice({ type: "success", text: "Draft attachment removed." }); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Attachment could not be removed." }); }
  };
  const toolbar = (command, value) => { editor.current?.focus(); document.execCommand(command, false, value); updateCompose("bodyHtml", safeHtml(editor.current?.innerHTML || "")); };

  const pageTitle = currentPage === "ad_email" ? "Email composer" : "Email management";
  return <main style={{ maxWidth: 1320, padding: "20px clamp(14px, 3vw, 28px) 40px", margin: "0 auto", color: C.navy, minWidth: 0 }}>
    <header style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 14, flexWrap: "wrap", marginBottom: 18 }}>
      <div><div style={{ color: C.coral, fontWeight: 800, fontSize: 11, textTransform: "uppercase", letterSpacing: ".12em" }}>Communication</div><h1 style={{ fontSize: 26, margin: "4px 0 0", color: C.navy }}>{pageTitle}</h1><p style={{ margin: "5px 0 0", color: C.muted }}>Send and track company email from your authorized sender accounts.</p></div>
      <Button onClick={refresh} disabled={loading}><RefreshCw size={15} />{loading ? "Refreshing" : "Refresh"}</Button>
    </header>
    <Notice notice={notice} clear={() => setNotice(null)} />
    <nav aria-label="Email management" style={{ display: "flex", gap: 5, overflowX: "auto", padding: 5, marginBottom: 16, border: `1px solid ${C.border}`, borderRadius: 12, background: C.white }}>
      {TABS.filter(([key]) => (canManage || ["dashboard", "compose", "history"].includes(key)) && (canSend || ["dashboard", "history"].includes(key))).map(([key, label]) => <button key={key} onClick={() => setTab(key)} style={{ border: 0, borderRadius: 8, padding: "9px 12px", background: tab === key ? C.navy : "transparent", color: tab === key ? "#fff" : C.muted, fontSize: 12, fontWeight: 750, cursor: "pointer", whiteSpace: "nowrap" }}>{label}</button>)}
    </nav>

    {tab === "dashboard" && <div style={{ display: "grid", gap: 16 }}>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(160px,1fr))", gap: 12 }}>
        {[["Sent", history.filter(m => m.status === "SENT").length, C.teal], ["Failed", history.filter(m => m.status === "FAILED").length, "#DC2626"], ["Drafts", drafts.length, C.coral], ["Connected senders", accounts.filter(a => a.status === "CONNECTED").length, C.slate]].map(([label, value, color]) => <div key={label} style={{ background: C.white, border: `1px solid ${C.border}`, borderRadius: 14, padding: 16 }}><div style={{ color: C.muted, fontSize: 12, fontWeight: 700 }}>{label}</div><div style={{ color, fontSize: 27, fontWeight: 850, marginTop: 7 }}>{value}</div></div>)}
      </div>
      <Card title="Recent email activity" description="Sent means the email provider accepted submission; inbox delivery is not inferred." action={<Button onClick={() => setTab("history")}>View history <ChevronRight size={14} /></Button>}>
        <MessageTable rows={history.slice(0, 6)} downloadAttachment={downloadAttachment} />
      </Card>
      {canSend && <Card title="Continue a draft" description="Your saved drafts are available only to their creator.">
        {drafts.length ? <div style={{ display: "grid", gap: 8 }}>{drafts.slice(0, 5).map(draft => <button key={draft.id} onClick={() => openDraft(draft)} style={{ border: `1px solid ${C.border}`, borderRadius: 10, background: "#fff", padding: 12, display: "flex", textAlign: "left", justifyContent: "space-between", gap: 10, cursor: "pointer" }}><span><b>{draft.subject || "Untitled draft"}</b><small style={{ display: "block", color: C.muted }}>{(draft.to || []).join(", ") || "No recipients yet"}</small></span><Pencil size={15} color={C.coral} /></button>)}</div> : <p style={{ color: C.muted, margin: 0 }}>No saved drafts.</p>}
      </Card>}
    </div>}

    {tab === "compose" && <div style={{ display: "grid", gridTemplateColumns: "minmax(0,1fr) minmax(250px,320px)", gap: 16, alignItems: "start" }} className="email-compose-layout">
      <Card title="Compose email" description="Review the recipients and message before sending.">
        <div style={{ display: "grid", gap: 13 }}>
          <Field label="From"><select value={compose.senderAccountId} onChange={e => updateCompose("senderAccountId", e.target.value)} style={inputStyle} required><option value="">Choose a verified sender</option>{accounts.filter(a => a.status === "CONNECTED").map(a => <option key={a.id} value={a.id}>{a.displayName} · {a.senderEmail}{a.defaultSender ? " (default)" : ""}</option>)}</select></Field>
          {!accounts.some(a => a.status === "CONNECTED") && <div style={calloutStyle}>Connect and verify an email account before sending. You can still save a draft or open a prepared message in Gmail.</div>}
          <Field label="To" hint="Enter one or more email addresses separated by commas, or choose employees on the right."><textarea rows={2} value={compose.to} onChange={e => updateCompose("to", e.target.value)} placeholder="name@company.com, another@example.com" style={inputStyle} /></Field>
          <div style={{ display: "flex", gap: 15 }}><button onClick={() => setShowCc(v => !v)} style={textButton}>Add CC</button><button onClick={() => setShowBcc(v => !v)} style={textButton}>Add BCC</button></div>
          {showCc && <Field label="CC"><textarea rows={2} value={compose.cc} onChange={e => updateCompose("cc", e.target.value)} style={inputStyle} /></Field>}
          {showBcc && <Field label="BCC"><textarea rows={2} value={compose.bcc} onChange={e => updateCompose("bcc", e.target.value)} style={inputStyle} /></Field>}
          <div style={{ display: "grid", gridTemplateColumns: "minmax(140px,220px) minmax(0,1fr)", gap: 12 }}><Field label="Category"><select value={compose.category} onChange={e => updateCompose("category", e.target.value)} style={inputStyle}>{categoryChoices.map(c => <option key={c}>{c}</option>)}</select></Field><Field label="Subject"><input maxLength={255} value={compose.subject} onChange={e => updateCompose("subject", e.target.value)} style={inputStyle} placeholder="Email subject" /></Field></div>
          <div><div style={{ display: "flex", flexWrap: "wrap", gap: 6, padding: 7, border: `1px solid ${C.border}`, borderBottom: 0, borderRadius: "10px 10px 0 0", background: "#FAFBFC" }}>
            {[ ["bold", "Bold"], ["italic", "Italic"], ["insertUnorderedList", "Bullets"], ["insertOrderedList", "Numbered"] ].map(([command, label]) => <button key={command} type="button" onClick={() => toolbar(command)} style={toolbarButton}>{label}</button>)}
            <button type="button" onClick={() => { const href = window.prompt("Link address (https:// or mailto:)"); if (href && /^(https:\/\/|mailto:)/i.test(href)) toolbar("createLink", href); }} style={toolbarButton}>Link</button>
            <select aria-label="Insert SamayaHR page link" defaultValue="" onChange={e => { const key = e.target.value; if (!key) return; const labels = { em_home: "Open SamayaHR", em_docs: "View my documents", em_pay: "View my payslips", em_leave: "Open leave management", em_time: "View my attendance" }; toolbar("createLink", `${window.location.origin}/?page=${key}`); e.target.value = ""; }} style={{ ...inputStyle, width: "auto", minHeight: 29, padding: "4px 6px", fontSize: 11 }}><option value="">Insert SamayaHR link</option><option value="em_home">Employee home</option><option value="em_docs">My documents</option><option value="em_pay">My payslips</option><option value="em_leave">Leave management</option><option value="em_time">Attendance</option></select>
          </div><div ref={editor} contentEditable suppressContentEditableWarning role="textbox" aria-label="Email message" aria-multiline="true" onInput={e => updateCompose("bodyHtml", safeHtml(e.currentTarget.innerHTML))} style={{ minHeight: 220, padding: 13, border: `1px solid ${C.border}`, borderRadius: "0 0 10px 10px", outlineColor: C.coral, background: "#fff", lineHeight: 1.6 }} /></div>
          <div style={{ border: `1px dashed ${C.border}`, borderRadius: 12, padding: 12, display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, flexWrap: "wrap" }}><div><b style={{ fontSize: 13 }}><Paperclip size={14} style={{ verticalAlign: "-2px", marginRight: 5 }} />Attachments</b><div style={{ color: C.muted, fontSize: 11, marginTop: 3 }}>PDF, DOC, DOCX, XLS, XLSX, JPG, PNG · 10 MB each · 20 MB total</div></div><Button onClick={() => fileInput.current?.click()}>Browse files</Button><input ref={fileInput} type="file" multiple accept=".pdf,.doc,.docx,.xls,.xlsx,.jpg,.jpeg,.png" onChange={e => setFiles(current => [...current, ...Array.from(e.target.files || [])])} hidden /></div>
          {(files.length > 0 || savedAttachments.length > 0) && <div style={{ display: "grid", gap: 6 }}>{savedAttachments.map(file => <div key={`saved-${file.id}`} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, border: `1px solid ${C.border}`, borderRadius: 9, padding: "8px 10px", fontSize: 12 }}><span><FileText size={14} style={{ marginRight: 6, verticalAlign: "-2px" }} />{file.fileName} · {(file.fileSize / 1024 / 1024).toFixed(2)} MB</span><button onClick={() => removeSavedAttachment(file)} aria-label={`Remove ${file.fileName}`} style={textButton}><X size={15} /></button></div>)}{files.map((file, index) => <div key={`${file.name}-${index}`} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, border: `1px solid ${C.border}`, borderRadius: 9, padding: "8px 10px", fontSize: 12 }}><span><FileText size={14} style={{ marginRight: 6, verticalAlign: "-2px" }} />{file.name} · {(file.size / 1024 / 1024).toFixed(2)} MB</span><button onClick={() => removeFile(index)} aria-label={`Remove ${file.name}`} style={textButton}><X size={15} /></button></div>)}</div>}
          {saving && files.length > 0 && <div role="status" style={{ color: C.muted, fontSize: 11 }}>Uploading attachments: {uploadProgress}%</div>}
          <div style={{ display: "flex", gap: 8, justifyContent: "flex-end", flexWrap: "wrap", borderTop: `1px solid ${C.border}`, paddingTop: 13 }}><Button onClick={() => setShowPreview(true)}>Preview</Button><Button onClick={() => saveDraft()} disabled={saving}>{saving ? "Saving…" : "Save draft"}</Button><Button onClick={openInGmail} disabled={saving}>Open in Gmail</Button><Button kind="primary" onClick={sendEmail} disabled={saving || !accounts.some(a => a.status === "CONNECTED")}><Send size={14} />{saving ? "Working…" : "Send email"}</Button></div>
        </div>
      </Card>
      <div style={{ display: "grid", gap: 14 }}>
        <Card title="Use a template"><Field label="Select template"><select defaultValue="" onChange={e => selectTemplate(e.target.value)} style={inputStyle}><option value="">Choose a template</option>{templates.filter(t => t.enabled).map(t => <option key={t.id} value={t.id}>{t.name}</option>)}</select></Field><p style={{ fontSize: 11, color: C.muted, margin: "10px 0 0" }}>You can edit the subject and message after applying a template.</p></Card>
        <Card title={<span><Users size={16} style={{ verticalAlign: "-3px", marginRight: 6 }} />Employees</span>} description="Only employees in your company are listed.">
          <div style={{ display: "flex", gap: 6, marginBottom: 8 }}><select aria-label="Select a department" defaultValue="" onChange={e => { if (e.target.value) selectDepartment(e.target.value); e.target.value = ""; }} style={{ ...inputStyle, minWidth: 0 }}><option value="">Select department</option>{[...new Set(employees.map(e => e.department).filter(Boolean))].sort().map(department => <option key={department}>{department}</option>)}</select><Button onClick={addSelectedEmployees} disabled={!selectedEmployees.length}>Add selected</Button></div>
          <input aria-label="Search employees" placeholder="Search name, email, department" onChange={e => { const q = e.target.value.toLowerCase(); document.querySelectorAll("[data-email-employee]").forEach(row => { row.style.display = row.textContent.toLowerCase().includes(q) ? "flex" : "none"; }); }} style={{ ...inputStyle, marginBottom: 8 }} />
          <div style={{ maxHeight: 235, overflow: "auto", display: "grid", gap: 4 }}>{employees.map(person => <label data-email-employee key={person.id} style={{ display: "flex", alignItems: "flex-start", gap: 8, padding: "7px 2px", borderBottom: `1px solid ${C.border}`, fontSize: 11, cursor: "pointer" }}><input type="checkbox" checked={selectedEmployees.includes(person.id)} onChange={e => setSelectedEmployees(current => e.target.checked ? [...current, person.id] : current.filter(id => id !== person.id))} /><span style={{ minWidth: 0 }}><b style={{ display: "block" }}>{person.name}</b><span style={{ color: C.muted }}>{person.email} · {person.department || "No department"}</span></span></label>)}</div>
          <Button onClick={addSelectedEmployees} disabled={!selectedEmployees.length} style={{ marginTop: 10 }}>Add selected recipients</Button>
        </Card>
        <Card title="Saved drafts" description="Choose a draft to continue editing.">{drafts.length ? drafts.slice(0, 5).map(d => <div key={d.id} style={{ display: "flex", alignItems: "center", gap: 4, marginBottom: 6 }}><button onClick={() => openDraft(d)} style={{ ...draftButton, marginBottom: 0, flex: 1 }}><span><b>{d.subject || "Untitled"}</b><small style={{ display: "block", color: C.muted }}>{(d.to || []).join(", ") || "No recipients"}</small></span><Pencil size={14} color={C.coral} /></button><button onClick={() => deleteDraft(d.id)} aria-label="Delete draft" style={textButton}><X size={15} /></button></div>) : <p style={{ color: C.muted, fontSize: 12, margin: 0 }}>No saved drafts.</p>}</Card>
      </div>
    </div>}

    {tab === "senders" && canManage && <div style={{ display: "grid", gap: 16 }}>
      <Card title="Connected sender accounts" description="Credentials and OAuth tokens stay on the server and are never returned to this page.">
        {editingAccount && <form onSubmit={saveAccountProfile} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(190px,1fr))", gap: 10, marginTop: 14, borderTop: `1px solid ${C.border}`, paddingTop: 14 }}><Field label="Display name"><input value={editingAccount.displayName} onChange={e => setEditingAccount({ ...editingAccount, displayName: e.target.value })} style={inputStyle} required /></Field><Field label="Reply-to address"><input type="email" value={editingAccount.replyToEmail} onChange={e => setEditingAccount({ ...editingAccount, replyToEmail: e.target.value })} style={inputStyle} /></Field><Field label="Email signature (HTML supported)"><textarea rows={3} value={editingAccount.signatureHtml} onChange={e => setEditingAccount({ ...editingAccount, signatureHtml: e.target.value })} style={inputStyle} /></Field><div style={{ alignSelf: "end", display: "flex", gap: 7 }}><Button type="submit" disabled={saving}>Save profile</Button><Button onClick={() => setEditingAccount(null)}>Cancel</Button></div></form>}
      </Card>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(min(100%,360px),1fr))", gap: 16 }}>
        <Card title="Connect Gmail or Google Workspace" description="Use Google’s OAuth screen. SamayaHR never asks for your Google password."><p style={{ color: C.muted, fontSize: 12, lineHeight: 1.55 }}>Grant the Gmail send permission to connect a company mailbox. You can disconnect the account here at any time.</p><Button kind="primary" onClick={connectGmail}>Connect Gmail</Button></Card>
        <Card title="Configure SMTP sender" description="Use a provider authorized to send for this email address.">
          <form onSubmit={saveSmtp} style={{ display: "grid", gridTemplateColumns: "repeat(2,minmax(0,1fr))", gap: 10 }}>
            <Field label="Display name"><input value={smtp.displayName} onChange={e => setSmtp({ ...smtp, displayName: e.target.value })} style={inputStyle} required /></Field><Field label="Sender email"><input type="email" value={smtp.senderEmail} onChange={e => setSmtp({ ...smtp, senderEmail: e.target.value })} style={inputStyle} required /></Field>
            <Field label="Reply-to address"><input type="email" value={smtp.replyToEmail} onChange={e => setSmtp({ ...smtp, replyToEmail: e.target.value })} style={inputStyle} /></Field><Field label="SMTP host"><input value={smtp.host} onChange={e => setSmtp({ ...smtp, host: e.target.value })} style={inputStyle} required /></Field>
            <Field label="Port"><input type="number" value={smtp.port} onChange={e => setSmtp({ ...smtp, port: e.target.value })} style={inputStyle} required /></Field><Field label="Username"><input value={smtp.username} onChange={e => setSmtp({ ...smtp, username: e.target.value })} style={inputStyle} required /></Field>
            <Field label="Password / app password"><input type="password" autoComplete="new-password" value={smtp.password} onChange={e => setSmtp({ ...smtp, password: e.target.value })} style={inputStyle} required /></Field><Field label="Email signature (HTML supported)"><textarea rows={3} value={smtp.signatureHtml} onChange={e => setSmtp({ ...smtp, signatureHtml: e.target.value })} style={inputStyle} /></Field><div style={{ alignSelf: "end", display: "flex", gap: 6, flexWrap: "wrap" }}><Button type="button" onClick={testSmtp} disabled={saving}>Test</Button><Button type="submit" disabled={saving}>Save sender</Button></div>
          </form>
        </Card>
      </div>
      <Card title="Provider setup required" description="The Google OAuth client and a 32 byte encryption key are deployment secrets, not values entered in this screen."><code style={{ display: "block", overflowWrap: "anywhere", whiteSpace: "pre-wrap", color: C.slate, fontSize: 11 }}>APP_GOOGLE_CLIENT_ID · APP_GOOGLE_CLIENT_SECRET · APP_GOOGLE_REDIRECT_URI · APP_EMAIL_CREDENTIALS_KEY</code></Card>
    </div>}

    {tab === "templates" && canManage && <div style={{ display: "grid", gridTemplateColumns: "minmax(0,1fr) minmax(280px,380px)", gap: 16, alignItems: "start" }} className="email-two-col">
      <Card title="Company templates" description="Templates belong to this company and are editable before sending.">{templates.length ? <div style={{ display: "grid", gap: 8 }}>{templates.map(t => <div key={t.id} style={{ display: "flex", justifyContent: "space-between", gap: 10, border: `1px solid ${C.border}`, borderRadius: 10, padding: 12 }}><div><b>{t.name}</b><span style={badgeStyle}>{t.category}</span><div style={{ color: C.muted, fontSize: 12, marginTop: 3 }}>{t.subject}</div></div><div style={{ display: "flex", gap: 5 }}><Button onClick={() => setTemplateForm(t)}>Edit</Button><Button onClick={async () => { if (!window.confirm(`Delete “${t.name}”?`)) return; try { await api.delete(`/api/email/templates/${t.id}`); setNotice({ type: "success", text: "Template deleted." }); await refresh(); } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Template could not be deleted." }); } }}>Delete</Button></div></div>)}</div> : <p style={{ color: C.muted, margin: 0 }}>No templates have been created yet.</p>}</Card>
      <Card title={templateForm.id ? "Edit template" : "Create template"}><form onSubmit={saveTemplate} style={{ display: "grid", gap: 10 }}><Field label="Name"><input value={templateForm.name} onChange={e => setTemplateForm({ ...templateForm, name: e.target.value })} style={inputStyle} required /></Field><Field label="Category"><select value={templateForm.category} onChange={e => setTemplateForm({ ...templateForm, category: e.target.value })} style={inputStyle}>{categoryChoices.map(c => <option key={c}>{c}</option>)}</select></Field><Field label="Subject"><input value={templateForm.subject} onChange={e => setTemplateForm({ ...templateForm, subject: e.target.value })} style={inputStyle} required /></Field><Field label="Message body (HTML supported)"><textarea rows={9} value={templateForm.bodyHtml} onChange={e => setTemplateForm({ ...templateForm, bodyHtml: e.target.value })} style={inputStyle} required /></Field><p style={{ margin: 0, color: C.muted, fontSize: 11 }}>Supported placeholders: {'{{Employee Name}}'}, {'{{Company Name}}'}, {'{{Employee ID}}'}, {'{{Department}}'}, {'{{Designation}}'}, {'{{Joining Date}}'}, {'{{Application Link}}'}.</p><div style={{ display: "flex", gap: 8 }}><Button type="submit" kind="primary" disabled={saving}>{saving ? "Saving…" : "Save template"}</Button>{templateForm.id && <Button onClick={() => setTemplateForm({ id: null, name: "", subject: "", bodyHtml: "", category: "GENERAL", enabled: true })}>Cancel</Button>}</div></form></Card>
    </div>}

    {tab === "history" && <Card title="Email history" description="Status is based on provider submission responses. Delivery events are not currently collected."><MessageTable rows={history} downloadAttachment={downloadAttachment} /></Card>}

    {tab === "permissions" && canManage && <Card title="Role sending permissions" description="These checks are enforced by the backend for each send request."><div style={{ display: "grid", gap: 12 }}>{permissions.map(permission => <PermissionEditor key={permission.role} permission={permission} saving={busyId === permission.role} onSave={savePermission} />)}</div></Card>}

    {showPreview && <div role="dialog" aria-modal="true" aria-label="Email preview" onClick={() => setShowPreview(false)} style={{ position: "fixed", inset: 0, zIndex: 1000, background: "rgba(13,31,45,.52)", display: "grid", placeItems: "center", padding: 16 }}><div onClick={e => e.stopPropagation()} style={{ background: "#fff", borderRadius: 16, width: "min(760px,100%)", maxHeight: "90vh", overflow: "auto", padding: 20 }}><div style={{ display: "flex", justifyContent: "space-between", gap: 10 }}><h2 style={{ margin: 0 }}>Email preview</h2><button onClick={() => setShowPreview(false)} style={textButton}><X /></button></div><hr style={{ border: 0, borderTop: `1px solid ${C.border}`, margin: "14px 0" }} /><p><b>From:</b> {accounts.find(a => String(a.id) === String(compose.senderAccountId))?.senderEmail || "Choose a sender"}</p><p><b>To:</b> {splitEmails(compose.to).join(", ") || "No recipients"}</p><p><b>Subject:</b> {compose.subject || "No subject"}</p><div style={{ borderTop: `1px solid ${C.border}`, paddingTop: 14 }} dangerouslySetInnerHTML={{ __html: safeHtml(`${compose.bodyHtml}${accounts.find(a => String(a.id) === String(compose.senderAccountId))?.signatureHtml ? `<br><br>${accounts.find(a => String(a.id) === String(compose.senderAccountId))?.signatureHtml}` : ""}`) }} /></div></div>}
    <style>{`@media(max-width:850px){.email-compose-layout,.email-two-col{grid-template-columns:minmax(0,1fr)!important}} @media(max-width:520px){.email-compose-layout{display:flex!important;flex-direction:column}.email-compose-layout>*,.email-two-col>*{width:100%}}`}</style>
  </main>;
}

function MessageTable({ rows, downloadAttachment }) {
  if (!rows?.length) return <div style={{ padding: 24, textAlign: "center", color: C.muted }}>No email activity yet.</div>;
  return <div style={{ overflowX: "auto" }}><table style={{ width: "100%", minWidth: 720, borderCollapse: "collapse", fontSize: 12 }}><thead><tr style={{ textAlign: "left", color: C.muted, borderBottom: `1px solid ${C.border}` }}>{["Status", "To", "Subject", "Sender", "Attachments", "Date"].map(v => <th key={v} style={{ padding: "10px 8px" }}>{v}</th>)}</tr></thead><tbody>{rows.map(row => <tr key={row.id} style={{ borderBottom: `1px solid ${C.border}`, verticalAlign: "top" }}><td style={{ padding: "11px 8px" }}><span style={{ ...badgeStyle, margin: 0, color: row.status === "SENT" ? "#047857" : row.status === "FAILED" ? "#B42318" : C.slate, background: row.status === "SENT" ? "#ECFDF5" : row.status === "FAILED" ? "#FEF2F2" : "#F1F5F9" }}>{row.status}</span>{row.failureReason && <small style={{ display: "block", color: "#B42318", maxWidth: 180 }}>{row.failureReason}</small>}</td><td style={{ padding: "11px 8px", maxWidth: 220, overflowWrap: "anywhere" }}>{(row.to || []).join(", ")}</td><td style={{ padding: "11px 8px" }}><b>{row.subject}</b><small style={{ display: "block", color: C.muted }}>{row.category}</small></td><td style={{ padding: "11px 8px" }}>{row.senderName}<small style={{ display: "block", color: C.muted }}>{row.senderEmail}</small></td><td style={{ padding: "11px 8px" }}>{(row.attachments || []).map(file => <button key={file.id} onClick={() => downloadAttachment(row.id, file)} style={{ ...textButton, display: "block", marginBottom: 4 }}><Paperclip size={12} /> {file.fileName}</button>)}</td><td style={{ padding: "11px 8px", whiteSpace: "nowrap" }}>{dateText(row.sentAt || row.createdAt)}</td></tr>)}</tbody></table></div>;
}

function PermissionEditor({ permission, onSave, saving }) {
  const [canSend, setCanSend] = useState(permission.canSend); const [categories, setCategories] = useState(permission.categories || []);
  useEffect(() => { setCanSend(permission.canSend); setCategories(permission.categories || []); }, [permission]);
  return <div style={{ border: `1px solid ${C.border}`, borderRadius: 12, padding: 14 }}><div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, flexWrap: "wrap" }}><div><b>{permission.role === "HR" ? "Human Resources" : permission.role === "FINANCE" ? "Finance" : "Admin"}</b><div style={{ color: C.muted, fontSize: 11 }}>Choose which categories this role may send.</div></div><label style={{ display: "flex", alignItems: "center", gap: 7, fontSize: 12 }}><input type="checkbox" checked={canSend} onChange={e => setCanSend(e.target.checked)} />Can send email</label></div><div style={{ display: "flex", flexWrap: "wrap", gap: 8, margin: "12px 0" }}>{categoryChoices.map(category => <label key={category} style={{ display: "flex", gap: 5, alignItems: "center", border: `1px solid ${C.border}`, borderRadius: 20, padding: "5px 8px", fontSize: 10 }}><input type="checkbox" checked={categories.includes(category)} onChange={e => setCategories(v => e.target.checked ? [...v, category] : v.filter(x => x !== category))} />{category}</label>)}</div><Button onClick={() => onSave({ role: permission.role, canSend, categories })} disabled={saving}>{saving ? "Saving…" : "Save permissions"}</Button></div>;
}

const inputStyle = { width: "100%", boxSizing: "border-box", border: `1px solid ${C.border}`, borderRadius: 9, padding: "10px 11px", fontSize: 13, color: C.navy, background: "#fff", outlineColor: C.coral };
const textButton = { display: "inline-flex", alignItems: "center", gap: 5, padding: 3, border: 0, background: "transparent", color: C.coral, fontSize: 12, fontWeight: 750, cursor: "pointer" };
const toolbarButton = { border: `1px solid ${C.border}`, background: "#fff", color: C.slate, borderRadius: 7, padding: "5px 8px", fontSize: 11, fontWeight: 700, cursor: "pointer" };
const badgeStyle = { display: "inline-block", color: C.slate, background: "#EEF2F7", borderRadius: 999, marginLeft: 8, padding: "3px 7px", fontSize: 10, fontWeight: 750 };
const calloutStyle = { background: "#FFF7ED", border: "1px solid #FED7AA", color: "#9A3412", padding: 11, borderRadius: 10, fontSize: 12 };
const draftButton = { display: "flex", textAlign: "left", alignItems: "center", justifyContent: "space-between", gap: 8, width: "100%", border: `1px solid ${C.border}`, background: "#fff", borderRadius: 9, padding: 10, marginBottom: 7, cursor: "pointer" };
