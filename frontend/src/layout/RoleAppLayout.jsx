import { useState } from "react";
import { Menu, X } from "lucide-react";
import { Button } from "@/components/ui/DesignSystem";

export default function RoleAppLayout({ sidebar, topbar, children }) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  return (
    <div className="ui-role-shell hrms-dashboard-shell">
      {mobileMenuOpen && <button className="ui-mobile-backdrop" aria-label="Close navigation" onClick={() => setMobileMenuOpen(false)} />}
      <div className={`ui-role-sidebar${mobileMenuOpen ? " is-mobile-open" : ""}`} onClick={() => setMobileMenuOpen(false)}>
        {sidebar}
      </div>
      <div className="ui-role-main-column hrms-dashboard-content">
        <div className="ui-role-topbar">
          <Button className="ui-mobile-menu-button" variant="ghost" size="small" aria-expanded={mobileMenuOpen} aria-label={mobileMenuOpen ? "Close navigation menu" : "Open navigation menu"} onClick={() => setMobileMenuOpen((open) => !open)}>
            {mobileMenuOpen ? <X size={18} /> : <Menu size={18} />}
          </Button>
          {topbar}
        </div>
        <main className="ui-role-content hrms-dashboard-main"><div className="ui-module-page">{children}</div></main>
      </div>
    </div>
  );
}
