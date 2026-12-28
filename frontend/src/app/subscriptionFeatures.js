// Page-to-entitlement routing map. Feature names and descriptions are owned by
// the backend registry and rendered dynamically by Global Admin.
export const FEATURE_BY_PAGE = {
  ad_team: "employee_management", ad_onboard: "employee_management",
  em_time: "attendance", ad_time: "attendance",
  em_leave: "leave_management", ad_leave: "leave_management",
  em_pay: "payroll", em_finance: "payroll", ad_payroll: "payroll", ad_autopayroll: "payroll", ad_finance: "payroll", ad_finview: "payroll", ad_salrev: "payroll", ad_manual: "payroll", ad_payslip: "payroll",
  em_claims: "reimbursements", ad_reimbursements: "reimbursements",
  em_docs: "documents", ad_docs: "documents", ad_hrdocs: "documents",
  em_org: "organization_hierarchy", ad_org: "organization_hierarchy",
  em_perf: "performance", ad_perf: "performance",
  em_gear: "assets", ad_gear: "assets",
  em_policy: "policies", ad_policy: "policies",
  em_tax: "tax_declarations", ad_tax: "tax_declarations",
  ad_compliance: "compliance",
  em_alerts: "notifications", ad_alerts: "notifications",
  em_offboard: "exit_management", em_status: "exit_management", ad_exit_requests: "exit_management",
  ad_company: "company_settings",
  ad_mgmt: "admin_management",
  ad_audit: "audit_logs",
};

export const pageFeatureEnabled = (pageKey, entitlements) => {
  const feature = FEATURE_BY_PAGE[pageKey];
  return !feature || entitlements == null || entitlements[feature] === true;
};
