import React, { useCallback, useEffect, useState } from "react";
import { RefreshCw, Mail, AlertCircle, Trash2 } from "lucide-react";
import api from "@/lib/apiClient";
import { Button } from "@/components/ui/DesignSystem";

const badge = status => status === "SUBMITTED"
  ? { color:"#047857", bg:"#d1fae5", label:"Submitted to provider" }
  : status === "FAILED" ? { color:"#b91c1c", bg:"#fee2e2", label:"Failed" }
  : { color:"#475569", bg:"#f1f5f9", label:status || "Pending" };
const retryable = row => row.emailType === "DEMO_ACKNOWLEDGEMENT" || row.emailType === "COMPANY_WELCOME" || row.emailType === "COMPANY_INVITATION" || String(row.emailType || "").startsWith("SUBSCRIPTION_REMINDER_");
const PAGE_SIZE = 5;

export default function CommunicationHistory({ companyId = null }) {
  const [rows, setRows] = useState([]);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [loading, setLoading] = useState(false);
  const [retryingId, setRetryingId] = useState(null);
  const [deletingId, setDeletingId] = useState(null);
  const [page, setPage] = useState(1);
  const refresh = useCallback(async () => {
    setLoading(true); setError("");
    try { const r = await api.get(companyId ? `/api/global-admin/companies/${companyId}/communications` : "/api/global-admin/communications"); setRows(r.data?.data || []); }
    catch (e) { setError(e.response?.data?.message || "Could Not Load Communication History."); }
    finally { setLoading(false); }
  }, [companyId]);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => { setPage(1); }, [companyId]);
  const scopedRows = rows;
  const pageCount = Math.max(1, Math.ceil(scopedRows.length / PAGE_SIZE));
  const currentPage = Math.min(page, pageCount);
  const visibleRows = scopedRows.slice((currentPage - 1) * PAGE_SIZE, currentPage * PAGE_SIZE);
  const retry = async row => {
    setRetryingId(row.id); setError("");
    try { await api.post(`/api/global-admin/email/communications/${row.id}/retry`); await refresh(); }
    catch (e) { setError(e.response?.data?.message || "This Email Could Not Be Retried."); }
    finally { setRetryingId(null); }
  };
  const remove = async row => {
    if (!window.confirm("Delete This Email History Entry? This Removes The Record From History; It Cannot Recall An Email That Was Already Sent.")) return;
    setDeletingId(row.id); setError(""); setNotice("");
    try {
      await api.delete(`/api/global-admin/email/communications/${row.id}`);
      setNotice("Email History Entry Deleted.");
      await refresh();
    } catch (e) { setError(e.response?.data?.message || "Email History Entry Could Not Be Deleted."); }
    finally { setDeletingId(null); }
  };
  return <div className="communication-history">
    {error && <div style={{ padding:12, marginBottom:14, borderRadius:10, color:"#b91c1c", background:"#fef2f2", display:"flex", gap:8 }}><AlertCircle size={16}/>{error}</div>}
    {notice && <div role="status" style={{ padding:12, marginBottom:14, borderRadius:10, color:"#047857", background:"#ecfdf5" }}>{notice}</div>}
    <div style={{ display:"flex", justifyContent:"flex-end", marginBottom:12 }}><Button variant="secondary" disabled={loading} onClick={refresh}><RefreshCw size={15}/>{loading ? "Refreshing…" : "Refresh"}</Button></div>
    <div style={{ border:"1px solid #e8ecf2", background:"#fff", borderRadius:14, overflowX:"auto" }}>
      <table style={{ width:"100%", minWidth:1040, borderCollapse:"collapse", fontSize:13 }}><thead><tr style={{ textAlign:"left", background:"#0d1f2d", color:"#fff" }}>{["Type", "Recipient", "Subject", "Company / Tenant", "Status", "Attempts", "Last Attempt", "Action"].map(x => <th key={x} style={{ padding:"13px 14px" }}>{x}</th>)}</tr></thead>
        <tbody>{visibleRows.map(row => { const b = badge(row.status); return <tr key={row.id} style={{ borderBottom:"1px solid #eef2f6" }}>
          <td style={{ padding:"12px 14px", fontWeight:700 }}><span style={{ display:"inline-flex", gap:7, alignItems:"center" }}><Mail size={14} color="#FF6B35"/>{row.emailType}</span></td>
          <td style={{ padding:"12px 14px" }}>{row.recipientEmail}</td><td style={{ padding:"12px 14px", maxWidth:320 }}>{row.subject}</td>
          <td style={{ padding:"12px 14px" }}>{row.companyId ? `Company #${row.companyId}` : "Registration Prospect"}</td>
          <td style={{ padding:"12px 14px" }}><span title="Submission Acknowledgement Does Not Confirm Inbox Delivery" style={{ color:b.color, background:b.bg, padding:"4px 8px", borderRadius:12, fontSize:11, fontWeight:800 }}>{b.label}</span>{row.failureReason && <div style={{ color:"#b91c1c", fontSize:11, marginTop:4 }}>{row.failureReason}</div>}</td>
          <td style={{ padding:"12px 14px" }}>{row.attemptCount}</td><td style={{ padding:"12px 14px", whiteSpace:"nowrap" }}>{row.lastAttemptAt ? new Date(row.lastAttemptAt).toLocaleString() : "—"}</td>
          <td style={{ padding:"12px 14px", whiteSpace:"nowrap" }}><div style={{ display:"flex", gap:6, alignItems:"center" }}>{row.status === "FAILED" && row.attemptCount < 4 && retryable(row) && <Button variant="secondary" disabled={retryingId === row.id} onClick={() => retry(row)}>{retryingId === row.id ? "Retrying…" : "Retry"}</Button>}<button type="button" aria-label={`Delete history for ${row.recipientEmail}`} title="Delete History Entry" disabled={deletingId === row.id} onClick={() => remove(row)} style={{ display:"inline-flex", alignItems:"center", gap:5, border:"1px solid #fecaca", borderRadius:8, padding:"7px 9px", background:"#fff7f7", color:"#b91c1c", fontSize:11, fontWeight:700, cursor:deletingId === row.id ? "wait" : "pointer", opacity:deletingId === row.id ? 0.6 : 1 }}><Trash2 size={13}/>{deletingId === row.id ? "Deleting…" : "Delete"}</button></div></td>
        </tr>; })}</tbody>
      </table>
      {!loading && scopedRows.length === 0 && <div style={{ padding:40, textAlign:"center", color:"#64748b" }}>{companyId ? "No Email Communications Were Recorded For This Company." : "No Email Communications Recorded Yet."}</div>}
    </div>
    {scopedRows.length > 0 && <footer style={{ display:"flex", justifyContent:"space-between", alignItems:"center", gap:12, flexWrap:"wrap", padding:"12px 2px", color:"#64748b", fontSize:12 }}><span>Showing {(currentPage - 1) * PAGE_SIZE + 1}–{Math.min(currentPage * PAGE_SIZE, scopedRows.length)} of {scopedRows.length} emails</span><div style={{ display:"flex", alignItems:"center", gap:8 }}><button type="button" disabled={currentPage <= 1} onClick={() => setPage(value => Math.max(1, value - 1))} style={{ border:"1px solid #dbe3eb", borderRadius:8, padding:"7px 11px", background:"#fff", color:"#334155", cursor:currentPage <= 1 ? "not-allowed" : "pointer", opacity:currentPage <= 1 ? 0.5 : 1 }}>Previous</button><span>Page {currentPage} of {pageCount}</span><button type="button" disabled={currentPage >= pageCount} onClick={() => setPage(value => Math.min(pageCount, value + 1))} style={{ border:"1px solid #dbe3eb", borderRadius:8, padding:"7px 11px", background:"#fff", color:"#334155", cursor:currentPage >= pageCount ? "not-allowed" : "pointer", opacity:currentPage >= pageCount ? 0.5 : 1 }}>Next</button></div></footer>}
  </div>;
}
