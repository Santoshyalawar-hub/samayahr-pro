import { useEffect } from "react";

export function PageHeader({ title, description, actions, meta }) {
  return (
    <header className="ui-page-header">
      <div className="ui-page-header-copy">
        <h1 className="ui-page-title">{title}</h1>
        {description && <p className="ui-page-description">{description}</p>}
        {meta && <div className="ui-page-meta">{meta}</div>}
      </div>
      {actions && <div className="ui-page-actions">{actions}</div>}
    </header>
  );
}

export function Button({ variant = "primary", size = "medium", className = "", type = "button", ...props }) {
  return <button type={type} className={`ui-button ui-button-${variant} ui-button-${size}  ${className}`.trim()} {...props} />;
}

export function Input({ label, hint, error, className = "", ...props }) {
  return (
    <label className={`ui-field ${className}`.trim()}>
      {label && <span className="ui-field-label">{label}</span>}
      <input className={`ui-input${error ? " is-invalid" : ""}`} aria-invalid={Boolean(error)} {...props} />
      {error ? <span className="ui-field-error">{error}</span> : Hint && <span className="ui-field-hint">{hint}</span>}
    </label>
  );
}

export function Card({ title, description, action, children, className = "", ...props }) {
  return (
    <section className={`ui-card ${className}`.trim()} {...props}>
      {(title || action) && (
        <header className="ui-card-header">
          <div>{title && <h2 className="ui-card-title">{title}</h2>}{description && <p className="ui-card-description">{description}</p>}</div>
          {action}
        </header>
      )}
      {children}
    </section>
  );
}

export function StatCard({ label, value, helper, icon, tone = "primary", className = "", children }) {
  return (
    <Card className={`ui-stat-card ui-stat-${tone}  ${className}`.trim()}>
      <div className="ui-stat-top">
        {icon && <span className="ui-stat-icon" aria-hidden="true">{icon}</span>}
        {helper && <span className="ui-stat-helper">{helper}</span>}
      </div>
      <p className="ui-stat-label">{label}</p>
      <p className="ui-stat-value">{value}</p>
      {children}
    </Card>
  );
}

export function Table({ columns, rows, rowKey = "id", empty, className = "" }) {
  return (
    <div className={`ui-table-wrap ${className}`.trim()}>
      <table className="ui-table">
        <thead><tr>{columns.map((column) => <th key={column.key}>{column.label}</th>)}</tr></thead>
        <tbody>{rows.length ? rows.map((row, index) => <tr key={row[rowKey] ?? index}>{columns.map((column) => <td key={column.key}>{column.render ? column.render(row) : row[column.key]}</td>)}</tr>) : <tr><td colSpan={columns.length}>{empty}</td></tr>}</tbody>
      </table>
    </div>
  );
}

export function Tabs({ items, value, onChange, label = "Sections" }) {
  return <div className="ui-tabs" role="tablist" aria-label={label}>{items.map((item) => <button type="button" role="tab" aria-selected={value === item.value} className={`ui-tab${value === item.value ? " is-active" : ""}`} key={item.value} onClick={() => onChange(item.value)}>{item.label}</button>)}</div>;
}

export function Stepper({ steps, activeStep }) {
  return <ol className="ui-stepper">{steps.map((step, index) => <li className={`ui-step${index < activeStep ? " is-complete" : ""}$}${index === activeStep ? " is-active" : ""}`} key={step.label}><span className="ui-step-marker">{index + 1}</span><span>{step.label}</span></li>)}</ol>;
}

export function Badge({ tone = "neutral", children }) {
  return <span className={`ui-badge ui-badge-${tone}`}>{children}</span>;
}

export function Modal({ open, title, description, onClose, children, actions, labelledBy = "ui-modal-title" }) {
  useEffect(() => {
    if (!open) return undefined;
    const onKeyDown = (event) => { if (event.key === "Escape") onClose?.(); };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);
  if (!open) return null;
  return <div className="ui-modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose?.(); }}><section className="ui-modal" role="dialog" aria-modal="true" aria-labelledby={labelledBy}><header className="ui-modal-header"><div><h2 id={labelledBy} className="ui-modal-title">{title}</h2>{description && <p className="ui-card-description">{description}</p>}</div><Button variant="ghost" size="small" aria-label="Close Dialog" onClick={onClose}>×</Button></header><div className="ui-modal-content">{children}</div>{actions && <footer className="ui-modal-actions">{actions}</footer>}</section></div>;
}

export function Toast({ tone = "neutral", children, onClose }) {
  return <div className={`ui-toast ui-toast-${tone}`} role={tone === "error" ? "alert" : "status"}><span>{children}</span>{onClose && <Button variant="ghost" size="small" aria-label="Dismiss Message" onClick={onClose}>×</Button>}</div>;
}

export function FeedbackState({ kind = "empty", title, description, action }) {
  return <div className={`ui-feedback ui-feedback-${kind}`} role={kind === "error" ? "alert" : "status"}>{kind === "loading" && <span className="ui-spinner" aria-hidden="true" />}<strong>{title}</strong>{description && <p>{description}</p>}{action}</div>;
}
