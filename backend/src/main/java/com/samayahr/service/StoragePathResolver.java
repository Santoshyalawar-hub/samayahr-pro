package com.samayahr.service;

import org.springframework.stereotype.Component;

/** Resolves approved Cloudinary folders from server-side company identity. */
@Component
public class StoragePathResolver {

    public enum Category {
        COMPANY_LOGO("company-profile/logo"),
        COMPANY_DOCUMENT("company-profile/documents"),
        EMPLOYEE_PROFILE("employees/profiles"),
        EMPLOYEE_DOCUMENT("employees/documents"),
        EMPLOYEE_CERTIFICATE("employees/certificates"),
        EMPLOYEE_IDENTITY("employees/identity-documents"),
        EMPLOYEE_OTHER("employees/other"),
        HR_OFFER_LETTER("hr/offer-letters"),
        HR_APPOINTMENT_LETTER("hr/appointment-letters"),
        HR_EXPERIENCE_LETTER("hr/experience-letters"),
        HR_RELIEVING_LETTER("hr/relieving-letters"),
        HR_SIGNED_DOCUMENT("hr/signed-documents"),
        HR_POLICY("hr/company-policies"),
        HR_DOCUMENT("hr/general-documents"),
        PAYSLIP("payroll/payslips"),
        PAYROLL_DOCUMENT("payroll/salary-documents"),
        TAX_DOCUMENT("payroll/tax-documents"),
        BANK_PROOF("payroll/bank-proofs"),
        PAYROLL_REPORT("payroll/payroll-reports"),
        ATTENDANCE_ATTACHMENT("attendance/attachments"),
        ATTENDANCE_SUPPORTING_DOCUMENT("attendance/supporting-documents"),
        LEAVE_ATTACHMENT("leave/attachments"),
        LEAVE_SUPPORTING_DOCUMENT("leave/supporting-documents"),
        RECRUITMENT_RESUME("recruitment/resumes"),
        RECRUITMENT_CANDIDATE_DOCUMENT("recruitment/candidate-documents"),
        RECRUITMENT_INTERVIEW_ATTACHMENT("recruitment/interview-attachments"),
        DEPARTMENT_ATTACHMENT("departments"),
        ASSET_ATTACHMENT("assets"),
        NOTIFICATION_ATTACHMENT("notifications"),
        ANNOUNCEMENT_ATTACHMENT("announcements"),
        OTHER("other");

        private final String relativePath;

        Category(String relativePath) {
            this.relativePath = relativePath;
        }
    }

    public String companyFolder(Long companyId, Category category) {
        if (companyId == null || companyId <= 0) {
            throw new IllegalArgumentException("A valid company ID is required for company storage.");
        }
        if (category == null) {
            throw new IllegalArgumentException("A storage category is required.");
        }
        return "samayahr/companies/company_" + companyId + "/" + category.relativePath;
    }

    public String platformFolder(String category) {
        if (category == null || !category.matches("[a-z][a-z0-9-]{0,63}")) {
            throw new IllegalArgumentException("A valid platform storage category is required.");
        }
        return "samayahr/platform/" + category;
    }
}
