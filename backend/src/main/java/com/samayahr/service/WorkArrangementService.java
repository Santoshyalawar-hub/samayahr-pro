package com.samayahr.service;

import java.time.LocalDate;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.samayahr.dto.request.WorkArrangementRequests;
import com.samayahr.entity.CompanyShift;
import com.samayahr.entity.CompanyHoliday;
import com.samayahr.entity.EmployeeWorkAssignment;
import com.samayahr.entity.OfficeLocation;
import com.samayahr.entity.TenantWorkPolicy;
import com.samayahr.entity.WorkArrangementChangeRequest;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyShiftRepository;
import com.samayahr.repository.CompanyHolidayRepository;
import com.samayahr.repository.EmployeeWorkAssignmentRepository;
import com.samayahr.repository.OfficeLocationRepository;
import com.samayahr.repository.TenantWorkPolicyRepository;
import com.samayahr.repository.WorkArrangementChangeRequestRepository;
import com.samayahr.repository.UserRepository;

@Service
public class WorkArrangementService {
    private final UserService userService;
    private final UserRepository userRepository;
    private final TenantWorkPolicyRepository policyRepository;
    private final OfficeLocationRepository officeRepository;
    private final CompanyShiftRepository shiftRepository;
    private final EmployeeWorkAssignmentRepository assignmentRepository;
    private final WorkArrangementChangeRequestRepository changeRequestRepository;
    private final CompanyHolidayRepository holidayRepository;

    public WorkArrangementService(UserService userService, UserRepository userRepository,
            TenantWorkPolicyRepository policyRepository, OfficeLocationRepository officeRepository,
            CompanyShiftRepository shiftRepository, EmployeeWorkAssignmentRepository assignmentRepository,
            WorkArrangementChangeRequestRepository changeRequestRepository, CompanyHolidayRepository holidayRepository) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.policyRepository = policyRepository;
        this.officeRepository = officeRepository;
        this.shiftRepository = shiftRepository;
        this.assignmentRepository = assignmentRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.holidayRepository = holidayRepository;
    }

    @Transactional(readOnly = true)
    public List<CompanyHoliday> holidays() {
        User actor = requireCompanyMember();
        return holidayRepository.findByTenantCodeAndCompanyIdOrderByHolidayDateAsc(actor.getTenantCode(), actor.getCompanyId());
    }

    @Transactional
    public CompanyHoliday saveHoliday(Long id, WorkArrangementRequests.Holiday request) {
        User actor = requireTenantManager();
        CompanyHoliday holiday = id == null ? new CompanyHoliday() : holidayRepository
                .findByIdAndTenantCodeAndCompanyId(id, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Holiday not found in your company"));
        holiday.setTenantCode(actor.getTenantCode()); holiday.setCompanyId(actor.getCompanyId());
        holiday.setHolidayDate(request.holidayDate()); holiday.setHolidayName(request.name().trim());
        holiday.setRepeatsAnnually(Boolean.TRUE.equals(request.repeatsAnnually()));
        holiday.setActive(request.active() == null || request.active()); holiday.setCreatedBy(actor.getId());
        return holidayRepository.save(holiday);
    }

    @Transactional(readOnly = true)
    public TenantWorkPolicy getPolicy() {
        User actor = requireCompanyMember();
        return policyRepository.findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId())
                .orElseGet(() -> {
                    TenantWorkPolicy policy = new TenantWorkPolicy();
                    policy.setTenantCode(actor.getTenantCode());
                    policy.setCompanyId(actor.getCompanyId());
                    return policy;
                });
    }

    @Transactional
    public TenantWorkPolicy savePolicy(WorkArrangementRequests.Policy request) {
        User actor = requireTenantManager();
        if (!request.wfoEnabled() && !request.wfhEnabled() && !request.hybridEnabled()
                && !request.rotationalEnabled() && !request.flexibleEnabled()) {
            throw new IllegalArgumentException("At least one work mode must be enabled");
        }
        TenantWorkPolicy policy = policyRepository
                .findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId())
                .orElseGet(TenantWorkPolicy::new);
        policy.setTenantCode(actor.getTenantCode());
        policy.setCompanyId(actor.getCompanyId());
        policy.setWfoEnabled(request.wfoEnabled());
        policy.setWfhEnabled(request.wfhEnabled());
        policy.setHybridEnabled(request.hybridEnabled());
        policy.setRotationalEnabled(request.rotationalEnabled());
        policy.setFlexibleEnabled(request.flexibleEnabled());
        policy.setDefaultGeofenceRadiusMeters(request.defaultGeofenceRadiusMeters());
        policy.setTimeZone(request.timeZone());
        policy.setVerifyCheckOutLocation(request.verifyCheckOutLocation());
        policy.setContinuousLocationEnabled(request.continuousLocationEnabled());
        policy.setLocationRetentionDays(request.locationRetentionDays() == null ? 30 : request.locationRetentionDays());
        policy.setLocationUpdateIntervalSeconds(request.locationUpdateIntervalSeconds() == null ? 30 : request.locationUpdateIntervalSeconds());
        return policyRepository.save(policy);
    }

    @Transactional(readOnly = true)
    public List<OfficeLocation> offices() {
        User actor = requireCompanyMember();
        List<OfficeLocation> items = officeRepository.findByTenantCodeAndCompanyIdOrderByOfficeNameAsc(actor.getTenantCode(), actor.getCompanyId());
        return actor.getRole() == User.Role.EMPLOYEE ? items.stream().filter(OfficeLocation::isActive).toList() : items;
    }

    @Transactional
    public OfficeLocation saveOffice(Long id, WorkArrangementRequests.Office request) {
        User actor = requireTenantManager();
        OfficeLocation office = id == null ? new OfficeLocation() : officeRepository
                .findByIdAndTenantCodeAndCompanyId(id, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Office not found in your company"));
        office.setTenantCode(actor.getTenantCode());
        office.setCompanyId(actor.getCompanyId());
        office.setOfficeName(request.officeName().trim());
        office.setAddress(request.address().trim());
        office.setLatitude(request.latitude());
        office.setLongitude(request.longitude());
        office.setGeofenceRadiusMeters(request.geofenceRadiusMeters() == null ? 100 : request.geofenceRadiusMeters());
        office.setGeofenceRadiusOverride(Boolean.TRUE.equals(request.geofenceRadiusOverride()));
        office.setActive(request.active() == null || request.active());
        return officeRepository.save(office);
    }

    @Transactional(readOnly = true)
    public List<CompanyShift> shifts() {
        User actor = requireCompanyMember();
        List<CompanyShift> items = shiftRepository.findByTenantCodeAndCompanyIdOrderByShiftNameAsc(actor.getTenantCode(), actor.getCompanyId());
        return actor.getRole() == User.Role.EMPLOYEE ? items.stream().filter(CompanyShift::isActive).toList() : items;
    }

    @Transactional
    public CompanyShift saveShift(Long id, WorkArrangementRequests.Shift request) {
        User actor = requireTenantManager();
        CompanyShift shift = id == null ? new CompanyShift() : shiftRepository
                .findByIdAndTenantCodeAndCompanyId(id, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Shift not found in your company"));
        String code = request.shiftCode().trim();
        if ((id == null && shiftRepository.existsByTenantCodeAndShiftCodeIgnoreCase(actor.getTenantCode(), code))
                || (id != null && shiftRepository.existsByTenantCodeAndShiftCodeIgnoreCaseAndIdNot(actor.getTenantCode(), code, id)))
            throw new IllegalArgumentException("Shift code already exists in this company");
        if (request.effectiveFrom() != null && request.effectiveTo() != null
                && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new IllegalArgumentException("Shift effective end date must not precede its start date");
        shift.setTenantCode(actor.getTenantCode());
        shift.setCompanyId(actor.getCompanyId());
        shift.setShiftName(request.shiftName().trim());
        shift.setShiftCode(code);
        shift.setStartTime(request.startTime());
        shift.setEndTime(request.endTime());
        shift.setBreakDurationMinutes(request.breakDurationMinutes() == null ? 0 : request.breakDurationMinutes());
        shift.setGracePeriodMinutes(request.gracePeriodMinutes() == null ? 0 : request.gracePeriodMinutes());
        shift.setWeeklyOffDays(request.weeklyOffDays());
        shift.setApplicableWorkModes(request.applicableWorkModes());
        shift.setEffectiveFrom(request.effectiveFrom());
        shift.setEffectiveTo(request.effectiveTo());
        shift.setActive(request.active() == null || request.active());
        return shiftRepository.save(shift);
    }

    @Transactional(readOnly = true)
    public List<EmployeeWorkAssignment> assignments(Long employeeId) {
        User actor = requireTenantManager();
        requireEmployeeInCompany(employeeId, actor);
        return assignmentRepository.findByEmployeeIdAndTenantCodeAndCompanyIdOrderByEffectiveFromDesc(
                employeeId, actor.getTenantCode(), actor.getCompanyId());
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> myEffectiveAssignment() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.EMPLOYEE)
            throw new AccessDeniedException("Employee access is required");
        EmployeeWorkAssignment assignment = assignmentRepository.findEffective(actor.getId(), actor.getTenantCode(),
                actor.getCompanyId(), LocalDate.now()).stream().findFirst().orElse(null);
        if (assignment == null) return java.util.Map.of("assigned", false);
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("assigned", true);
        result.put("workMode", assignment.getWorkMode());
        result.put("effectiveWorkMode", resolveDailyMode(assignment, LocalDate.now()));
        result.put("effectiveFrom", assignment.getEffectiveFrom());
        result.put("effectiveTo", assignment.getEffectiveTo());
        result.put("schedule", assignment.getScheduleJson());
        policyRepository.findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId()).ifPresent(policy -> {
            result.put("verifyCheckOutLocation", policy.isVerifyCheckOutLocation());
            result.put("continuousLocationEnabled", policy.isContinuousLocationEnabled()
                    && "WFO".equals(resolveDailyMode(assignment, LocalDate.now())));
            result.put("locationUpdateIntervalSeconds", policy.getLocationUpdateIntervalSeconds());
        });
        if (assignment.getShiftId() != null) shiftRepository
                .findByIdAndTenantCodeAndCompanyId(assignment.getShiftId(), actor.getTenantCode(), actor.getCompanyId())
                .ifPresent(shift -> result.put("shiftName", shift.getShiftName()));
        if (assignment.getPrimaryOfficeId() != null) officeRepository
                .findByIdAndTenantCodeAndCompanyId(assignment.getPrimaryOfficeId(), actor.getTenantCode(), actor.getCompanyId())
                .ifPresent(office -> result.put("officeName", office.getOfficeName()));
        return result;
    }

    @Transactional(readOnly = true)
    public List<java.util.Map<String, Object>> adminPermissions() {
        User actor = requireSuperAdmin();
        return userRepository.findAdminsByTenantCompany(actor.getTenantCode(), actor.getCompanyId()).stream()
                .map(admin -> java.util.Map.<String, Object>of("id", admin.getId(),
                        "name", admin.getFullName() == null ? admin.getEmail() : admin.getFullName(),
                        "email", admin.getEmail(), "canManageWorkArrangements", admin.isCanManageWorkArrangements()))
                .toList();
    }

    @Transactional
    public java.util.Map<String, Object> setAdminPermission(Long adminId, boolean allowed) {
        User actor = requireSuperAdmin();
        User admin = userRepository.findByIdAndDeletedAtIsNull(adminId)
                .filter(user -> user.getRole() == User.Role.ADMIN
                        && actor.getTenantCode().equals(user.getTenantCode())
                        && actor.getCompanyId().equals(user.getCompanyId()))
                .orElseThrow(() -> new AccessDeniedException("Admin is outside your company"));
        admin.setCanManageWorkArrangements(allowed);
        userRepository.save(admin);
        return java.util.Map.of("id", admin.getId(), "canManageWorkArrangements", allowed);
    }

    @Transactional
    public WorkArrangementChangeRequest submitChangeRequest(WorkArrangementRequests.ChangeRequest request) {
        User employee = userService.getCurrentUser();
        if (employee.getRole() != User.Role.EMPLOYEE)
            throw new AccessDeniedException("Employee access is required");
        if (employee.getTenantCode() == null || employee.getCompanyId() == null)
            throw new AccessDeniedException("Company tenant context is missing");
        String mode = request.workMode().trim().toUpperCase(java.util.Locale.ROOT);
        String requestType = request.requestType().trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("WORK_MODE_CHANGE", "SHIFT_CHANGE", "OFFICE_CHANGE", "TEMPORARY_ARRANGEMENT").contains(requestType))
            throw new IllegalArgumentException("Unsupported work arrangement request type");
        TenantWorkPolicy policy = policyRepository.findByTenantCodeAndCompanyId(employee.getTenantCode(), employee.getCompanyId())
                .orElseThrow(() -> new IllegalStateException("Company work policy is not configured"));
        if (!isEnabled(policy, mode)) throw new IllegalArgumentException("Requested work mode is not enabled by the company");
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new IllegalArgumentException("Requested end date must not precede start date");
        if (request.effectiveFrom().isBefore(LocalDate.now()))
            throw new IllegalArgumentException("Work arrangement requests cannot change historical dates");
        if (!"FLEXIBLE".equals(mode) && request.shiftId() == null)
            throw new IllegalArgumentException("A shift is required for this work mode");
        if (("WFO".equals(mode) || "HYBRID".equals(mode)) && request.primaryOfficeId() == null)
            throw new IllegalArgumentException("An office is required for this work mode");
        if ("HYBRID".equals(mode) || "ROTATIONAL".equals(mode) || "FLEXIBLE".equals(mode))
            validateSchedule(mode, request.scheduleJson());
        if (request.shiftId() != null) shiftRepository
                .findByIdAndTenantCodeAndCompanyId(request.shiftId(), employee.getTenantCode(), employee.getCompanyId())
                .filter(CompanyShift::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Active shift not found in your company"));
        if (request.primaryOfficeId() != null) officeRepository
                .findByIdAndTenantCodeAndCompanyId(request.primaryOfficeId(), employee.getTenantCode(), employee.getCompanyId())
                .filter(OfficeLocation::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Active office not found in your company"));
        WorkArrangementChangeRequest saved = new WorkArrangementChangeRequest();
        assignmentRepository.findEffective(employee.getId(), employee.getTenantCode(), employee.getCompanyId(), LocalDate.now())
                .stream().findFirst().ifPresent(current -> {
                    saved.setCurrentWorkMode(current.getWorkMode());
                    saved.setCurrentShiftId(current.getShiftId());
                    saved.setCurrentOfficeId(current.getPrimaryOfficeId());
                });
        saved.setTenantCode(employee.getTenantCode()); saved.setCompanyId(employee.getCompanyId());
        saved.setEmployeeId(employee.getId()); saved.setRequestType(requestType);
        saved.setProposedWorkMode(mode); saved.setProposedShiftId(request.shiftId());
        saved.setProposedOfficeId(request.primaryOfficeId()); saved.setEffectiveFrom(request.effectiveFrom());
        saved.setEffectiveTo(request.effectiveTo()); saved.setScheduleJson(request.scheduleJson());
        saved.setReason(request.reason().trim()); saved.setStatus("PENDING");
        return changeRequestRepository.save(saved);
    }

    @Transactional(readOnly = true)
    public List<WorkArrangementChangeRequest> myChangeRequests() {
        User employee = userService.getCurrentUser();
        if (employee.getRole() != User.Role.EMPLOYEE) throw new AccessDeniedException("Employee access is required");
        return changeRequestRepository.findByEmployeeIdAndTenantCodeAndCompanyIdOrderByRequestedAtDesc(
                employee.getId(), employee.getTenantCode(), employee.getCompanyId());
    }

    @Transactional(readOnly = true)
    public List<WorkArrangementChangeRequest> pendingChangeRequests() {
        User actor = requireTenantManager();
        return changeRequestRepository.findByTenantCodeAndCompanyIdAndStatusOrderByRequestedAtAsc(
                actor.getTenantCode(), actor.getCompanyId(), "PENDING");
    }

    @Transactional
    public WorkArrangementChangeRequest decideChangeRequest(Long requestId, WorkArrangementRequests.Decision decision) {
        User actor = requireTenantManager();
        WorkArrangementChangeRequest request = changeRequestRepository
                .findByIdAndTenantCodeAndCompanyId(requestId, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new AccessDeniedException("Request is outside your company"));
        if (!"PENDING".equals(request.getStatus())) throw new IllegalStateException("Request has already been decided");
        if (!Boolean.TRUE.equals(decision.approved()) && (decision.reason() == null || decision.reason().isBlank()))
            throw new IllegalArgumentException("A rejection reason is required");
        if (Boolean.TRUE.equals(decision.approved())) {
            assign(new WorkArrangementRequests.Assignment(request.getEmployeeId(), request.getProposedWorkMode(),
                    request.getProposedShiftId(), request.getProposedOfficeId(), request.getEffectiveFrom(),
                    request.getEffectiveTo(), request.getScheduleJson()));
            request.setStatus("APPROVED");
        } else {
            request.setStatus("REJECTED");
        }
        request.setDecidedBy(actor.getId());
        request.setDecidedAt(java.time.LocalDateTime.now());
        request.setDecisionReason(decision.reason() == null ? null : decision.reason().trim());
        return changeRequestRepository.save(request);
    }

    private String resolveDailyMode(EmployeeWorkAssignment assignment, LocalDate date) {
        String mode = assignment.getWorkMode();
        if (!"HYBRID".equals(mode) && !"ROTATIONAL".equals(mode)) return mode;
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(assignment.getScheduleJson());
            String dailyMode = schedule.path(date.getDayOfWeek().name()).asText("");
            return dailyMode.isBlank() ? mode : dailyMode.toUpperCase(java.util.Locale.ROOT);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            return mode;
        }
    }

    @Transactional
    public EmployeeWorkAssignment assign(WorkArrangementRequests.Assignment request) {
        User actor = requireTenantManager();
        User employee = requireEmployeeInCompany(request.employeeId(), actor);
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new IllegalArgumentException("Assignment end date must not precede its start date");
        String mode = request.workMode().trim().toUpperCase();
        TenantWorkPolicy policy = policyRepository
                .findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalStateException("Configure company work policy before assigning employees"));
        if (!isEnabled(policy, mode)) throw new IllegalArgumentException("Work mode is not enabled for this company");
        if (!"FLEXIBLE".equals(mode) && request.shiftId() == null)
            throw new IllegalArgumentException("A shift is required for this work mode");
        if (("WFO".equals(mode) || "HYBRID".equals(mode)) && request.primaryOfficeId() == null)
            throw new IllegalArgumentException("An office is required for this work mode");
        if ("HYBRID".equals(mode) || "ROTATIONAL".equals(mode) || "FLEXIBLE".equals(mode))
            validateSchedule(mode, request.scheduleJson());
        if (request.primaryOfficeId() != null) officeRepository
                .findByIdAndTenantCodeAndCompanyId(request.primaryOfficeId(), actor.getTenantCode(), actor.getCompanyId())
                .filter(OfficeLocation::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Active office not found in your company"));
        if (request.shiftId() != null) shiftRepository
                .findByIdAndTenantCodeAndCompanyId(request.shiftId(), actor.getTenantCode(), actor.getCompanyId())
                .filter(CompanyShift::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Active shift not found in your company"));

        EmployeeWorkAssignment current = assignmentRepository
                .findFirstByEmployeeIdAndTenantCodeAndCompanyIdAndEffectiveToIsNullOrderByEffectiveFromDesc(
                        employee.getId(), actor.getTenantCode(), actor.getCompanyId()).orElse(null);
        if (assignmentRepository.existsOverlapping(employee.getId(), actor.getTenantCode(), actor.getCompanyId(),
                request.effectiveFrom(), request.effectiveTo(), current == null ? null : current.getId()))
            throw new IllegalArgumentException("Assignment dates overlap an existing assignment");
        if (current != null) {
            if (!current.getEffectiveFrom().isBefore(request.effectiveFrom()))
                throw new IllegalArgumentException("New assignment must start after the current assignment");
                    current.setEffectiveTo(request.effectiveFrom().minusDays(1));
                    assignmentRepository.save(current);
        }
        EmployeeWorkAssignment assignment = new EmployeeWorkAssignment();
        assignment.setTenantCode(actor.getTenantCode());
        assignment.setCompanyId(actor.getCompanyId());
        assignment.setEmployeeId(employee.getId());
        assignment.setWorkMode(mode);
        assignment.setShiftId(request.shiftId());
        assignment.setPrimaryOfficeId(request.primaryOfficeId());
        assignment.setEffectiveFrom(request.effectiveFrom());
        assignment.setEffectiveTo(request.effectiveTo());
        assignment.setScheduleJson(request.scheduleJson());
        assignment.setCreatedBy(actor.getId());
        return assignmentRepository.save(assignment);
    }

    private User requireTenantManager() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.ADMIN)
            throw new AccessDeniedException("Company HR administration access is required");
        if (actor.getRole() == User.Role.ADMIN && !actor.isCanManageWorkArrangements())
            throw new AccessDeniedException("Your Super Admin has not granted work arrangement permissions");
        if (actor.getTenantCode() == null || actor.getTenantCode().isBlank() || actor.getCompanyId() == null)
            throw new AccessDeniedException("Company tenant context is missing");
        return actor;
    }

    private User requireCompanyMember() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.EMPLOYEE)
            throw new AccessDeniedException("Company access is required");
        if (actor.getTenantCode() == null || actor.getTenantCode().isBlank() || actor.getCompanyId() == null)
            throw new AccessDeniedException("Company tenant context is missing");
        return actor;
    }

    private User requireSuperAdmin() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN)
            throw new AccessDeniedException("Super Admin access is required");
        if (actor.getTenantCode() == null || actor.getCompanyId() == null)
            throw new AccessDeniedException("Company tenant context is missing");
        return actor;
    }

    private User requireEmployeeInCompany(Long employeeId, User actor) {
        return userRepository.findByIdAndDeletedAtIsNull(employeeId)
                .filter(user -> user.getRole() == User.Role.EMPLOYEE
                        && actor.getTenantCode().equals(user.getTenantCode())
                        && actor.getCompanyId().equals(user.getCompanyId()))
                .orElseThrow(() -> new AccessDeniedException("Employee is outside your company"));
    }

    private boolean isEnabled(TenantWorkPolicy policy, String mode) {
        return switch (mode) {
            case "WFO" -> policy.isWfoEnabled();
            case "WFH" -> policy.isWfhEnabled();
            case "HYBRID" -> policy.isHybridEnabled();
            case "ROTATIONAL" -> policy.isRotationalEnabled();
            case "FLEXIBLE" -> policy.isFlexibleEnabled();
            default -> false;
        };
    }

    private void validateSchedule(String mode, String scheduleJson) {
        if (scheduleJson == null || scheduleJson.isBlank())
            throw new IllegalArgumentException("A schedule is required for this work mode");
        final com.fasterxml.jackson.databind.JsonNode schedule;
        try {
            schedule = new com.fasterxml.jackson.databind.ObjectMapper().readTree(scheduleJson);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalArgumentException("Schedule must be valid JSON");
        }
        if (schedule == null || !schedule.isObject())
            throw new IllegalArgumentException("Schedule must be a JSON object");
        if ("HYBRID".equals(mode) || "ROTATIONAL".equals(mode)) {
            for (java.time.DayOfWeek day : java.time.DayOfWeek.values()) {
                String dayMode = schedule.path(day.name()).asText("").toUpperCase(java.util.Locale.ROOT);
                if (!java.util.Set.of("WFO", "WFH", "OFF").contains(dayMode))
                    throw new IllegalArgumentException("Provide WFO, WFH, or OFF for each weekday in the schedule");
            }
        }
        if ("FLEXIBLE".equals(mode)
                && (schedule.path("checkInStart").asText("").isBlank()
                    || schedule.path("checkInEnd").asText("").isBlank()
                    || schedule.path("coreStart").asText("").isBlank()
                    || schedule.path("coreEnd").asText("").isBlank()
                    || schedule.path("dailyWorkHours").asInt(0) < 4
                    || schedule.path("dailyWorkHours").asInt(0) > 16))
            throw new IllegalArgumentException("Flexible schedule requires check-in window, core hours, and dailyWorkHours between 4 and 16");
        if ("FLEXIBLE".equals(mode)) {
            try {
                java.time.LocalTime.parse(schedule.path("checkInStart").asText());
                java.time.LocalTime.parse(schedule.path("checkInEnd").asText());
                java.time.LocalTime.parse(schedule.path("coreStart").asText());
                java.time.LocalTime.parse(schedule.path("coreEnd").asText());
            } catch (java.time.format.DateTimeParseException ex) {
                throw new IllegalArgumentException("Flexible schedule times must use HH:mm format");
            }
        }
    }
}
