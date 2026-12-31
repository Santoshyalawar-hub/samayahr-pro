package com.samayahr.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "subscription_plans", uniqueConstraints = @UniqueConstraint(name = "uk_subscription_plan_key", columnNames = "plan_key"))
public class SubscriptionPlan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "plan_key", nullable = false, length = 80) private String planKey;
    @Column(nullable = false, length = 120) private String name;
    @Column(length = 500) private String description;
    @Column(nullable = false) private boolean active = true;
    @Column(name = "price_amount", precision = 12, scale = 2) private BigDecimal priceAmount;
    @Column(name = "currency_code", length = 3, nullable = false) private String currencyCode = "USD";
    @Column(name = "duration_days") private Integer durationDays = 30;
    @Column(name = "trial_days") private Integer trialDays = 0;
    @Column(name = "employee_limit") private Integer employeeLimit;
    @Column(name = "storage_limit") private String storageLimit;

    public Long getId() { return id; }
    public String getPlanKey() { return planKey; }
    public void setPlanKey(String planKey) { this.planKey = planKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public BigDecimal getPriceAmount() { return priceAmount; }
    public void setPriceAmount(BigDecimal value) { this.priceAmount = value; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String value) { this.currencyCode = value; }
    public Integer getDurationDays() { return durationDays; }
    public void setDurationDays(Integer value) { this.durationDays = value; }
    public Integer getTrialDays() { return trialDays; }
    public void setTrialDays(Integer value) { this.trialDays = value; }
    public Integer getEmployeeLimit() { return employeeLimit; }
    public void setEmployeeLimit(Integer value) { this.employeeLimit = value; }
    public String getStorageLimit() { return storageLimit; }
    public void setStorageLimit(String value) { this.storageLimit = value; }
}
