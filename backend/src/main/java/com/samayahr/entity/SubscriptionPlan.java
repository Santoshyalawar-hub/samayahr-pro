package com.samayahr.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "subscription_plans", uniqueConstraints = @UniqueConstraint(name = "uk_subscription_plan_key", columnNames = "plan_key"))
public class SubscriptionPlan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "plan_key", nullable = false, length = 80) private String planKey;
    @Column(nullable = false, length = 120) private String name;
    @Column(nullable = false) private boolean active = true;

    public Long getId() { return id; }
    public String getPlanKey() { return planKey; }
    public void setPlanKey(String planKey) { this.planKey = planKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
