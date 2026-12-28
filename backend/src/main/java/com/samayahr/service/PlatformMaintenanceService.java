package com.samayahr.service;

import com.samayahr.entity.PlatformMaintenanceSettings;
import com.samayahr.repository.PlatformMaintenanceSettingsRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlatformMaintenanceService {
    private static final String DEFAULT_MESSAGE = "SamayaHR is currently undergoing scheduled maintenance. Please try again later.";
    private final PlatformMaintenanceSettingsRepository repository;

    public PlatformMaintenanceService(PlatformMaintenanceSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PlatformMaintenanceSettings current() {
        return repository.findById(1L).orElseGet(() -> {
            PlatformMaintenanceSettings settings = new PlatformMaintenanceSettings();
            settings.setMessage(DEFAULT_MESSAGE);
            return settings;
        });
    }

    @Transactional
    public PlatformMaintenanceSettings update(boolean enabled, String message, LocalDateTime estimatedCompletionAt, String actor) {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("Maintenance message is required");
        PlatformMaintenanceSettings settings = repository.findById(1L).orElseGet(PlatformMaintenanceSettings::new);
        settings.setId(1L);
        settings.setEnabled(enabled);
        settings.setMessage(message.trim());
        settings.setEstimatedCompletionAt(estimatedCompletionAt);
        settings.setUpdatedBy(actor);
        return repository.save(settings);
    }
}
