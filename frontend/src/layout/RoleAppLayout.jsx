import { cloneElement, isValidElement, useState } from "react";

export default function RoleAppLayout({ sidebar, topbar, children }) {
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => typeof window !== "undefined" && window.matchMedia?.("(max-width: 720px)").matches);
  const sidebarWithLayoutState = isValidElement(sidebar)
    ? cloneElement(sidebar, { layoutCollapsed: sidebarCollapsed, onLayoutCollapseChange: setSidebarCollapsed })
    : sidebar;

  return (
    <div className="ui-role-shell hrms-dashboard-shell">
      <div className={`ui-role-sidebar${sidebarCollapsed ? " is-collapsed" : ""}`}>
        {sidebarWithLayoutState}
      </div>
      <div className="ui-role-main-column hrms-dashboard-content">
        <div className="ui-role-topbar">
          {topbar}
        </div>
        <main className="ui-role-content hrms-dashboard-main"><div className="ui-module-page">{children}</div></main>
      </div>
    </div>
  );
}
