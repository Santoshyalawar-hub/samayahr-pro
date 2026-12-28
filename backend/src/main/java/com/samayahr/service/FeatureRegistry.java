package com.samayahr.service;

import java.util.List;

/** Register platform capabilities once here; new plan grants are created disabled. */
public final class FeatureRegistry {
    private FeatureRegistry() {}
    public record Definition(String key, String name, String description, String category, List<String> apiPrefixes) {}
    public static final List<Definition> FEATURES = List.of(
        f("employee_management", "Employee Management", "Employee records and workforce administration", "HR", "/api/users"),
        f("attendance", "Attendance Management", "Attendance records and summaries", "Attendance", "/api/admin/attendance", "/api/attendance"),
        f("leave_management", "Leave Management", "Leave requests, balances, and approvals", "HR", "/api/leaves"),
        f("payroll", "Payroll Management", "Payroll runs, payslips, and payroll analytics", "Finance", "/api/payroll", "/api/auto-payroll", "/api/salary-components", "/api/salary", "/api/finance"),
        f("reimbursements", "Reimbursements", "Employee expense claims and reimbursements", "Finance", "/api/reimbursements"),
        f("documents", "Document Management", "Employee and HR document management", "HR", "/api/documents", "/api/hr-documents", "/api/signed-docs"),
        f("organization_hierarchy", "Organization Hierarchy", "Organization chart and reporting relationships", "Organization", "/api/organization", "/api/hierarchy"),
        f("performance", "Performance Management", "Performance reviews and analytics", "People", "/api/performance"),
        f("assets", "Asset Management", "Company and employee asset tracking", "Operations", "/api/assets"),
        f("policies", "Policy Management", "Company policy publishing and access", "HR", "/api/policies"),
        f("tax_declarations", "Tax Declarations", "Employee tax declarations", "Finance", "/api/tax-declarations"),
        f("compliance", "Compliance", "Compliance workflows and records", "Governance", "/api/compliance"),
        f("support", "Support", "Company support tickets", "Platform", "/api/tickets"),
        f("notifications", "Notifications", "Company announcements and employee notifications", "Platform", "/api/admin/notifications", "/api/employee/notifications"),
        f("exit_management", "Exit Management", "Employee exit requests, approvals, and status", "HR", "/api/employee/exit-request", "/api/employee/exit-requests"),
        f("company_settings", "Company Settings", "Company profile and branding settings", "Organization", "/api/company-profile"),
        f("admin_management", "Admin Management", "Company administrator accounts and access", "Security", "/api/users/tenant/admins", "/api/login-access"),
        f("audit_logs", "Audit Logs", "Company activity and audit history", "Governance", "/api/audit")
    );
    private static Definition f(String key, String name, String description, String category, String... paths) {
        return new Definition(key, name, description, category, List.of(paths));
    }
}
