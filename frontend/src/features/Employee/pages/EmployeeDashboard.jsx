import React, { useEffect, useState, useRef } from "react";
import api, { API_BASE_URL } from "@/lib/apiClient";
import { Calendar, Clock, Activity, Camera, Upload, X, Check, TrendingUp, Lock } from "lucide-react";

const cleanBase = API_BASE_URL.replace(/\/+$/, "");
const T = { navy:"#0D1F2D", coral:"#FF6B35", teal:"#00C2A8", navyMid:"#1E3448", bg:"#F5F7FB", border:"#E8ECF2" };

const CSS = `
@import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600&display=swap');
.edb * { font-family:'DM Sans',sans-serif; box-sizing:border-box; }
.edb .fd { font-family:'Sora',sans-serif; }
.edb-card { background:#fff; border:1.5px solid #E8ECF2; border-radius:18px; box-shadow:0 2px 12px rgba(13,31,45,.05); transition:box-shadow .2s; }
.edb-card:hover { box-shadow:0 4px 20px rgba(13,31,45,.09); }
.edb-stat-chip { display:inline-flex; align-items:center; gap:6px; border-radius:999px; padding:5px 12px; font-size:11px; font-weight:600; border:1.5px solid; }
.edb-avatar-ring { border-radius:50%; overflow:hidden; cursor:pointer; position:relative; background:linear-gradient(135deg,rgba(255,107,53,.15),rgba(0,194,168,.15)); border:3px solid rgba(255,107,53,.3); transition:all .2s; }
.edb-avatar-ring:hover { border-color:#FF6B35; }
.edb-avatar-ring .cam-overlay { position:absolute; inset:0; background:rgba(0,0,0,0); display:flex; align-items:center; justify-content:center; opacity:0; transition:all .2s; }
.edb-avatar-ring:hover .cam-overlay { background:rgba(0,0,0,.45); opacity:1; }
@keyframes edbFadeUp { from{opacity:0;transform:translateY(10px)} to{opacity:1;transform:translateY(0)} }
.edb-animate { animation:edbFadeUp .4s ease both; }
@keyframes spin { to{transform:rotate(360deg)} }
.edb-action-card { background:#fff; border:1.5px solid #E8ECF2; border-radius:14px; padding:14px 16px; cursor:pointer; transition:all .2s; display:flex; align-items:center; gap:12px; }
.edb-action-card:hover { border-color:#FF6B35; box-shadow:0 4px 16px rgba(255,107,53,.12); transform:translateY(-1px); }
@media(max-width:640px){.edb-mini-grid{grid-template-columns:1fr!important}}
`;

function fixPhotoUrl(raw) {
  if (!raw || typeof raw !== "string") return "";
  const url = raw.trim();
  if (url.startsWith("blob:")) return url;
  if (url.includes("cloudinary.com")||url.includes("amazonaws.com")||url.includes("googleapis.com")||url.includes("firebasestorage")) return url;
  if (url.includes("localhost")||url.includes("127.0.0.1")) { const m=url.match(/https?:\/\/[^/]+(\/.*)/); if(m) return `${cleanBase}${m[1]}`; }
  if (url.startsWith("/")) return `${cleanBase}${url}`;
  return url;
}

function Avatar({ src, name }) {
  const [err, setErr] = useState(false);
  useEffect(() => { setErr(false); }, [src]);
  const initials = (name||"?").trim().split(/\s+/).map(w=>w[0]).join("").slice(0,2).toUpperCase();
  if (src && !err) return <img src={src} alt={name||"Profile"} style={{width:"100%",height:"100%",objectFit:"cover",display:"block"}} onError={()=>setErr(true)} />;
  return <div style={{width:"100%",height:"100%",display:"flex",alignItems:"center",justifyContent:"center",background:"linear-gradient(135deg,rgba(255,107,53,.18),rgba(0,194,168,.18))",color:"#FF6B35",fontFamily:"'Sora',sans-serif",fontWeight:800,fontSize:22}}>{initials}</div>;
}

export default function EmployeeDashboard({ navigateTo }) {
  const fileInputRef = useRef(null);

  const [employeeName,  setEmployeeName]  = useState(localStorage.getItem("employeeName")||"");
  const [employeeRole,  setEmployeeRole]  = useState("Employee");
  const [employeeEmail, setEmployeeEmail] = useState(localStorage.getItem("userEmail")||"");
  const [employeeId,    setEmployeeId]    = useState(localStorage.getItem("employeeId")||"");
  const [photoUrl,      setPhotoUrl]      = useState("");
  const [photoKey,      setPhotoKey]      = useState(0);
  const [loading,       setLoading]       = useState(true);
  const [loadError,     setLoadError]     = useState("");
  const [uploading,     setUploading]     = useState(false);
  const [uploadMsg,     setUploadMsg]     = useState({type:"",text:""});
  const [showModal,     setShowModal]     = useState(false);
  const [pwdSummary,    setPwdSummary]    = useState(null);
  const [stats, setStats] = useState({
    todayStatus:null, performanceStatus:null, attendancePct:null,
    totalEntitlement:null, usedLeaveDays:null,
    remainingDays:null, pendingLeaves:0
  });

  const storePhoto = raw => {
    if (!raw) return;
    const f = fixPhotoUrl(raw);
    if (!f) return;
    setPhotoUrl(f);
    setPhotoKey(k => k + 1);
    if (!f.startsWith("blob:")) {
      localStorage.setItem("employeePhotoUrl", f);
    }
  };

  const showMsg = (type, text) => {
    setUploadMsg({type, text});
    setTimeout(() => setUploadMsg({type:"",text:""}), type==="success" ? 2500 : 4000);
  };

  const getCurrentMonthYear = () => {
    const n = new Date();
    return { month: String(n.getMonth()+1).padStart(2,"0"), year: String(n.getFullYear()) };
  };

  const handleFileSelect = e => {
    const file = e.target.files?.[0];
    if (fileInputRef.current) fileInputRef.current.value = "";
    if (!file) return;
    if (!file.type.startsWith("image/")) { showMsg("error","Please select an image file"); return; }
    if (file.size > 5*1024*1024) { showMsg("error","File too large — max 5 MB"); return; }
    doUpload(file);
  };

  const doUpload = async file => {
    setUploading(true);
    setUploadMsg({type:"",text:""});

    // Immediate local preview
    const blobUrl = URL.createObjectURL(file);
    setPhotoUrl(blobUrl);
    setPhotoKey(k => k + 1);

    try {
      const fd = new FormData();
      fd.append("photo", file);

      // ✅ KEY FIX: No custom Content-Type header at all.
      // Axios + browser must set "multipart/form-data; boundary=----XYZ"
      // automatically. Passing "Content-Type": undefined, null, or the string
      // "multipart/form-data" all strip the boundary, making Spring's
      // MultipartResolver unable to parse the body → 400 Bad Request.
      const res = await api.post("/api/users/me/upload-photo", fd);

      const json = res.data;

      if (json?.success) {
        const serverUrl = json.data?.photoUrl || json.photoUrl || "";
        if (serverUrl) {
          URL.revokeObjectURL(blobUrl);
          storePhoto(serverUrl);
        }
        showMsg("success","Photo updated!");
        setTimeout(() => setShowModal(false), 2000);
      } else {
        URL.revokeObjectURL(blobUrl);
        const prevUrl = localStorage.getItem("employeePhotoUrl") || "";
        setPhotoUrl(prevUrl);
        setPhotoKey(k => k + 1);
        showMsg("error", json?.message || "Upload failed");
      }
    } catch (e) {
      URL.revokeObjectURL(blobUrl);
      const prevUrl = localStorage.getItem("employeePhotoUrl") || "";
      setPhotoUrl(prevUrl);
      setPhotoKey(k => k + 1);
      const msg = e.response?.data?.message || e.response?.data?.error || e.message || "Network error";
      showMsg("error", msg);
    } finally {
      setUploading(false);
    }
  };

  const handleDelete = async () => {
    if (!window.confirm("Remove your profile photo?")) return;
    setUploading(true);
    try {
      const res = await api.delete("/api/users/me/photo");
      const json = res.data;
      if (json?.success) {
        setPhotoUrl("");
        setPhotoKey(k => k + 1);
        localStorage.removeItem("employeePhotoUrl");
        showMsg("success","Photo removed");
        setTimeout(() => setShowModal(false), 2000);
      } else {
        showMsg("error", json?.message || "Delete failed");
      }
    } catch(e) {
      showMsg("error", e.response?.data?.message || "Network error");
    } finally {
      setUploading(false);
    }
  };

  useEffect(() => {
    const cachedPhoto = localStorage.getItem("employeePhotoUrl");
    if (cachedPhoto) storePhoto(cachedPhoto);

    (async () => {
      setLoading(true);

      let userId = localStorage.getItem("userId")||localStorage.getItem("user_id")||localStorage.getItem("id")||"";

      if (!userId) {
        for (const endpoint of ["/api/auth/me","/api/users/me"]) {
          try {
            const r = await api.get(endpoint);
            const u = r.data?.data||r.data?.user||r.data||{};
            const id = String(u.id||u.userId||"");
            if (id) {
              userId = id;
              localStorage.setItem("userId", id);
              if (u.email) { localStorage.setItem("userEmail",u.email); setEmployeeEmail(u.email); }
              const n = u.fullName||u.full_name||u.name||"";
              if (n) { localStorage.setItem("employeeName",n); setEmployeeName(n); }
              if (u.profilePhotoUrl) storePhoto(u.profilePhotoUrl);
              if (u.employeeId) { localStorage.setItem("employeeId",u.employeeId); setEmployeeId(u.employeeId); }
              break;
            }
          } catch {}
        }
      }

      try {
        if (userId) {
          try {
            const r = await api.get(`/api/users/${userId}`);
            const u = r.data?.data||r.data||{};
            const n = u.fullName||u.full_name||u.name||"";
            if (n) { setEmployeeName(n); localStorage.setItem("employeeName",n); }
            const em = u.email||"";
            if (em) { setEmployeeEmail(em); localStorage.setItem("userEmail",em); }
            const pos = u.position||u.designation||u.jobTitle||"";
            if (pos) setEmployeeRole(pos);
            if (u.profilePhotoUrl) storePhoto(u.profilePhotoUrl);
          } catch {
            try {
              const r2 = await api.get("/api/users/me");
              const u2 = r2.data?.data||r2.data||{};
              const n2 = u2.fullName||u2.full_name||u2.name||"";
              if (n2) { setEmployeeName(n2); localStorage.setItem("employeeName",n2); }
              const em2 = u2.email||"";
              if (em2) { setEmployeeEmail(em2); localStorage.setItem("userEmail",em2); }
              if (u2.profilePhotoUrl) storePhoto(u2.profilePhotoUrl);
            } catch {}
          }
        }

        try {
          const r = await api.get("/api/login-access/password-summary");
          const j = r.data; if (j.success) setPwdSummary(j.data);
        } catch {}

        let balanceFetched = false;
        try {
          const r = await api.get("/api/leaves/my-balance");
          const balances = Array.isArray(r.data?.data) ? r.data.data : [];
          const eligible = balances.filter(b => ["EARNED","ANNUAL","CASUAL","SICK","COMPENSATORY"].includes(String(b.leaveType||"").toUpperCase()));
          const byType = Object.fromEntries(eligible.map(b=>[String(b.leaveType||"").toUpperCase(),b]));
          const legacy26DayDefault = Number(byType.EARNED?.totalEntitled)===12 && Number(byType.CASUAL?.totalEntitled)===7 && Number(byType.SICK?.totalEntitled)===7
            && [byType.EARNED,byType.CASUAL,byType.SICK].every(b=>Number(b?.carriedForward||0)===0);
          const entitlement = b => legacy26DayDefault && ["CASUAL","SICK"].includes(String(b.leaveType||"").toUpperCase()) ? 6 : Number(b.totalEntitled||0);
          const total = eligible.reduce((sum,b)=>sum+entitlement(b)+Number(b.carriedForward||0),0);
          const used = eligible.reduce((sum,b)=>sum+Number(b.used||0),0);
          const remaining = eligible.reduce((sum,b)=>sum+Math.max(0,entitlement(b)+Number(b.carriedForward||0)-Number(b.used||0)-Number(b.pending||0)),0);
          const pending = eligible.reduce((sum,b)=>sum+Number(b.pending||0),0);
          setStats(p=>({...p,totalEntitlement:total,usedLeaveDays:used,remainingDays:remaining,pendingLeaves:pending}));
          balanceFetched = true;
        } catch {}

        if (!balanceFetched) {
          try {
            const r = await api.get("/api/leaves/my-leaves");
            const leaves   = r.data?.data||[];
            const pending  = leaves.filter(l=>(l.status||"").toUpperCase()==="PENDING").length;
            setStats(p=>({...p,pendingLeaves:pending}));
          } catch {}
        }

        if (userId) {
          try {
            const r = await api.get(`/api/attendance/today/${userId}`);
            const d = r.data?.data||{};
            setStats(p=>({...p,todayStatus:d.status||d.attendanceStatus||"—"}));
          } catch {}
        }

        if (userId) {
          try {
            const {month,year} = getCurrentMonthYear();
            const r = await api.get(`/api/attendance/monthly?employeeId=${userId}&year=${year}&month=${month}`);
            const d = r.data?.data||{};
            const pct = d.totalDays>0 ? Math.round((d.presentDays/d.totalDays)*1000)/10 : null;
            setStats(p=>({...p,attendancePct:pct}));
          } catch {}
        }

        try {
          const r = await api.get("/api/performance/me");
          const d = r.data?.data||{};
          setStats(p=>({...p,performanceStatus:d.status||d.performanceStatus||"Good"}));
        } catch {}

        setLoadError("");
      } catch { setLoadError("Failed to load some data."); }
      finally { setLoading(false); }
    })();
  }, []);

  const displayName = employeeName||localStorage.getItem("employeeName")||"Employee";
  const {month,year} = getCurrentMonthYear();
  const leaveColor = stats.remainingDays>10
    ? {bg:"#ECFDF5",border:"#A7F3D0"}
    : stats.remainingDays>0
      ? {bg:"#FFFBEB",border:"#FDE68A"}
      : {bg:"#FEF2F2",border:"#FECACA"};
  const pwdUsed      = pwdSummary?.usedThisMonth??null;
  const pwdLimit     = pwdSummary?.monthlyLimit??2;
  const pwdLimitHit  = pwdUsed!==null&&pwdUsed>=pwdLimit;
  const pwdBadgeColor = pwdLimitHit?"#dc2626":pwdUsed===1?"#d97706":"#16a34a";
  const pwdBadgeBg    = pwdLimitHit?"#fef2f2":pwdUsed===1?"#fffbeb":"#f0fdf4";
  const pwdBorderClr  = pwdLimitHit?"#fecaca":pwdUsed===1?"#fde68a":"#bbf7d0";

  const FeedbackBanner = () => uploadMsg.text ? (
    <div style={{display:"flex",alignItems:"center",gap:8,padding:"10px 14px",borderRadius:10,fontSize:13,width:"100%",
      background:uploadMsg.type==="success"?"#ECFDF5":"#FEF2F2",
      border:`1px solid ${uploadMsg.type==="success"?"#A7F3D0":"#FECACA"}`,
      color:uploadMsg.type==="success"?"#065F46":"#991B1B"}}>
      {uploadMsg.type==="success"?<Check size={14}/>:<X size={14}/>}{uploadMsg.text}
    </div>
  ) : null;

  return (
    <div className="edb" style={{minHeight:"100vh",background:T.bg,padding:"0 0 40px"}}>
      <style>{CSS}</style>

      {/* Root-level hidden file input — always mounted, ref always valid */}
      <input
        ref={fileInputRef}
        type="file"
        accept="image/jpeg,image/jpg,image/png,image/gif"
        onChange={handleFileSelect}
        style={{display:"none",position:"absolute"}}
      />

      {/* ── PHOTO MODAL ── */}
      {showModal && (
        <div style={{position:"fixed",inset:0,background:"rgba(0,0,0,.5)",display:"flex",alignItems:"center",justifyContent:"center",zIndex:50,padding:16}}>
          <div style={{background:"#fff",borderRadius:20,maxWidth:400,width:"100%",padding:24,boxShadow:"0 20px 60px rgba(0,0,0,.2)"}}>
            <div style={{display:"flex",alignItems:"center",justifyContent:"space-between",marginBottom:20}}>
              <span className="fd" style={{fontSize:16,fontWeight:800,color:T.navy}}>Profile Photo</span>
              <button onClick={()=>setShowModal(false)} style={{background:"none",border:"none",cursor:"pointer",color:"#9ca3af"}}><X size={18}/></button>
            </div>
            <div style={{display:"flex",flexDirection:"column",alignItems:"center",gap:16}}>
              <div style={{width:120,height:120,borderRadius:"50%",overflow:"hidden",border:`4px solid ${T.border}`,position:"relative",flexShrink:0}}>
                <Avatar key={`modal-${photoKey}`} src={photoUrl} name={displayName}/>
                {uploading && (
                  <div style={{position:"absolute",inset:0,background:"rgba(0,0,0,.6)",display:"flex",flexDirection:"column",alignItems:"center",justifyContent:"center",gap:6}}>
                    <div style={{width:24,height:24,borderRadius:"50%",border:"2px solid #fff",borderTopColor:"transparent",animation:"spin 0.8s linear infinite"}}/>
                    <span style={{color:"#fff",fontSize:11,fontWeight:600}}>Uploading…</span>
                  </div>
                )}
              </div>

              <div style={{display:"flex",gap:8,width:"100%"}}>
                <button
                  onClick={() => fileInputRef.current && fileInputRef.current.click()}
                  disabled={uploading}
                  style={{flex:1,padding:"10px 16px",background:T.coral,color:"#fff",border:"none",borderRadius:10,fontWeight:600,fontFamily:"inherit",cursor:uploading?"not-allowed":"pointer",display:"flex",alignItems:"center",justifyContent:"center",gap:6,opacity:uploading?0.6:1,fontSize:13}}
                >
                  <Upload size={14}/>{uploading ? "Uploading…" : photoUrl ? "Change Photo" : "Upload Photo"}
                </button>
                {photoUrl && !uploading && (
                  <button
                    onClick={handleDelete}
                    style={{padding:"10px 14px",background:"#FEE2E2",color:"#DC2626",border:"none",borderRadius:10,fontWeight:600,cursor:"pointer",display:"flex",alignItems:"center",gap:6,fontFamily:"inherit",fontSize:13}}
                  >
                    <X size={14}/> Remove
                  </button>
                )}
              </div>
              <p style={{fontSize:11,color:"#9ca3af",margin:0}}>JPG, PNG or GIF · Max 5 MB</p>
              <FeedbackBanner/>
            </div>
          </div>
        </div>
      )}

      {/* ── MAIN CONTENT ── */}
      <div style={{padding:"20px 24px"}}>
        <div className="edb-card edb-animate" style={{padding:20,position:"relative",overflow:"hidden"}}>
          <div style={{position:"absolute",top:-20,right:-20,width:100,height:100,borderRadius:"50%",background:"rgba(255,107,53,.06)",pointerEvents:"none"}}/>

          <div style={{display:"flex",alignItems:"center",gap:14,marginBottom:18,flexWrap:"wrap"}}>
            <div className="edb-avatar-ring" style={{width:68,height:68,flexShrink:0}} onClick={()=>setShowModal(true)}>
              <Avatar key={`hero-${photoKey}`} src={photoUrl} name={displayName}/>
              <div className="cam-overlay"><Camera size={16} color="#fff"/></div>
            </div>
            <div>
              <p style={{fontSize:10,fontWeight:700,color:T.coral,textTransform:"uppercase",letterSpacing:".1em",marginBottom:2}}>Welcome back</p>
              <h2 className="fd" style={{fontSize:20,fontWeight:900,color:T.navy,margin:0}}>{displayName}</h2>
              <p style={{fontSize:12,color:"#64748b",marginTop:2}}>
                {employeeRole||"Employee"}
                {employeeId&&<span style={{marginLeft:8,color:"#94a3b8"}}>· {employeeId}</span>}
              </p>
            </div>
          </div>

          <div style={{display:"grid",gridTemplateColumns:"1fr 1fr",gap:10,marginBottom:14}} className="edb-mini-grid">
            <div style={{background:"#F8FAFF",border:`1.5px solid ${T.border}`,borderRadius:12,padding:"10px 12px"}}>
              <p style={{fontSize:10,color:"#64748b",marginBottom:4,textTransform:"uppercase",letterSpacing:".06em"}}>{month}/{year} Attendance</p>
              <p className="fd" style={{fontSize:20,fontWeight:900,color:T.navy}}>{stats.attendancePct!=null?`${stats.attendancePct}%`:"—"}</p>
              <p style={{fontSize:10,color:T.teal,marginTop:2,display:"flex",alignItems:"center",gap:4}}><Activity size={10}/> Monthly avg</p>
            </div>
            <div
              onClick={()=>navigateTo&&navigateTo("em_leave")}
              style={{background:leaveColor.bg,border:`1.5px solid ${leaveColor.border}`,borderRadius:12,padding:"10px 12px",cursor:navigateTo?"pointer":"default",transition:"all .2s ease"}}
            >
              <p style={{fontSize:10,color:"#64748b",marginBottom:4,textTransform:"uppercase",letterSpacing:".06em"}}>Leave Balance</p>
              <p className="fd" style={{fontSize:20,fontWeight:900,color:T.navy}}>{stats.remainingDays}</p>
              <p style={{fontSize:10,color:"#64748b",marginTop:2,display:"flex",alignItems:"center",gap:4,flexWrap:"wrap"}}>
                <Calendar size={10}/>{stats.remainingDays == null ? "Balance unavailable" : `${stats.usedLeaveDays} used · ${stats.remainingDays} of ${stats.totalEntitlement} left`}
                {stats.pendingLeaves>0&&` · ${stats.pendingLeaves} pending`}
              </p>
            </div>
          </div>

          <div style={{display:"flex",flexWrap:"wrap",gap:6}}>
            <span className="edb-stat-chip" style={{background:"#EBF8FF",color:"#0369A1",borderColor:"#BAE6FD"}}><Clock size={10}/> Today: {stats.todayStatus||"—"}</span>
            <span className="edb-stat-chip" style={{background:"#ECFDF5",color:"#065F46",borderColor:"#A7F3D0"}}><TrendingUp size={10}/> {stats.performanceStatus||"Good"}</span>
            {stats.pendingLeaves>0&&(
              <span className="edb-stat-chip" style={{background:"#FFFBEB",color:"#92400E",borderColor:"#FDE68A"}}>
                <Calendar size={10}/> {stats.pendingLeaves} leave{stats.pendingLeaves>1?"s":""} pending
              </span>
            )}
          </div>
          {loadError&&<p style={{fontSize:11,color:"#f87171",marginTop:8}}>{loadError}</p>}
        </div>

        <div style={{marginTop:14}}>
          <p style={{fontSize:10,fontWeight:700,color:"#94a3b8",textTransform:"uppercase",letterSpacing:".08em",marginBottom:10}}>Quick Actions</p>
          <div style={{display:"grid",gridTemplateColumns:"1fr 1fr",gap:10}} className="edb-mini-grid">
            <div
              className="edb-action-card"
              onClick={()=>navigateTo&&navigateTo("em_change_pwd")}
              style={{background:pwdLimitHit?"#fef2f2":"#fff",border:`1.5px solid ${pwdLimitHit?"#fecaca":T.border}`}}
            >
              <div style={{width:36,height:36,borderRadius:10,flexShrink:0,background:pwdLimitHit?"linear-gradient(135deg,#fee2e2,#fecaca)":"linear-gradient(135deg,rgba(255,107,53,.12),rgba(0,194,168,.12))",display:"flex",alignItems:"center",justifyContent:"center"}}>
                <Lock size={16} color={pwdLimitHit?"#dc2626":T.coral}/>
              </div>
              <div style={{flex:1,minWidth:0}}>
                <p style={{fontSize:13,fontWeight:700,color:T.navy,margin:0}}>Change Password</p>
                {pwdSummary!==null ? (
                  <div style={{marginTop:4,display:"flex",alignItems:"center",gap:5}}>
                    <div style={{display:"inline-flex",alignItems:"center",gap:4,padding:"2px 8px",borderRadius:99,fontSize:10,fontWeight:700,background:pwdBadgeBg,color:pwdBadgeColor,border:`1px solid ${pwdBorderClr}`}}>
                      {pwdUsed} / {pwdLimit} this month
                    </div>
                    {pwdLimitHit&&<span style={{fontSize:10,color:"#dc2626",fontWeight:600}}>Limit reached</span>}
                  </div>
                ) : (
                  <p style={{fontSize:10,color:"#94a3b8",margin:"3px 0 0"}}>Max 2 changes/month</p>
                )}
              </div>
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#94a3b8" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="9 18 15 12 9 6"/></svg>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
