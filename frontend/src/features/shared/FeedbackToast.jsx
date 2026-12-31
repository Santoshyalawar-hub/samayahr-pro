import { useEffect } from "react";
import { AlertCircle, CheckCircle2, Info, X } from "lucide-react";

const tones = {
  error: { accent: "#dc2626", soft: "#fef2f2", icon: AlertCircle, title: "Something needs attention" },
  success: { accent: "#15803d", soft: "#f0fdf4", icon: CheckCircle2, title: "Completed" },
  info: { accent: "#2563eb", soft: "#eff6ff", icon: Info, title: "Information" },
};

export default function FeedbackToast({ message, type = "info", title, referenceId, onClose }) {
  const tone = tones[type] || tones.info;
  const Icon = tone.icon;

  useEffect(() => {
    const timer = window.setTimeout(onClose, type === "error" ? 9000 : 4500);
    return () => window.clearTimeout(timer);
  }, [message, onClose, type]);

  return (
    <div
      role={type === "error" ? "alert" : "status"}
      aria-live={type === "error" ? "assertive" : "polite"}
      style={{
        position: "fixed", top: 20, right: 20, zIndex: 2000,
        width: "min(430px, calc(100vw - 32px))", boxSizing: "border-box",
        display: "grid", gridTemplateColumns: "42px minmax(0, 1fr) 28px",
        alignItems: "start", gap: 12, padding: "16px 14px",
        color: "#172033", background: "#fff", border: "1px solid #e5eaf1",
        borderLeft: `4px solid ${tone.accent}`, borderRadius: 14,
        boxShadow: "0 18px 48px rgba(15, 23, 42, .18)",
        fontFamily: "inter, system-ui, sans-serif",
      }}
    >
      <span style={{ width: 40, height: 40, borderRadius: 12, display: "grid", placeItems: "center", color: tone.accent, background: tone.soft }}>
        <Icon size={20} />
      </span>
      <div style={{ minWidth: 0, paddingTop: 1 }}>
        <strong style={{ display: "block", marginBottom: 4, fontSize: 14, lineHeight: 1.35 }}>
          {title || tone.title}
        </strong>
        <p style={{ margin: 0, color: "#526174", fontSize: 13, lineHeight: 1.5, overflowWrap: "anywhere" }}>
          {message}
        </p>
        {referenceId && (
          <p style={{ margin: "8px 0 0", color: "#64748b", fontSize: 11 }}>
            Support reference: <span style={{ fontFamily: "ui-monospace, monospace" }}>{referenceId}</span>
          </p>
        )}
      </div>
      <button
        type="button" aria-label="Dismiss Notification" onClick={onClose}
        style={{ width: 28, height: 28, display: "grid", placeItems: "center", padding: 0,
          color: "#64748b", background: "transparent", border: 0, borderRadius: 7, cursor: "pointer" }}
      >
        <X size={16} />
      </button>
    </div>
  );
}
