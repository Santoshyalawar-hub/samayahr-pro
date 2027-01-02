package com.samayahr.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.samayahr.dto.request.WorkArrangementRequests;
import com.samayahr.entity.CompanyShift;
import com.samayahr.entity.Company;
import com.samayahr.entity.CompanyHoliday;
import com.samayahr.entity.EmployeeWorkAssignment;
import com.samayahr.entity.OfficeLocation;
import com.samayahr.entity.TenantWorkPolicy;
import com.samayahr.entity.WorkArrangementChangeRequest;
import com.samayahr.entity.User;
import com.samayahr.dto.response.WorkArrangementEmployeePage;
import com.samayahr.repository.CompanyShiftRepository;
import com.samayahr.repository.CompanyRepository;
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
    private final CompanyRepository companyRepository;

    public WorkArrangementService(UserService userService, UserRepository userRepository,
            TenantWorkPolicyRepository policyRepository, OfficeLocationRepository officeRepository,
            CompanyShiftRepository shiftRepository, EmployeeWorkAssignmentRepository assignmentRepository,
            WorkArrangementChangeRequestRepository changeRequestRepository, CompanyHolidayRepository holidayRepository,
            CompanyRepository companyRepository) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.policyRepository = policyRepository;
        this.officeRepository = officeRepository;
        this.shiftRepository = shiftRepository;
        this.assignmentRepository = assignmentRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.holidayRepository = holidayRepository;
        this.companyRepository = companyRepository;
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

    @Transactional
    public void deleteHoliday(Long id) {
        User actor = requireTenantManager();
        CompanyHoliday holiday = holidayRepository.findByIdAndTenantCodeAndCompanyId(
                id, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Holiday not found in your company"));
        holiday.setActive(false);
        holidayRepository.save(holiday);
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
        if (request.geofenceEnabled() != null) {
            policy.setGeofenceEnabled(request.geofenceEnabled());
        }
        policy.setDefaultGeofenceRadiusMeters(request.defaultGeofenceRadiusMeters());
        policy.setTimeZone(request.timeZone());
        policy.setVerifyCheckOutLocation(request.verifyCheckOutLocation());
        policy.setContinuousLocationEnabled(false);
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

    @Transactional(readOnly = true)
    public WorkArrangementEmployeePage employeeAssignmentPage(String query, String modeFilter, int requestedPage) {
        User actor = requireTenantManager();
        final int pageSize = 500;
        int page = Math.max(1, requestedPage);
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String filter = modeFilter == null || modeFilter.isBlank() ? "ALL" : modeFilter.trim().toUpperCase(Locale.ROOT);
        Set<String> allowed = Set.of("ALL", "NOT_ASSIGNED", "WFO", "WFH", "HYBRID", "ROTATIONAL", "FLEXIBLE");
        if (!allowed.contains(filter)) throw new IllegalArgumentException("Unknown work mode filter");

        LocalDate today = LocalDate.now();
        Map<String, Long> counts = new HashMap<>();
        for (String countMode : List.of("ALL", "NOT_ASSIGNED", "WFO", "WFH", "HYBRID", "ROTATIONAL", "FLEXIBLE"))
            counts.put(countMode, userRepository.countWorkArrangementEmployees(
                    actor.getTenantCode(), actor.getCompanyId(), needle, countMode, today));
        long total = counts.getOrDefault(filter, 0L);
        int totalPages = Math.max(1, (int) Math.ceil(total / (double) pageSize));
        page = Math.min(page, totalPages);
        org.springframework.data.domain.Page<User> employeePage = userRepository.findWorkArrangementEmployees(
                actor.getTenantCode(), actor.getCompanyId(), needle, filter, today,
                PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.ASC, "fullName")));
        List<User> companyEmployees = employeePage.getContent();
        Map<Long, EmployeeWorkAssignment> effectiveByEmployee = new HashMap<>();
        List<Long> pageEmployeeIds = companyEmployees.stream().map(User::getId).toList();
        if (!pageEmployeeIds.isEmpty()) assignmentRepository.findEffectiveForEmployees(
                actor.getTenantCode(), actor.getCompanyId(), pageEmployeeIds, today)
                .forEach(assignment -> effectiveByEmployee.putIfAbsent(assignment.getEmployeeId(), assignment));
        Map<Long, CompanyShift> shiftsById = shiftRepository
                .findByTenantCodeAndCompanyIdOrderByShiftNameAsc(actor.getTenantCode(), actor.getCompanyId())
                .stream().collect(Collectors.toMap(CompanyShift::getId, shift -> shift, (first, ignored) -> first));
        Map<Long, OfficeLocation> officesById = officeRepository
                .findByTenantCodeAndCompanyIdOrderByOfficeNameAsc(actor.getTenantCode(), actor.getCompanyId())
                .stream().collect(Collectors.toMap(OfficeLocation::getId, office -> office, (first, ignored) -> first));

        List<WorkArrangementEmployeePage.EmployeeRow> rows = companyEmployees.stream().map(employee -> {
                    EmployeeWorkAssignment assignment = effectiveByEmployee.get(employee.getId());
                    CompanyShift shift = assignment == null ? null : shiftsById.get(assignment.getShiftId());
                    OfficeLocation office = assignment == null ? null : officesById.get(assignment.getPrimaryOfficeId());
                    return new WorkArrangementEmployeePage.EmployeeRow(employee.getId(), employee.getFullName(),
                            employee.getEmployeeId(), employee.getDepartment(), assignment == null ? null : assignment.getWorkMode(),
                            assignment == null ? null : assignment.getShiftId(), shift == null ? null : shift.getShiftName(),
                            assignment == null ? null : assignment.getPrimaryOfficeId(), office == null ? null : office.getOfficeName(),
                            assignment == null ? null : assignment.getEffectiveFrom(), assignment == null ? null : assignment.getEffectiveTo());
                }).toList();
        return new WorkArrangementEmployeePage(new ArrayList<>(rows), page, pageSize,
                total, totalPages, counts);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> departments() {
        User actor = requireTenantManager();
        return userRepository.findDepartmentsByTenantAndCompany(actor.getTenantCode(), actor.getCompanyId()).stream()
                .map(name -> Map.<String, Object>of("name", name, "employeeCount",
                        userRepository.findEmployeeIdsByTenantCompanyAndDepartment(actor.getTenantCode(), actor.getCompanyId(), name).size()))
                .toList();
    }

    @Transactional
    public Map<String, Object> bulkAssign(WorkArrangementRequests.BulkAssignment request) {
        User actor = requireTenantManager();
        Set<Long> employeeIds = new java.util.LinkedHashSet<>();
        if (request.employeeIds() != null) employeeIds.addAll(request.employeeIds());
        if (request.departments() != null) {
            for (String department : request.departments()) {
                if (department == null || department.isBlank()) continue;
                employeeIds.addAll(userRepository.findEmployeeIdsByTenantCompanyAndDepartment(
                        actor.getTenantCode(), actor.getCompanyId(), department.trim()));
            }
        }
        if (employeeIds.isEmpty()) throw new IllegalArgumentException("Select at least one department or employee");
        if (employeeIds.size() > 1000) throw new IllegalArgumentException("Bulk assignments are limited to 1000 employees at a time");
        // Reuse the single-employee validation and versioning path. The surrounding transaction
        // makes the batch atomic: any conflict rolls back the entire batch without partial saves.
        for (Long employeeId : employeeIds) {
            assign(new WorkArrangementRequests.Assignment(employeeId, request.workMode(), request.shiftId(),
                    request.primaryOfficeId(), request.effectiveFrom(), request.effectiveTo(), request.scheduleJson()));
        }
        return Map.of("assignedCount", employeeIds.size(), "employeeIds", employeeIds);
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
        validateOfficeCoordinates(request.latitude(), request.longitude());
        office.setLatitude(request.latitude());
        office.setLongitude(request.longitude());
        office.setGeofenceEnabled(request.latitude() != null && request.longitude() != null
                && (request.geofenceEnabled() == null || request.geofenceEnabled()));
        office.setGeofenceRadiusMeters(request.geofenceRadiusMeters() == null ? 100 : request.geofenceRadiusMeters());
        office.setGeofenceRadiusOverride(Boolean.TRUE.equals(request.geofenceRadiusOverride()));
        office.setActive(request.active() == null || request.active());
        OfficeLocation saved = officeRepository.save(office);
        return saved;
    }

    @Transactional
    public void deleteOffice(Long id) {
        User actor = requireTenantManager();
        OfficeLocation office = officeRepository.findByIdAndTenantCodeAndCompanyId(
                id, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Office not found in your company"));
        if (assignmentRepository.existsByPrimaryOfficeIdAndTenantCodeAndCompanyId(
                id, actor.getTenantCode(), actor.getCompanyId()))
            throw new IllegalStateException("This office is assigned to one or more employees. Reassign them before removing it.");
        office.setActive(false);
        officeRepository.save(office);
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> geofenceForGlobalAdmin(Long companyId) {
        requireGlobalAdmin();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        TenantWorkPolicy policy = policyRepository.findByTenantCodeAndCompanyId(company.getTenantCode(), companyId).orElse(null);
        return java.util.Map.of("enabled", policy != null && policy.isGeofenceEnabled(),
                "defaultRadiusMeters", policy == null || policy.getDefaultGeofenceRadiusMeters() == null
                        ? 100 : policy.getDefaultGeofenceRadiusMeters());
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> workModesForGlobalAdmin(Long companyId) {
        requireGlobalAdmin();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        TenantWorkPolicy policy = policyRepository.findByTenantCodeAndCompanyId(company.getTenantCode(), companyId).orElse(null);
        return java.util.Map.of("wfhEnabled", policy != null && policy.isWfhEnabled(),
                "hybridEnabled", policy != null && policy.isHybridEnabled());
    }

    @Transactional
    public java.util.Map<String, Object> saveWorkModesForGlobalAdmin(Long companyId,
            WorkArrangementRequests.CompanyWorkModes request) {
        requireGlobalAdmin();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        TenantWorkPolicy policy = policyRepository.findByTenantCodeAndCompanyId(company.getTenantCode(), companyId)
                .orElseGet(() -> {
                    TenantWorkPolicy created = new TenantWorkPolicy();
                    created.setTenantCode(company.getTenantCode());
                    created.setCompanyId(companyId);
                    return created;
                });
        policy.setWfhEnabled(Boolean.TRUE.equals(request.wfhEnabled()));
        policy.setHybridEnabled(Boolean.TRUE.equals(request.hybridEnabled()));
        policyRepository.save(policy);
        return java.util.Map.of("wfhEnabled", policy.isWfhEnabled(), "hybridEnabled", policy.isHybridEnabled());
    }

    @Transactional
    public java.util.Map<String, Object> saveGeofenceForGlobalAdmin(Long companyId,
            WorkArrangementRequests.CompanyGeofence request) {
        requireGlobalAdmin();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        TenantWorkPolicy policy = policyRepository.findByTenantCodeAndCompanyId(company.getTenantCode(), companyId)
                .orElseGet(() -> {
                    TenantWorkPolicy created = new TenantWorkPolicy();
                    created.setTenantCode(company.getTenantCode());
                    created.setCompanyId(companyId);
                    return created;
                });
        if (request.enabled() != null) {
            policy.setGeofenceEnabled(request.enabled());
        }
        if (request.defaultRadiusMeters() != null) policy.setDefaultGeofenceRadiusMeters(request.defaultRadiusMeters());
        policyRepository.save(policy);
        return java.util.Map.of("enabled", policy.isGeofenceEnabled(),
                "defaultRadiusMeters", policy.getDefaultGeofenceRadiusMeters());
    }

    public List<OfficeLocation> officesForGlobalAdmin(Long companyId) {
        requireGlobalAdmin();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        return officeRepository.findByTenantCodeAndCompanyIdOrderByOfficeNameAsc(company.getTenantCode(), company.getId());
    }

    private User requireGlobalAdmin() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.GLOBAL_ADMIN)
            throw new AccessDeniedException("Global Admin access is required.");
        return actor;
    }

    private void validateOfficeCoordinates(java.math.BigDecimal latitude, java.math.BigDecimal longitude) {
        if ((latitude == null) != (longitude == null))
            throw new IllegalArgumentException("Enter both office latitude and longitude, or leave both blank.");
    }

    @Transactional
    public OfficeLocation saveOfficeForGlobalAdmin(Long companyId, Long id, WorkArrangementRequests.Office request) {
        requireGlobalAdmin();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        OfficeLocation office = id == null ? new OfficeLocation() : officeRepository
                .findByIdAndTenantCodeAndCompanyId(id, company.getTenantCode(), company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Office not found in this company"));
        office.setTenantCode(company.getTenantCode());
        office.setCompanyId(company.getId());
        office.setOfficeName(request.officeName().trim());
        office.setAddress(request.address().trim());
        validateOfficeCoordinates(request.latitude(), request.longitude());
        office.setLatitude(request.latitude());
        office.setLongitude(request.longitude());
        office.setGeofenceEnabled(request.latitude() != null && request.longitude() != null
                && (request.geofenceEnabled() == null || request.geofenceEnabled()));
        office.setGeofenceRadiusMeters(request.geofenceRadiusMeters() == null ? 100 : request.geofenceRadiusMeters());
        office.setGeofenceRadiusOverride(Boolean.TRUE.equals(request.geofenceRadiusOverride()));
        office.setActive(request.active() == null || request.active());
        OfficeLocation saved = officeRepository.save(office);
        return saved;
    }

    @Transactional
    public void deleteOfficeForGlobalAdmin(Long companyId, Long id) {
        requireGlobalAdmin();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found"));
        OfficeLocation office = officeRepository.findByIdAndTenantCodeAndCompanyId(id, company.getTenantCode(), company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Office not found in this company"));
        if (assignmentRepository.existsByPrimaryOfficeIdAndTenantCodeAndCompanyId(
                id, company.getTenantCode(), company.getId()))
            throw new IllegalStateException("This office is assigned to one or more employees. Reassign them before removing it.");
        office.setActive(false);
        officeRepository.save(office);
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

    @Transactional
    public void deleteShift(Long id) {
        User actor = requireTenantManager();
        CompanyShift shift = shiftRepository.findByIdAndTenantCodeAndCompanyId(
                id, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Shift not found in your company"));
        shift.setActive(false);
        shiftRepository.save(shift);
    }

    @Transactional(readOnly = true)
    public List<EmployeeWorkAssignment> assignments(Long employeeId) {
        User actor = requireTenantManager();
        requireEmployeeInCompany(employeeId, actor);
        return assignmentRepository.findByEmployeeIdAndTenantCodeAndCompanyIdOrderByEffectiveFromDesc(
                employeeId, actor.getTenantCode(), actor.getCompanyId());
    }

    @Transactional(readOnly = true)
    public List<EmployeeWorkAssignment> myAssignments() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.EMPLOYEE)
            throw new AccessDeniedException("Employee access is required");
        return assignmentRepository.findByEmployeeIdAndTenantCodeAndCompanyIdOrderByEffectiveFromDesc(
                actor.getId(), actor.getTenantCode(), actor.getCompanyId());
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> myEffectiveAssignment() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.EMPLOYEE)
            throw new AccessDeniedException("Employee access is required");
        EmployeeWorkAssignment assignment = assignmentRepository.findEffective(actor.getId(), actor.getTenantCode(),
                actor.getCompanyId(), LocalDate.now()).stream().findFirst().orElse(null);
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("assigned", assignment != null);
        boolean geofenceEnabled = policyRepository.findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId())
                .map(TenantWorkPolicy::isGeofenceEnabled).orElse(false);
        result.put("geofenceEnabled", geofenceEnabled);
        result.put("geofenceRequired", false);
        policyRepository.findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId()).ifPresent(policy -> {
            result.put("verifyCheckOutLocation", policy.isVerifyCheckOutLocation());
            result.put("continuousLocationEnabled", false);
            result.put("locationUpdateIntervalSeconds", policy.getLocationUpdateIntervalSeconds());
        });
        if (assignment == null) return result;
        result.put("workMode", assignment.getWorkMode());
        String effectiveWorkMode = resolveDailyMode(assignment, LocalDate.now());
        Long effectiveShiftId = resolveDailyShiftId(assignment, LocalDate.now());
        result.put("shiftId", assignment.getShiftId());
        result.put("effectiveShiftId", effectiveShiftId);
        result.put("effectiveWorkMode", effectiveWorkMode);
        result.put("geofenceRequired", geofenceEnabled && !"WFH".equalsIgnoreCase(effectiveWorkMode)
                && !"OFF".equalsIgnoreCase(effectiveWorkMode));
        result.put("effectiveFrom", assignment.getEffectiveFrom());
        result.put("effectiveTo", assignment.getEffectiveTo());
        result.put("schedule", assignment.getScheduleJson());
        if (effectiveShiftId != null) shiftRepository
                .findByIdAndTenantCodeAndCompanyId(effectiveShiftId, actor.getTenantCode(), actor.getCompanyId())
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
        if (("WFO".equals(mode) || "HYBRID".equals(mode) || "ROTATIONAL".equals(mode)) && request.primaryOfficeId() == null)
            throw new IllegalArgumentException("An office is required for this work mode");
        if ("HYBRID".equals(mode) || "ROTATIONAL".equals(mode) || "FLEXIBLE".equals(mode)) {
            validateSchedule(mode, request.scheduleJson(), employee.getTenantCode(), employee.getCompanyId());
            validateDateOverrideModes(request.scheduleJson(), policy, mode);
            validateDateOverrideBounds(request.scheduleJson(), request.effectiveFrom(), request.effectiveTo());
        }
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
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(assignment.getScheduleJson());
            com.fasterxml.jackson.databind.JsonNode dateOverrides = schedule.path("dateOverrides");
            if (dateOverrides.isArray()) {
                for (com.fasterxml.jackson.databind.JsonNode override : dateOverrides) {
                    LocalDate from = LocalDate.parse(override.path("from").asText());
                    LocalDate to = override.hasNonNull("to") && !override.path("to").asText().isBlank()
                            ? LocalDate.parse(override.path("to").asText()) : from;
                    if (!date.isBefore(from) && !date.isAfter(to))
                        return override.path("workMode").asText(mode).toUpperCase(java.util.Locale.ROOT);
                }
            }
            if (!"HYBRID".equals(mode) && !"ROTATIONAL".equals(mode)) return mode;
            com.fasterxml.jackson.databind.JsonNode rotation = schedule.path("rotation");
            if ("ROTATIONAL".equals(mode) && rotation.isArray() && !rotation.isEmpty()) {
                LocalDate anchor = schedule.hasNonNull("anchorDate")
                        ? LocalDate.parse(schedule.path("anchorDate").asText()) : assignment.getEffectiveFrom();
                long weeks = java.time.temporal.ChronoUnit.WEEKS.between(anchor, date);
                com.fasterxml.jackson.databind.JsonNode entry = rotation.get(weeklyRotationIndex(anchor, date, rotation.size()));
                return entry.isObject() ? entry.path("workMode").asText(entry.path("mode").asText(mode))
                        : entry.asText(mode);
            }
            com.fasterxml.jackson.databind.JsonNode day = schedule.path(date.getDayOfWeek().name());
            String dailyMode = day.isObject() ? day.path("workMode").asText(day.path("mode").asText("")) : day.asText("");
            return dailyMode.isBlank() ? mode : dailyMode.toUpperCase(java.util.Locale.ROOT);
        } catch (Exception ex) {
            return mode;
        }
    }

    private Long resolveDailyShiftId(EmployeeWorkAssignment assignment, LocalDate date) {
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(assignment.getScheduleJson());
            com.fasterxml.jackson.databind.JsonNode dateOverrides = schedule.path("dateOverrides");
            if (dateOverrides.isArray()) {
                for (com.fasterxml.jackson.databind.JsonNode override : dateOverrides) {
                    LocalDate from = LocalDate.parse(override.path("from").asText());
                    LocalDate to = override.hasNonNull("to") && !override.path("to").asText().isBlank()
                            ? LocalDate.parse(override.path("to").asText()) : from;
                    if (!date.isBefore(from) && !date.isAfter(to) && override.hasNonNull("shiftId"))
                        return override.path("shiftId").asLong();
                }
            }
            if ("HYBRID".equals(assignment.getWorkMode())) {
                com.fasterxml.jackson.databind.JsonNode day = schedule.path(date.getDayOfWeek().name());
                if (day.isObject() && day.hasNonNull("shiftId")) return day.path("shiftId").asLong();
                return assignment.getShiftId();
            }
            if (!"ROTATIONAL".equals(assignment.getWorkMode())) return assignment.getShiftId();
            com.fasterxml.jackson.databind.JsonNode rotation = schedule.path("rotation");
            if (!rotation.isArray() || rotation.isEmpty()) return assignment.getShiftId();
            LocalDate anchor = schedule.hasNonNull("anchorDate")
                    ? LocalDate.parse(schedule.path("anchorDate").asText()) : assignment.getEffectiveFrom();
            long weeks = java.time.temporal.ChronoUnit.WEEKS.between(anchor, date);
            com.fasterxml.jackson.databind.JsonNode entry = rotation.get(weeklyRotationIndex(anchor, date, rotation.size()));
            return entry.hasNonNull("shiftId") ? entry.path("shiftId").asLong() : assignment.getShiftId();
        } catch (Exception ex) {
            return assignment.getShiftId();
        }
    }

    static int weeklyRotationIndex(LocalDate anchor, LocalDate date, int cycleLength) {
        if (cycleLength < 1) throw new IllegalArgumentException("Rotation cycle must contain a week.");
        int elapsedWeeks = Math.toIntExact(java.time.temporal.ChronoUnit.WEEKS.between(anchor, date));
        return Math.floorMod(elapsedWeeks, cycleLength);
    }

    @Transactional
    public EmployeeWorkAssignment updateFutureAssignment(Long assignmentId, WorkArrangementRequests.Assignment request) {
        User actor = requireTenantManager();
        EmployeeWorkAssignment assignment = assignmentRepository
                .findByIdAndTenantCodeAndCompanyId(assignmentId, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Work assignment not found in your company"));
        requireEmployeeInCompany(assignment.getEmployeeId(), actor);
        if (!assignment.getEmployeeId().equals(request.employeeId()))
            throw new IllegalArgumentException("Assignment employee cannot be changed");
        if (!assignment.getEffectiveFrom().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("Current and historical arrangements are versioned; only future arrangements can be edited in place");
        if (request.effectiveFrom().isBefore(LocalDate.now()))
            throw new IllegalArgumentException("An assignment cannot be moved into the past");
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new IllegalArgumentException("Assignment end date must not precede its start date");
        String mode = request.workMode().trim().toUpperCase(java.util.Locale.ROOT);
        TenantWorkPolicy policy = policyRepository.findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalStateException("Configure company work policy before assigning employees"));
        if (!isEnabled(policy, mode)) throw new IllegalArgumentException("Work mode is not enabled for this company");
        if (!"FLEXIBLE".equals(mode) && request.shiftId() == null)
            throw new IllegalArgumentException("A shift is required for this work mode");
        if (("WFO".equals(mode) || "HYBRID".equals(mode) || "ROTATIONAL".equals(mode)) && request.primaryOfficeId() == null)
            throw new IllegalArgumentException("An office is required for this work mode");
        if (request.scheduleJson() != null && !request.scheduleJson().isBlank()) {
            validateSchedule(mode, request.scheduleJson(), actor.getTenantCode(), actor.getCompanyId());
            validateDateOverrideModes(request.scheduleJson(), policy, mode);
            validateDateOverrideBounds(request.scheduleJson(), request.effectiveFrom(), request.effectiveTo());
        }
        if (request.primaryOfficeId() != null) officeRepository.findByIdAndTenantCodeAndCompanyId(
                request.primaryOfficeId(), actor.getTenantCode(), actor.getCompanyId()).filter(OfficeLocation::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Active office not found in your company"));
        if (request.shiftId() != null) shiftRepository.findByIdAndTenantCodeAndCompanyId(
                request.shiftId(), actor.getTenantCode(), actor.getCompanyId()).filter(CompanyShift::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Active shift not found in your company"));
        if (assignmentRepository.existsOverlapping(assignment.getEmployeeId(), actor.getTenantCode(), actor.getCompanyId(),
                request.effectiveFrom(), request.effectiveTo(), assignmentId))
            throw new IllegalArgumentException("Assignment dates overlap another assignment");
        assignment.setWorkMode(mode);
        assignment.setShiftId(request.shiftId());
        assignment.setPrimaryOfficeId(request.primaryOfficeId());
        assignment.setEffectiveFrom(request.effectiveFrom());
        assignment.setEffectiveTo(request.effectiveTo());
        assignment.setScheduleJson(request.scheduleJson());
        return assignmentRepository.save(assignment);
    }

    @Transactional
    public EmployeeWorkAssignment endAssignment(Long assignmentId, LocalDate effectiveTo) {
        User actor = requireTenantManager();
        EmployeeWorkAssignment assignment = assignmentRepository
                .findByIdAndTenantCodeAndCompanyId(assignmentId, actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Work assignment not found in your company"));
        requireEmployeeInCompany(assignment.getEmployeeId(), actor);
        if (effectiveTo == null || effectiveTo.isBefore(LocalDate.now()))
            throw new IllegalArgumentException("An arrangement can only be ended today or on a future date");
        if (effectiveTo.isBefore(assignment.getEffectiveFrom()))
            throw new IllegalArgumentException("End date cannot precede the assignment start date");
        if (assignmentRepository.existsOverlapping(assignment.getEmployeeId(), actor.getTenantCode(), actor.getCompanyId(),
                assignment.getEffectiveFrom(), effectiveTo, assignmentId))
            throw new IllegalArgumentException("Another assignment overlaps this end date");
        assignment.setEffectiveTo(effectiveTo);
        return assignmentRepository.save(assignment);
    }

    @Transactional
    public EmployeeWorkAssignment assign(WorkArrangementRequests.Assignment request) {
        User actor = requireTenantManager();
        User employee = requireEmployeeInCompany(request.employeeId(), actor);
        if (request.effectiveFrom().isBefore(LocalDate.now()))
            throw new IllegalArgumentException("An assignment cannot be created for a past date");
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new IllegalArgumentException("Assignment end date must not precede its start date");
        String mode = request.workMode().trim().toUpperCase();
        TenantWorkPolicy policy = policyRepository
                .findByTenantCodeAndCompanyId(actor.getTenantCode(), actor.getCompanyId())
                .orElseThrow(() -> new IllegalStateException("Configure company work policy before assigning employees"));
        if (!isEnabled(policy, mode)) throw new IllegalArgumentException("Work mode is not enabled for this company");
        if (!"FLEXIBLE".equals(mode) && request.shiftId() == null)
            throw new IllegalArgumentException("A shift is required for this work mode");
        if (("WFO".equals(mode) || "HYBRID".equals(mode) || "ROTATIONAL".equals(mode)) && request.primaryOfficeId() == null)
            throw new IllegalArgumentException("An office is required for this work mode");
        if (request.scheduleJson() != null && !request.scheduleJson().isBlank()) {
            validateSchedule(mode, request.scheduleJson(), actor.getTenantCode(), actor.getCompanyId());
            validateDateOverrideModes(request.scheduleJson(), policy, mode);
            validateDateOverrideBounds(request.scheduleJson(), request.effectiveFrom(), request.effectiveTo());
        }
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

    private void validateSchedule(String mode, String scheduleJson, String tenantCode, Long companyId) {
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
        com.fasterxml.jackson.databind.JsonNode dateOverrides = schedule.path("dateOverrides");
        if (!dateOverrides.isMissingNode() && !dateOverrides.isArray())
            throw new IllegalArgumentException("dateOverrides must be an array");
        for (com.fasterxml.jackson.databind.JsonNode override : dateOverrides) {
            if (!override.isObject() || !override.hasNonNull("from"))
                throw new IllegalArgumentException("Each date override needs a start date and work mode");
            LocalDate from;
            LocalDate to;
            try {
                from = LocalDate.parse(override.path("from").asText());
                to = override.hasNonNull("to") && !override.path("to").asText().isBlank()
                        ? LocalDate.parse(override.path("to").asText()) : from;
            } catch (java.time.DateTimeException ex) {
                throw new IllegalArgumentException("Date overrides must use YYYY-MM-DD");
            }
            if (to.isBefore(from)) throw new IllegalArgumentException("Date override end must not precede its start");
            String overrideMode = override.path("workMode").asText("").toUpperCase(java.util.Locale.ROOT);
            if (!java.util.Set.of("WFO", "WFH", "HYBRID", "ROTATIONAL", "FLEXIBLE", "OFF").contains(overrideMode))
                throw new IllegalArgumentException("Date override work mode is not supported");
            if (override.hasNonNull("shiftId")) {
                Long overrideShiftId = override.path("shiftId").asLong();
                shiftRepository.findByIdAndTenantCodeAndCompanyId(overrideShiftId, tenantCode, companyId)
                        .filter(CompanyShift::isActive)
                        .orElseThrow(() -> new IllegalArgumentException("Date override shift must be active and belong to this company"));
            }
        }
        for (int left = 0; left < dateOverrides.size(); left++) {
            com.fasterxml.jackson.databind.JsonNode a = dateOverrides.get(left);
            LocalDate aFrom = LocalDate.parse(a.path("from").asText());
            LocalDate aTo = a.hasNonNull("to") && !a.path("to").asText().isBlank() ? LocalDate.parse(a.path("to").asText()) : aFrom;
            for (int right = left + 1; right < dateOverrides.size(); right++) {
                com.fasterxml.jackson.databind.JsonNode b = dateOverrides.get(right);
                LocalDate bFrom = LocalDate.parse(b.path("from").asText());
                LocalDate bTo = b.hasNonNull("to") && !b.path("to").asText().isBlank() ? LocalDate.parse(b.path("to").asText()) : bFrom;
                if (!aTo.isBefore(bFrom) && !bTo.isBefore(aFrom))
                    throw new IllegalArgumentException("Date overrides cannot overlap");
            }
        }
        com.fasterxml.jackson.databind.JsonNode rotation = schedule.path("rotation");
        if ("ROTATIONAL".equals(mode) && rotation.isArray()) {
            if (rotation.isEmpty()) throw new IllegalArgumentException("Rotation must contain at least one weekly shift.");
            if (schedule.hasNonNull("anchorDate")) {
                try { LocalDate.parse(schedule.path("anchorDate").asText()); }
                catch (java.time.DateTimeException ex) { throw new IllegalArgumentException("Rotation anchorDate must use YYYY-MM-DD."); }
            }
            for (com.fasterxml.jackson.databind.JsonNode entry : rotation) {
                if (!entry.isObject()) throw new IllegalArgumentException("Each rotation week must define workMode and shiftId.");
                String dailyMode = entry.path("workMode").asText(entry.path("mode").asText("")).toUpperCase(java.util.Locale.ROOT);
                if (!java.util.Set.of("WFO", "WFH", "OFF").contains(dailyMode))
                    throw new IllegalArgumentException("Each rotation week needs WFO, WFH, or OFF workMode.");
                if (entry.hasNonNull("shiftId")) {
                    if (!entry.path("shiftId").canConvertToLong())
                        throw new IllegalArgumentException("Rotation shift IDs must be numeric.");
                    Long shiftId = entry.path("shiftId").asLong();
                    shiftRepository.findByIdAndTenantCodeAndCompanyId(shiftId, tenantCode, companyId)
                            .filter(CompanyShift::isActive)
                            .orElseThrow(() -> new IllegalArgumentException("Every rotation shift must be active and belong to this company."));
                }
            }
            return;
        }
        if ("HYBRID".equals(mode) || "ROTATIONAL".equals(mode)) {
            for (java.time.DayOfWeek day : java.time.DayOfWeek.values()) {
                com.fasterxml.jackson.databind.JsonNode entry = schedule.path(day.name());
                String dayMode = (entry.isObject()
                        ? entry.path("workMode").asText(entry.path("mode").asText(""))
                        : entry.asText("")).toUpperCase(java.util.Locale.ROOT);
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

    private void validateDateOverrideModes(String scheduleJson, TenantWorkPolicy policy, String assignmentMode) {
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper().readTree(scheduleJson);
            if ("HYBRID".equals(assignmentMode)) {
                for (java.time.DayOfWeek day : java.time.DayOfWeek.values()) {
                    com.fasterxml.jackson.databind.JsonNode entry = schedule.path(day.name());
                    String dailyMode = entry.isObject()
                            ? entry.path("workMode").asText(entry.path("mode").asText("")).toUpperCase(java.util.Locale.ROOT)
                            : entry.asText("").toUpperCase(java.util.Locale.ROOT);
                    if (dailyMode.isBlank()) continue;
                    boolean hybridDayMode = "HYBRID".equals(assignmentMode) && policy.isHybridEnabled()
                            && ("WFO".equals(dailyMode) || "WFH".equals(dailyMode));
                    if (!"OFF".equals(dailyMode) && !isEnabled(policy, dailyMode) && !hybridDayMode)
                        throw new IllegalArgumentException(day + " work mode is not enabled for this company");
                    if (entry.isObject() && entry.hasNonNull("shiftId")) {
                        long shiftId = entry.path("shiftId").asLong();
                        shiftRepository.findByIdAndTenantCodeAndCompanyId(shiftId, policy.getTenantCode(), policy.getCompanyId())
                                .filter(CompanyShift::isActive)
                                .orElseThrow(() -> new IllegalArgumentException(day + " shift must be active and belong to this company"));
                    }
                }
            }
            if ("ROTATIONAL".equals(assignmentMode)) {
                for (com.fasterxml.jackson.databind.JsonNode entry : schedule.path("rotation")) {
                    String dailyMode = entry.path("workMode").asText(entry.path("mode").asText("")).toUpperCase(java.util.Locale.ROOT);
                    if (!"OFF".equals(dailyMode) && !isEnabled(policy, dailyMode))
                        throw new IllegalArgumentException("Rotation work mode is not enabled for this company");
                }
            }
            for (com.fasterxml.jackson.databind.JsonNode override : schedule.path("dateOverrides")) {
                String mode = override.path("workMode").asText("").toUpperCase(java.util.Locale.ROOT);
                boolean hybridDateMode = "HYBRID".equals(assignmentMode) && policy.isHybridEnabled()
                        && ("WFO".equals(mode) || "WFH".equals(mode));
                if (!"OFF".equals(mode) && !isEnabled(policy, mode) && !hybridDateMode)
                    throw new IllegalArgumentException("Date override work mode is not enabled for this company");
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalArgumentException("Schedule must be valid JSON");
        }
    }

    private void validateDateOverrideBounds(String scheduleJson, LocalDate effectiveFrom, LocalDate effectiveTo) {
        try {
            com.fasterxml.jackson.databind.JsonNode overrides = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(scheduleJson).path("dateOverrides");
            for (com.fasterxml.jackson.databind.JsonNode override : overrides) {
                LocalDate from = LocalDate.parse(override.path("from").asText());
                LocalDate to = override.hasNonNull("to") && !override.path("to").asText().isBlank()
                        ? LocalDate.parse(override.path("to").asText()) : from;
                if (from.isBefore(effectiveFrom) || (effectiveTo != null && (from.isAfter(effectiveTo) || to.isAfter(effectiveTo))))
                    throw new IllegalArgumentException("Date assignments must stay within the arrangement's effective dates.");
                if (to.isBefore(from)) throw new IllegalArgumentException("Date assignment end must not precede its start.");
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalArgumentException("Schedule must be valid JSON");
        }
    }
}
