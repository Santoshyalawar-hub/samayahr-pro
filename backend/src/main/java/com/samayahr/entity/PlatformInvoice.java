package com.samayahr.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "platform_invoices", uniqueConstraints = @UniqueConstraint(name = "uk_platform_invoice_number", columnNames = "invoice_number"), indexes = {
    @Index(name = "idx_platform_invoice_company_date", columnList = "company_id, invoice_date")
})
@Getter @Setter
public class PlatformInvoice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "company_id", nullable = false) private Long companyId;
    @Column(name = "tenant_code", nullable = false, length = 80) private String tenantCode;
    @Column(name = "invoice_number", nullable = false, length = 40) private String invoiceNumber;
    @Column(name = "company_name", nullable = false, length = 200) private String companyName;
    @Column(name = "legal_name", length = 200) private String legalName;
    @Column(name = "billing_email", length = 254) private String billingEmail;
    @Column(name = "billing_address", length = 1000) private String billingAddress;
    @Column(name = "plan_name", length = 120) private String planName;
    @Column(name = "line_description", nullable = false, length = 500) private String lineDescription;
    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2) private BigDecimal subtotal;
    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2) private BigDecimal discountAmount;
    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2) private BigDecimal taxAmount;
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2) private BigDecimal totalAmount;
    @Column(name = "currency_code", nullable = false, length = 3) private String currencyCode;
    @Column(name = "invoice_date", nullable = false) private LocalDate invoiceDate;
    @Column(name = "due_date", nullable = false) private LocalDate dueDate;
    @Column(name = "period_start") private LocalDate periodStart;
    @Column(name = "period_end") private LocalDate periodEnd;
    @Column(nullable = false, length = 20) private String status;
    @Column(length = 1000) private String notes;
    @Column(name = "created_by") private Long createdBy;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt;
}
