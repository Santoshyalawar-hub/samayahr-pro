package com.samayahr.repository;

import com.samayahr.entity.PlanFeature;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PlanFeatureRepository extends JpaRepository<PlanFeature, Long> {
    List<PlanFeature> findByPlanId(Long planId);
    Optional<PlanFeature> findByPlanIdAndFeatureId(Long planId, Long featureId);
}
