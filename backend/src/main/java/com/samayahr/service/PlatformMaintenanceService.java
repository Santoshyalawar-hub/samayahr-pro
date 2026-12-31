package com.samayahr.service;

import com.samayahr.entity.PlatformMaintenanceSettings;
import com.samayahr.repository.PlatformMaintenanceSettingsRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlatformMaintenanceService {
    private static final String DEFAULT_MESSAGE = "SamayaHR is currently undergoing scheduled maintenance. Please try again later.";
    private final PlatformMaintenanceSettingsRepository repository;
    private final ActivityLogService activityLogService;

    public PlatformMaintenanceService(PlatformMaintenanceSettingsRepository repository, ActivityLogService activityLogService) {
        this.repository = repository;
        this.activityLogService = activityLogService;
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
        if (enabled && estimatedCompletionAt != null && !estimatedCompletionAt.isAfter(LocalDateTime.now()))
            throw new IllegalArgumentException("Scheduled maintenance end time must be in the future");
        PlatformMaintenanceSettings settings = repository.findById(1L).orElseGet(PlatformMaintenanceSettings::new);
        settings.setId(1L);
        settings.setEnabled(enabled);
        settings.setMessage(message.trim());
        settings.setEstimatedCompletionAt(estimatedCompletionAt);
        settings.setUpdatedBy(actor);
        PlatformMaintenanceSettings saved = repository.save(settings);
        activityLogService.log("PLATFORM_MAINTENANCE_UPDATED", "Platform maintenance " + (enabled ? "enabled" : "disabled"), enabled ? "warning" : "success", "System", null, null, null, actor);
        return saved;
    }

    @Scheduled(fixedDelay = 60000L, initialDelay = 60000L)
    @Transactional
    public void disableAfterScheduledEnd() {
        PlatformMaintenanceSettings settings = repository.findById(1L).orElse(null);
        if (settings == null || !settings.isEnabled() || settings.getEstimatedCompletionAt() == null
                || settings.getEstimatedCompletionAt().isAfter(LocalDateTime.now())) return;
        settings.setEnabled(false);
        settings.setUpdatedBy("maintenance-scheduler");
        repository.save(settings);
        activityLogService.log("PLATFORM_MAINTENANCE_COMPLETED", "Scheduled platform maintenance completed automatically",
                "success", "System", null, null, null, "Maintenance scheduler");
    }
}
