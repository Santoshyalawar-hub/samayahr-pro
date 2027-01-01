import React, { useEffect, useRef, useState } from "react";
import api, { API_BASE_URL } from "@/lib/apiClient";
import { Check, Lock, Upload, X } from "lucide-react";

const cleanBase = API_BASE_URL.replace(/\/+$/, "");
const T = { navy: "#0D1F2D", coral: "#FF6B35", teal: "#00C2A8", border: "#E8ECF2", bg: "#F5F7FB" };
const MAX_PHOTO_BYTES = 2 * 1024 * 1024;

const CSS = `
@import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600;700&display=swap');
.edb * { font-family:'DM Sans',sans-serif; box-sizing:border-box; }
.edb .fd { font-family:'Sora',sans-serif; }
.edb-card { background:#fff; border:1.5px solid ${T.border}; border-radius:18px; box-shadow:0 2px 12px rgba(13,31,45,.05); }
.edb-profile-grid { display:grid; grid-template-columns:minmax(0,3fr) minmax(0,7fr); gap:24px; align-items:stretch; }
.edb-info-row { display:grid; grid-template-columns:minmax(150px,.55fr) minmax(0,1fr); gap:18px; min-height:60px; padding:16px 0; border-bottom:1px solid ${T.border}; align-items:center; }
.edb-info-row:last-child { border-bottom:0; padding-bottom:0; }
.edb-photo { width:180px; height:180px; flex:0 0 180px; border-radius:50%; overflow:hidden; border:3px solid rgba(255,107,53,.2); background:linear-gradient(135deg,rgba(255,107,53,.18),rgba(0,194,168,.18)); }
.edb-photo img { width:100%; height:100%; display:block; object-fit:cover; }
.edb-btn { min-height:44px; border:1px solid ${T.border}; border-radius:10px; padding:9px 13px; background:#fff; color:${T.navy}; font-weight:700; cursor:pointer; display:inline-flex; align-items:center; justify-content:center; gap:7px; }
.edb-btn-primary { background:linear-gradient(135deg,${T.coral},#ff8c5a); border-color:transparent; color:#fff; }
@media(max-width:900px){ .edb-profile-grid { grid-template-columns:1fr; gap:16px; } }
@media(max-width:700px){ .edb-info-row { grid-template-columns:minmax(120px,.6fr) minmax(0,1fr); } }
@media(max-width:700px){ .edb { padding-left:16px !important; padding-right:16px !important; } }
@media(max-width:420px){ .edb-info-row { grid-template-columns:1fr; gap:4px; } }
`;

function fixPhotoUrl(raw) {
  if (!raw || typeof raw !== "string") return "";
  const url = raw.trim();
  if (url.startsWith("blob:")) return url;
  if (url.includes("localhost") || url.includes("127.0.0.1")) {
    const match = url.match(/https?:\/\/[^/]+(\/.*)/);
    if (match) return `${cleanBase}${match[1]}`;
  }
  if (url.startsWith("/")) return `${cleanBase}${url}`;
  return url;
}

function getInitials(name) {
  return String(name || "").trim().split(/\s+/).filter(Boolean).slice(0, 2).map(part => part[0]).join("").toUpperCase();
}

export default function EmployeeDashboard({ navigateTo }) {
  const fileInputRef = useRef(null);
  const [employee, setEmployee] = useState(null);
  const [photoUrl, setPhotoUrl] = useState("");
  const [pendingPhoto, setPendingPhoto] = useState(null);
  const [pendingPhotoUrl, setPendingPhotoUrl] = useState("");
  const [loading, setLoading] = useState(true);
  const [profileError, setProfileError] = useState("");
  const [uploading, setUploading] = useState(false);
  const [photoNotice, setPhotoNotice] = useState("");
  const [showPhotoPreview, setShowPhotoPreview] = useState(false);
  const [passwordSummary, setPasswordSummary] = useState(null);
  const [passwordSummaryLoading, setPasswordSummaryLoading] = useState(true);

  useEffect(() => {
    let active = true;
    Promise.all([
      api.get("/api/users/me"),
      api.get("/api/login-access/password-summary").catch(() => null),
    ]).then(([profileResponse, passwordResponse]) => {
      if (!active) return;
      const record = profileResponse.data?.data;
      if (!record?.id || String(record.role || "").toUpperCase() !== "EMPLOYEE") {
        throw new Error("The signed-in account is not linked to an employee profile.");
      }
      setEmployee(record);
      setPhotoUrl(fixPhotoUrl(record.profilePhotoUrl));
      const summary = passwordResponse?.data;
      if (summary?.success && summary.data) setPasswordSummary(summary.data);
      setPasswordSummaryLoading(false);
    }).catch((error) => {
      if (!active) return;
      setProfileError(error.response?.data?.message || error.message || "Unable to load your employee profile.");
      setPasswordSummaryLoading(false);
    }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  const cancelPhotoPreview = () => {
    if (pendingPhotoUrl) URL.revokeObjectURL(pendingPhotoUrl);
    setPendingPhoto(null);
    setPendingPhotoUrl("");
    setPhotoNotice("");
    setShowPhotoPreview(false);
    if (fileInputRef.current) fileInputRef.current.value = "";
  };

  const handleFileSelect = (event) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    const acceptedTypes = new Set(["image/jpeg", "image/jpg", "image/png"]);
    if (!acceptedTypes.has(String(file.type || "").toLowerCase())) {
      setPhotoNotice("Choose a JPG or PNG image.");
      return;
    }
    if (file.size > MAX_PHOTO_BYTES) {
      setPhotoNotice("The photo must be 2 MB or smaller.");
      return;
    }
    if (pendingPhotoUrl) URL.revokeObjectURL(pendingPhotoUrl);
    const previewUrl = URL.createObjectURL(file);
    setPendingPhoto(file);
    setPendingPhotoUrl(previewUrl);
    setPhotoNotice("");
    setShowPhotoPreview(true);
  };

  const savePhoto = async () => {
    if (!pendingPhoto || uploading) return;
    setUploading(true);
    setPhotoNotice("");
    try {
      const body = new FormData();
      body.append("photo", pendingPhoto);
      const response = await api.post("/api/users/me/upload-photo", body);
      const savedUrl = response.data?.data?.photoUrl || response.data?.photoUrl;
      if (!response.data?.success || !savedUrl) throw new Error(response.data?.message || "Photo upload did not return a saved image.");
      const storedUrl = fixPhotoUrl(savedUrl);
      setPhotoUrl(storedUrl);
      setEmployee(current => current ? { ...current, profilePhotoUrl: savedUrl } : current);
      URL.revokeObjectURL(pendingPhotoUrl);
      setPendingPhoto(null);
      setPendingPhotoUrl("");
      setShowPhotoPreview(false);
    } catch (error) {
      setPhotoNotice(error.response?.data?.message || error.message || "Photo upload failed. Please try again.");
    } finally {
      setUploading(false);
    }
  };

  const openFilePicker = () => {
    setPhotoNotice("");
    fileInputRef.current?.click();
  };

  const passwordUsed = Number(passwordSummary?.usedThisMonth ?? 0);
  const passwordLimit = Number(passwordSummary?.monthlyLimit ?? 2);
  const identity = employee || {};
  const fullName = String(identity.fullName || "").trim();
  const initials = getInitials(fullName) || "?";
  const details = [
    ["Employee ID", identity.employeeId],
    ["Email", identity.email],
    ["Phone", identity.phone || identity.mobile],
    ["Date of birth", identity.dob],
    ["Joining date", identity.joiningDate],
  ].filter(([, value]) => value != null && String(value).trim() !== "");

  if (loading) return <div className="edb" style={{ minHeight: "100vh", background: T.bg, padding: 24 }}><style>{CSS}</style><div className="edb-card" role="status" style={{ maxWidth: 900, margin: "auto", padding: 24, color: "#64748b" }}>Loading your employee profile…</div></div>;
  if (profileError || !employee) return <div className="edb" style={{ minHeight: "100vh", background: T.bg, padding: 24 }}><style>{CSS}</style><div className="edb-card" role="alert" style={{ maxWidth: 900, margin: "auto", padding: 24, color: "#b91c1c" }}>{profileError || "Your employee profile is unavailable."}</div></div>;

  return <main className="edb" style={{ minHeight: "100vh", width: "100%", background: T.bg, padding: "24px 28px 40px", color: T.navy, overflowX: "hidden" }}>
    <style>{CSS}</style>
    <input ref={fileInputRef} type="file" accept=".jpg,.jpeg,.png,image/jpeg,image/png" onChange={handleFileSelect} style={{ display: "none" }} />

    <div style={{ width: "100%", maxWidth: "none", margin: 0 }}>
      <h1 className="fd" style={{ fontSize: 32, fontWeight: 800, margin: "0 0 18px" }}>My Profile</h1>
      <div className="edb-profile-grid">
        <section className="edb-card" aria-label="Employee profile" style={{ minHeight: 420, padding: "32px 24px", display: "flex", flexDirection: "column", justifyContent: "center", alignItems: "center", textAlign: "center" }}>
          <div className="edb-photo" style={{ display: "grid", placeItems: "center", marginBottom: 18 }}>
            {photoUrl ? <img src={photoUrl} alt={`${fullName || "Employee"} profile`} onError={() => setPhotoUrl("")} /> : <span className="fd" style={{ fontSize: 52, color: "#b54708", fontWeight: 800 }}>{initials}</span>}
          </div>
          <button type="button" className="edb-btn" onClick={openFilePicker} disabled={uploading} style={{ marginBottom: 18 }}>Change photo</button>
          {identity.department && <p style={{ color: T.coral, fontSize: 16, fontWeight: 700, margin: "0 0 10px" }}>{identity.department}</p>}
          {fullName && <h2 className="fd" style={{ fontSize: 26, margin: "0 0 8px", color: T.navy }}>{fullName}</h2>}
          {identity.position && <p style={{ color: "#64748b", fontSize: 16, margin: 0 }}>{identity.position}</p>}
          {photoNotice && !showPhotoPreview && <p role="alert" style={{ color: "#b91c1c", fontSize: 12, margin: "12px 0 0" }}>{photoNotice}</p>}
        </section>

        <section className="edb-card" aria-labelledby="employee-information-title" style={{ minHeight: 420, padding: "28px 30px" }}>
          <h2 id="employee-information-title" className="fd" style={{ fontSize: 22, margin: "0 0 10px", color: T.navy }}>Employee information</h2>
          {details.length ? details.map(([label, value]) => <div className="edb-info-row" key={label}>
            <span style={{ fontSize: 16, color: "#64748b" }}>{label}</span>
            <span style={{ fontSize: 16, color: T.navy, fontWeight: 600, overflowWrap: "anywhere" }}>{String(value)}</span>
          </div>) : <p style={{ fontSize: 13, color: "#64748b" }}>No additional employee information is available.</p>}
        </section>
      </div>

      <button type="button" className="edb-card" onClick={() => navigateTo?.("em_change_pwd")} style={{ width: "100%", minHeight: 96, marginTop: 24, padding: "20px 24px", display: "flex", alignItems: "center", gap: 12, textAlign: "left", cursor: "pointer", color: T.navy }}>
        <span style={{ width: 38, height: 38, flex: "0 0 38px", display: "grid", placeItems: "center", borderRadius: 11, background: "rgba(255,107,53,.1)", color: T.coral }}><Lock size={17}/></span>
        <span style={{ flex: 1 }}><strong style={{ display: "block", fontSize: 14 }}>Change password</strong><span style={{ display: "block", marginTop: 4, fontSize: 11, color: "#64748b" }}>{passwordSummaryLoading ? "Loading monthly limit…" : `${passwordUsed} / ${passwordLimit} changes this month`}</span></span>
        <span aria-hidden="true" style={{ color: "#94a3b8", fontSize: 20 }}>›</span>
      </button>
    </div>

    {showPhotoPreview && <div role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !uploading) cancelPhotoPreview(); }} style={{ position: "fixed", inset: 0, zIndex: 90, padding: 16, background: "rgba(15,23,42,.5)", display: "grid", placeItems: "center" }}>
      <section role="dialog" aria-modal="true" aria-labelledby="photo-preview-title" className="edb-card" style={{ width: "min(100%,400px)", padding: 22, textAlign: "center" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 16 }}><h2 id="photo-preview-title" className="fd" style={{ fontSize: 16, margin: 0 }}>Preview photo</h2><button type="button" className="edb-btn" aria-label="Close preview" onClick={cancelPhotoPreview} disabled={uploading} style={{ padding: 7 }}><X size={16}/></button></div>
        <img src={pendingPhotoUrl} alt="Preview of selected profile photo" style={{ width: 140, height: 140, borderRadius: "50%", objectFit: "cover", border: `3px solid ${T.border}` }}/>
        <p style={{ color: "#64748b", fontSize: 12, margin: "12px 0 16px" }}>JPG or PNG · Up to 2 MB</p>
        {photoNotice && <p role="alert" style={{ color: "#b91c1c", fontSize: 12 }}>{photoNotice}</p>}
        <div style={{ display: "flex", gap: 9 }}><button type="button" className="edb-btn" onClick={cancelPhotoPreview} disabled={uploading} style={{ flex: 1 }}>Cancel</button><button type="button" className="edb-btn edb-btn-primary" onClick={savePhoto} disabled={uploading || !pendingPhoto} style={{ flex: 1, opacity: uploading ? .7 : 1 }}>{uploading ? "Saving…" : <><Check size={15}/> Save photo</>}</button></div>
      </section>
    </div>}
  </main>;
}
