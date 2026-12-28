package com.samayahr.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "application_features", uniqueConstraints = @UniqueConstraint(name = "uk_application_feature_key", columnNames = "feature_key"))
public class ApplicationFeature {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "feature_key", nullable = false, length = 100) private String featureKey;
    @Column(nullable = false, length = 140) private String name;
    @Column(length = 500) private String description;
    @Column(nullable = false, length = 80) private String category;
    @Column(nullable = false) private boolean active = true;

    public Long getId() { return id; }
    public String getFeatureKey() { return featureKey; }
    public void setFeatureKey(String featureKey) { this.featureKey = featureKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
