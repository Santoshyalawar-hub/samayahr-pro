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
  return <div role="status" style={{ display: "flex", alignItems: "flex-start", gap: 9, padding: "12px 14px", marginBottom: 16, color: good ? "#047857" : "#b42318", border: `1px solid ${good ? "#a7f3d0" : "#fecaca"}`, background: good ? "#ecfdf5" : "#fef2f2", borderRadius: 12 }}>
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
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Could Not Load Email Management Data. Check Your Connection And Access." }); }
    finally { setLoading(false); }
  }, [canManage, canSend]);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => {
    const params = new URLSearchParams(window.location.search); const result = params.get("email_connect");
    if (!result) return;
    setNotice(result === "success" ? { type: "success", text: "Google Confirmed The Company Gmail Connection." } : { type: "error", text: "Google Connection Did Not Complete. Please Retry And Approve The Requested Permission." });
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
      if (!quiet) setNotice({ type: "success", text: "Draft Saved. You Can Continue Editing It Here." });
      await refresh(); return unwrap(response);
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Draft Could Not Be Saved." }); return null; }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const sendEmail = async () => {
    setSaving(true); setNotice(null);
    try {
      const path = activeDraftId ? `/api/email/drafts/${activeDraftId}/send` : "/api/email/send";
      const response = await api.post(path, formDataFor(), { headers: { "Content-Type": "multipart/form-data" }, onUploadProgress: event => setUploadProgress(event.total ? Math.round((event.loaded * 100) / event.total) : 0) });
      const sent = unwrap(response);
      if (sent.status === "SENT") { setNotice({ type: "success", text: "The Provider Accepted The Email For Submission. This Does Not Confirm Inbox Delivery." }); setCompose({ senderAccountId: defaultAccount ? String(defaultAccount.id) : "", to: "", cc: "", bcc: "", subject: "", bodyHtml: "", category: "GENERAL" }); setFiles([]); setSavedAttachments([]); setSelectedEmployees([]); setActiveDraftId(null); if (editor.current) editor.current.innerHTML = ""; }
      else { setActiveDraftId(null); setSavedAttachments([]); setNotice({ type: "error", text: sent.failureReason || "The Provider Did Not Confirm Submission. Your Message Remains In History As Failed; Retrying Will Create A New Attempt." }); }
      await refresh();
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Email Could Not Be Sent. Your Draft Is Still Available." }); }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const openInGmail = async () => {
    if (!splitEmails(compose.to).length || !compose.subject.trim()) { setNotice({ type: "error", text: "Add A Recipient And Subject Before Opening Gmail." }); return; }
    const saved = await saveDraft(true); if (!saved) return;
    const currentSender = accounts.find(account => String(account.id) === String(compose.senderAccountId));
    const plainBody = htmlToText(`${compose.bodyHtml}${currentSender?.signatureHtml ? `<br><br>${currentSender.signatureHtml}` : ""}`);
    if (plainBody.length > 8000) { setNotice({ type: "error", text: "This Message Is Too Long To Prefill Safely In Gmail. Use Direct Sending Or Copy The Saved Draft From The Email Page." }); return; }
    const params = new URLSearchParams({ view: "cm", fs: "1", to: splitEmails(compose.to).join(","), su: compose.subject, body: plainBody });
    if (splitEmails(compose.cc).length) params.set("cc", splitEmails(compose.cc).join(","));
    if (splitEmails(compose.bcc).length) params.set("bcc", splitEmails(compose.bcc).join(","));
    window.open(`https://mail.google.com/mail/?${params.toString()}`, "_blank", "noopener,noreferrer");
    setNotice({ type: "success", text: files.length || savedAttachments.length ? "Gmail Opened With Your Draft. Attach The Selected Files In Gmail; Opening Gmail Does Not Send The Message." : "Gmail Opened With Your Draft. Review It There Before Sending; The Message Has Not Been Marked As Sent." });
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
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Google Connection Could Not Start. Check Oauth Setup." }); }
  };
  const testSmtp = async () => {
    setSaving(true); setNotice(null);
    try { await api.post("/api/email/accounts/smtp/test", { ...smtp, port: Number(smtp.port) }); setNotice({ type: "success", text: "Smtp Connection Verified. Save The Sender, Then Verify It In The Account List." }); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Smtp Connection Failed. Review The Host, Port, And Credentials." }); }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const saveSmtp = async event => {
    event.preventDefault(); setSaving(true); setNotice(null);
    try { await api.post("/api/email/accounts/smtp", { ...smtp, port: Number(smtp.port) }); setSmtp(s => ({ ...s, password: "" })); setNotice({ type: "success", text: "Smtp Sender Saved. Verify The Saved Connection Before Selecting It To Send." }); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Smtp Sender Could Not Be Saved." }); }
    finally { setSaving(false); setUploadProgress(0); }
  };
  const accountAction = async (id, action) => {
    setBusyId(id); setNotice(null);
    try { if (action === "disconnect") await api.delete(`/api/email/accounts/${id}`); else await api.post(`/api/email/accounts/${id}/${action}`); setNotice({ type: "success", text: action === "verify" ? "Sender Connection Verified." : action === "default" ? "Default Sender Updated." : "Sender Disconnected." }); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Sender Account Action Failed." }); }
    finally { setBusyId(null); }
  };
  const saveAccountProfile = async event => {
    event.preventDefault(); if (!editingAccount) return; setSaving(true); setNotice(null);
    try { await api.put(`/api/email/accounts/${editingAccount.id}/profile`, { displayName: editingAccount.displayName, replyToEmail: editingAccount.replyToEmail, signatureHtml: editingAccount.signatureHtml }); setNotice({ type: "success", text: "Sender Display Name, Reply-To Address, And Signature Updated." }); setEditingAccount(null); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Sender Profile Could Not Be Updated." }); }
    finally { setSaving(false); }
  };
  const saveTemplate = async event => {
    event.preventDefault(); setSaving(true); setNotice(null);
    try { const payload = { name: templateForm.name, subject: templateForm.subject, bodyHtml: templateForm.bodyHtml, category: templateForm.category, enabled: templateForm.enabled };
      if (templateForm.id) await api.put(`/api/email/templates/${templateForm.id}`, payload); else await api.post("/api/email/templates", payload);
      setTemplateForm({ id: null, name: "", subject: "", bodyHtml: "", category: "GENERAL", enabled: true }); setNotice({ type: "success", text: "Template Saved." }); await refresh();
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Template Could Not Be Saved." }); }
    finally { setSaving(false); }
  };
  const savePermission = async permission => {
    setBusyId(permission.role); setNotice(null);
    try { await api.put("/api/email/permissions", permission); setNotice({ type: "success", text: `${permission.role} email permissions updated.` }); await refresh(); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Permission Update Failed." }); }
    finally { setBusyId(null); }
  };
  const downloadAttachment = async (messageId, attachment) => {
    try { const response = await api.get(`/api/email/messages/${messageId}/attachments/${attachment.id}`, { responseType: "blob" }); const url = URL.createObjectURL(response.data); const link = document.createElement("a"); link.href = url; link.download = attachment.fileName; link.click(); URL.revokeObjectURL(url); }
    catch { setNotice({ type: "error", text: "This Attachment Is Unavailable Or Your Access Has Changed." }); }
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
      setNotice({ type: "success", text: "Draft Deleted." }); await refresh();
    } catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Draft Could Not Be Deleted." }); }
  };
  const removeFile = index => setFiles(current => current.filter((_, i) => i !== index));
  const removeSavedAttachment = async attachment => {
    if (!activeDraftId) return;
    try { await api.delete(`/api/email/drafts/${activeDraftId}/attachments/${attachment.id}`); setSavedAttachments(current => current.filter(file => file.id !== attachment.id)); setNotice({ type: "success", text: "Draft Attachment Removed." }); }
    catch (error) { setNotice({ type: "error", text: error.response?.data?.message || "Attachment Could Not Be Removed." }); }
  };
  const toolbar = (command, value) => { editor.current?.focus(); document.execCommand(command, false, value); updateCompose("bodyHtml", safeHtml(editor.current?.innerHTML || "")); };

  const pageTitle = currentPage === "ad_email" ? "Email composer" : "Email management";
  return <main style={{ maxWidth: 1320, padding: "20px clamp(14px, 3vw, 28px) 40px", margin: "0 auto", color: C.navy, minWidth: 0 }}>
    <header style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 14, flexWrap: "wrap", marginBottom: 18 }}>
      <div><div style={{ color: C.coral, fontWeight: 800, fontSize: 11, textTransform: "uppercase", letterSpacing: ".12em" }}>Communication</div><h1 style={{ fontSize: 26, margin: "4px 0 0", color: C.navy }}>{pageTitle}</h1><p style={{ margin: "5px 0 0", color: C.muted }}>Send And Track Company Email From Your Authorized Sender Accounts.</p></div>
      <Button onClick={refresh} disabled={loading}><RefreshCw size={15} />{loading ? "Refreshing" : "Refresh"}</Button>
    </header>
    <Notice notice={notice} clear={() => setNotice(null)} />
    <nav aria-label="Email Management" style={{ display: "flex", gap: 5, overflowX: "auto", padding: 5, marginBottom: 16, border: `1px solid ${C.border}`, borderRadius: 12, background: C.white }}>
      {TABS.filter(([key]) => (canManage || ["dashboard", "compose", "history"].includes(key)) && (canSend || ["dashboard", "history"].includes(key))).map(([key, label]) => <button key={key} onClick={() => setTab(key)} style={{ border: 0, borderRadius: 8, padding: "9px 12px", background: tab === key ? C.navy : "transparent", color: tab === key ? "#fff" : C.muted, fontSize: 12, fontWeight: 750, cursor: "pointer", whiteSpace: "nowrap" }}>{label}</button>)}
    </nav>

    {tab === "dashboard" && <div style={{ display: "grid", gap: 16 }}>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(160px,1fr))", gap: 12 }}>
        {[["Sent", history.filter(m => m.status === "SENT").length, C.teal], ["Failed", history.filter(m => m.status === "FAILED").length, "#DC2626"], ["Drafts", drafts.length, C.coral], ["Connected Senders", accounts.filter(a => a.status === "CONNECTED").length, C.slate]].map(([label, value, color]) => <div key={label} style={{ background: C.white, border: `1px solid ${C.border}`, borderRadius: 14, padding: 16 }}><div style={{ color: C.muted, fontSize: 12, fontWeight: 700 }}>{label}</div><div style={{ color, fontSize: 27, fontWeight: 850, marginTop: 7 }}>{value}</div></div>)}
      </div>
      <Card title="Recent Email Activity" description="Sent Means The Email Provider Accepted Submission; Inbox Delivery Is Not Inferred." action={<Button onClick={() => setTab("history")}>View History <ChevronRight size={14} /></Button>}>
        <MessageTable rows={history.slice(0, 6)} downloadAttachment={downloadAttachment} />
      </Card>
      {canSend && <Card title="Continue A Draft" description="Your Saved Drafts Are Available Only To Their Creator.">
        {drafts.length ? <div style={{ display: "grid", gap: 8 }}>{drafts.slice(0, 5).map(draft => <button key={draft.id} onClick={() => openDraft(draft)} style={{ border: `1px solid ${C.border}`, borderRadius: 10, background: "#fff", padding: 12, display: "flex", textAlign: "left", justifyContent: "space-between", gap: 10, cursor: "pointer" }}><span><b>{draft.subject || "Untitled Draft"}</b><small style={{ display: "block", color: C.muted }}>{(draft.to || []).join(", ") || "No Recipients Yet"}</small></span><Pencil size={15} color={C.coral} /></button>)}</div> : <p style={{ color: C.muted, margin: 0 }}>No Saved Drafts.</p>}
      </Card>}
    </div>}

    {tab === "compose" && <div style={{ display: "grid", gridTemplateColumns: "minmax(0,1fr) minmax(250px,320px)", gap: 16, alignItems: "start" }} className="email-compose-layout">
      <Card title="Compose Email" description="Review The Recipients And Message Before Sending.">
        <div style={{ display: "grid", gap: 13 }}>
          <Field label="From"><select value={compose.senderAccountId} onChange={e => updateCompose("Senderaccountid", e.target.value)} style={inputStyle} required><option value="">Choose A Verified Sender</option>{accounts.filter(a => a.status === "CONNECTED").map(a => <option key={a.id} value={a.id}>{a.displayName} · {a.senderEmail}{a.defaultSender ? " (Default)" : ""}</option>)}</select></Field>
          {!accounts.some(a => a.status === "Connected") && <div style={calloutStyle}>Connect And Verify An Email Account Before Sending. You Can Still Save A Draft Or Open A Prepared Message In Gmail.</div>}
          <Field label="To" hint="Enter One Or More Email Addresses Separated By Commas, Or Choose Employees On The Right."><textarea rows={2} value={compose.to} onChange={e => updateCompose("to", e.target.value)} placeholder="Name@Company.Com, Another@Example.Com" style={inputStyle} /></Field>
          <div style={{ display: "flex", gap: 15 }}><button onClick={() => setShowCc(v => !v)} style={textButton}>Add Cc</button><button onClick={() => setShowBcc(v => !v)} style={textButton}>Add Bcc</button></div>
          {showCc && <Field label="Cc"><textarea rows={2} value={compose.cc} onChange={e => updateCompose("cc", e.target.value)} style={inputStyle} /></Field>}
          {showBcc && <Field label="Bcc"><textarea rows={2} value={compose.bcc} onChange={e => updateCompose("bcc", e.target.value)} style={inputStyle} /></Field>}
          <div style={{ display: "grid", gridTemplateColumns: "minmax(140px,220px) minmax(0,1fr)", gap: 12 }}><Field label="Category"><select value={compose.category} onChange={e => updateCompose("category", e.target.value)} style={inputStyle}>{categoryChoices.map(c => <option key={c}>{c}</option>)}</select></Field><Field label="Subject"><input maxLength={255} value={compose.subject} onChange={e => updateCompose("subject", e.target.value)} style={inputStyle} placeholder="Email Subject" /></Field></div>
          <div><div style={{ display: "flex", flexWrap: "wrap", gap: 6, padding: 7, border: `1px solid ${C.border}`, borderBottom: 0, borderRadius: "10px 10px 0 0", background: "#fafbfc" }}>
            {[ ["bold", "Bold"], ["italic", "Italic"], ["Insertunorderedlist", "Bullets"], ["Insertorderedlist", "Numbered"] ].map(([command, label]) => <button key={command} type="button" onClick={() => toolbar(command)} style={toolbarButton}>{label}</button>)}
            <button type="button" onClick={() => { const href = window.prompt("Link Address (Https:// Or Mailto:)"); if (href && /^(https:\/\/|mailto:)/i.test(href)) toolbar("Createlink", href); }} style={toolbarButton}>Link</button>
            <select aria-label="Insert Company Page Link" defaultValue="" onChange={e => { const key = e.target.value; if (!key) return; const labels = { em_home: "Open Employee Home", em_docs: "View My Documents", em_pay: "View My Payslips", em_leave: "Open Leave Management", em_time: "View My Attendance" }; toolbar("Createlink", `${window.location.origin}/?page=${key}`); e.target.value = ""; }} style={{ ...inputStyle, width: "auto", minHeight: 29, padding: "4px 6px", fontSize: 11 }}><option value="">Insert Company Link</option><option value="em_home">Employee Home</option><option value="em_docs">My Documents</option><option value="em_pay">My Payslips</option><option value="em_leave">Leave Management</option><option value="em_time">Attendance</option></select>
          </div><div ref={editor} contentEditable suppressContentEditableWarning role="textbox" aria-label="Email Message" aria-multiline="true" onInput={e => updateCompose("Bodyhtml", safeHtml(e.currentTarget.innerHTML))} style={{ minHeight: 220, padding: 13, border: `1px solid ${C.border}`, borderRadius: "0 0 10px 10px", outlineColor: C.coral, background: "#fff", lineHeight: 1.6 }} /></div>
          <div style={{ border: `1px dashed ${C.border}`, borderRadius: 12, padding: 12, display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, flexWrap: "wrap" }}><div><b style={{ fontSize: 13 }}><Paperclip size={14} style={{ verticalAlign: "-2px", marginRight: 5 }} />Attachments</b><div style={{ color: C.muted, fontSize: 11, marginTop: 3 }}>PDF, Doc, Docx, Xls, Xlsx, JPG, PNG · 10 Mb Each · 20 Mb Total</div></div><Button onClick={() => fileInput.current?.click()}>Browse Files</Button><input ref={fileInput} type="file" multiple accept=".Pdf,.Doc,.Docx,.Xls,.Xlsx,.Jpg,.Jpeg,.Png" onChange={e => setFiles(current => [...current, ...Array.from(e.target.files || [])])} hidden /></div>
          {(files.length > 0 || savedAttachments.length > 0) && <div style={{ display: "grid", gap: 6 }}>{savedAttachments.map(file => <div key={`saved-${file.id}`} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, border: `1px solid ${C.border}`, borderRadius: 9, padding: "8px 10px", fontSize: 12 }}><span><FileText size={14} style={{ marginRight: 6, verticalAlign: "-2px" }} />{file.fileName} · {(file.fileSize / 1024 / 1024).toFixed(2)} MB</span><button onClick={() => removeSavedAttachment(file)} aria-label={`Remove ${file.fileName}`} style={textButton}><X size={15} /></button></div>)}{files.map((file, index) => <div key={`${file.name}-${index}`} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, border: `1px solid ${C.border}`, borderRadius: 9, padding: "8px 10px", fontSize: 12 }}><span><FileText size={14} style={{ marginRight: 6, verticalAlign: "-2px" }} />{file.name} · {(file.size / 1024 / 1024).toFixed(2)} MB</span><button onClick={() => removeFile(index)} aria-label={`Remove ${file.name}`} style={textButton}><X size={15} /></button></div>)}</div>}
          {saving && files.length > 0 && <div role="status" style={{ color: C.muted, fontSize: 11 }}>Uploading attachments: {uploadProgress}%</div>}
          <div style={{ display: "flex", gap: 8, justifyContent: "flex-end", flexWrap: "wrap", borderTop: `1px solid ${C.border}`, paddingTop: 13 }}><Button onClick={() => setShowPreview(true)}>Preview</Button><Button onClick={() => saveDraft()} disabled={saving}>{saving ? "Saving…" : "Save Draft"}</Button><Button onClick={openInGmail} disabled={saving}>Open In Gmail</Button><Button kind="primary" onClick={sendEmail} disabled={saving || !accounts.some(a => a.status === "CONNECTED")}><Send size={14} />{saving ? "Working…" : "Send Email"}</Button></div>
        </div>
      </Card>
      <div style={{ display: "grid", gap: 14 }}>
        <Card title="Use A Template"><Field label="Select Template"><select defaultValue="" onChange={e => selectTemplate(e.target.value)} style={inputStyle}><option value="">Choose A Template</option>{templates.filter(t => t.enabled).map(t => <option key={t.id} value={t.id}>{t.name}</option>)}</select></Field><p style={{ fontSize: 11, color: C.muted, margin: "10px 0 0" }}>You Can Edit The Subject And Message After Applying A Template.</p></Card>
        <Card title={<span><Users size={16} style={{ verticalAlign: "-3px", marginRight: 6 }} />Employees</span>} description="Only Employees In Your Company Are Listed.">
          <div style={{ display: "flex", gap: 6, marginBottom: 8 }}><select aria-label="Select A Department" defaultValue="" onChange={e => { if (e.target.value) selectDepartment(e.target.value); e.target.value = ""; }} style={{ ...inputStyle, minWidth: 0 }}><option value="">Select Department</option>{[...new Set(employees.map(e => e.department).filter(Boolean))].sort().map(department => <option key={department}>{department}</option>)}</select><Button onClick={addSelectedEmployees} disabled={!selectedEmployees.length}>Add Selected</Button></div>
          <input aria-label="Search Employees" placeholder="Search Name, Email, Department" onChange={e => { const q = e.target.value.toLowerCase(); document.querySelectorAll("[Data-Email-Employee]").forEach(row => { row.style.display = row.textContent.toLowerCase().includes(q) ? "flex" : "none"; }); }} style={{ ...inputStyle, marginBottom: 8 }} />
          <div style={{ maxHeight: 235, overflow: "auto", display: "grid", gap: 4 }}>{employees.map(person => <label data-email-employee key={person.id} style={{ display: "flex", alignItems: "flex-start", gap: 8, padding: "7px 2px", borderBottom: `1px solid ${C.border}`, fontSize: 11, cursor: "pointer" }}><input type="checkbox" checked={selectedEmployees.includes(person.id)} onChange={e => setSelectedEmployees(current => e.target.checked ? [...current, person.id] : current.filter(id => id !== person.id))} /><span style={{ minWidth: 0 }}><b style={{ display: "block" }}>{person.name}</b><span style={{ color: C.muted }}>{person.email} · {person.department || "No Department"}</span></span></label>)}</div>
          <Button onClick={addSelectedEmployees} disabled={!selectedEmployees.length} style={{ marginTop: 10 }}>Add Selected Recipients</Button>
        </Card>
        <Card title="Saved Drafts" description="Choose A Draft To Continue Editing.">{drafts.length ? drafts.slice(0, 5).map(d => <div key={d.id} style={{ display: "flex", alignItems: "center", gap: 4, marginBottom: 6 }}><button onClick={() => openDraft(d)} style={{ ...draftButton, marginBottom: 0, flex: 1 }}><span><b>{d.subject || "Untitled"}</b><small style={{ display: "block", color: C.muted }}>{(d.to || []).join(", ") || "No Recipients"}</small></span><Pencil size={14} color={C.coral} /></button><button onClick={() => deleteDraft(d.id)} aria-label="Delete Draft" style={textButton}><X size={15} /></button></div>) : <p style={{ color: C.muted, fontSize: 12, margin: 0 }}>No Saved Drafts.</p>}</Card>
      </div>
    </div>}

    {tab === "senders" && canManage && <div style={{ display: "grid", gap: 16 }}>
      <Card title="Connected Sender Accounts" description="Credentials And OAuth Tokens Stay On The Server And Are Never Returned To This Page.">
        {editingAccount && <form onSubmit={saveAccountProfile} style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(190px,1fr))", gap: 10, marginTop: 14, borderTop: `1px solid ${C.border}`, paddingTop: 14 }}><Field label="Display Name"><input value={editingAccount.displayName} onChange={e => setEditingAccount({ ...editingAccount, displayName: e.target.value })} style={inputStyle} required /></Field><Field label="Reply-To Address"><input type="email" value={editingAccount.replyToEmail} onChange={e => setEditingAccount({ ...editingAccount, replyToEmail: e.target.value })} style={inputStyle} /></Field><Field label="Email Signature (Html Supported)"><textarea rows={3} value={editingAccount.signatureHtml} onChange={e => setEditingAccount({ ...editingAccount, signatureHtml: e.target.value })} style={inputStyle} /></Field><div style={{ alignSelf: "end", display: "flex", gap: 7 }}><Button type="submit" disabled={saving}>Save Profile</Button><Button onClick={() => setEditingAccount(null)}>Cancel</Button></div></form>}
      </Card>
      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(min(100%,360px),1fr))", gap: 16 }}>
        <Card title="Connect Gmail Or Google Workspace" description="Use Google’S OAuth Screen. Your Google Password Is Never Requested Here."><p style={{ color: C.muted, fontSize: 12, lineHeight: 1.55 }}>Grant The Gmail Send Permission To Connect A Company Mailbox. You Can Disconnect The Account Here At Any Time.</p><Button kind="primary" onClick={connectGmail}>Connect Gmail</Button></Card>
        <Card title="Configure Smtp Sender" description="Use A Provider Authorized To Send For This Email Address.">
          <form onSubmit={saveSmtp} style={{ display: "grid", gridTemplateColumns: "repeat(2,minmax(0,1fr))", gap: 10 }}>
            <Field label="Display Name"><input value={smtp.displayName} onChange={e => setSmtp({ ...smtp, displayName: e.target.value })} style={inputStyle} required /></Field><Field label="Sender Email"><input type="email" value={smtp.senderEmail} onChange={e => setSmtp({ ...smtp, senderEmail: e.target.value })} style={inputStyle} required /></Field>
            <Field label="Reply-To Address"><input type="email" value={smtp.replyToEmail} onChange={e => setSmtp({ ...smtp, replyToEmail: e.target.value })} style={inputStyle} /></Field><Field label="Smtp Host"><input value={smtp.host} onChange={e => setSmtp({ ...smtp, host: e.target.value })} style={inputStyle} required /></Field>
            <Field label="Port"><input type="number" value={smtp.port} onChange={e => setSmtp({ ...smtp, port: e.target.value })} style={inputStyle} required /></Field><Field label="Username"><input value={smtp.username} onChange={e => setSmtp({ ...smtp, username: e.target.value })} style={inputStyle} required /></Field>
            <Field label="Password / App Password"><input type="password" autoComplete="new-password" value={smtp.password} onChange={e => setSmtp({ ...smtp, password: e.target.value })} style={inputStyle} required /></Field><Field label="Email Signature (Html Supported)"><textarea rows={3} value={smtp.signatureHtml} onChange={e => setSmtp({ ...smtp, signatureHtml: e.target.value })} style={inputStyle} /></Field><div style={{ alignSelf: "end", display: "flex", gap: 6, flexWrap: "wrap" }}><Button type="button" onClick={testSmtp} disabled={saving}>Test</Button><Button type="submit" disabled={saving}>Save Sender</Button></div>
          </form>
        </Card>
      </div>
      <Card title="Provider Setup Required" description="The Google OAuth Client And A 32 Byte Encryption Key Are Deployment Secrets, Not Values Entered In This Screen."><code style={{ display: "block", overflowWrap: "anywhere", whiteSpace: "pre-wrap", color: C.slate, fontSize: 11 }}>App_Google_Client_ID · App_Google_Client_Secret · App_Google_Redirect_Uri · App_Email_Credentials_Key</code></Card>
    </div>}

    {tab === "templates" && canManage && <div style={{ display: "grid", gridTemplateColumns: "minmax(0,1fr) minmax(280px,380px)", gap: 16, alignItems: "start" }} className="email-two-col">
      <Card title="Company Templates" description="Templates Belong To This Company And Are Editable Before Sending.">{templates.length ? <div style={{ display: "grid", gap: 8 }}>{templates.map(t => <div key={t.id} style={{ display: "flex", justifyContent: "space-between", gap: 10, border: `1px solid ${C.border}`, borderRadius: 10, padding: 12 }}><div><b>{t.name}</b><span style={badgeStyle}>{t.category}</span><div style={{ color: C.muted, fontSize: 12, marginTop: 3 }}>{t.subject}</div></div><div style={{ display: "flex", gap: 5 }}><Button onClick={() => setTemplateForm(t)}>Edit</Button><Button onClick={async () => { if (!window.confirm(`Delete “${t.name}”?`)) return; try { await api.delete(`/api/email/templates/${t.id}`); setNotice({ type: "success", text: "Template Deleted." }); await refresh(); } catch (e) { setNotice({ type: "error", text: e.response?.data?.message || "Template Could Not Be Deleted." }); } }}>Delete</Button></div></div>)}</div> : <p style={{ color: C.muted, margin: 0 }}>No Templates Have Been Created Yet.</p>}</Card>
      <Card title={templateForm.id ? "Edit Template" : "Create Template"}><form onSubmit={saveTemplate} style={{ display: "grid", gap: 10 }}><Field label="Name"><input value={templateForm.name} onChange={e => setTemplateForm({ ...templateForm, name: e.target.value })} style={inputStyle} required /></Field><Field label="Category"><select value={templateForm.category} onChange={e => setTemplateForm({ ...templateForm, category: e.target.value })} style={inputStyle}>{categoryChoices.map(c => <option key={c}>{c}</option>)}</select></Field><Field label="Subject"><input value={templateForm.subject} onChange={e => setTemplateForm({ ...templateForm, subject: e.target.value })} style={inputStyle} required /></Field><Field label="Message Body (Html Supported)"><textarea rows={9} value={templateForm.bodyHtml} onChange={e => setTemplateForm({ ...templateForm, bodyHtml: e.target.value })} style={inputStyle} required /></Field><p style={{ margin: 0, color: C.muted, fontSize: 11 }}>Supported placeholders: {'{{Employee Name}}'}, {'{{Company Name}}'}, {'{{Employee ID}}'}, {'{{Department}}'}, {'{{Designation}}'}, {'{{Joining Date}}'}, {'{{Application Link}}'}.</p><div style={{ display: "flex", gap: 8 }}><Button type="submit" kind="primary" disabled={saving}>{saving ? "Saving…" : "Save Template"}</Button>{templateForm.id && <Button onClick={() => setTemplateForm({ id: null, name: "", subject: "", bodyHtml: "", category: "GENERAL", enabled: true })}>Cancel</Button>}</div></form></Card>
    </div>}

    {tab === "history" && <Card title="Email History" description="Status Is Based On Provider Submission Responses. Delivery Events Are Not Currently Collected."><MessageTable rows={history} downloadAttachment={downloadAttachment} /></Card>}

    {tab === "permissions" && canManage && <Card title="Role Sending Permissions" description="These Checks Are Enforced By The Backend For Each Send Request."><div style={{ display: "grid", gap: 12 }}>{permissions.map(permission => <PermissionEditor key={permission.role} permission={permission} saving={busyId === permission.role} onSave={savePermission} />)}</div></Card>}

    {showPreview && <div role="dialog" aria-modal="true" aria-label="Email Preview" onClick={() => setShowPreview(false)} style={{ position: "fixed", inset: 0, zIndex: 1000, background: "rgba(13,31,45,.52)", display: "grid", placeItems: "center", padding: 16 }}><div onClick={e => e.stopPropagation()} style={{ background: "#fff", borderRadius: 16, width: "min(760px,100%)", maxHeight: "90vh", overflow: "auto", padding: 20 }}><div style={{ display: "flex", justifyContent: "space-between", gap: 10 }}><h2 style={{ margin: 0 }}>Email Preview</h2><button onClick={() => setShowPreview(false)} style={textButton}><X /></button></div><hr style={{ border: 0, borderTop: `1px solid ${C.border}`, margin: "14px 0" }} /><p><b>From:</b> {accounts.find(a => String(a.id) === String(compose.senderAccountId))?.senderEmail || "Choose A Sender"}</p><p><b>To:</b> {splitEmails(compose.to).join(", ") || "No Recipients"}</p><p><b>Subject:</b> {compose.subject || "No Subject"}</p><div style={{ borderTop: `1px solid ${C.border}`, paddingTop: 14 }} dangerouslySetInnerHTML={{ __html: safeHtml(`${compose.bodyHtml}${accounts.find(a => String(a.id) === String(compose.senderAccountId))?.signatureHtml ? `<br><br>${accounts.find(a => String(a.id) === String(compose.senderAccountId))?.signatureHtml}` : ""}`) }} /></div></div>}
    <style>{`@media(max-width:850px){.email-compose-layout,.email-two-col{grid-template-columns:minmax(0,1fr)!important}} @media(max-width:520px){.email-compose-layout{display:flex!important;flex-direction:column}.email-compose-layout>*,.email-two-col>*{width:100%}}`}</style>
  </main>;
}

function MessageTable({ rows, downloadAttachment }) {
  if (!rows?.length) return <div style={{ padding: 24, textAlign: "center", color: C.muted }}>No Email Activity Yet.</div>;
  return <div style={{ overflowX: "auto" }}><table style={{ width: "100%", minWidth: 720, borderCollapse: "collapse", fontSize: 12 }}><thead><tr style={{ textAlign: "left", color: C.muted, borderBottom: `1px solid ${C.border}` }}>{["Status", "To", "Subject", "Sender", "Attachments", "Date"].map(v => <th key={v} style={{ padding: "10px 8px" }}>{v}</th>)}</tr></thead><tbody>{rows.map(row => <tr key={row.id} style={{ borderBottom: `1px solid ${C.border}`, verticalAlign: "top" }}><td style={{ padding: "11px 8px" }}><span style={{ ...badgeStyle, margin: 0, color: row.status === "sent" ? "#047857" : row.status === "failed" ? "#b42318" : C.slate, background: row.status === "sent" ? "#ecfdf5" : row.status === "failed" ? "#fef2f2" : "#f1f5f9" }}>{row.status}</span>{row.failureReason && <small style={{ display: "block", color: "#b42318", maxWidth: 180 }}>{row.failureReason}</small>}</td><td style={{ padding: "11px 8px", maxWidth: 220, overflowWrap: "anywhere" }}>{(row.to || []).join(", ")}</td><td style={{ padding: "11px 8px" }}><b>{row.subject}</b><small style={{ display: "block", color: C.muted }}>{row.category}</small></td><td style={{ padding: "11px 8px" }}>{row.senderName}<small style={{ display: "block", color: C.muted }}>{row.senderEmail}</small></td><td style={{ padding: "11px 8px" }}>{(row.attachments || []).map(file => <button key={file.id} onClick={() => downloadAttachment(row.id, file)} style={{ ...textButton, display: "block", marginBottom: 4 }}><Paperclip size={12} /> {file.fileName}</button>)}</td><td style={{ padding: "11px 8px", whiteSpace: "nowrap" }}>{dateText(row.sentAt || row.createdAt)}</td></tr>)}</tbody></table></div>;
}

function PermissionEditor({ permission, onSave, saving }) {
  const [canSend, setCanSend] = useState(permission.canSend); const [categories, setCategories] = useState(permission.categories || []);
  useEffect(() => { setCanSend(permission.canSend); setCategories(permission.categories || []); }, [permission]);
  return <div style={{ border: `1px solid ${C.border}`, borderRadius: 12, padding: 14 }}><div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, flexWrap: "wrap" }}><div><b>{permission.role === "HR" ? "Human Resources" : permission.role === "FINANCE" ? "Finance" : "Admin"}</b><div style={{ color: C.muted, fontSize: 11 }}>Choose Which Categories This Role May Send.</div></div><label style={{ display: "flex", alignItems: "center", gap: 7, fontSize: 12 }}><input type="checkbox" checked={canSend} onChange={e => setCanSend(e.target.checked)} />Can Send Email</label></div><div style={{ display: "flex", flexWrap: "wrap", gap: 8, margin: "12px 0" }}>{categoryChoices.map(category => <label key={category} style={{ display: "flex", gap: 5, alignItems: "center", border: `1px solid ${C.border}`, borderRadius: 20, padding: "5px 8px", fontSize: 10 }}><input type="checkbox" checked={categories.includes(category)} onChange={e => setCategories(v => e.target.checked ? [...v, category] : v.filter(x => x !== category))} />{category}</label>)}</div><Button onClick={() => onSave({ role: permission.role, canSend, categories })} disabled={saving}>{saving ? "Saving…" : "Save Permissions"}</Button></div>;
}

const inputStyle = { width: "100%", boxSizing: "border-box", border: `1px solid ${C.border}`, borderRadius: 9, padding: "10px 11px", fontSize: 13, color: C.navy, background: "#fff", outlineColor: C.coral };
const textButton = { display: "inline-flex", alignItems: "center", gap: 5, padding: 3, border: 0, background: "transparent", color: C.coral, fontSize: 12, fontWeight: 750, cursor: "pointer" };
const toolbarButton = { border: `1px solid ${C.border}`, background: "#fff", color: C.slate, borderRadius: 7, padding: "5px 8px", fontSize: 11, fontWeight: 700, cursor: "pointer" };
const badgeStyle = { display: "inline-block", color: C.slate, background: "#EEF2F7", borderRadius: 999, marginLeft: 8, padding: "3px 7px", fontSize: 10, fontWeight: 750 };
const calloutStyle = { background: "#FFF7ED", border: "1px solid #FED7AA", color: "#9A3412", padding: 11, borderRadius: 10, fontSize: 12 };
const draftButton = { display: "flex", textAlign: "left", alignItems: "center", justifyContent: "space-between", gap: 8, width: "100%", border: `1px solid ${C.border}`, background: "#fff", borderRadius: 9, padding: 10, marginBottom: 7, cursor: "pointer" };
