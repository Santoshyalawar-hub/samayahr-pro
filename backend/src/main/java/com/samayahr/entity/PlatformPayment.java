package com.samayahr.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "platform_invoice_payments", indexes = @Index(name = "idx_platform_payment_invoice", columnList = "invoice_id"))
@Getter @Setter
public class PlatformPayment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "invoice_id", nullable = false) private Long invoiceId;
    @Column(name = "company_id", nullable = false) private Long companyId;
    @Column(name = "tenant_code", nullable = false, length = 80) private String tenantCode;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal amount;
    @Column(name = "payment_date", nullable = false) private LocalDate paymentDate;
    @Column(name = "payment_method", nullable = false, length = 40) private String paymentMethod;
    @Column(name = "reference_number", length = 120) private String referenceNumber;
    @Column(length = 1000) private String notes;
    @Column(name = "recorded_by", nullable = false) private Long recordedBy;
    @Column(name = "recorded_at", nullable = false) private LocalDateTime recordedAt;
    @Column(nullable = false, length = 30) private String source = "MANUAL";
}
