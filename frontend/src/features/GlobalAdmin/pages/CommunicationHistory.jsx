import React, { useCallback, useEffect, useState } from "react";
import { RefreshCw, Mail, AlertCircle } from "lucide-react";
import api from "@/lib/apiClient";
import { Button } from "@/components/ui/DesignSystem";

const badge = status => status === "SUBMITTED"
  ? { color:"#047857", bg:"#d1fae5", label:"Submitted to provider" }
  : status === "FAILED" ? { color:"#b91c1c", bg:"#fee2e2", label:"Failed" }
  : { color:"#475569", bg:"#f1f5f9", label:status || "Pending" };

export default function CommunicationHistory() {
  const [rows, setRows] = useState([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const refresh = useCallback(async () => {
    setLoading(true); setError("");
    try { const r = await api.get("/api/global-admin/communications"); setRows(r.data?.data || []); }
    catch (e) { setError(e.response?.data?.message || "Could not load communication history."); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { refresh(); }, [refresh]);
  return <div className="communication-history">
    {error && <div style={{ padding:12, marginBottom:14, borderRadius:10, color:"#b91c1c", background:"#fef2f2", display:"flex", gap:8 }}><AlertCircle size={16}/>{error}</div>}
    <div style={{ display:"flex", justifyContent:"flex-end", marginBottom:12 }}><Button variant="secondary" disabled={loading} onClick={refresh}><RefreshCw size={15}/>{loading ? "Refreshing…" : "Refresh"}</Button></div>
    <div style={{ border:"1px solid #E8ECF2", background:"#fff", borderRadius:14, overflowX:"auto" }}>
      <table style={{ width:"100%", minWidth:900, borderCollapse:"collapse", fontSize:13 }}><thead><tr style={{ textAlign:"left", background:"#0D1F2D", color:"#fff" }}>{["Type", "Recipient", "Subject", "Company / Tenant", "Status", "Attempts", "Last Attempt"].map(x => <th key={x} style={{ padding:"13px 14px" }}>{x}</th>)}</tr></thead>
        <tbody>{rows.map(row => { const b = badge(row.status); return <tr key={row.id} style={{ borderBottom:"1px solid #eef2f6" }}>
          <td style={{ padding:"12px 14px", fontWeight:700 }}><span style={{ display:"inline-flex", gap:7, alignItems:"center" }}><Mail size={14} color="#FF6B35"/>{row.emailType}</span></td>
          <td style={{ padding:"12px 14px" }}>{row.recipientEmail}</td><td style={{ padding:"12px 14px", maxWidth:320 }}>{row.subject}</td>
          <td style={{ padding:"12px 14px" }}>{row.companyId ? `#${row.companyId} · ${row.tenantCode || ""}` : "Registration prospect"}</td>
          <td style={{ padding:"12px 14px" }}><span title="Submission acknowledgement does not confirm inbox delivery" style={{ color:b.color, background:b.bg, padding:"4px 8px", borderRadius:12, fontSize:11, fontWeight:800 }}>{b.label}</span>{row.failureReason && <div style={{ color:"#b91c1c", fontSize:11, marginTop:4 }}>{row.failureReason}</div>}</td>
          <td style={{ padding:"12px 14px" }}>{row.attemptCount}</td><td style={{ padding:"12px 14px", whiteSpace:"nowrap" }}>{row.lastAttemptAt ? new Date(row.lastAttemptAt).toLocaleString() : "—"}</td>
        </tr>; })}</tbody>
      </table>
      {!loading && rows.length === 0 && <div style={{ padding:40, textAlign:"center", color:"#64748B" }}>No email communications recorded yet.</div>}
    </div>
  </div>;
}
