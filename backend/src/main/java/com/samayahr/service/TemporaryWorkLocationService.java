package com.samayahr.service;

import java.time.LocalDate;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.samayahr.dto.request.TemporaryWorkLocationRequest;
import com.samayahr.entity.EmployeeTemporaryWorkLocation;
import com.samayahr.entity.User;
import com.samayahr.repository.EmployeeTemporaryWorkLocationRepository;
import com.samayahr.repository.UserRepository;

@Service
public class TemporaryWorkLocationService {
    private final UserService userService;
    private final UserRepository userRepository;
    private final EmployeeTemporaryWorkLocationRepository temporaryLocationRepository;

    public TemporaryWorkLocationService(UserService userService, UserRepository userRepository,
            EmployeeTemporaryWorkLocationRepository temporaryLocationRepository) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.temporaryLocationRepository = temporaryLocationRepository;
    }

    @Transactional(readOnly = true)
    public List<EmployeeTemporaryWorkLocation> list(Long employeeId) {
        User actor = requireManager();
        requireEmployee(employeeId, actor);
        return temporaryLocationRepository.findByTenantCodeAndCompanyIdAndEmployeeIdOrderByEffectiveFromDesc(
                actor.getTenantCode(), actor.getCompanyId(), employeeId);
    }

    @Transactional
    public EmployeeTemporaryWorkLocation save(Long employeeId, Long locationId,
            TemporaryWorkLocationRequest request) {
        User actor = requireManager();
        requireEmployee(employeeId, actor);
        if (request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new IllegalArgumentException("Temporary location end date must be on or after its start date.");
        if (temporaryLocationRepository.existsOverlap(actor.getTenantCode(), actor.getCompanyId(), employeeId,
                request.effectiveFrom(), request.effectiveTo(), locationId))
            throw new IllegalArgumentException("This employee already has a temporary location during those dates.");

        EmployeeTemporaryWorkLocation location = locationId == null ? new EmployeeTemporaryWorkLocation()
                : temporaryLocationRepository.findByIdAndTenantCodeAndCompanyIdAndEmployeeId(
                        locationId, actor.getTenantCode(), actor.getCompanyId(), employeeId)
                        .orElseThrow(() -> new IllegalArgumentException("Temporary location not found for this employee."));
        location.setTenantCode(actor.getTenantCode());
        location.setCompanyId(actor.getCompanyId());
        location.setEmployeeId(employeeId);
        location.setLocationName(request.locationName().trim());
        location.setAddress(request.address().trim());
        location.setLatitude(request.latitude());
        location.setLongitude(request.longitude());
        location.setRadiusMeters(request.radiusMeters());
        location.setEffectiveFrom(request.effectiveFrom());
        location.setEffectiveTo(request.effectiveTo());
        location.setReason(request.reason().trim());
        if (locationId == null) location.setCreatedBy(actor.getId());
        return temporaryLocationRepository.save(location);
    }

    @Transactional(readOnly = true)
    public EmployeeTemporaryWorkLocation effectiveForDate(Long employeeId, LocalDate date) {
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee account was not found."));
        return temporaryLocationRepository
                .findFirstByTenantCodeAndCompanyIdAndEmployeeIdAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
                        employee.getTenantCode(), employee.getCompanyId(), employeeId, date, date)
                .orElse(null);
    }

    private User requireManager() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.ADMIN)
            throw new AccessDeniedException("Company HR administration access is required.");
        if (actor.getRole() == User.Role.ADMIN && !actor.isCanManageWorkArrangements())
            throw new AccessDeniedException("Your Super Admin has not granted work arrangement permissions.");
        if (actor.getTenantCode() == null || actor.getTenantCode().isBlank() || actor.getCompanyId() == null)
            throw new AccessDeniedException("Company tenant context is missing.");
        return actor;
    }

    private void requireEmployee(Long employeeId, User actor) {
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee account was not found."));
        if (employee.getRole() != User.Role.EMPLOYEE
                || !actor.getTenantCode().equals(employee.getTenantCode())
                || !actor.getCompanyId().equals(employee.getCompanyId()))
            throw new AccessDeniedException("The employee is outside your company.");
    }
}
