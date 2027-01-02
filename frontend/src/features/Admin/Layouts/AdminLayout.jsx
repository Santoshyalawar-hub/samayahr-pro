import Sidebar from "../components/Sidebar.jsx";
import TopNav from "../components/Navbar.jsx";
import RoleAppLayout from "@/layout/RoleAppLayout";
import { ArrowLeft } from "lucide-react";

const ADMIN_BACK_TARGETS = {
  ad_payroll: "ad_finance",
  ad_autopayroll: "ad_finance",
  ad_finview: "ad_finance",
  ad_manual: "ad_finance",
  ad_salrev: "ad_finance",
  ad_reimbursements: "ad_finance",
  ad_tax: "ad_finance",
  ad_payslip: "ad_finance",
  ad_compliance: "ad_finance",
  ad_audit: "ad_finance",
  ad_company: "ad_finance",
  ad_onboard: "ad_team",
  ad_mgmt: "ad_team",
  ad_work: "ad_team",
};

const FINANCE_SUBPAGES_WITHOUT_BACK = new Set([
  "ad_payroll",
  "ad_autopayroll",
  "ad_finview",
  "ad_manual",
  "ad_salrev",
  "ad_reimbursements",
  "ad_tax",
  "ad_payslip",
  "ad_compliance",
  "ad_audit",
  "ad_company",
  "ad_onboard",
  "ad_mgmt",
  "ad_work",
]);

export default function AdminLayout({ children, currentPage, navigateTo, onLogout, pageTitle, pageOptions }) {
  const showFinanceBack = FINANCE_SUBPAGES_WITHOUT_BACK.has(currentPage);
  return <RoleAppLayout
    sidebar={<Sidebar currentPage={currentPage} navigateTo={navigateTo} onLogout={onLogout} />}
    topbar={<TopNav onLogout={onLogout} pageTitle={pageTitle} currentPage={currentPage} navigateTo={navigateTo} pageOptions={pageOptions} />}
  >
    <div className={`admin-page-content${showFinanceBack ? " admin-finance-page" : ""}`} style={showFinanceBack ? { position:"relative" } : undefined}>
      <style>{`.admin-page-content .ui-page-description { display: none !important; } .admin-finance-page .ui-page-header { padding-left: 44px; margin-bottom: 16px; }`}</style>
      {showFinanceBack && <button
        type="button"
        aria-label={currentPage === "ad_work" ? "Back to Workforce Hub" : "Back to Finance Hub"}
        title={currentPage === "ad_work" ? "Back to Workforce Hub" : "Back to Finance Hub"}
        onClick={() => navigateTo(ADMIN_BACK_TARGETS[currentPage])}
        style={{
          position:"absolute", top:0, left:0, zIndex:1,
          width: 36, height: 36, padding: 0,
          display: "inline-flex", alignItems: "center", justifyContent: "center",
          border: "1px solid #ffd6c7", borderRadius: 9,
          background: "#fff3ee", color: "#ff6b35", cursor: "pointer",
        }}
      >
        <ArrowLeft size={16} strokeWidth={1.8} aria-hidden="true" />
      </button>}
      {children}
    </div>
  </RoleAppLayout>;
}
