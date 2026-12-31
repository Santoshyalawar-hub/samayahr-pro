package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.samayahr.entity.PlatformMaintenanceSettings;
import com.samayahr.repository.PlatformMaintenanceSettingsRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlatformMaintenanceServiceTest {
    @Test
    void publishesMaintenanceSettingsPersistently() {
        PlatformMaintenanceSettingsRepository repository = mock(PlatformMaintenanceSettingsRepository.class);
        ActivityLogService activityLogService = mock(ActivityLogService.class);
        when(repository.findById(1L)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PlatformMaintenanceService service = new PlatformMaintenanceService(repository, activityLogService);
        var saved = service.update(true, "Scheduled maintenance", LocalDateTime.now().plusHours(2), "global-admin");
        assertTrue(saved.isEnabled());
        verify(repository).save(any(PlatformMaintenanceSettings.class));
    }
}
