package com.samayahr.service;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.samayahr.entity.Company;
import com.samayahr.entity.PlatformInvoice;
import com.samayahr.entity.PlatformPayment;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.PlatformInvoiceRepository;
import com.samayahr.repository.PlatformPaymentRepository;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlatformBillingService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final CompanyRepository companies;
    private final PlatformInvoiceRepository invoices;
    private final PlatformPaymentRepository payments;
    private final UserService users;
    private final ActivityLogService activity;
    private final SaasEmailCommunicationService email;

    public PlatformBillingService(CompanyRepository companies, PlatformInvoiceRepository invoices,
            PlatformPaymentRepository payments, UserService users, ActivityLogService activity,
            SaasEmailCommunicationService email) {
        this.companies = companies; this.invoices = invoices; this.payments = payments;
        this.users = users; this.activity = activity; this.email = email;
    }

    public List<Map<String, Object>> list(Long companyId) {
        requireAdmin();
        return (companyId == null ? invoices.findAllByOrderByInvoiceDateDescIdDesc()
                : invoices.findAllByCompanyIdOrderByInvoiceDateDescIdDesc(companyId)).stream().map(this::view).toList();
    }

    public List<Map<String, Object>> allPayments() {
        requireAdmin();
        return payments.findAllByOrderByPaymentDateDescIdDesc().stream().map(p -> {
            Map<String,Object> row = new LinkedHashMap<>(); row.put("id", p.getId()); row.put("invoiceId", p.getInvoiceId());
            row.put("companyId", p.getCompanyId()); row.put("tenantCode", p.getTenantCode()); row.put("amount", p.getAmount());
            row.put("paymentDate", p.getPaymentDate()); row.put("paymentMethod", p.getPaymentMethod()); row.put("referenceNumber", p.getReferenceNumber());
            row.put("notes", p.getNotes()); row.put("source", p.getSource()); row.put("recordedAt", p.getRecordedAt());
            invoices.findById(p.getInvoiceId()).ifPresent(i -> { row.put("invoiceNumber", i.getInvoiceNumber()); row.put("companyName", i.getCompanyName()); row.put("currencyCode", i.getCurrencyCode()); });
            return row;
        }).toList();
    }

    @Transactional
    public Map<String, Object> create(Long companyId, InvoiceInput input) {
        User actor = requireAdmin();
        Company company = companies.findById(companyId).orElseThrow(() -> new IllegalArgumentException("Company not found."));
        if (input == null || input.subtotal() == null || input.subtotal().signum() <= 0) throw new IllegalArgumentException("Invoice subtotal must be greater than zero.");
        BigDecimal subtotal = money(input.subtotal());
        BigDecimal discount = money(input.discountAmount());
        BigDecimal tax = money(input.taxAmount());
        if (discount.signum() < 0 || tax.signum() < 0 || discount.compareTo(subtotal) > 0) throw new IllegalArgumentException("Discount and tax amounts are invalid.");
        LocalDate today = LocalDate.now();
        LocalDate invoiceDate = input.invoiceDate() == null ? today : input.invoiceDate();
        LocalDate dueDate = input.dueDate() == null ? invoiceDate.plusDays(14) : input.dueDate();
        if (dueDate.isBefore(invoiceDate)) throw new IllegalArgumentException("Due date cannot be before invoice date.");
        if (input.periodStart() != null && input.periodEnd() != null && input.periodEnd().isBefore(input.periodStart())) throw new IllegalArgumentException("Billing period end cannot be before its start.");
        String currency = input.currencyCode() == null ? "INR" : input.currencyCode().trim().toUpperCase(Locale.ROOT);
        if (!currency.matches("[A-Z]{3}")) throw new IllegalArgumentException("Currency must be a three-letter ISO code.");
        String status = input.status() == null ? "ISSUED" : input.status().trim().toUpperCase(Locale.ROOT);
        if (!List.of("DRAFT", "ISSUED").contains(status)) throw new IllegalArgumentException("New invoices can be saved as draft or issued.");
        PlatformInvoice invoice = new PlatformInvoice();
        invoice.setCompanyId(company.getId()); invoice.setTenantCode(company.getTenantCode());
        invoice.setInvoiceNumber("PENDING-" + UUID.randomUUID());
        invoice.setCompanyName(company.getDisplayName()); invoice.setLegalName(company.getLegalName());
        invoice.setBillingEmail(company.getOfficialEmail() != null && !company.getOfficialEmail().isBlank() ? company.getOfficialEmail() : company.getAdminEmail());
        invoice.setBillingAddress(joinAddress(company)); invoice.setPlanName(clean(input.planName(), 120));
        invoice.setLineDescription(required(input.lineDescription(), "Invoice line description is required.", 500));
        invoice.setSubtotal(subtotal); invoice.setDiscountAmount(discount); invoice.setTaxAmount(tax);
        invoice.setTotalAmount(subtotal.subtract(discount).add(tax)); invoice.setCurrencyCode(currency);
        invoice.setInvoiceDate(invoiceDate); invoice.setDueDate(dueDate); invoice.setPeriodStart(input.periodStart()); invoice.setPeriodEnd(input.periodEnd());
        invoice.setStatus(status); invoice.setNotes(clean(input.notes(), 1000)); invoice.setCreatedBy(actor.getId()); invoice.setCreatedAt(LocalDateTime.now());
        PlatformInvoice saved = invoices.saveAndFlush(invoice);
        saved.setInvoiceNumber(String.format(Locale.ROOT, "SH-%d-%06d", Year.now().getValue(), saved.getId()));
        saved = invoices.save(saved);
        activity.log("PLATFORM_INVOICE_CREATED", "Invoice " + saved.getInvoiceNumber() + " created for " + saved.getCompanyName(), "info", "BILLING", company.getId(), company.getTenantCode(), actor.getId(), actor.getFullName());
        return view(saved);
    }

    @Transactional
    public Map<String, Object> recordPayment(Long invoiceId, PaymentInput input) {
        User actor = requireAdmin();
        PlatformInvoice invoice = invoices.findLockedById(invoiceId).orElseThrow(() -> new IllegalArgumentException("Invoice not found."));
        if ("CANCELLED".equals(invoice.getStatus()) || "DRAFT".equals(invoice.getStatus())) throw new IllegalArgumentException("Payments can only be recorded against an issued invoice.");
        if (input == null || input.amount() == null || input.amount().signum() <= 0) throw new IllegalArgumentException("Payment amount must be greater than zero.");
        BigDecimal amount = money(input.amount());
        BigDecimal balance = invoice.getTotalAmount().subtract(payments.sumByInvoiceId(invoiceId));
        if (amount.compareTo(balance) > 0) throw new IllegalArgumentException("Payment exceeds the outstanding invoice balance of " + balance + ".");
        String method = required(input.paymentMethod(), "Payment method is required.", 40).toUpperCase(Locale.ROOT);
        if (!List.of("BANK_TRANSFER", "CASH", "CHEQUE", "UPI", "OTHER").contains(method)) throw new IllegalArgumentException("Unsupported manual payment method.");
        PlatformPayment payment = new PlatformPayment(); payment.setInvoiceId(invoiceId); payment.setCompanyId(invoice.getCompanyId());
        payment.setTenantCode(invoice.getTenantCode()); payment.setAmount(amount); payment.setPaymentDate(input.paymentDate() == null ? LocalDate.now() : input.paymentDate());
        payment.setPaymentMethod(method); payment.setReferenceNumber(clean(input.referenceNumber(), 120)); payment.setNotes(clean(input.notes(), 1000));
        payment.setRecordedBy(actor.getId()); payment.setRecordedAt(LocalDateTime.now()); payment.setSource("MANUAL"); payments.save(payment);
        refreshStatus(invoice);
        activity.log("PLATFORM_MANUAL_PAYMENT_RECORDED", "Manual payment " + amount + " " + invoice.getCurrencyCode() + " recorded for invoice " + invoice.getInvoiceNumber(), "success", "BILLING", invoice.getCompanyId(), invoice.getTenantCode(), actor.getId(), actor.getFullName());
        return view(invoice);
    }

    @Transactional
    public Map<String, Object> cancel(Long invoiceId, String note) {
        User actor = requireAdmin(); PlatformInvoice invoice = invoices.findLockedById(invoiceId).orElseThrow(() -> new IllegalArgumentException("Invoice not found."));
        if (payments.sumByInvoiceId(invoiceId).signum() > 0) throw new IllegalArgumentException("An invoice with recorded payments cannot be cancelled; issue an adjustment invoice instead.");
        invoice.setStatus("CANCELLED"); invoice.setNotes(clean(note, 1000)); invoices.save(invoice);
        activity.log("PLATFORM_INVOICE_CANCELLED", "Invoice " + invoice.getInvoiceNumber() + " cancelled", "warning", "BILLING", invoice.getCompanyId(), invoice.getTenantCode(), actor.getId(), actor.getFullName());
        return view(invoice);
    }

    public byte[] pdf(Long invoiceId) {
        requireAdmin(); PlatformInvoice invoice = invoices.findById(invoiceId).orElseThrow(() -> new IllegalArgumentException("Invoice not found."));
        BigDecimal paid = payments.sumByInvoiceId(invoiceId);
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 42, 42, 44, 44); PdfWriter.getInstance(document, output); document.open();
            Font brand = new Font(Font.FontFamily.HELVETICA, 20, Font.BOLD, new BaseColor(13,31,45));
            Font heading = new Font(Font.FontFamily.HELVETICA, 16, Font.BOLD, new BaseColor(13,31,45));
            Font regular = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL, new BaseColor(51,65,85));
            Font small = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL, new BaseColor(100,116,139));
            document.add(new Paragraph("SamayaHR", brand)); document.add(new Paragraph("Platform subscription invoice", small)); document.add(Chunk.NEWLINE);
            PdfPTable top = new PdfPTable(2); top.setWidthPercentage(100); top.setWidths(new float[]{1.4f,1f});
            top.addCell(cell("BILL TO\n" + invoice.getCompanyName() + (blank(invoice.getLegalName()) ? "" : "\n" + invoice.getLegalName()) + "\n" + safe(invoice.getTenantCode()) + "\n" + safe(invoice.getBillingAddress()) + "\n" + safe(invoice.getBillingEmail()), regular));
            top.addCell(cell("INVOICE\n" + invoice.getInvoiceNumber() + "\nDate: " + invoice.getInvoiceDate() + "\nDue: " + invoice.getDueDate() + "\nStatus: " + currentStatus(invoice, paid), regular));
            document.add(top); document.add(Chunk.NEWLINE);
            if (invoice.getPeriodStart() != null || invoice.getPeriodEnd() != null) document.add(new Paragraph("Billing period: " + safe(invoice.getPeriodStart()) + " to " + safe(invoice.getPeriodEnd()), small));
            PdfPTable lines = new PdfPTable(new float[]{3.7f,1f}); lines.setWidthPercentage(100); lines.setSpacingBefore(12);
            lines.addCell(header("Description")); lines.addCell(header("Amount"));
            lines.addCell(cell(invoice.getLineDescription() + (blank(invoice.getPlanName()) ? "" : "\nPlan: " + invoice.getPlanName()), regular)); lines.addCell(cell(moneyText(invoice.getSubtotal(), invoice.getCurrencyCode()), regular));
            if (invoice.getDiscountAmount().signum() > 0) { lines.addCell(cell("Discount", regular)); lines.addCell(cell("- " + moneyText(invoice.getDiscountAmount(), invoice.getCurrencyCode()), regular)); }
            if (invoice.getTaxAmount().signum() > 0) { lines.addCell(cell("Tax", regular)); lines.addCell(cell(moneyText(invoice.getTaxAmount(), invoice.getCurrencyCode()), regular)); }
            lines.addCell(header("Invoice total")); lines.addCell(header(moneyText(invoice.getTotalAmount(), invoice.getCurrencyCode())));
            lines.addCell(cell("Paid", regular)); lines.addCell(cell(moneyText(paid, invoice.getCurrencyCode()), regular));
            lines.addCell(header("Balance due")); lines.addCell(header(moneyText(invoice.getTotalAmount().subtract(paid).max(BigDecimal.ZERO), invoice.getCurrencyCode())));
            document.add(lines); if (!blank(invoice.getNotes())) { document.add(Chunk.NEWLINE); document.add(new Paragraph("Notes: " + invoice.getNotes(), small)); }
            document.close(); return output.toByteArray();
        } catch (Exception error) { throw new IllegalStateException("Invoice PDF could not be generated.", error); }
    }

    @Transactional
    public Map<String,Object> issue(Long invoiceId) {
        User actor = requireAdmin(); PlatformInvoice invoice = invoices.findLockedById(invoiceId).orElseThrow(() -> new IllegalArgumentException("Invoice not found."));
        if (!"DRAFT".equals(invoice.getStatus())) throw new IllegalArgumentException("Only draft invoices can be issued.");
        invoice.setStatus("ISSUED"); invoices.save(invoice);
        activity.log("PLATFORM_INVOICE_ISSUED", "Invoice " + invoice.getInvoiceNumber() + " issued", "success", "BILLING", invoice.getCompanyId(), invoice.getTenantCode(), actor.getId(), actor.getFullName());
        return view(invoice);
    }

    @Transactional
    public Map<String, Object> send(Long invoiceId) {
        User actor = requireAdmin(); PlatformInvoice invoice = invoices.findById(invoiceId).orElseThrow(() -> new IllegalArgumentException("Invoice not found."));
        if ("DRAFT".equals(invoice.getStatus())) throw new IllegalArgumentException("Issue the invoice before emailing it.");
        if (blank(invoice.getBillingEmail()) || !EMAIL.matcher(invoice.getBillingEmail()).matches()) throw new IllegalArgumentException("The company has no valid registered billing email address.");
        BigDecimal paid = payments.sumByInvoiceId(invoiceId); BigDecimal balance = invoice.getTotalAmount().subtract(paid).max(BigDecimal.ZERO);
        String subject = "SamayaHR invoice " + invoice.getInvoiceNumber();
        String body = "<p>Hello " + esc(invoice.getCompanyName()) + ",</p><p>Please find invoice <b>" + esc(invoice.getInvoiceNumber()) + "</b> attached.</p><p>Billing period: " + esc(safe(invoice.getPeriodStart())) + " – " + esc(safe(invoice.getPeriodEnd())) + "<br>Invoice amount: " + esc(moneyText(invoice.getTotalAmount(), invoice.getCurrencyCode())) + "<br>Due date: " + invoice.getDueDate() + "<br>Payment status: " + esc(currentStatus(invoice, paid)) + "<br>Outstanding balance: " + esc(moneyText(balance, invoice.getCurrencyCode())) + "</p>";
        boolean submitted = email.sendOnce("PLATFORM_INVOICE", "INVOICE_EMAIL:" + invoice.getId() + ":" + UUID.randomUUID(), companies.findById(invoice.getCompanyId()).orElseThrow(), invoice.getId(), invoice.getBillingEmail(), subject, "GLOBAL_ADMIN_INVOICE", body, invoice.getInvoiceNumber() + ".pdf", pdf(invoiceId));
        activity.log("PLATFORM_INVOICE_EMAIL_" + (submitted ? "SUBMITTED" : "FAILED"), "Invoice " + invoice.getInvoiceNumber() + " email submission " + (submitted ? "accepted by configured provider" : "failed"), submitted ? "success" : "warning", "BILLING", invoice.getCompanyId(), invoice.getTenantCode(), actor.getId(), actor.getFullName());
        Map<String,Object> result = new LinkedHashMap<>(); result.put("status", submitted ? "SUBMITTED" : "FAILED"); result.put("recipient", invoice.getBillingEmail()); result.put("message", submitted ? "Email provider accepted submission; delivery is not confirmed." : "Email submission failed. Check email history and provider configuration."); return result;
    }

    public List<Map<String,Object>> payments(Long invoiceId) {
        requireAdmin(); PlatformInvoice invoice = invoices.findById(invoiceId).orElseThrow(() -> new IllegalArgumentException("Invoice not found."));
        return payments.findAllByInvoiceIdOrderByPaymentDateDescIdDesc(invoice.getId()).stream().map(p -> Map.<String,Object>of("id", p.getId(), "amount", p.getAmount(), "paymentDate", p.getPaymentDate(), "paymentMethod", p.getPaymentMethod(), "referenceNumber", safe(p.getReferenceNumber()), "notes", safe(p.getNotes()), "source", p.getSource(), "recordedAt", p.getRecordedAt())).toList();
    }

    private Map<String,Object> view(PlatformInvoice invoice) {
        BigDecimal paid = payments.sumByInvoiceId(invoice.getId()); BigDecimal balance = invoice.getTotalAmount().subtract(paid).max(BigDecimal.ZERO);
        Map<String,Object> row = new LinkedHashMap<>(); row.put("id", invoice.getId()); row.put("companyId", invoice.getCompanyId()); row.put("tenantCode", invoice.getTenantCode()); row.put("invoiceNumber", invoice.getInvoiceNumber()); row.put("companyName", invoice.getCompanyName()); row.put("legalName", invoice.getLegalName()); row.put("billingEmail", invoice.getBillingEmail()); row.put("billingAddress", invoice.getBillingAddress()); row.put("planName", invoice.getPlanName()); row.put("lineDescription", invoice.getLineDescription()); row.put("subtotal", invoice.getSubtotal()); row.put("discountAmount", invoice.getDiscountAmount()); row.put("taxAmount", invoice.getTaxAmount()); row.put("totalAmount", invoice.getTotalAmount()); row.put("paidAmount", paid); row.put("outstandingBalance", balance); row.put("currencyCode", invoice.getCurrencyCode()); row.put("invoiceDate", invoice.getInvoiceDate()); row.put("dueDate", invoice.getDueDate()); row.put("periodStart", invoice.getPeriodStart()); row.put("periodEnd", invoice.getPeriodEnd()); row.put("status", currentStatus(invoice, paid)); row.put("notes", invoice.getNotes()); row.put("payments", payments.findAllByInvoiceIdOrderByPaymentDateDescIdDesc(invoice.getId()).size()); return row;
    }
    private void refreshStatus(PlatformInvoice invoice) { BigDecimal paid = payments.sumByInvoiceId(invoice.getId()); invoice.setStatus(currentStatus(invoice, paid)); invoices.save(invoice); }
    private String currentStatus(PlatformInvoice invoice, BigDecimal paid) { if ("CANCELLED".equals(invoice.getStatus()) || "DRAFT".equals(invoice.getStatus())) return invoice.getStatus(); if (paid.compareTo(invoice.getTotalAmount()) >= 0) return "PAID"; if (paid.signum() > 0) return "PARTIALLY_PAID"; if (invoice.getDueDate().isBefore(LocalDate.now())) return "OVERDUE"; return "ISSUED"; }
    private User requireAdmin() { User actor = users.getCurrentUser(); if (actor.getRole() != User.Role.GLOBAL_ADMIN) throw new org.springframework.security.access.AccessDeniedException("Global Admin access is required."); return actor; }
    private BigDecimal money(BigDecimal value) { return value == null ? BigDecimal.ZERO.setScale(2) : value.setScale(2, RoundingMode.HALF_UP); }
    private String moneyText(BigDecimal amount, String currency) { return currency + " " + money(amount).toPlainString(); }
    private String joinAddress(Company c) { return List.of(safe(c.getAddress()), safe(c.getCity()), safe(c.getState()), safe(c.getCountry()), safe(c.getPincode())).stream().filter(s -> !s.isBlank()).collect(java.util.stream.Collectors.joining(", ")); }
    private String required(String value, String message, int max) { if (blank(value)) throw new IllegalArgumentException(message); return clean(value, max); }
    private String clean(String value, int max) { if (value == null) return null; String v = value.trim(); return v.length() > max ? v.substring(0, max) : v; }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private String safe(Object value) { return value == null ? "" : value.toString(); }
    private String esc(String value) { return safe(value).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;"); }
    private PdfPCell cell(String text, Font font) { PdfPCell cell = new PdfPCell(new Phrase(text, font)); cell.setPadding(9); cell.setBorderColor(new BaseColor(226,232,240)); return cell; }
    private PdfPCell header(String text) { PdfPCell cell = cell(text, new Font(Font.FontFamily.HELVETICA, 10, Font.BOLD, new BaseColor(13,31,45))); cell.setBackgroundColor(new BaseColor(245,247,251)); return cell; }

    public record InvoiceInput(BigDecimal subtotal, BigDecimal discountAmount, BigDecimal taxAmount, String currencyCode, LocalDate invoiceDate, LocalDate dueDate, LocalDate periodStart, LocalDate periodEnd, String planName, String lineDescription, String notes, String status) {}
    public record PaymentInput(BigDecimal amount, LocalDate paymentDate, String paymentMethod, String referenceNumber, String notes) {}
}
