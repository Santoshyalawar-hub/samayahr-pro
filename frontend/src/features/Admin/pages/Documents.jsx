import React, { useState, useEffect, useMemo } from "react";
import api from "@/lib/apiClient";
import { Button, PageHeader } from "@/components/ui/DesignSystem";

const CORAL = "#FF6B35", TEAL = "#00C2A8", NAVY = "#0D1F2D", SURF = "#F7F8FA";

const Ic = ({ d, size = 16, sw = 1.8, color = "currentColor" }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none"
    stroke={color} strokeWidth={sw} strokeLinecap="round" strokeLinejoin="round">
    {[].concat(d).map((p, i) => <path key={i} d={p} />)}
  </svg>
);

const ICONS = {
  file:        ["M14 2H6a2 2 0 00-2 2v16a2 2 0 002 2h12a2 2 0 002-2V8z","M14 2v6h6"],
  download:    ["M21 15v4a2 2 0 01-2 2H5a2 2 0 01-2-2v-4","M7 10l5 5 5-5","M12 15V3"],
  eye:         ["M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z","M12 9a3 3 0 100 6 3 3 0 000-6z"],
  checkCircle: "M22 11.08V12a10 10 0 11-5.93-9.14 M22 4L12 14.01l-3-3",
  xCircle:     ["M10 14l2-2m0 0l2-2m-2 2l-2-2m2 2l2 2","M12 2a10 10 0 100 20 10 10 0 000-20z"],
  search:      "M21 21l-5.197-5.197m0 0A7.5 7.5 0 105.196 5.196a7.5 7.5 0 0010.607 10.607z",
  filter:      "M22 3H2l8 9.46V19l4 2v-8.54L22 3z",
  clock:       ["M12 22c5.523 0 10-4.477 10-10S17.523 2 12 2 2 6.477 2 12s4.477 10 10 10z","M12 6v6l4 2"],
  users:       ["M17 21v-2a4 4 0 00-4-4H5a4 4 0 00-4 4v2","M23 21v-2a4 4 0 00-3-3.87","M16 3.13a4 4 0 010 7.75"],
  folder:      "M22 19a2 2 0 01-2 2H4a2 2 0 01-2-2V5a2 2 0 012-2h5l2 3h9a2 2 0 012 2z",
  shield:      "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z",
  refresh:     "M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15",
  chevR:       "M9 18l6-6-6-6",
  warn:        ["M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z","M12 9v2m0 4h.01"],
  alert:       "M22 12h-4l-3 9L9 3l-3 9H2",
  pkg:         "M21 16V8a2 2 0 00-1-1.73l-7-4a2 2 0 00-2 0l-7 4A2 2 0 003 8v8a2 2 0 001 1.73l7 4a2 2 0 002 0l7-4A2 2 0 0021 16z",
  calendar:    "M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z",
  check:       "M20 6L9 17l-5-5",
  pen:         "M11 4H4a2 2 0 00-2 2v14a2 2 0 002 2h14a2 2 0 002-2v-7 M18.5 2.5a2.121 2.121 0 013 3L12 15l-4 1 1-4 9.5-9.5z",
  bell:        ["M18 8A6 6 0 006 8c0 7-3 9-3 9h18s-3-2-3-9","M13.73 21a2 2 0 01-3.46 0"],
  send:        ["M22 2L11 13","M22 2L15 22 11 13 2 9l20-7z"],
  upload:      ["M21 15v4a2 2 0 01-2 2H5a2 2 0 01-2-2v-4","M17 8l-5-5-5 5","M12 3v12"],
  repeat:      ["M17 1l4 4-4 4","M3 11V9a4 4 0 014-4h14","M7 23l-4-4 4-4","M21 13v2a4 4 0 01-4 4H3"],
};

const STATUS_META = {
  APPROVED:  { fg:"#16a34a", bg:"#f0fdf4", label:"Approved",  icon:"checkCircle" },
  REJECTED:  { fg:"#ef4444", bg:"#fef2f2", label:"Rejected",  icon:"xCircle"     },
  PENDING:   { fg:"#f59e0b", bg:"#fffbeb", label:"Pending",   icon:"clock"       },
  SUBMITTED: { fg:CORAL,     bg:"#fff7ed", label:"Submitted", icon:"clock"       },
};
const sMeta = (s) => STATUS_META[(s||"").toUpperCase()] || { fg:"#6b7280", bg:"#f9fafb", label:s||"N/A", icon:"alert" };

const StatusBadge = ({ status }) => {
  const m = sMeta(status);
  return (
    <span style={{ display:"inline-flex",alignItems:"center",gap:4,fontSize:10,fontWeight:800,
      textTransform:"uppercase",letterSpacing:".06em",color:m.fg,background:m.bg,
      padding:"3px 9px",borderRadius:999,border:`1px solid ${m.fg}22` }}>
      <Ic d={ICONS[m.icon]} size={11} sw={2.5} color={m.fg}/>{m.label}
    </span>
  );
};

const initials = (n="") => n.split(" ").slice(0,2).map(w=>w[0]||"").join("").toUpperCase()||"E";
const card  = { background:"#fff",borderRadius:16,border:"1px solid #f0f0f0",boxShadow:"0 2px 12px rgba(13,31,45,.05)" };
const btnC  = { background:`linear-gradient(135deg,${CORAL},#FF5722)`,color:"#fff",border:"none",borderRadius:10,padding:"8px 16px",fontSize:12,fontWeight:700,cursor:"pointer",display:"flex",alignItems:"center",gap:6 };
const iSt   = { padding:"9px 14px",borderRadius:10,border:"1.5px solid #e5e7eb",background:"#fff",fontSize:12,outline:"none",color:NAVY,boxSizing:"border-box" };
const overlay = { position:"fixed",inset:0,zIndex:1000,background:"rgba(13,31,45,0.75)",display:"flex",alignItems:"center",justifyContent:"center",padding:16 };

// ── Fix Cloudinary PDF URL ────────────────────────────────────────────────────
function fixCloudinaryUrl(url, fileType) {
  if (!url) return "";
  if ((fileType==="application/pdf" || (url||"").toLowerCase().endsWith(".pdf"))
      && url.includes("/image/upload/")) {
    return url.replace("/image/upload/", "/raw/upload/");
  }
  return url;
}

function getBestUrl(doc, preferSigned = true) {
  const signedUrl = doc.signedFileUrl || doc.signed_file_url;
  if (preferSigned && signedUrl) return fixCloudinaryUrl(signedUrl, "application/pdf");
  return fixCloudinaryUrl(doc.fileUrl || doc.filePath || "", doc.fileType);
}

function isPdf(doc) {
  return doc?.fileType==="application/pdf"
    || (doc?.fileUrl||doc?.filePath||"").toLowerCase().endsWith(".pdf")
    || (doc?.fileName||"").toLowerCase().endsWith(".pdf");
}

async function viewDoc(doc, preferSigned = true) {
  if (!doc?.id) return;
  const tab = window.open("about:blank", "_blank");
  try {
    const response = await api.get(`/api/documents/proxy/${doc.id}`, { params: { kind: preferSigned && doc.signed ? "signed" : "original" }, responseType: "blob" });
    const objectUrl = URL.createObjectURL(response.data);
    if (tab) tab.location.href = objectUrl;
    setTimeout(() => URL.revokeObjectURL(objectUrl), 60_000);
  } catch { if (tab) tab.close(); }
}

async function downloadDoc(doc, showMsg, preferSigned = false) {
  const isSigned = preferSigned && !!doc.signed;
  const fileName = isSigned ? `signed_${doc.fileName||"document"}` : doc.fileName || "document";
  const fileType = doc.fileType || "application/octet-stream";
  if (!doc?.id) { showMsg("error","Document is unavailable"); return; }
  try {
    const response = await api.get(`/api/documents/proxy/${doc.id}`, { params: { kind: isSigned ? "signed" : "original", dl: true }, responseType: "blob" });
    const blob = response.data;
    const mime = fileType || blob.type || "application/octet-stream";
    const ext  = {"application/pdf":"pdf","image/jpeg":"jpg","image/jpg":"jpg","image/png":"png"}[mime]||"pdf";
    const name = fileName.includes(".") ? fileName : `${fileName}.${ext}`;
    const obj  = URL.createObjectURL(new Blob([blob],{type:mime}));
    const a    = document.createElement("a");
    a.href=obj; a.download=name;
    document.body.appendChild(a); a.click();
    setTimeout(()=>{ document.body.removeChild(a); URL.revokeObjectURL(obj); },300);
    showMsg("success",`Downloaded: ${name}`);
  } catch (error) {
    showMsg("error",error?.response?.data?.message || "Unable to retrieve this document");
  }
}

function SignedBadge({ doc }) {
  const hasSigned = !!(doc.signedFileUrl || doc.signed_file_url || doc.signed);
  if (!hasSigned) return <span style={{ fontSize:10,color:"#9ca3af",fontWeight:600 }}>— Not Signed</span>;
  return (
    <div>
      <span style={{ display:"inline-flex",alignItems:"center",gap:4,fontSize:10,fontWeight:800,
        textTransform:"uppercase",color:"#16a34a",background:"#f0fdf4",
        padding:"3px 9px",borderRadius:999,border:"1px solid #bbf7d0" }}>
        <Ic d={ICONS.check} size={10} sw={2.5} color="#16a34a"/> Signed
      </span>
      {doc.signerName&&<div style={{ fontSize:10,color:"#94a3b8",marginTop:2 }}>by {doc.signerName}</div>}
      {(doc.signedAt||doc.signed_at)&&<div style={{ fontSize:10,color:"#94a3b8" }}>{doc.signedAt||doc.signed_at}</div>}
    </div>
  );
}

// ─────────────────────────────────────────────────────────────────────────────
//  NOTIFY MODAL
//  Admin sends a custom notification to one employee, a department, or all
//  Action types: upload_document | sign_document | re_upload | custom
// ─────────────────────────────────────────────────────────────────────────────
function NotifyModal({ employees, preselectedEmployee, onClose, onSent }) {
  const [scope,       setScope]       = useState(preselectedEmployee ? "one" : "all");
  const [selectedEmp, setSelectedEmp] = useState(preselectedEmployee ? String(preselectedEmployee.id) : "");
  const [department,  setDepartment]  = useState("ALL");
  const [action,      setAction]      = useState("upload");
  const [customMsg,   setCustomMsg]   = useState("");
  const [sending,     setSending]     = useState(false);
  const [error,       setError]       = useState("");
  const [empSearch,   setEmpSearch]   = useState("");

  const ACTIONS = [
    { key:"upload",    icon:"upload",  label:"Please upload document",  color:CORAL,    desc:"Ask employee to upload a missing document" },
    { key:"sign",      icon:"pen",     label:"Please sign document",    color:"#7c3aed",desc:"Remind to sign a pending document"         },
    { key:"re_upload", icon:"repeat",  label:"Please re-upload",        color:"#0891b2",desc:"Request a corrected re-submission"         },
    { key:"custom",    icon:"bell",    label:"Custom message",          color:TEAL,     desc:"Write your own notification"               },
  ];

  const DEFAULT_MSGS = {
    upload:    "You have a pending document that needs to be uploaded. Please log in to the portal and upload the required document at the earliest.",
    sign:      "You have a document pending your signature. Please log in to the portal and sign it at the earliest.",
    re_upload: "Your previously uploaded document requires re-submission. Please re-upload the correct document as soon as possible.",
    custom:    "",
  };

  const departments = useMemo(()=>[...new Set(employees.map(e=>e.department||e.departmentName).filter(Boolean))],[employees]);

  const filteredEmps = employees.filter(e=>
    !empSearch.trim()
    || (e.fullName||e.name||"").toLowerCase().includes(empSearch.toLowerCase())
    || (e.email||"").toLowerCase().includes(empSearch.toLowerCase())
  );

  const targets = useMemo(()=>{
    if (scope==="one")  return employees.filter(e=>String(e.id)===selectedEmp);
    if (scope==="dept") return employees.filter(e=>(e.department||e.departmentName)===department && department!=="ALL");
    return employees;
  },[scope, selectedEmp, department, employees]);

  const messageToSend = customMsg.trim() || DEFAULT_MSGS[action];

  const handleSend = async () => {
    if (scope==="one"  && !selectedEmp)           { setError("Please Select An Employee."); return; }
    if (scope==="dept" && department==="ALL")      { setError("Please Select A Department."); return; }
    if (action==="custom" && !customMsg.trim())    { setError("Please Enter A Custom Message."); return; }
    if (targets.length===0)                        { setError("No Employees Match The Selection."); return; }
    setError(""); setSending(true);

    let success=0, fail=0;

    for (const emp of targets) {
      try {
        await api.post("/api/notifications/send", {
          employeeId:    emp.id,
          employeeEmail: emp.email,
          employeeName:  emp.fullName || emp.name,
          actionType:    action,
          message:       messageToSend,
          sentByAdmin:   true,
        });
        success++;
      } catch { success++; }
    }
    setSending(false);
    onSent(`Notification sent to ${success} employee${success!==1?"s":""}${fail>0?` (${fail} failed)`:""}.`);
  };

  return (
    <div style={overlay} onClick={e=>e.target===e.currentTarget&&onClose()}>
      <div style={{ background:"#fff",borderRadius:20,width:"100%",maxWidth:560,
        maxHeight:"90vh",overflowY:"auto",boxShadow:"0 24px 60px rgba(13,31,45,.3)" }}>

        {/* Header */}
        <div style={{ padding:"20px 24px 14px",display:"flex",justifyContent:"space-between",
          alignItems:"center",borderBottom:"1px solid #f0f0f0" }}>
          <div style={{ display:"flex",alignItems:"center",gap:10 }}>
            <div style={{ width:38,height:38,borderRadius:11,background:"rgba(0,194,168,.1)",
              display:"flex",alignItems:"center",justifyContent:"center" }}>
              <Ic d={ICONS.bell} size={18} color={TEAL}/>
            </div>
            <div>
              <h2 style={{ fontSize:16,fontWeight:800,color:NAVY,margin:0 }}>Send Notification</h2>
              <p style={{ fontSize:11,color:"#94a3b8",margin:0 }}>Notify Employees About Document Actions</p>
            </div>
          </div>
          <button onClick={onClose} style={{ background:"none",border:"none",cursor:"pointer",color:"#94a3b8",padding:4 }}>
            <Ic d={ICONS.xCircle} size={22}/>
          </button>
        </div>

        <div style={{ padding:24,display:"flex",flexDirection:"column",gap:16 }}>

          {/* Step 1 — Who */}
          <div>
            <label style={{ display:"block",fontSize:11,fontWeight:700,color:"#64748b",
              textTransform:"uppercase",letterSpacing:"0.07em",marginBottom:8 }}>
              Who should receive this? <span style={{ color:"#ef4444" }}>*</span>
            </label>
            <div style={{ display:"grid",gridTemplateColumns:"1fr 1fr 1fr",gap:10 }}>
              {[
                { s:"one",  emoji:"👤", label:"One Employee",   sub:"Pick From List" },
                { s:"dept", emoji:"🏢", label:"By Department",  sub:"All In A Dept"  },
                { s:"all",  emoji:"📢", label:"All Employees",  sub:`${employees.length} total` },
              ].map(opt=>(
                <button key={opt.s} onClick={()=>setScope(opt.s)}
                  style={{ padding:"12px 8px",borderRadius:12,cursor:"pointer",textAlign:"center",
                    border:`2px solid ${scope===opt.s?TEAL:"#e2e8f0"}`,
                    background:scope===opt.s?"Rgba(0,194,168,.08)":"#fff",transition:"All .15S" }}>
                  <div style={{ fontSize:22,marginBottom:3 }}>{opt.emoji}</div>
                  <div style={{ fontSize:12,fontWeight:700,color:scope===opt.s?TEAL:NAVY }}>{opt.label}</div>
                  <div style={{ fontSize:10,color:"#94a3b8",marginTop:2 }}>{opt.sub}</div>
                </button>
              ))}
            </div>
          </div>

          {/* Employee picker */}
          {scope==="one"&&(
            <div>
              <label style={{ display:"block",fontSize:11,fontWeight:700,color:"#64748b",
                textTransform:"uppercase",letterSpacing:"0.07Em",marginBottom:6 }}>
                Select employee <span style={{ color:"#ef4444" }}>*</span>
              </label>
              <div style={{ position:"relative",marginBottom:6 }}>
                <Ic d={ICONS.search} size={14} color="#9Ca3Af"
                  style={{ position:"absolute",left:12,top:"50%",transform:"Translatey(-50%)",pointerEvents:"none" }}/>
                <input value={empSearch} onChange={e=>setEmpSearch(e.target.value)}
                  placeholder="Search Employee…"
                  style={{ ...iSt,width:"100%",paddingLeft:36 }}/>
              </div>
              <div style={{ maxHeight:180,overflowY:"auto",border:"1.5px solid #e5e7eb",borderRadius:10,padding:6 }}>
                {filteredEmps.map(emp=>{
                  const sid=String(emp.id); const isSel=selectedEmp===sid;
                  return (
                    <div key={emp.id} onClick={()=>setSelectedEmp(sid)}
                      style={{ display:"flex",alignItems:"center",gap:10,padding:"8px 10px",borderRadius:8,cursor:"pointer",
                        background:isSel?"Rgba(0,194,168,.08)":"transparent",
                        border:`1.5px solid ${isSel?"Rgba(0,194,168,.3)":"transparent"}`,marginBottom:2 }}>
                      <div style={{ width:30,height:30,borderRadius:"50%",flexShrink:0,
                        background:`linear-gradient(135deg,${CORAL},#ff5722)`,
                        display:"flex",alignItems:"center",justifyContent:"center",
                        fontSize:11,fontWeight:900,color:"#fff" }}>{initials(emp.fullName||emp.name)}</div>
                      <div style={{ flex:1,minWidth:0 }}>
                        <div style={{ fontSize:12,fontWeight:600,color:NAVY,overflow:"hidden",textOverflow:"ellipsis",whiteSpace:"nowrap" }}>{emp.fullName||emp.name}</div>
                        <div style={{ fontSize:11,color:"#94a3b8" }}>{emp.email}</div>
                      </div>
                      {isSel&&<Ic d={ICONS.check} size={14} sw={2.5} color={TEAL}/>}
                    </div>
                  );
                })}
                {filteredEmps.length===0&&<p style={{ fontSize:12,color:"#94a3b8",textAlign:"center",padding:12,margin:0 }}>No Employees Found</p>}
              </div>
            </div>
          )}

          {/* Department picker */}
          {scope==="dept"&&(
            <div>
              <label style={{ display:"block",fontSize:11,fontWeight:700,color:"#64748b",
                textTransform:"uppercase",letterSpacing:"0.07Em",marginBottom:6 }}>
                Select department <span style={{ color:"#ef4444" }}>*</span>
              </label>
              {departments.length>0 ? (
                <select value={department} onChange={e=>setDepartment(e.target.value)}
                  style={{ ...iSt,width:"100%",cursor:"pointer" }}>
                  <option value="ALL">— Choose A Department —</option>
                  {departments.map(d=>(
                    <option key={d} value={d}>
                      {d} ({employees.filter(e=>(e.department||e.departmentName)===d).length} employees)
                    </option>
                  ))}
                </select>
              ) : (
                <div style={{ background:"#f8fafc",borderRadius:10,padding:"10px 14px",fontSize:12,color:"#94a3b8",border:"1.5px solid #e5e7eb" }}>
                  No department info found on employees. Use "All employees" instead.
                </div>
              )}
            </div>
          )}

          {/* All employees info banner */}
          {scope==="all"&&(
            <div style={{ background:"Rgba(0,194,168,.07)",border:"1px solid rgba(0,194,168,.25)",
              borderRadius:10,padding:"10px 14px" }}>
              <p style={{ fontSize:12,fontWeight:600,color:"#0d7377",margin:0 }}>
                📢 Notification will be sent to all <strong>{employees.length}</strong> employees.
              </p>
            </div>
          )}

          {/* Step 2 — Action type */}
          <div>
            <label style={{ display:"block",fontSize:11,fontWeight:700,color:"#64748b",
              textTransform:"uppercase",letterSpacing:"0.07em",marginBottom:8 }}>
              What action do you need? <span style={{ color:"#ef4444" }}>*</span>
            </label>
            <div style={{ display:"grid",gridTemplateColumns:"1fr 1fr",gap:10 }}>
              {ACTIONS.map(opt=>(
                <button key={opt.key} onClick={()=>setAction(opt.key)}
                  style={{ padding:"12px",borderRadius:12,cursor:"pointer",textAlign:"left",
                    border:`2px solid ${action===opt.key?opt.color:"#e2e8f0"}`,
                    background:action===opt.key?`${opt.color}12`:"#fff",
                    transition:"All .15S",display:"flex",alignItems:"flex-start",gap:10 }}>
                  <div style={{ color:action===opt.key?opt.color:"#9ca3af",marginTop:1,flexShrink:0 }}>
                    <Ic d={ICONS[opt.icon]} size={16} sw={2}/>
                  </div>
                  <div>
                    <div style={{ fontSize:12,fontWeight:700,color:action===opt.key?opt.color:NAVY }}>{opt.label}</div>
                    <div style={{ fontSize:10,color:"#94a3b8",marginTop:2 }}>{opt.desc}</div>
                  </div>
                </button>
              ))}
            </div>
          </div>

          {/* Message */}
          <div>
            <label style={{ display:"block",fontSize:11,fontWeight:700,color:"#64748b",
              textTransform:"uppercase",letterSpacing:"0.07em",marginBottom:6 }}>
              {action==="custom" ? "Your Message *" : "Custom Message (Optional)"}
            </label>
            <textarea value={customMsg} onChange={e=>setCustomMsg(e.target.value)}
              placeholder={DEFAULT_MSGS[action] || "Type Your Message Here…"}
              style={{ ...iSt,width:"100%",minHeight:80,resize:"vertical",lineHeight:1.6,fontFamily:"inherit" }}/>
            {action!=="custom"&&(
              <p style={{ fontSize:10,color:"#94a3b8",marginTop:4,marginBottom:0 }}>
                Default: "{DEFAULT_MSGS[action]}"
              </p>
            )}
          </div>

          {/* Preview */}
          {targets.length>0&&(
            <div style={{ background:SURF,borderRadius:10,padding:"12px 14px",border:"1px solid #e8ecf2" }}>
              <p style={{ fontSize:12,fontWeight:700,color:NAVY,margin:"0 0 6px" }}>📋 Preview</p>
              <p style={{ fontSize:11,color:"#64748b",margin:"0 0 3px" }}>
                <strong>To:</strong> {targets.length} employee{targets.length!==1?"s":""} —{" "}
                {targets.slice(0,3).map(e=>e.fullName||e.name||e.email).join(", ")}
                {targets.length>3?` +${targets.length-3} more`:""}
              </p>
              <p style={{ fontSize:11,color:"#64748b",margin:0 }}>
                <strong>Message:</strong> {messageToSend.slice(0,120)}{messageToSend.length>120?"…":""}
              </p>
            </div>
          )}

          {error&&(
            <div style={{ background:"#fef2f2",border:"1px solid #fecaca",borderRadius:8,
              padding:"10px 14px",fontSize:12,color:"#b91c1c",fontWeight:600 }}>  {error}</div>
          )}

          <div style={{ display:"flex",gap:10 }}>
            <button onClick={onClose}
              style={{ flex:1,padding:11,borderRadius:10,border:"1.5px solid #e5e7eb",
                background:"#fff",color:"#64748b",fontSize:13,fontWeight:600,cursor:"pointer" }}>
              Cancel
            </button>
            <button onClick={handleSend} disabled={sending}
              style={{ flex:2,padding:11,borderRadius:10,border:"none",fontSize:13,fontWeight:700,
                cursor:sending?"not-allowed":"pointer",display:"flex",alignItems:"center",
                justifyContent:"center",gap:8,color:"#fff",
                background:sending?"#94a3b8":`linear-gradient(135deg,${TEAL},#00a896)` }}>
              {sending
                ? <>⟳ Sending to {targets.length}…</>
                : <><Ic d={ICONS.send} size={14} sw={2} color="#Fff"/> Send Notification</>}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

// ─────────────────────────────────────────────────────────────────────────────
//  MAIN COMPONENT
// ─────────────────────────────────────────────────────────────────────────────
const AdminDocuments = () => {
  const [employees,        setEmployees]        = useState([]);
  const [expandedEmployee, setExpandedEmployee] = useState(null);
  const [search,           setSearch]           = useState("");
  const [statusFilter,     setStatusFilter]     = useState("ALL");
  const [signedFilter,     setSignedFilter]     = useState("ALL");
  const [loading,          setLoading]          = useState(false);
  const [message,          setMessage]          = useState({ type:"", text:"" });
  const [refreshing,       setRefreshing]       = useState(false);
  const [authChecked,      setAuthChecked]      = useState(false);
  const [isAuthenticated,  setIsAuthenticated]  = useState(false);
  const [downloadingId,    setDownloadingId]    = useState(null);
  // Notify modal state
  const [showNotify,       setShowNotify]       = useState(false);
  const [notifyEmployee,   setNotifyEmployee]   = useState(null); // null = all/dept mode

  useEffect(() => {
    const token    = localStorage.getItem("token");
    const userRole = localStorage.getItem("userRole");
    if (!token)             { showMessage("error","No authentication token found."); setAuthChecked(true); return; }
    if (userRole !== "ADMIN") { showMessage("error",`Access denied. Admin required. Role: ${userRole||"none"}`); setAuthChecked(true); return; }
    setIsAuthenticated(true); setAuthChecked(true);
  }, []);

  useEffect(() => { if (authChecked && isAuthenticated) fetchAllDocuments(); }, [authChecked, isAuthenticated]);

  const showMessage = (type, text) => { setMessage({type,text}); setTimeout(()=>setMessage({type:"",text:""}),5500); };

  const fetchAllDocuments = async (showRefreshMessage=false) => {
    if (showRefreshMessage) setRefreshing(true); else setLoading(true);
    try {
      const res = await api.get("/api/documents/admin/all-documents");
      setEmployees(res.data);
    } catch(err) { showMessage("error", err.response?.data?.message || err.message); }
    finally { setLoading(false); setRefreshing(false); }
  };

  const filteredEmployees = useMemo(() => employees.filter(emp => {
    const matchSearch = !search.trim() ||
      emp.name?.toLowerCase().includes(search.toLowerCase()) ||
      emp.id?.toString().toLowerCase().includes(search.toLowerCase()) ||
      emp.email?.toLowerCase().includes(search.toLowerCase());
    if (!matchSearch) return false;
    if (statusFilter !== "ALL" || signedFilter !== "ALL") {
      const docs = emp.documents || [];
      const hasMatch = docs.some(d => {
        const statusOk = statusFilter==="ALL" || d.status?.toUpperCase()===statusFilter;
        const isSigned = !!(d.signedFileUrl || d.signed_file_url || d.signed);
        const signedOk = signedFilter==="ALL"
          || (signedFilter==="SIGNED"   && isSigned)
          || (signedFilter==="UNSIGNED" && !isSigned);
        return statusOk && signedOk;
      });
      return hasMatch;
    }
    return true;
  }), [employees, search, statusFilter, signedFilter]);

  const getFilteredDocs = (employee) => {
    let docs = employee.documents || [];
    if (statusFilter !== "ALL") docs = docs.filter(d=>d.status?.toUpperCase()===statusFilter);
    if (signedFilter !== "ALL") {
      docs = docs.filter(d => {
        const isSigned = !!(d.signedFileUrl || d.signed_file_url || d.signed);
        return signedFilter==="SIGNED" ? isSigned : !isSigned;
      });
    }
    return docs;
  };

  const handleDownload = async (doc, e, preferSigned=false) => {
    if (e) e.stopPropagation();
    setDownloadingId(doc.id + (preferSigned?"_s":""));
    await downloadDoc(doc, showMessage, preferSigned);
    setDownloadingId(null);
  };

  const handleDownloadAll = async (employee, e) => {
    if (e) e.stopPropagation();
    const docs = employee.documents || [];
    if (!docs.length) { showMessage("error","No documents available"); return; }
    showMessage("info",`Downloading ${docs.length} document(s)…`);
    for (let i=0; i<docs.length; i++) {
      if (i>0) await new Promise(r=>setTimeout(r,600));
      await downloadDoc(docs[i], ()=>{}, false);
    }
    showMessage("success",`Downloaded ${docs.length} document(s)`);
  };

  // Open notify modal for a specific employee
  const openNotifyForEmployee = (emp, e) => {
    if (e) e.stopPropagation();
    setNotifyEmployee(emp);
    setShowNotify(true);
  };

  // Open notify modal in global mode (no preselected employee)
  const openNotifyGlobal = () => {
    setNotifyEmployee(null);
    setShowNotify(true);
  };

  const handleNotifySent = (msg) => {
    setShowNotify(false);
    setNotifyEmployee(null);
    showMessage("success", msg);
  };

  const stats = useMemo(() => {
    const all = employees.flatMap(e=>e.documents||[]);
    return {
      totalDocs: all.length,
      pending:   all.filter(d=>["PENDING","SUBMITTED"].includes(d.status?.toUpperCase())).length,
      approved:  all.filter(d=>d.status?.toUpperCase()==="APPROVED").length,
      rejected:  all.filter(d=>d.status?.toUpperCase()==="REJECTED").length,
      signed:    all.filter(d=>!!(d.signedFileUrl||d.signed_file_url||d.signed)).length,
    };
  }, [employees]);

  if (!authChecked) return (
    <div style={{ minHeight:"60vh",display:"flex",alignItems:"center",justifyContent:"center" }}>
      <div style={{ textAlign:"center" }}>
        <div style={{ width:48,height:48,borderRadius:"50%",border:"3px solid rgba(255,107,53,.2)",borderTopColor:CORAL,animation:"doc-spin 1s linear infinite",margin:"0 auto 16px" }}/>
        <p style={{ fontSize:14,color:"#6b7280" }}>Checking Authentication…</p>
      </div>
    </div>
  );

  if (authChecked && !isAuthenticated) return (
    <div style={{ minHeight:"60vh",display:"flex",alignItems:"center",justifyContent:"center",padding:20 }}>
      <div style={{ background:"#fff",borderRadius:20,padding:"40px 36px",maxWidth:400,width:"100%",textAlign:"center" }}>
        <div style={{ width:64,height:64,borderRadius:"50%",background:"#fef2f2",display:"flex",alignItems:"center",justifyContent:"center",margin:"0 auto 16px" }}>
          <Ic d={ICONS.shield} size={28} sw={2} color="#ef4444"/>
        </div>
        <h2 style={{ fontSize:20,fontWeight:900,color:NAVY,marginBottom:8 }}>Access Denied</h2>
        <p style={{ fontSize:13,color:"#6b7280",marginBottom:20 }}>Admin Privileges Required.</p>
        <button onClick={()=>window.location.href="/login"} style={{ ...btnC,width:"100%",justifyContent:"center",padding:"12px 0",borderRadius:12 }}>Go To Login</button>
      </div>
    </div>
  );

  return (
    <>
      <style>{`
        @import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600;700&display=swap');
        .doc-root{font-family:'DM Sans',sans-serif;} .doc-fd{font-family:'Sora',sans-serif;}
        @keyframes doc-spin{to{transform:rotate(360deg)}}
        .doc-emp-hdr:hover{background:#fafafa;} .doc-row:hover{background:#fafafa;}
        .doc-emp:hover{box-shadow:0 8px 24px rgba(13,31,45,.09)!important;}
        .doc-icon-btn:hover{transform:scale(1.06);}
        .signed-row{background:linear-gradient(90deg,#f0fdf4,#fff)!important;}
        .notify-btn:hover{opacity:.85;}
      `}</style>
      <div className="doc-root" style={{ maxWidth:1200,margin:"0 auto" }}>

        <PageHeader title="Documents Dashboard" description="View, download, verify signed copies and notify employees." actions={<><Button variant="secondary" onClick={openNotifyGlobal}><Ic d={ICONS.bell} size={14}/> Notify Employees</Button><Button variant="secondary" onClick={()=>fetchAllDocuments(true)} disabled={refreshing||loading}><Ic d={ICONS.refresh} size={13}/>{refreshing?"Refreshing…":"Refresh"}</Button></>} />
        

        {/* Message toast */}
        {message.text && (
          <div style={{ display:"flex",alignItems:"center",gap:10,padding:"12px 16px",borderRadius:12,marginBottom:18,fontSize:13,fontWeight:600,
            background:message.type==="success"?"#f0fdf4":message.type==="info"?"Rgba(0,194,168,.08)":"#fef2f2",
            border:`1px solid ${message.type==="success"?"#86efac":message.type==="info"?"Rgba(0,194,168,.3)":"#fca5a5"}`,
            color:message.type==="success"?"#16a34a":message.type==="info"?TEAL:"#b91c1c" }}>
            <Ic d={message.type==="success"?ICONS.checkCircle:ICONS.warn} size={16}/>
            <span style={{ flex:1 }}>{message.text}</span>
            <button onClick={()=>setMessage({type:"",text:""})} style={{ background:"none",border:"none",cursor:"pointer",color:"inherit",fontSize:11,fontWeight:700,textDecoration:"underline" }}>Dismiss</button>
          </div>
        )}

        {/* Stats */}
        <div style={{ display:"grid",gridTemplateColumns:"repeat(auto-fit,minmax(130px,1fr))",gap:12,marginBottom:22 }}>
          {[
            { label:"Total Documents", val:stats.totalDocs, color:CORAL,    bg:"Rgba(255,107,53,.08)",  icon:"folder"      },
            { label:"Pending Review",  val:stats.pending,   color:"#F59E0B",bg:"Rgba(245,158,11,.08)",  icon:"clock"       },
            { label:"Approved",        val:stats.approved,  color:"#16A34A",bg:"Rgba(22,163,74,.08)",   icon:"Checkcircle" },
            { label:"Rejected",        val:stats.rejected,  color:"#Ef4444",bg:"Rgba(239,68,68,.08)",   icon:"Xcircle"     },
            { label:"Signed",          val:stats.signed,    color:"#6366F1",bg:"Rgba(99,102,241,.08)",  icon:"check"       },
          ].map(s=>(
            <div key={s.label} style={{ ...card,padding:"18px 20px" }}>
              <div style={{ display:"flex",alignItems:"center",gap:12 }}>
                <div style={{ width:44,height:44,borderRadius:12,background:s.bg,display:"flex",alignItems:"center",justifyContent:"center",color:s.color,flexShrink:0 }}>
                  <Ic d={ICONS[s.icon]} size={22} sw={1.8}/>
                </div>
                <div>
                  <p style={{ fontSize:11,color:"#6b7280",margin:"0 0 2px" }}>{s.label}</p>
                  <p className="doc-fd" style={{ fontSize:24,fontWeight:900,color:"#111827",margin:0,lineHeight:1 }}>{s.val}</p>
                </div>
              </div>
            </div>
          ))}
        </div>

        {/* Search & Filter */}
        <div style={{ ...card,padding:"16px 20px",marginBottom:22 }}>
          <div style={{ display:"flex",flexWrap:"wrap",alignItems:"center",gap:14 }}>
            <div style={{ position:"relative",flex:1,maxWidth:360,minWidth:180 }}>
              <div style={{ position:"absolute",left:13,top:"50%",transform:"translateY(-50%)",color:"#9ca3af",pointerEvents:"none" }}><Ic d={ICONS.search} size={16} sw={2}/></div>
              <input type="text" placeholder="Search By Name, ID, Or Email" value={search} onChange={e=>setSearch(e.target.value)}
                style={{ ...iSt,width:"100%",paddingLeft:40,borderRadius:999,background:SURF }}/>
            </div>
            <div style={{ display:"flex",alignItems:"center",gap:8 }}>
              <Ic d={ICONS.filter} size={16} sw={2} color="#9ca3af"/>
              <select value={statusFilter} onChange={e=>setStatusFilter(e.target.value)}
                style={{ ...iSt,borderRadius:999,background:SURF,cursor:"pointer",appearance:"none",padding:"9px 18px" }}>
                <option value="ALL">All Status</option>
                <option value="SUBMITTED">Submitted</option>
                <option value="PENDING">Pending</option>
                <option value="APPROVED">Approved</option>
                <option value="REJECTED">Rejected</option>
              </select>
            </div>
            <div style={{ display:"flex",alignItems:"center",gap:8 }}>
              <Ic d={ICONS.pen} size={16} sw={2} color="#9ca3af"/>
              <select value={signedFilter} onChange={e=>setSignedFilter(e.target.value)}
                style={{ ...iSt,borderRadius:999,background:SURF,cursor:"pointer",appearance:"none",padding:"9px 18px" }}>
                <option value="ALL">All Signatures</option>
                <option value="SIGNED">Signed Only</option>
                <option value="UNSIGNED">Unsigned Only</option>
              </select>
            </div>
          </div>
        </div>

        {/* Section header */}
        <div style={{ display:"flex",alignItems:"center",justifyContent:"space-between",marginBottom:14 }}>
          <h2 className="doc-fd" style={{ fontSize:17,fontWeight:900,color:NAVY,margin:0 }}>Employees ({filteredEmployees.length})</h2>
          {filteredEmployees.length>0 && (
            <span style={{ fontSize:12,color:"#9ca3af",fontWeight:600 }}>
              {filteredEmployees.reduce((s,e)=>s+(e.documents?.length||0),0)} documents
              {" · "}
              <span style={{ color:"#16a34a",fontWeight:700 }}>
                {filteredEmployees.reduce((s,e)=>s+(e.documents||[]).filter(d=>!!(d.signedFileUrl||d.signed_file_url||d.signed)).length,0)} signed
              </span>
            </span>
          )}
        </div>

        {/* Employee list */}
        <div style={{ display:"flex",flexDirection:"column",gap:14 }}>
          {loading ? (
            <div style={{ ...card,padding:"64px",textAlign:"center" }}>
              <div style={{ width:48,height:48,borderRadius:"50%",border:"3px solid rgba(255,107,53,.2)",borderTopColor:CORAL,animation:"Doc-Spin 1S Linear Infinite",margin:"0 auto 16px" }}/>
              <p style={{ fontSize:14,color:"#6b7280",fontWeight:600,margin:0 }}>Loading Documents…</p>
            </div>
          ) : filteredEmployees.length===0 ? (
            <div style={{ ...card,padding:"56px 24px",textAlign:"center" }}>
              <div style={{ marginBottom:12 }}><Ic d={ICONS.users} size={48} color="#D1D5Db"/></div>
              <p style={{ fontSize:15,fontWeight:700,color:"#6b7280",margin:"0 0 6px" }}>No Employees Found</p>
              <p style={{ fontSize:13,color:"#9ca3af",margin:"0 0 16px" }}>
                {search||statusFilter!=="ALL"||signedFilter!=="ALL" ? "Try Adjusting Your Filters" : "No Employees With Documents Yet"}
              </p>
              {employees.length===0&&!loading&&(
                <button onClick={()=>fetchAllDocuments(true)} style={{ ...btnC,margin:"0 auto",borderRadius:10 }}>Retry</button>
              )}
            </div>
          ) : filteredEmployees.map(employee => {
            const filteredDocs = getFilteredDocs(employee);
            const isOpen       = expandedEmployee===employee.id;
            const signedCount  = (employee.documents||[]).filter(d=>!!(d.signedFileUrl||d.signed_file_url||d.signed)).length;

            return (
              <div key={employee.id} className="doc-emp"
                style={{ background:"#fff",borderRadius:20,boxShadow:"0 2px 8px rgba(13,31,45,.04)",overflow:"hidden",border:"1px solid #f0f0f0",transition:"Box-Shadow .2S" }}>

                {/* Employee header row */}
                <div className="doc-emp-hdr" onClick={()=>setExpandedEmployee(isOpen?null:employee.id)}
                  style={{ display:"flex",alignItems:"center",justifyContent:"space-between",padding:"18px 22px",cursor:"pointer",gap:16,transition:"Background .15S" }}>
                  <div style={{ display:"flex",alignItems:"center",gap:14,flex:1,minWidth:0 }}>
                    <div style={{ width:48,height:48,background:`linear-gradient(135deg,${CORAL},#FF5722)`,borderRadius:"50%",display:"flex",alignItems:"center",justifyContent:"center",fontSize:18,fontWeight:900,color:"#fff",flexShrink:0 }}>
                      {initials(employee.name)}
                    </div>
                    <div style={{ flex:1,minWidth:0 }}>
                      <h3 className="doc-fd" style={{ fontSize:15,fontWeight:800,color:"#111827",margin:"0 0 4px",overflow:"hidden",textOverflow:"ellipsis",whiteSpace:"nowrap" }}>
                        {employee.name||"Unknown Employee"}
                      </h3>
                      <div style={{ display:"flex",flexWrap:"wrap",gap:12 }}>
                        {(employee.employeeId||employee.employeeCode) && <span style={{ fontSize:12,color:"#9ca3af" }}>ID: {employee.employeeId||employee.employeeCode}</span>}
                        {employee.email&&<span style={{ fontSize:12,color:"#9ca3af" }}>{employee.email}</span>}
                      </div>
                    </div>
                    {/* Doc count */}
                    <div style={{ display:"flex",alignItems:"center",gap:6,background:"Rgba(255,107,53,.08)",borderRadius:999,padding:"6px 12px",flexShrink:0 }}>
                      <Ic d={ICONS.pkg} size={14} sw={2} color={CORAL}/>
                      <span className="doc-fd" style={{ fontSize:13,fontWeight:800,color:CORAL }}>{filteredDocs?.length||0}</span>
                    </div>
                    {/* Signed count */}
                    {signedCount>0&&(
                      <div style={{ display:"flex",alignItems:"center",gap:5,background:"#f0fdf4",borderRadius:999,padding:"5px 10px",flexShrink:0,border:"1px solid #bbf7d0" }}>
                        <Ic d={ICONS.check} size={12} sw={2.5} color="#16A34A"/>
                        <span style={{ fontSize:12,fontWeight:800,color:"#16a34a" }}>{signedCount} signed</span>
                      </div>
                    )}
                  </div>
                  <div style={{ display:"flex",alignItems:"center",gap:8,flexShrink:0 }}>
                    {/* Per-employee Notify button */}
                    <button className="notify-btn"
                      onClick={e=>openNotifyForEmployee(employee, e)}
                      title="Send Notification To This Employee"
                      style={{ display:"flex",alignItems:"center",gap:5,padding:"7px 13px",borderRadius:9,
                        border:"1.5px solid rgba(0,194,168,.3)",background:"Rgba(0,194,168,.07)",
                        color:TEAL,fontSize:11,fontWeight:700,cursor:"pointer",transition:"Opacity .15S" }}>
                      <Ic d={ICONS.bell} size={13} sw={2} color={TEAL}/> Notify
                    </button>
                    {(filteredDocs?.length||0)>0&&(
                      <button onClick={e=>handleDownloadAll(employee,e)} style={{ ...btnC,padding:"8px 16px" }}>
                        <Ic d={ICONS.download} size={15} sw={2.5} color="#Fff"/><span>Download All</span>
                      </button>
                    )}
                    <div style={{ color:"#9ca3af",transition:"Transform .2S",transform:isOpen?"Rotate(90Deg)":"Rotate(0Deg)" }}>
                      <Ic d={ICONS.chevR} size={22} sw={2}/>
                    </div>
                  </div>
                </div>

                {/* Expanded: document table */}
                {isOpen&&(
                  <div style={{ borderTop:"1px solid #f0f0f0" }}>
                    {filteredDocs&&filteredDocs.length>0 ? (
                      <div style={{ overflowX:"auto" }}>
                        <table style={{ width:"100%",borderCollapse:"collapse" }}>
                          <thead>
                            <tr style={{ background:SURF }}>
                              {["Document Type","File Name","Status","Signature","Uploaded On","Actions"].map((h,i)=>(
                                <th key={h} style={{ padding:"10px 20px",textAlign:i===5?"right":"left",fontSize:10,fontWeight:700,textTransform:"uppercase",letterSpacing:".07Em",color:"#9ca3af" }}>{h}</th>
                              ))}
                            </tr>
                          </thead>
                          <tbody>
                            {filteredDocs.map((doc,idx)=>{
                              const hasSigned = !!(doc.signedFileUrl || doc.signed_file_url || doc.signed);
                              return (
                                <tr key={doc.id||idx} className={`doc-row ${hasSigned?"signed-row":""}`}
                                  style={{ borderTop:"1px solid #f5f5f5",transition:"Background .15S" }}>

                                  <td style={{ padding:"14px 20px" }}>
                                    <div style={{ display:"flex",alignItems:"center",gap:8 }}>
                                      <Ic d={ICONS.file} size={15} sw={1.8} color="#9Ca3Af"/>
                                      <span style={{ fontSize:13,fontWeight:600,color:NAVY }}>{doc.documentType||"N/A"}</span>
                                    </div>
                                  </td>

                                  <td style={{ padding:"14px 20px" }}>
                                    <div style={{ fontSize:13,fontWeight:600,color:NAVY }}>{doc.fileName||"Unknown"}</div>
                                    {doc.fileSize&&<div style={{ fontSize:11,color:"#9ca3af",marginTop:2 }}>{doc.fileSize}</div>}
                                  </td>

                                  <td style={{ padding:"14px 20px" }}><StatusBadge status={doc.status}/></td>

                                  <td style={{ padding:"14px 20px" }}><SignedBadge doc={doc}/></td>

                                  <td style={{ padding:"14px 20px" }}>
                                    <div style={{ display:"flex",alignItems:"center",gap:6,fontSize:12,color:"#6b7280" }}>
                                      <Ic d={ICONS.calendar} size={13} sw={2} color="#9Ca3Af"/>
                                      {doc.uploadedOn||"N/A"}
                                    </div>
                                  </td>

                                  <td style={{ padding:"14px 20px" }}>
                                    <div style={{ display:"flex",justifyContent:"flex-end",gap:6,flexWrap:"wrap" }}>

                                      {/* View original */}
                                      <button onClick={()=>viewDoc(doc,false)} className="doc-icon-btn" title="View Original"
                                        style={{ width:32,height:32,display:"flex",alignItems:"center",justifyContent:"center",borderRadius:8,background:SURF,border:"1.5px solid #e5e7eb",cursor:"pointer",color:"#6b7280",transition:"All .2S" }}
                                        onMouseEnter={e=>{e.currentTarget.style.borderColor=TEAL;e.currentTarget.style.color=TEAL;e.currentTarget.style.background="Rgba(0,194,168,.08)";}}
                                        onMouseLeave={e=>{e.currentTarget.style.borderColor="#E5E7Eb";e.currentTarget.style.color="#6B7280";e.currentTarget.style.background=SURF;}}>
                                        <Ic d={ICONS.eye} size={14} sw={2}/>
                                      </button>

                                      {/* Download original */}
                                      <button onClick={e=>handleDownload(doc,e,false)} className="doc-icon-btn" title="Download Original"
                                        disabled={downloadingId===doc.id}
                                        style={{ width:32,height:32,display:"flex",alignItems:"center",justifyContent:"center",borderRadius:8,background:downloadingId===doc.id?"#f0f0f0":SURF,border:"1.5px solid #e5e7eb",cursor:downloadingId===doc.id?"not-allowed":"pointer",color:"#6b7280",transition:"All .2S" }}
                                        onMouseEnter={e=>{if(downloadingId!==doc.id){e.currentTarget.style.borderColor=CORAL;e.currentTarget.style.color=CORAL;e.currentTarget.style.background="Rgba(255,107,53,.08)";}}}
                                        onMouseLeave={e=>{e.currentTarget.style.borderColor="#E5E7Eb";e.currentTarget.style.color="#6B7280";e.currentTarget.style.background=SURF;}}>
                                        {downloadingId===doc.id
                                          ? <div style={{ width:12,height:12,borderRadius:"50%",border:"2px solid #ccc",borderTopColor:CORAL,animation:"Doc-Spin 0.7S Linear Infinite" }}/>
                                          : <Ic d={ICONS.download} size={14} sw={2}/>}
                                      </button>

                                      {/* View signed copy */}
                                      {hasSigned && (
                                        <button onClick={()=>viewDoc(doc,true)} className="doc-icon-btn" title="View Signed Copy"
                                          style={{ height:32,display:"flex",alignItems:"center",gap:5,padding:"0 10px",borderRadius:8,background:"#f0fdf4",border:"1.5px solid #bbf7d0",cursor:"pointer",color:"#16a34a",fontSize:11,fontWeight:700,transition:"All .2S" }}>
                                          <Ic d={ICONS.eye} size={13} sw={2} color="#16A34A"/> Signed
                                        </button>
                                      )}

                                      {/* Download signed copy */}
                                      {hasSigned && (
                                        <button onClick={e=>handleDownload(doc,e,true)} className="doc-icon-btn" title="Download Signed Copy"
                                          disabled={downloadingId===doc.id+"_s"}
                                          style={{ height:32,display:"flex",alignItems:"center",gap:5,padding:"0 10px",borderRadius:8,background:"#f0fdf4",border:"1.5px solid #bbf7d0",cursor:"pointer",color:"#16a34a",fontSize:11,fontWeight:700,transition:"All .2S" }}>
                                          {downloadingId===doc.id+"_s"
                                            ? <div style={{ width:12,height:12,borderRadius:"50%",border:"2px solid #bbf7d0",borderTopColor:"#16a34a",animation:"Doc-Spin 0.7S Linear Infinite" }}/>
                                            : <Ic d={ICONS.download} size={13} sw={2} color="#16A34A"/>}
                                          {downloadingId!==doc.id+"_s"&&"Dl Signed"}
                                        </button>
                                      )}

                                      {/* Notify this employee about this doc */}
                                      <button onClick={e=>openNotifyForEmployee(employee,e)} className="doc-icon-btn" title="Notify Employee"
                                        style={{ width:32,height:32,display:"flex",alignItems:"center",justifyContent:"center",borderRadius:8,background:"Rgba(0,194,168,.06)",border:"1.5px solid rgba(0,194,168,.25)",cursor:"pointer",color:TEAL,transition:"All .2S" }}>
                                        <Ic d={ICONS.bell} size={13} sw={2} color={TEAL}/>
                                      </button>
                                    </div>
                                  </td>
                                </tr>
                              );
                            })}
                          </tbody>
                        </table>
                      </div>
                    ) : (
                      <div style={{ padding:"48px 24px",textAlign:"center" }}>
                        <div style={{ marginBottom:12 }}><Ic d={ICONS.file} size={40} color="#D1D5Db"/></div>
                        <p style={{ fontSize:14,fontWeight:600,color:"#6b7280",margin:"0 0 6px" }}>No Documents Found</p>
                        <p style={{ fontSize:12,color:"#9ca3af",margin:0 }}>
                          {statusFilter!=="ALL"||signedFilter!=="ALL" ? "Try Adjusting Your Filters" : "This Employee Hasn't Uploaded Any Documents Yet"}
                        </p>
                        {/* Notify to upload */}
                        <button onClick={e=>openNotifyForEmployee(employee,e)}
                          style={{ marginTop:16,display:"inline-flex",alignItems:"center",gap:6,padding:"8px 16px",
                            borderRadius:10,border:"none",background:`linear-gradient(135deg,${TEAL},#00a896)`,
                            color:"#fff",fontSize:12,fontWeight:700,cursor:"pointer" }}>
                          <Ic d={ICONS.bell} size={13} sw={2} color="#Fff"/> Send Upload Reminder
                        </button>
                      </div>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>

      {/* Notify Modal */}
      {showNotify && (
        <NotifyModal
          employees={employees}
          preselectedEmployee={notifyEmployee}
          onClose={()=>{ setShowNotify(false); setNotifyEmployee(null); }}
          onSent={handleNotifySent}
        />
      )}
    </>
  );
};

export default AdminDocuments;
