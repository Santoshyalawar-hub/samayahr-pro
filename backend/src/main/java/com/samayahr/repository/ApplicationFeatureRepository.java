package com.samayahr.repository;

import com.samayahr.entity.ApplicationFeature;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ApplicationFeatureRepository extends JpaRepository<ApplicationFeature, Long> {
    Optional<ApplicationFeature> findByFeatureKey(String featureKey);
}
