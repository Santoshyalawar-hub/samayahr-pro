import React, { useState } from "react";
import { CheckCircle2, KeyRound, ShieldCheck } from "lucide-react";
import api from "@/lib/apiClient";

export default function AccountSecurity() {
  const [form, setForm] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState(null);
  const update = (key, value) => setForm(current => ({ ...current, [key]: value }));

  const submit = async event => {
    event.preventDefault();
    setNotice(null);
    if (form.newPassword.length < 8) { setNotice({ type: "error", text: "Use A Password With At Least 8 Characters." }); return; }
    if (form.newPassword !== form.confirmPassword) { setNotice({ type: "error", text: "The New Password And Confirmation Do Not Match." }); return; }
    setBusy(true);
    try {
      await api.post("/api/users/change-password", { oldPassword: form.currentPassword, newPassword: form.newPassword });
      setForm({ currentPassword: "", newPassword: "", confirmPassword: "" });
      setNotice({ type: "success", text: "Your Password Was Changed." });
    } catch (error) {
      setNotice({ type: "error", text: error.response?.data?.message || "Password Could Not Be Changed." });
    } finally { setBusy(false); }
  };

  return <main style={{ maxWidth: 720, margin: "0 auto", padding: "clamp(16px,3vw,28px)" }}>
    <section style={{ border: "1px solid #e5eaf0", borderRadius: 16, background: "#fff", padding: "clamp(18px,3vw,28px)", boxShadow: "0 6px 24px rgba(13,31,45,.05)" }}>
      <div style={{ display: "flex", gap: 12, alignItems: "center", marginBottom: 20 }}><span style={{ width: 44, height: 44, display: "grid", placeItems: "center", borderRadius: 13, color: "#d94e22", background: "#fff0e9" }}><KeyRound size={21} /></span><div><h1 style={{ margin: 0, color: "#0d1f2d", fontSize: 20 }}>Password & Account Security</h1><p style={{ margin: "4px 0 0", color: "#64748b", fontSize: 13 }}>Update Your Password At Any Time, Including After Your First Sign-In.</p></div></div>
      <div style={{ display: "flex", gap: 9, padding: 12, marginBottom: 18, borderRadius: 10, color: "#315270", background: "#f1f7fc", fontSize: 12, lineHeight: 1.5 }}><ShieldCheck size={17} style={{ flex: "0 0 auto" }} /><span>Use Your Temporary Or Current Password To Verify The Change. Google Sign-In Does Not Change Or Reveal Your Password.</span></div>
      {notice && <div role="status" style={{ display: "flex", gap: 8, alignItems: "center", padding: 11, marginBottom: 14, borderRadius: 9, color: notice.type === "success" ? "#047857" : "#b42318", background: notice.type === "success" ? "#ecfdf5" : "#fef2f2", fontSize: 13 }}>{notice.type === "success" && <CheckCircle2 size={16} />}{notice.text}</div>}
      <form onSubmit={submit} style={{ display: "grid", gap: 13 }}>
        {[["Currentpassword", "Current Password", "current-password"], ["Newpassword", "New Password", "new-password"], ["Confirmpassword", "Confirm New Password", "new-password"]].map(([key, label, autocomplete]) => <label key={key} style={{ display: "grid", gap: 6, color: "#334155", fontSize: 12, fontWeight: 700 }}>{label}<input type="password" autoComplete={autocomplete} value={form[key]} onChange={event => update(key, event.target.value)} required minLength={key === "Currentpassword" ? undefined : 8} style={{ width: "100%", boxSizing: "border-box", border: "1px solid #cbd5e1", borderRadius: 9, padding: "11px 12px", fontSize: 14 }} /></label>)}
        <button type="submit" disabled={busy} style={{ justifySelf: "start", minHeight: 41, border: 0, borderRadius: 9, padding: "10px 16px", background: "#ff6b35", color: "#fff", fontWeight: 750, cursor: busy ? "wait" : "pointer", opacity: busy ? .65 : 1 }}>{busy ? "Updating…" : "Change Password"}</button>
      </form>
    </section>
  </main>;
}
