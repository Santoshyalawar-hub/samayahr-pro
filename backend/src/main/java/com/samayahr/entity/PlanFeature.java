package com.samayahr.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "plan_features", uniqueConstraints = @UniqueConstraint(name = "uk_plan_feature", columnNames = {"plan_id", "feature_id"}))
public class PlanFeature {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "plan_id", nullable = false, foreignKey = @ForeignKey(name = "fk_plan_features_plan")) private SubscriptionPlan plan;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "feature_id", nullable = false, foreignKey = @ForeignKey(name = "fk_plan_features_feature")) private ApplicationFeature feature;
    @Column(nullable = false) private boolean enabled;

    public Long getId() { return id; }
    public SubscriptionPlan getPlan() { return plan; }
    public void setPlan(SubscriptionPlan plan) { this.plan = plan; }
    public ApplicationFeature getFeature() { return feature; }
    public void setFeature(ApplicationFeature feature) { this.feature = feature; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
