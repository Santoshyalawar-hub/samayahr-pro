import { useEffect, useMemo, useRef, useState } from "react";
import { Bell, CheckCheck } from "lucide-react";
import api from "@/lib/apiClient";

const ROLE_PAGES = {
  EMPLOYEE: { alerts: "em_alerts", home: "em_home" },
  ADMIN: { alerts: "ad_alerts", home: "ad_home" },
  SUPER_ADMIN: { home: "sa_home" },
  GLOBAL_ADMIN: { home: "ga_home" },
};

export default function NotificationBell({ roleGroup, navigateTo, className = "", style = {} }) {
  const [open, setOpen] = useState(false);
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [selected, setSelected] = useState(null);
  const rootRef = useRef(null);
  const pages = ROLE_PAGES[roleGroup] || ROLE_PAGES.EMPLOYEE;
  const unread = useMemo(() => items.reduce((count, item) => count + (item.read ? 0 : 1), 0), [items]);

  const refresh = async () => {
    setLoading(true);
    try {
      const { data } = await api.get("/api/employee/notifications");
      const list = Array.isArray(data) ? data : Array.isArray(data?.data) ? data.data : [];
      setItems(list.sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0)));
      setError("");
    } catch {
      setError("Notifications Could Not Be Loaded.");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { refresh(); const id = setInterval(refresh, 60000); return () => clearInterval(id); }, []);
  useEffect(() => {
    const onPointer = event => { if (!rootRef.current?.contains(event.target)) { setOpen(false); setSelected(null); } };
    document.addEventListener("pointerdown", onPointer);
    return () => document.removeEventListener("pointerdown", onPointer);
  }, []);

  const markRead = async item => {
    if (!item.read) {
      setItems(previous => previous.map(row => row.id === item.id ? { ...row, read: true } : row));
      try { await api.put(`/api/employee/notifications/${item.id}/read`); }
      catch { setItems(previous => previous.map(row => row.id === item.id ? { ...row, read: false } : row)); }
    }
    const page = item.destinationPage || item.pageKey || item.targetPage;
    if (page) { setOpen(false); setSelected(null); navigateTo?.(page); }
    else setSelected(item);
  };

  const markAllRead = async () => {
    const previous = items;
    setItems(rows => rows.map(row => ({ ...row, read: true })));
    try { await api.put("/api/employee/notifications/read-all"); }
    catch { setItems(previous); setError("Could Not Mark Notifications As Read."); }
  };

  return <div ref={rootRef} style={{ position: "relative", flex: "0 0 auto" }}>
    <button type="button" className={className} style={{ position: "relative", ...style }} aria-label={`Notifications${unread ? `, ${unread} unread` : ""}`} aria-expanded={open} onClick={() => { setOpen(value => !value); setSelected(null); if (!open) refresh(); }}>
      <Bell size={17} />
      {unread > 0 && <span style={{ position: "absolute", top: -5, right: -5, minWidth: 17, height: 17, padding: "0 4px", borderRadius: 999, display: "grid", placeItems: "center", background: "#dc2626", color: "#fff", border: "2px solid #fff", fontSize: 9, fontWeight: 800 }}>{unread > 99 ? "99+" : unread}</span>}
    </button>
    {open && <section role="dialog" aria-label="Notifications" style={{ position: "absolute", zIndex: 200, top: "calc(100% + 10px)", right: 0, width: "min(360px, calc(100vw - 24px))", maxHeight: "min(70vh, 520px)", overflow: "auto", border: "1px solid #e2e8f0", borderRadius: 14, background: "#fff", boxShadow: "0 18px 50px rgba(15,23,42,.2)", color: "#0d1f2d" }}>
      <header style={{ position: "sticky", top: 0, zIndex: 1, display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10, padding: "13px 15px", borderBottom: "1px solid #e8ecf2", background: "#fff" }}>
        <strong style={{ fontSize: 14 }}>Notifications{unread > 0 ? ` (${unread} unread)` : ""}</strong>
        {unread > 0 && <button type="button" onClick={markAllRead} style={{ display: "inline-flex", alignItems: "center", gap: 5, border: 0, padding: 5, background: "transparent", color: "#c2410c", fontSize: 11, fontWeight: 700, cursor: "pointer" }}><CheckCheck size={14}/> Mark All Read</button>}
      </header>
      {loading && items.length === 0 ? <p style={{ margin: 0, padding: 18, color: "#64748b", fontSize: 12 }}>Loading Notifications…</p>
        : error && items.length === 0 ? <p role="alert" style={{ margin: 0, padding: 18, color: "#b91c1c", fontSize: 12 }}>{error}<button type="button" onClick={refresh} style={{ display: "block", marginTop: 8 }}>Retry</button></p>
        : selected ? <div style={{ padding: 15 }}><button type="button" onClick={() => setSelected(null)} style={{ marginBottom: 9, border: 0, background: "transparent", color: "#c2410c", cursor: "pointer" }}>← All Notifications</button><h3 style={{ margin: "0 0 7px", fontSize: 14 }}>{selected.title || "Notification"}</h3><p style={{ margin: 0, color: "#475569", fontSize: 12, lineHeight: 1.55, whiteSpace: "pre-wrap" }}>{selected.message || "No Details Provided."}</p>{selected.attachmentUrl && <a href={selected.attachmentUrl} target="_blank" rel="noreferrer" style={{ display: "inline-block", marginTop: 10, color: "#c2410c", fontSize: 12 }}>{selected.attachmentName || "Open Attachment"}</a>}{pages.alerts && <button type="button" onClick={() => { setOpen(false); navigateTo?.(pages.alerts); }} style={{ display: "block", marginTop: 14, border: 0, borderRadius: 8, padding: "8px 11px", background: "#fff1eb", color: "#c2410c", fontWeight: 700, cursor: "pointer" }}>Open Notification Center</button>}</div>
        : items.length === 0 ? <p style={{ margin: 0, padding: 20, color: "#64748b", fontSize: 12, textAlign: "center" }}>You’Re All Caught Up.</p>
        : <div>{items.slice(0, 30).map(item => <button key={item.id} type="button" onClick={() => markRead(item)} style={{ display: "block", width: "100%", padding: "12px 15px", textAlign: "left", border: 0, borderBottom: "1px solid #f1f5f9", background: item.read ? "#fff" : "#fff8f5", cursor: "pointer" }}><span style={{ display: "flex", alignItems: "flex-start", gap: 9 }}><i aria-hidden="true" style={{ width: 7, height: 7, marginTop: 5, flex: "0 0 7px", borderRadius: 9, background: item.read ? "#cbd5e1" : "#f97316" }}/><span style={{ minWidth: 0, flex: 1 }}><strong style={{ display: "block", fontSize: 12, color: "#0d1f2d" }}>{item.title || "Notification"}</strong><span style={{ display: "-webkit-box", marginTop: 3, overflow: "hidden", color: "#64748b", fontSize: 11, lineHeight: 1.45, WebkitLineClamp: 2, WebkitBoxOrient: "vertical" }}>{item.message || "Open To View Details."}</span><time style={{ display: "block", marginTop: 5, color: "#94a3b8", fontSize: 10 }}>{item.createdAt ? new Date(item.createdAt).toLocaleString() : ""}</time></span></span></button>)}</div>}
    </section>}
  </div>;
}
