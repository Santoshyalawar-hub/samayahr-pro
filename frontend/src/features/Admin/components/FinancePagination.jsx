import React, { useEffect } from "react";

export default function FinancePagination({ page, total, pageSize = 10, onPageChange }) {
  const pageCount = Math.max(1, Math.ceil(total / pageSize));
  useEffect(() => {
    if (page > pageCount) onPageChange(pageCount);
  }, [page, pageCount, onPageChange]);

  const first = total ? (page - 1) * pageSize + 1 : 0;
  const last = Math.min(page * pageSize, total);
  return (
    <div style={{ display:"flex", alignItems:"center", justifyContent:"flex-end", gap:10, flexWrap:"wrap", padding:"12px 16px", borderTop:"1px solid #e8ecf2", color:"#64748b", fontSize:12 }}>
      <span>Showing {first}–{last} of {total}</span>
      <button type="button" disabled={page <= 1} onClick={() => onPageChange(page - 1)} style={{ padding:"6px 10px", border:"1px solid #e8ecf2", borderRadius:8, background:page <= 1 ? "#f8fafc" : "#fff", color:"#0d1f2d", cursor:page <= 1 ? "not-allowed" : "pointer" }}>Previous</button>
      <span style={{ minWidth:72, textAlign:"center", fontWeight:700, color:"#0d1f2d" }}>Page {Math.min(page, pageCount)} / {pageCount}</span>
      <button type="button" disabled={page >= pageCount} onClick={() => onPageChange(page + 1)} style={{ padding:"6px 10px", border:"1px solid #e8ecf2", borderRadius:8, background:page >= pageCount ? "#f8fafc" : "#fff", color:"#0d1f2d", cursor:page >= pageCount ? "not-allowed" : "pointer" }}>Next</button>
    </div>
  );
}
