import { cloneElement, isValidElement, useState } from "react";
import { Menu, X } from "lucide-react";
import { Button } from "@/components/ui/DesignSystem";

export default function RoleAppLayout({ sidebar, topbar, children }) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);
  const sidebarWithLayoutState = isValidElement(sidebar)
    ? cloneElement(sidebar, { layoutCollapsed: sidebarCollapsed, onLayoutCollapseChange: setSidebarCollapsed })
    : sidebar;

  return (
    <div className="ui-role-shell hrms-dashboard-shell">
      {mobileMenuOpen && <button className="ui-mobile-backdrop" aria-label="Close Navigation" onClick={() => setMobileMenuOpen(false)} />}
      <div className={`ui-role-sidebar${mobileMenuOpen ? " is-mobile-open" : ""}`} onClick={() => setMobileMenuOpen(false)}>
        {sidebarWithLayoutState}
      </div>
      <div className="ui-role-main-column hrms-dashboard-content">
        <div className="ui-role-topbar">
          <Button className={`ui-mobile-menu-button${sidebarCollapsed ? " is-sidebar-collapsed" : ""}`} variant="ghost" size="small" aria-expanded={mobileMenuOpen} aria-label={mobileMenuOpen ? "Close Navigation Menu" : sidebarCollapsed ? "Open Sidebar" : "Open Navigation Menu"} onClick={() => {
            if (window.matchMedia("(max-width: 720px)").matches) {
              if (!mobileMenuOpen) setSidebarCollapsed(false);
              setMobileMenuOpen((open) => !open);
            } else {
              setSidebarCollapsed(false);
            }
          }}>
            {mobileMenuOpen ? <X size={18} /> : <Menu size={18} />}
          </Button>
          {topbar}
        </div>
        <main className="ui-role-content hrms-dashboard-main"><div className="ui-module-page">{children}</div></main>
      </div>
    </div>
  );
}
