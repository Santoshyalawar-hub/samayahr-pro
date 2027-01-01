export default function SidebarBrandButton({ collapsed, expanded, onClick, children, label }) {
  const action = collapsed ? "Expand" : "Collapse";
  return (
    <button
      type="button"
      className="ui-sidebar-brand-button"
      onClick={onClick}
      aria-label={`${action} sidebar`}
      title={`${action} sidebar`}
      aria-expanded={expanded ?? !collapsed}
    >
      {children}
      {label && !collapsed && <span className="ui-sidebar-brand-label">{label}</span>}
    </button>
  );
}
