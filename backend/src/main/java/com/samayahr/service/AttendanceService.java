package com.samayahr.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.samayahr.dto.request.AttendanceRequest;
import com.samayahr.dto.request.LeaveRequest;
import com.samayahr.dto.request.TimesheetRequest;
import com.samayahr.dto.response.AttendanceResponse;
import com.samayahr.entity.AttendanceSession;
import com.samayahr.entity.Break;
import com.samayahr.entity.CorrectionRequest;
import com.samayahr.entity.Leave;
import com.samayahr.entity.Timesheet;
import com.samayahr.entity.User;
import com.samayahr.entity.EmployeeWorkAssignment;
import com.samayahr.entity.OfficeLocation;
import com.samayahr.entity.TenantWorkPolicy;
import com.samayahr.entity.EmployeeTemporaryWorkLocation;
import com.samayahr.entity.CompanyHoliday;
import com.samayahr.repository.AttendanceSessionRepository;
import com.samayahr.repository.BreakRepository;
import com.samayahr.repository.CorrectionRequestRepository;
import com.samayahr.repository.LeaveRepository;
import com.samayahr.repository.TimesheetRepository;
import com.samayahr.repository.UserRepository;
import com.samayahr.repository.EmployeeWorkAssignmentRepository;
import com.samayahr.repository.OfficeLocationRepository;
import com.samayahr.repository.TenantWorkPolicyRepository;
import com.samayahr.repository.CompanyShiftRepository;
import com.samayahr.repository.CompanyHolidayRepository;
import com.samayahr.repository.AttendanceLocationUpdateRepository;
import com.samayahr.repository.EmployeeTemporaryWorkLocationRepository;

@Service
public class AttendanceService {

    @Autowired private AttendanceSessionRepository attendanceSessionRepository;
    @Autowired private BreakRepository             breakRepository;
    @Autowired private TimesheetRepository         timesheetRepository;
    @Autowired private LeaveRepository             leaveRepository;
    @Autowired private CorrectionRequestRepository correctionRequestRepository;
    @Autowired private UserRepository              userRepository;
    @Autowired private UserService                 userService;
    @Autowired private EmployeeWorkAssignmentRepository assignmentRepository;
    @Autowired private OfficeLocationRepository officeLocationRepository;
    @Autowired private TenantWorkPolicyRepository workPolicyRepository;
    @Autowired private CompanyShiftRepository companyShiftRepository;
    @Autowired private CompanyHolidayRepository companyHolidayRepository;
    @Autowired private AttendanceLocationUpdateRepository locationUpdateRepository;
    @Autowired private EmployeeTemporaryWorkLocationRepository temporaryWorkLocationRepository;

    private static final int MAX_WORK_SECONDS           = 9 * 60 * 60; // 9 h
    private static final int HALF_DAY_THRESHOLD_SECONDS = 4 * 60 * 60; // 4 h
    private static final int HALF_DAY_CREDIT_SECONDS    = 5 * 60 * 60; // 5 h credit
    private static final int FULL_DAY_CREDIT_SECONDS    = 8 * 60 * 60; // 8 h credit

    // ─────────────────────────────────────────────────────────────
    //  PRIVATE HELPER — safe leave fetch
    //
    //  Always call THIS instead of the repository directly.
    //  Reason: the JPQL query now requires an explicit enum parameter.
    //  Wrapping in try-catch here means a misconfigured DB or missing
    //  Leave table never crashes the calendar/attendance endpoints —
    //  it just returns an empty list, which renders correctly as "no leave".
    // ─────────────────────────────────────────────────────────────
    private List<Leave> safeGetApprovedLeaves(Long userId,
                                               LocalDate startDate,
                                               LocalDate endDate) {
        try {
            return leaveRepository.findApprovedLeavesByUserIdAndDateRange(
                    userId, startDate, endDate, Leave.LeaveStatus.APPROVED);
        } catch (Exception e) {
            System.err.println("[AttendanceService] Could not fetch approved leaves for user "
                    + userId + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  CLOCK IN / OUT
    // ─────────────────────────────────────────────────────────────

    @Transactional
    public AttendanceSession startWork(Long employeeId) {
        return startWork(employeeId, null, null, null);
    }

    @Transactional
    public AttendanceSession startWork(Long employeeId, Double latitude, Double longitude, Double accuracyMeters) {
        validateEmployeeAccess(employeeId);
        User employee = userRepository.findByIdAndDeletedAtIsNullForUpdate(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        LocalDate today = LocalDate.now();

        attendanceSessionRepository.findActiveSessionByEmployeeId(employeeId).ifPresent(active -> {
            throw new IllegalStateException("An active attendance session already exists from " + active.getStartTime());
        });

        List<AttendanceSession> todaySessions =
                attendanceSessionRepository.findByEmployeeIdAndDate(employeeId, today);

        if (!todaySessions.isEmpty()) {
            AttendanceSession existing = todaySessions.get(0);
            if (existing.getStatus() == AttendanceSession.AttendanceStatus.COMPLETED
                    || existing.getStatus() == AttendanceSession.AttendanceStatus.HALF_DAY
                    || existing.getStatus() == AttendanceSession.AttendanceStatus.PRESENT) {
                throw new RuntimeException(
                        "Work already ended for today. You can start work again tomorrow.");
            }
            throw new RuntimeException("Work session already started today at "
                    + existing.getStartTime().toLocalTime());
        }

        AttendanceSession session = new AttendanceSession();
        session.setEmployeeId(employeeId);
        session.setStartTime(LocalDateTime.now());
        session.setStatus(AttendanceSession.AttendanceStatus.WORKING);
        session.setInternalWorkSeconds(0);
        session.setTotalSeconds(0);

        List<EmployeeWorkAssignment> effectiveAssignments = assignmentRepository.findEffective(
                employeeId, employee.getTenantCode(), employee.getCompanyId(), today);
        if (!safeGetApprovedLeaves(employeeId, today, today).isEmpty())
            throw new IllegalStateException("You have approved leave for today. Contact HR if this is incorrect.");
        effectiveAssignments.stream().findFirst().ifPresent(assignment -> applyAssignmentAndCheckLocation(
                        session, employee, assignment, today));
        if (workPolicyRepository.findByTenantCodeAndCompanyId(employee.getTenantCode(), employee.getCompanyId()).isPresent()
                && effectiveAssignments.isEmpty()) {
            throw new IllegalStateException("Your work arrangement has not been assigned. Contact your HR team before checking in.");
        }
        if (userService.getCurrentUser().getRole() == User.Role.EMPLOYEE) {
            double distance = validateEmployeeAttendanceLocation(employee, session.getOfficeId(), session.getWorkMode(), today, latitude, longitude, accuracyMeters);
            boolean locationWasRequired = distance >= 0;
            if (locationWasRequired) {
            session.setCheckInLatitude(BigDecimal.valueOf(latitude));
            session.setCheckInLongitude(BigDecimal.valueOf(longitude));
            session.setCheckInAccuracyMeters(BigDecimal.valueOf(accuracyMeters));
            session.setCheckInDistanceMeters(BigDecimal.valueOf(distance));
            }
        }

        return attendanceSessionRepository.save(session);
    }

    private void applyAssignmentAndCheckLocation(AttendanceSession session, User employee,
            EmployeeWorkAssignment assignment, LocalDate date) {
        String mode = assignment.getWorkMode();
        Long dailyShiftId = assignment.getShiftId();
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(assignment.getScheduleJson() == null ? "{}" : assignment.getScheduleJson());
            boolean dateOverrideApplied = false;
            for (com.fasterxml.jackson.databind.JsonNode override : schedule.path("dateOverrides")) {
                LocalDate from = LocalDate.parse(override.path("from").asText());
                LocalDate to = override.hasNonNull("to") && !override.path("to").asText().isBlank()
                        ? LocalDate.parse(override.path("to").asText()) : from;
                if (!date.isBefore(from) && !date.isAfter(to)) {
                    mode = override.path("workMode").asText(mode).toUpperCase(java.util.Locale.ROOT);
                    if (override.hasNonNull("shiftId")) dailyShiftId = override.path("shiftId").asLong();
                    dateOverrideApplied = true;
                    break;
                }
            }
            if (!dateOverrideApplied && ("HYBRID".equals(mode) || "ROTATIONAL".equals(mode))) {
                com.fasterxml.jackson.databind.JsonNode rotation = schedule.path("rotation");
                String dailyMode;
                if (rotation.isArray() && !rotation.isEmpty()) {
                    LocalDate anchor = schedule.hasNonNull("anchorDate")
                            ? LocalDate.parse(schedule.path("anchorDate").asText()) : assignment.getEffectiveFrom();
                    long weeks = java.time.temporal.ChronoUnit.WEEKS.between(anchor, date);
                    com.fasterxml.jackson.databind.JsonNode entry = rotation.get(WorkArrangementService.weeklyRotationIndex(anchor, date, rotation.size()));
                    dailyMode = entry.isObject() ? entry.path("workMode").asText(entry.path("mode").asText(""))
                            : entry.asText("");
                    if (entry.hasNonNull("shiftId")) dailyShiftId = entry.path("shiftId").asLong();
                } else {
                    com.fasterxml.jackson.databind.JsonNode day = schedule.path(date.getDayOfWeek().name());
                    dailyMode = day.isObject() ? day.path("workMode").asText(day.path("mode").asText("")) : day.asText("");
                    if (day.isObject() && day.hasNonNull("shiftId")) dailyShiftId = day.path("shiftId").asLong();
                }
                if (dailyMode.isBlank()) dailyMode = schedule.path("workMode").asText("");
                if (dailyMode.isBlank())
                    throw new IllegalStateException("Your daily work mode is missing from the assigned schedule.");
                mode = dailyMode.toUpperCase(java.util.Locale.ROOT);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("The assigned work schedule is invalid. Ask HR to correct it.");
        }
        session.setWorkAssignmentId(assignment.getId());
        session.setWorkMode(mode);
        session.setShiftId(dailyShiftId);
        session.setOfficeId(assignment.getPrimaryOfficeId());
        if (dailyShiftId != null) companyShiftRepository
                .findByIdAndTenantCodeAndCompanyId(dailyShiftId, employee.getTenantCode(), employee.getCompanyId())
                .ifPresent(shift -> {
                    session.setScheduledShiftStart(shift.getStartTime());
                    session.setScheduledShiftEnd(shift.getEndTime());
                    session.setShiftGracePeriodMinutes(shift.getGracePeriodMinutes());
                    session.setShiftBreakDurationMinutes(shift.getBreakDurationMinutes());
                });
        if ("FLEXIBLE".equals(mode)) applyFlexiblePolicy(session, assignment, date);
    }

    /** Enforces company geofencing only for an authenticated employee performing their own attendance action. */
    double validateEmployeeAttendanceLocation(User employee, Long preferredOfficeId, String effectiveWorkMode,
            Double latitude, Double longitude, Double accuracyMeters) {
        return validateEmployeeAttendanceLocation(employee, preferredOfficeId, effectiveWorkMode,
                LocalDate.now(), latitude, longitude, accuracyMeters);
    }

    double validateEmployeeAttendanceLocation(User employee, Long preferredOfficeId, String effectiveWorkMode,
            LocalDate date, Double latitude, Double longitude, Double accuracyMeters) {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.EMPLOYEE) return 0d;
        if (!java.util.Objects.equals(actor.getId(), employee.getId()))
            throw new org.springframework.security.access.AccessDeniedException("Employees can update only their own attendance.");
        TenantWorkPolicy policy = workPolicyRepository.findByTenantCodeAndCompanyId(
                employee.getTenantCode(), employee.getCompanyId()).orElse(null);
        if (policy == null || !policy.isGeofenceEnabled()) return -1d;
        EmployeeTemporaryWorkLocation temporaryLocation = temporaryWorkLocationRepository
                .findFirstByTenantCodeAndCompanyIdAndEmployeeIdAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
                        employee.getTenantCode(), employee.getCompanyId(), employee.getId(), date, date)
                .orElse(null);
        if (temporaryLocation != null) {
            if (temporaryLocation.getLatitude() == null || temporaryLocation.getLongitude() == null
                    || temporaryLocation.getRadiusMeters() == null || temporaryLocation.getRadiusMeters() < 1)
                throw new IllegalStateException("Your approved temporary work location is missing valid coordinates or radius. Ask your administrator to correct it.");
            double distance = validateCoordinates(latitude, longitude, accuracyMeters,
                    "Location is required for your approved temporary work location. Allow GPS and try again.");
            double tempDistance = haversineMeters(latitude, longitude,
                    temporaryLocation.getLatitude().doubleValue(), temporaryLocation.getLongitude().doubleValue());
            if (tempDistance > temporaryLocation.getRadiusMeters())
                throw new org.springframework.security.access.AccessDeniedException("You are outside your approved temporary work location radius. Move within "
                        + temporaryLocation.getRadiusMeters() + " meters and retry.");
            return tempDistance;
        }
        if (!requiresOfficeGeofence(effectiveWorkMode)) return -1d;
        if (preferredOfficeId == null)
            throw new IllegalStateException("Your assigned office is missing. Ask your administrator to update your work arrangement.");
        OfficeLocation office = officeLocationRepository.findByIdAndTenantCodeAndCompanyId(
                preferredOfficeId, employee.getTenantCode(), employee.getCompanyId())
                .filter(OfficeLocation::isActive)
                .orElseThrow(() -> new IllegalStateException("Your assigned office is unavailable. Ask your administrator to update your work arrangement."));
        if (!office.isGeofenceEnabled()) return -1d;
        if (office.getLatitude() == null || office.getLongitude() == null)
            throw new IllegalStateException("Your assigned office is missing geo-fencing coordinates. Ask your administrator to update the office.");
        validateCoordinates(latitude, longitude, accuracyMeters,
                "Location is required because your company requires geofenced attendance. Allow GPS and try again.");
        double distance = haversineMeters(latitude, longitude,
                office.getLatitude().doubleValue(), office.getLongitude().doubleValue());
        int radius = office.isGeofenceRadiusOverride() && office.getGeofenceRadiusMeters() != null
                ? office.getGeofenceRadiusMeters() : (policy.getDefaultGeofenceRadiusMeters() == null ? 100 : policy.getDefaultGeofenceRadiusMeters());
        if (distance > radius)
            throw new org.springframework.security.access.AccessDeniedException("You are outside your assigned office geofence. Move within " + radius + " meters and retry.");
        return distance;
    }

    private double validateCoordinates(Double latitude, Double longitude, Double accuracyMeters, String missingMessage) {
        if (latitude == null || longitude == null || accuracyMeters == null) throw new IllegalArgumentException(missingMessage);
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || !Double.isFinite(accuracyMeters)
                || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180
                || accuracyMeters < 0 || accuracyMeters > 100)
            throw new IllegalArgumentException("GPS coordinates are invalid or too inaccurate (maximum accuracy error is 100 meters). Please retry your location.");
        return 0d;
    }

    private boolean requiresOfficeGeofence(String effectiveWorkMode) {
        if (effectiveWorkMode == null || effectiveWorkMode.isBlank()) return true;
        String mode = effectiveWorkMode.trim().toUpperCase(java.util.Locale.ROOT);
        return !"WFH".equals(mode) && !"OFF".equals(mode);
    }

    private void applyFlexiblePolicy(AttendanceSession session, EmployeeWorkAssignment assignment, LocalDate date) {
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(assignment.getScheduleJson());
            java.time.LocalTime checkInStart = java.time.LocalTime.parse(schedule.path("checkInStart").asText());
            java.time.LocalTime checkInEnd = java.time.LocalTime.parse(schedule.path("checkInEnd").asText());
            java.time.LocalTime coreStart = java.time.LocalTime.parse(schedule.path("coreStart").asText());
            java.time.LocalTime coreEnd = java.time.LocalTime.parse(schedule.path("coreEnd").asText());
            java.time.LocalTime current = session.getStartTime().toLocalTime();
            boolean inWindow = checkInStart.isAfter(checkInEnd)
                    ? !current.isBefore(checkInStart) || !current.isAfter(checkInEnd)
                    : !current.isBefore(checkInStart) && !current.isAfter(checkInEnd);
            if (!inWindow) throw new IllegalArgumentException("Check-in is outside your assigned flexible check-in window.");
            int dailyHours = schedule.path("dailyWorkHours").asInt(0);
            if (dailyHours < 4 || dailyHours > 16)
                throw new IllegalStateException("Flexible daily work hours are invalid. Ask HR to correct your schedule.");
            session.setRequiredWorkSeconds(dailyHours * 3600);
            session.setHalfDayThresholdSeconds(dailyHours * 1800);
            session.setFlexibleCoreStart(coreStart);
            session.setFlexibleCoreEnd(coreEnd);
        } catch (java.time.format.DateTimeParseException | com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("Your flexible schedule is invalid. Ask HR to correct it.");
        }
    }

    private double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double earthRadius = 6_371_000d;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    @Transactional
    public void startBreak(Long employeeId) {
        startBreak(employeeId, null, null, null);
    }

    @Transactional
    public void startBreak(Long employeeId, Double latitude, Double longitude, Double accuracyMeters) {
        User employee = validateEmployeeAccess(employeeId);
        AttendanceSession session = getLockedActiveTodaySession(employeeId);

        if (session.getStatus() != AttendanceSession.AttendanceStatus.WORKING)
            throw new IllegalStateException("Break can start only while your attendance session is working.");
        validateEmployeeAttendanceLocation(employee, session.getOfficeId(), session.getWorkMode(), session.getStartTime().toLocalDate(), latitude, longitude, accuracyMeters);

        if (performAutoSubmitIfExceeded(session))
            throw new RuntimeException(
                    "Work session automatically ended after 9 hours. Timesheet submitted.");

        Break breakEntry = new Break();
        breakEntry.setSessionId(session.getId());
        breakEntry.setBreakStart(LocalDateTime.now());
        breakRepository.save(breakEntry);

        session.setStatus(AttendanceSession.AttendanceStatus.ON_BREAK);
        attendanceSessionRepository.save(session);
    }

    @Transactional
    public void resumeWork(Long employeeId) {
        resumeWork(employeeId, null, null, null);
    }

    @Transactional
    public void resumeWork(Long employeeId, Double latitude, Double longitude, Double accuracyMeters) {
        User employee = validateEmployeeAccess(employeeId);
        AttendanceSession session = getLockedActiveTodaySession(employeeId);
        if (session.getStatus() != AttendanceSession.AttendanceStatus.ON_BREAK)
            throw new IllegalStateException("Work can resume only while you are on an active break.");
        validateEmployeeAttendanceLocation(employee, session.getOfficeId(), session.getWorkMode(), session.getStartTime().toLocalDate(), latitude, longitude, accuracyMeters);

        Break breakEntry = breakRepository
                .findActiveBreakBySessionId(session.getId())
                .orElseThrow(() -> new RuntimeException("No active break found"));

        LocalDateTime now = LocalDateTime.now();
        breakEntry.setBreakEnd(now);
        breakEntry.setDurationSeconds(
                (int) ChronoUnit.SECONDS.between(breakEntry.getBreakStart(), now));
        breakRepository.save(breakEntry);

        session.setStatus(AttendanceSession.AttendanceStatus.WORKING);
        attendanceSessionRepository.save(session);

        if (performAutoSubmitIfExceeded(session))
            throw new RuntimeException(
                    "Work session automatically ended after 9 hours. Timesheet submitted.");
    }

    @Transactional
    public AttendanceSession endWork(Long employeeId) {
        return endWork(employeeId, null, null, null);
    }

    @Transactional
    public AttendanceSession endWork(Long employeeId, Double latitude, Double longitude, Double accuracyMeters) {
        User employee = validateEmployeeAccess(employeeId);
        AttendanceSession session = getLockedActiveTodaySession(employeeId);
        if (session.getStatus() != AttendanceSession.AttendanceStatus.WORKING)
            throw new IllegalStateException("Clock out is allowed only while your attendance session is working. Resume your break first.");
        double checkOutDistance = validateEmployeeAttendanceLocation(employee, session.getOfficeId(), session.getWorkMode(), session.getStartTime().toLocalDate(), latitude, longitude, accuracyMeters);
        if (userService.getCurrentUser().getRole() == User.Role.EMPLOYEE && checkOutDistance >= 0) {
            session.setCheckOutLatitude(BigDecimal.valueOf(latitude));
            session.setCheckOutLongitude(BigDecimal.valueOf(longitude));
            session.setCheckOutAccuracyMeters(BigDecimal.valueOf(accuracyMeters));
            session.setCheckOutDistanceMeters(BigDecimal.valueOf(checkOutDistance));
        }

        // Close any open break
        Optional<Break> activeBreak =
                breakRepository.findActiveBreakBySessionId(session.getId());
        if (activeBreak.isPresent()) {
            Break b = activeBreak.get();
            LocalDateTime now = LocalDateTime.now();
            b.setBreakEnd(now);
            b.setDurationSeconds(
                    (int) ChronoUnit.SECONDS.between(b.getBreakStart(), now));
            breakRepository.save(b);
        }

        LocalDateTime now = LocalDateTime.now();
        session.setEndTime(now);
        session.setTotalSeconds(
                (int) ChronoUnit.SECONDS.between(session.getStartTime(), now));

        int netWorkSeconds = calculateNetWorkSeconds(session);
        calculateShiftVariances(session);
        int creditSeconds = session.getRequiredWorkSeconds() == null
                ? calculateInternalWorkHours(netWorkSeconds)
                : Math.min(netWorkSeconds, session.getRequiredWorkSeconds());
        session.setInternalWorkSeconds(creditSeconds);

        if (session.isFullDay())
            session.setStatus(AttendanceSession.AttendanceStatus.PRESENT);
        else if (session.isHalfDay())
            session.setStatus(AttendanceSession.AttendanceStatus.HALF_DAY);
        else
            session.setStatus(AttendanceSession.AttendanceStatus.PARTIAL);

        if (creditSeconds > 0 && isCompanyHoliday(session.getEmployeeId(), session.getStartTime().toLocalDate()))
            session.setStatus(AttendanceSession.AttendanceStatus.HOLIDAY_WORK);
        else if (creditSeconds > 0 && isWeeklyOff(session.getEmployeeId(), session.getStartTime().toLocalDate()))
            session.setStatus(AttendanceSession.AttendanceStatus.WEEK_OFF_WORK);

        AttendanceSession saved = attendanceSessionRepository.save(session);
        return saved;
    }

    @Transactional
    public Map<String, Object> recordLocationUpdate(Long employeeId, Double latitude, Double longitude, Double accuracyMeters) {
        throw new org.springframework.security.access.AccessDeniedException(
                "Background location tracking is disabled. GPS is requested only for attendance actions that require geo-fencing.");
    }

    @Scheduled(cron = "0 20 2 * * *")
    @Transactional
    public void purgeExpiredLocationUpdates() {
        LocalDateTime now = LocalDateTime.now();
        workPolicyRepository.findAll().forEach(policy -> {
            int days = policy.getLocationRetentionDays() == null ? 30 : policy.getLocationRetentionDays();
            locationUpdateRepository.deleteByTenantCodeAndRecordedAtBefore(policy.getTenantCode(), now.minusDays(days));
        });
    }

    private boolean isCompanyHoliday(Long employeeId, LocalDate date) {
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId).orElse(null);
        if (employee == null || employee.getTenantCode() == null || employee.getCompanyId() == null) return false;
        return companyHolidayRepository.findByTenantCodeAndCompanyIdAndActiveTrue(employee.getTenantCode(), employee.getCompanyId())
                .stream().anyMatch(holiday -> holiday.getHolidayDate().equals(date)
                        || (holiday.isRepeatsAnnually() && holiday.getHolidayDate().getMonth() == date.getMonth()
                            && holiday.getHolidayDate().getDayOfMonth() == date.getDayOfMonth()));
    }

    private boolean isWeeklyOff(Long employeeId, LocalDate date) {
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId).orElse(null);
        if (employee == null) return false;
        EmployeeWorkAssignment assignment = assignmentRepository.findEffective(employeeId,
                employee.getTenantCode(), employee.getCompanyId(), date).stream().findFirst().orElse(null);
        if (assignment == null) return false;
        Long shiftId = assignment.getShiftId();
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper().readTree(assignment.getScheduleJson());
            for (com.fasterxml.jackson.databind.JsonNode override : schedule.path("dateOverrides")) {
                LocalDate from = LocalDate.parse(override.path("from").asText());
                LocalDate to = override.hasNonNull("to") && !override.path("to").asText().isBlank()
                        ? LocalDate.parse(override.path("to").asText()) : from;
                if (!date.isBefore(from) && !date.isAfter(to))
                    return "OFF".equalsIgnoreCase(override.path("workMode").asText());
            }
        } catch (Exception ignored) { }
        if ("HYBRID".equals(assignment.getWorkMode()) || "ROTATIONAL".equals(assignment.getWorkMode())) {
            try {
                com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper().readTree(assignment.getScheduleJson());
                String daily = "";
                com.fasterxml.jackson.databind.JsonNode rotation = schedule.path("rotation");
                if ("ROTATIONAL".equals(assignment.getWorkMode()) && rotation.isArray() && !rotation.isEmpty()) {
                    LocalDate anchor = schedule.hasNonNull("anchorDate") ? LocalDate.parse(schedule.path("anchorDate").asText()) : assignment.getEffectiveFrom();
                    long weeks = ChronoUnit.WEEKS.between(anchor, date);
                    com.fasterxml.jackson.databind.JsonNode entry = rotation.get(WorkArrangementService.weeklyRotationIndex(anchor, date, rotation.size()));
                    daily = entry.isObject() ? entry.path("workMode").asText(entry.path("mode").asText("")) : entry.asText("");
                } else {
                    com.fasterxml.jackson.databind.JsonNode day = schedule.path(date.getDayOfWeek().name());
                    daily = day.isObject() ? day.path("workMode").asText(day.path("mode").asText("")) : day.asText("");
                    if (day.isObject() && day.hasNonNull("shiftId")) shiftId = day.path("shiftId").asLong();
                }
                if ("OFF".equalsIgnoreCase(daily)) return true;
                if ("HYBRID".equals(assignment.getWorkMode()) && !daily.isBlank()) return false;
            } catch (Exception ignored) { return false; }
        }
        if ("ROTATIONAL".equals(assignment.getWorkMode())) {
            try {
                com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper().readTree(assignment.getScheduleJson());
                com.fasterxml.jackson.databind.JsonNode rotation = schedule.path("rotation");
                if (rotation.isArray() && !rotation.isEmpty()) {
                    LocalDate anchor = schedule.hasNonNull("anchorDate") ? LocalDate.parse(schedule.path("anchorDate").asText()) : assignment.getEffectiveFrom();
                    com.fasterxml.jackson.databind.JsonNode entry = rotation.get(WorkArrangementService.weeklyRotationIndex(anchor, date, rotation.size()));
                    if (entry.hasNonNull("shiftId")) shiftId = entry.path("shiftId").asLong();
                }
            } catch (Exception ignored) { }
        }
        if (shiftId == null) return false;
        return companyShiftRepository.findByIdAndTenantCodeAndCompanyId(shiftId,
                employee.getTenantCode(), employee.getCompanyId())
                .map(shift -> java.util.Arrays.stream(shift.getWeeklyOffDays() == null ? new String[0]
                                : shift.getWeeklyOffDays().split(","))
                        .map(String::trim).anyMatch(day -> day.equalsIgnoreCase(date.getDayOfWeek().name())))
                .orElse(false);
    }

    void calculateShiftVariances(AttendanceSession session) {
        java.time.LocalTime shiftStart = session.getScheduledShiftStart() != null ? session.getScheduledShiftStart() : session.getFlexibleCoreStart();
        java.time.LocalTime shiftEnd = session.getScheduledShiftEnd() != null ? session.getScheduledShiftEnd() : session.getFlexibleCoreEnd();
        if (shiftStart == null || shiftEnd == null || session.getEndTime() == null) return;
        LocalDateTime scheduledStart = session.getStartTime().toLocalDate().atTime(shiftStart);
        LocalDateTime scheduledEnd = session.getStartTime().toLocalDate().atTime(shiftEnd);
        if (!shiftEnd.isAfter(shiftStart)) scheduledEnd = scheduledEnd.plusDays(1);
        int grace = session.getShiftGracePeriodMinutes() == null ? 0 : session.getShiftGracePeriodMinutes();
        LocalDateTime lateThreshold = scheduledStart.plusMinutes(grace);
        if (session.getStartTime().isAfter(lateThreshold))
            session.setLateArrivalMinutes((int) ChronoUnit.MINUTES.between(lateThreshold, session.getStartTime()));
        if (session.getEndTime().isBefore(scheduledEnd))
            session.setEarlyDepartureMinutes((int) ChronoUnit.MINUTES.between(session.getEndTime(), scheduledEnd));
        else
            session.setOvertimeSeconds((int) Math.min(Integer.MAX_VALUE,
                    ChronoUnit.SECONDS.between(scheduledEnd, session.getEndTime())));
    }

    // ─────────────────────────────────────────────────────────────
    //  AUTO-SUBMIT (9-HOUR RULE)
    // ─────────────────────────────────────────────────────────────

    @Transactional
    public boolean performAutoSubmitIfExceeded(AttendanceSession session) {
        if (session.getStatus() == AttendanceSession.AttendanceStatus.COMPLETED
                || session.getStatus() == AttendanceSession.AttendanceStatus.PRESENT
                || session.getStatus() == AttendanceSession.AttendanceStatus.HALF_DAY
                || session.getStatus() == AttendanceSession.AttendanceStatus.PARTIAL)
            return false;

        int sessionLimit = session.getRequiredWorkSeconds() == null ? MAX_WORK_SECONDS : session.getRequiredWorkSeconds();
        if (calculateNetWorkSeconds(session) < sessionLimit)
            return false;

        // Close open break
        Optional<Break> activeBreak =
                breakRepository.findActiveBreakBySessionId(session.getId());
        if (activeBreak.isPresent()) {
            Break b = activeBreak.get();
            LocalDateTime now = LocalDateTime.now();
            b.setBreakEnd(now);
            b.setDurationSeconds(
                    (int) ChronoUnit.SECONDS.between(b.getBreakStart(), now));
            breakRepository.save(b);
        }

        LocalDateTime now = LocalDateTime.now();
        session.setEndTime(now);
        session.setTotalSeconds(
                (int) ChronoUnit.SECONDS.between(session.getStartTime(), now));

        int finalNet    = calculateNetWorkSeconds(session);
        int creditSecs  = session.getRequiredWorkSeconds() == null
                ? calculateInternalWorkHours(finalNet) : Math.min(finalNet, session.getRequiredWorkSeconds());
        session.setInternalWorkSeconds(creditSecs);
        session.setStatus(session.isFullDay() ? AttendanceSession.AttendanceStatus.PRESENT
                : session.isHalfDay() ? AttendanceSession.AttendanceStatus.HALF_DAY : AttendanceSession.AttendanceStatus.PARTIAL);
        calculateShiftVariances(session);

        attendanceSessionRepository.save(session);
        autoSubmitTimesheet(session, "Auto-submitted: Work duration exceeded 9 hours");
        return true;
    }

    @Scheduled(cron = "0 * * * * *")
    @Transactional
    public void autoSubmitExceededSessions() {
        List<AttendanceSession> candidates =
                attendanceSessionRepository.findActiveSessionsExceedingDuration(MAX_WORK_SECONDS);
        for (AttendanceSession session : candidates) {
            try {
                performAutoSubmitIfExceeded(session);
            } catch (Exception e) {
                System.err.println("Error auto-submitting session "
                        + session.getId() + ": " + e.getMessage());
            }
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  TIMESHEET
    // ─────────────────────────────────────────────────────────────

    @Transactional
    public void saveTimesheet(TimesheetRequest request) {
        if (request == null) throw new IllegalArgumentException("Timesheet request is required");
        Long sessionId  = request.getSessionId();
        Long employeeId = request.getEmployeeId();

        if (employeeId != null) validateEmployeeAccess(employeeId);

        if (sessionId == null && employeeId != null) {
            List<AttendanceSession> sessions =
                    attendanceSessionRepository.findByEmployeeIdAndDate(
                            employeeId, LocalDate.now());
            if (sessions.isEmpty())
                throw new RuntimeException("No attendance session found for today");
            sessionId = sessions.get(0).getId();
        }

        if (sessionId == null)
            throw new RuntimeException("Unable to determine session for timesheet");

        AttendanceSession session = attendanceSessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("Attendance session not found"));
        validateEmployeeAccess(session.getEmployeeId());
        if (employeeId != null && !employeeId.equals(session.getEmployeeId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Timesheet employee does not own the attendance session");
        }
        employeeId = session.getEmployeeId();

        if (timesheetRepository.findBySessionId(sessionId).isPresent())
            throw new RuntimeException("Timesheet already submitted for this session");

        Timesheet ts = new Timesheet();
        ts.setSessionId(sessionId);
        ts.setEmployeeId(employeeId);
        ts.setTasks(request.getTasks());
        ts.setRemarks(request.getRemarks());
        ts.setSubmittedAt(LocalDateTime.now());
        timesheetRepository.save(ts);
    }

    // ─────────────────────────────────────────────────────────────
    //  TODAY'S ATTENDANCE
    //
    //  FIX: Status is now always serialised as a plain lowercase STRING
    //  so the frontend can safely call .toLowerCase() on it.
    //  The AttendanceStatus enum name is explicitly converted to string
    //  — we never let the JSON serialiser decide how to represent an enum.
    // ─────────────────────────────────────────────────────────────

    public AttendanceResponse getTodayAttendance(Long employeeId) {
        validateEmployeeAccess(employeeId);
        LocalDate today = LocalDate.now();
        List<AttendanceSession> sessions =
                attendanceSessionRepository.findByEmployeeIdAndDate(employeeId, today);

        if (sessions.isEmpty()) {
            AttendanceResponse r = new AttendanceResponse();
            r.setStatus("not_started");   // ← always plain string
            r.setMessage("No work session started today");
            return r;
        }

        AttendanceSession session = sessions.get(0);
        AttendanceResponse r = new AttendanceResponse();
        r.setId(session.getId());
        r.setStartTime(session.getStartTime());
        r.setEndTime(session.getEndTime());

        // ── Explicit string mapping — NEVER send raw enum to frontend ──────
        String statusStr;
        switch (session.getStatus()) {
            case WORKING:          statusStr = "working";    break;
            case ON_BREAK:         statusStr = "on_break";   break;
            case PRESENT:          // fall-through intentional
            case COMPLETED:        statusStr = "completed";  break;
            case HOLIDAY_WORK:     statusStr = "holiday_work"; break;
            case WEEK_OFF_WORK:    statusStr = "week_off_work"; break;
            case HALF_DAY:         statusStr = "half_day";   break;
            case PARTIAL:          statusStr = "partial";    break;
            case ABSENT:           statusStr = "absent";     break;
            case LEAVE:            statusStr = "leave";      break;
            case COMPENSATION_OFF: statusStr = "compensation_off"; break;
            default:               statusStr = session.getStatus().name().toLowerCase();
        }
        r.setStatus(statusStr);

        // Work seconds
        int totalSeconds = session.getTotalSeconds() != null ? session.getTotalSeconds() : 0;
        if (session.getStatus() == AttendanceSession.AttendanceStatus.WORKING
                || session.getStatus() == AttendanceSession.AttendanceStatus.ON_BREAK) {
            totalSeconds = (int) ChronoUnit.SECONDS.between(
                    session.getStartTime(), LocalDateTime.now());
        }
        r.setTotalSeconds(totalSeconds);

        // Break seconds
        int totalBreakSeconds = breakRepository.findBySessionId(session.getId())
                .stream()
                .mapToInt(b -> {
                    if (b.getBreakEnd() != null) return b.getDurationSeconds();
                    r.setCurrentBreakStart(b.getBreakStart());
                    return (int) ChronoUnit.SECONDS.between(
                            b.getBreakStart(), LocalDateTime.now());
                })
                .sum();
        r.setTotalBreakSeconds(totalBreakSeconds);
        r.setNetWorkSeconds(totalSeconds - totalBreakSeconds);

        if (session.getStartTime() != null)
            r.setShiftStartTime(session.getStartTime().toLocalTime().toString());
        if (session.getEndTime() != null)
            r.setShiftEndTime(session.getEndTime().toLocalTime().toString());

        r.setTimesheetSubmitted(
                timesheetRepository.findBySessionId(session.getId()).isPresent());

        return r;
    }

    // ─────────────────────────────────────────────────────────────
    //  CALENDAR DATA
    //
    //  FIX: Uses safeGetApprovedLeaves() so a leave-table error never
    //  crashes the calendar. The whole method is also wrapped so any
    //  other unexpected exception returns an empty-but-valid calendar
    //  instead of a 500.
    // ─────────────────────────────────────────────────────────────

    public Map<String, Object> getCalendarData(Long employeeId,
                                                Integer year, Integer month) {
        validateEmployeeAccess(employeeId);
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate   = startDate.withDayOfMonth(startDate.lengthOfMonth());

        List<AttendanceSession> sessions;
        try {
            sessions = attendanceSessionRepository
                    .findByEmployeeIdAndDateRange(employeeId, startDate, endDate);
        } catch (Exception e) {
            System.err.println("[AttendanceService] getCalendarData sessions error: "
                    + e.getMessage());
            sessions = new ArrayList<>();
        }

        // ✅ Uses safe wrapper — leave query error returns empty list, not 500
        List<Leave> approvedLeaves = safeGetApprovedLeaves(employeeId, startDate, endDate);
        User calendarEmployee = userRepository.findByIdAndDeletedAtIsNull(employeeId).orElse(null);
        List<CompanyHoliday> companyHolidays = calendarEmployee == null ? List.of()
                : companyHolidayRepository.findByTenantCodeAndCompanyIdAndActiveTrue(
                        calendarEmployee.getTenantCode(), calendarEmployee.getCompanyId());

        Map<LocalDate, AttendanceSession> sessionByDate = sessions.stream()
                .filter(s -> s.getStartTime() != null)
                .collect(Collectors.toMap(
                        s -> s.getStartTime().toLocalDate(),
                        s -> s, (s1, s2) -> s1));

        List<Map<String, Object>> days = new ArrayList<>();

        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            final LocalDate cur = date;
            Map<String, Object> day = new HashMap<>();
            day.put("date",      cur.toString());
            day.put("day",       cur.getDayOfMonth());
            day.put("dayOfWeek", cur.getDayOfWeek().toString());
            Map<String, Object> arrangement = resolveArrangementForDate(employeeId, cur);
            day.putAll(arrangement);

            boolean isWeekend = isWeeklyOff(employeeId, cur);
            CompanyHoliday holiday = companyHolidays.stream().filter(h -> h.getHolidayDate().equals(cur) || (h.isRepeatsAnnually()
                            && h.getHolidayDate().getMonth() == cur.getMonth() && h.getHolidayDate().getDayOfMonth() == cur.getDayOfMonth()))
                    .findFirst().orElse(null);

            boolean isOnLeave = approvedLeaves.stream().anyMatch(l ->
                    !cur.isBefore(l.getStartDate()) && !cur.isAfter(l.getEndDate()));

            if (isOnLeave) {
                applyCalendarColors(day, "LEAVE");
                days.add(day);
                continue;
            }

            AttendanceSession session = sessionByDate.get(cur);

            if (session != null) {
                int intSec = session.getInternalWorkSeconds() != null
                        ? session.getInternalWorkSeconds() : 0;
                double hours = intSec / 3600.0;

                day.put("startTime",         session.getStartTime());
                day.put("endTime",           session.getEndTime());
                day.put("internalWorkHours", hours);

                AttendanceSession.AttendanceStatus st = session.getStatus();

                if      (st == AttendanceSession.AttendanceStatus.COMPENSATION_OFF)
                    applyCalendarColors(day, "COMPENSATION_OFF");
                else if (st == AttendanceSession.AttendanceStatus.WORKING)
                    applyCalendarColors(day, "WORKING");
                else if (st == AttendanceSession.AttendanceStatus.ON_BREAK)
                    applyCalendarColors(day, "ON_BREAK");
                else if (st == AttendanceSession.AttendanceStatus.COMPLETED
                        || st == AttendanceSession.AttendanceStatus.PRESENT)
                    applyCalendarColors(day, "FULL");
                else if (st == AttendanceSession.AttendanceStatus.HALF_DAY)
                    applyCalendarColors(day, "HALF");
                else if (hours >= 8)  applyCalendarColors(day, "FULL");
                else if (hours >= 5)  applyCalendarColors(day, "HALF");
                else if (hours >  0)  applyCalendarColors(day, "PARTIAL");
                else                  applyCalendarColors(day, "ABSENT");

                if ((st == AttendanceSession.AttendanceStatus.HOLIDAY_WORK || st == AttendanceSession.AttendanceStatus.WEEK_OFF_WORK)
                        || (holiday != null && hours > 0)) applyCalendarColors(day, "HOLIDAY_WORK");
                else if (isWeekend && hours > 0) applyCalendarColors(day, "HOLIDAY_WORK");
                if (holiday != null) day.put("holidayName", holiday.getHolidayName());

            } else {
                if      (holiday != null) { applyCalendarColors(day, "HOLIDAY"); day.put("holidayName", holiday.getHolidayName()); }
                else if (isWeekend)                       applyCalendarColors(day, "WEEKLY_OFF");
                else if (cur.isAfter(LocalDate.now()))     applyCalendarColors(day, "UPCOMING");
                else                                       applyCalendarColors(day, "ABSENT");
            }

            days.add(day);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("year",      year);
        response.put("month",     month);
        response.put("monthName", startDate.getMonth().toString());
        response.put("days",      days);
        return response;
    }

    // ─────────────────────────────────────────────────────────────
    //  MONTHLY ATTENDANCE — tenant-aware (new)
    // ─────────────────────────────────────────────────────────────

    public Map<String, Object> getMonthlyAttendanceForEmployee(
            Long employeeId, Integer year, Integer month, String tenantCode) {
        validateEmployeeTenant(employeeId, tenantCode);
        validateEmployeeAccess(employeeId);
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate   = startDate.withDayOfMonth(startDate.lengthOfMonth());
        List<AttendanceSession> sessions =
                attendanceSessionRepository.findByEmployeeIdAndDateRange(
                        employeeId, startDate, endDate);
        List<Leave> leaves = safeGetApprovedLeaves(employeeId, startDate, endDate);
        return buildMonthlyAttendanceSummary(sessions, leaves, year, month, startDate, endDate);
    }

    public List<Map<String, Object>> getMonthlyAttendanceForAllEmployees(
            Integer year, Integer month, String tenantCode, Long companyId) {
        validateCompanyScope(tenantCode, companyId);
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate   = startDate.withDayOfMonth(startDate.lengthOfMonth());
        List<Long> empIds   =
                userRepository.findEmployeeIdsByTenantAndCompany(tenantCode, companyId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Long empId : empIds) {
            List<AttendanceSession> sessions =
                    attendanceSessionRepository.findByEmployeeIdAndDateRange(
                            empId, startDate, endDate);
            List<Leave> leaves = safeGetApprovedLeaves(empId, startDate, endDate);
            Map<String, Object> summary =
                    buildMonthlyAttendanceSummary(sessions, leaves, year, month, startDate, endDate);
            summary.put("dailyRecords", buildDailyRecords(empId, sessions, leaves, startDate, endDate));
            summary.put("employeeId", empId);
            userRepository.findById(empId).ifPresent(u -> {
                summary.put("employeeName",  u.getFullName());
                summary.put("department",    u.getDepartment());
                summary.put("designation",   u.getPosition());
                summary.put("employeeCode", u.getEmployeeId());
                summary.put("profilePhotoUrl", u.getProfilePhotoUrl());
            });
            result.add(summary);
        }
        return result;
    }

    public Map<String, Object> getMonthlyAttendanceByDepartment(
            Integer year, Integer month, String tenantCode, Long companyId) {
        validateCompanyScope(tenantCode, companyId);
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate   = startDate.withDayOfMonth(startDate.lengthOfMonth());
        List<Long> empIds   =
                userRepository.findEmployeeIdsByTenantAndCompany(tenantCode, companyId);

        Map<String, List<Map<String, Object>>> byDept = new HashMap<>();
        for (Long empId : empIds) {
            String dept = userRepository.findById(empId)
                    .map(u -> u.getDepartment() != null ? u.getDepartment() : "Unassigned")
                    .orElse("Unassigned");
            List<AttendanceSession> sessions =
                    attendanceSessionRepository.findByEmployeeIdAndDateRange(
                            empId, startDate, endDate);
            List<Leave> leaves = safeGetApprovedLeaves(empId, startDate, endDate);
            Map<String, Object> emp =
                    buildMonthlyAttendanceSummary(sessions, leaves, year, month, startDate, endDate);
            emp.put("employeeId", empId);
            userRepository.findById(empId).ifPresent(u -> {
                emp.put("employeeName",  u.getFullName());
                emp.put("designation",   u.getPosition());
                emp.put("employeeCode", u.getEmployeeId());
            });
            byDept.computeIfAbsent(dept, k -> new ArrayList<>()).add(emp);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("year", year); result.put("month", month);
        result.put("tenantCode", tenantCode); result.put("companyId", companyId);

        List<Map<String, Object>> departments = new ArrayList<>();
        for (Map.Entry<String, List<Map<String, Object>>> entry : byDept.entrySet()) {
            Map<String, Object> deptData = new HashMap<>();
            deptData.put("department",     entry.getKey());
            deptData.put("employees",      entry.getValue());
            deptData.put("totalEmployees", entry.getValue().size());
            deptData.put("deptFullDays",   entry.getValue().stream().mapToLong(e -> toLong(e.get("fullDays"))).sum());
            deptData.put("deptHalfDays",   entry.getValue().stream().mapToLong(e -> toLong(e.get("halfDays"))).sum());
            deptData.put("deptAbsentDays", entry.getValue().stream().mapToLong(e -> toLong(e.get("absentDays"))).sum());
            deptData.put("deptLeaveDays",  entry.getValue().stream().mapToLong(e -> toLong(e.get("leaveDays"))).sum());
            deptData.put("deptTotalWorkHours", String.format("%.2f",
                    entry.getValue().stream().mapToDouble(e -> toDouble(e.get("totalWorkHours"))).sum()));
            departments.add(deptData);
        }
        result.put("departments", departments);
        return result;
    }

    public Map<String, Object> getPayrollAttendanceForEmployee(
            Long employeeId, Integer year, Integer month, String tenantCode) {
        validateEmployeeTenant(employeeId, tenantCode);
        validateEmployeeAccess(employeeId);
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate   = startDate.withDayOfMonth(startDate.lengthOfMonth());
        List<AttendanceSession> sessions =
                attendanceSessionRepository.findByEmployeeIdAndDateRange(
                        employeeId, startDate, endDate);
        List<Leave> leaves = safeGetApprovedLeaves(employeeId, startDate, endDate);
        Map<String, Object> summary =
                buildMonthlyAttendanceSummary(sessions, leaves, year, month, startDate, endDate);
        summary.put("employeeId",   employeeId);
        summary.put("dailyRecords", buildDailyRecords(employeeId, sessions, leaves, startDate, endDate));
        userRepository.findById(employeeId).ifPresent(u -> {
            summary.put("employeeName", u.getFullName());
            summary.put("department",   u.getDepartment());
            summary.put("designation",  u.getPosition());
        });
        return summary;
    }

    // ─────────────────────────────────────────────────────────────
    //  LEGACY monthly summary (backward compat)
    // ─────────────────────────────────────────────────────────────

    public Map<String, Object> getMonthlyAttendance(
            Long employeeId, Integer year, Integer month) {
        validateEmployeeAccess(employeeId);
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate   = startDate.withDayOfMonth(startDate.lengthOfMonth());
        List<AttendanceSession> sessions =
                attendanceSessionRepository.findByEmployeeIdAndDateRange(
                        employeeId, startDate, endDate);

        long presentDays = sessions.stream()
                .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.COMPLETED
                        || s.getStatus() == AttendanceSession.AttendanceStatus.PRESENT
                        || s.getStatus() == AttendanceSession.AttendanceStatus.WORKING)
                .map(s -> s.getStartTime().toLocalDate()).distinct().count();
        long halfDays = sessions.stream()
                .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.HALF_DAY)
                .count();
        long leaves   = sessions.stream()
                .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.LEAVE)
                .count();
        int totalWorkSecs = sessions.stream()
                .filter(s -> s.getTotalSeconds() != null)
                .mapToInt(AttendanceSession::getTotalSeconds).sum();
        double totalWorkHours = totalWorkSecs / 3600.0;
        double avgWorkHours   = presentDays > 0 ? totalWorkHours / presentDays : 0;

        Map<String, Object> data = new HashMap<>();
        data.put("year",           year);
        data.put("month",          month);
        data.put("totalDays",      startDate.lengthOfMonth());
        data.put("presentDays",    presentDays);
        data.put("halfDays",       halfDays);
        data.put("leaves",         leaves);
        data.put("totalWorkHours", String.format("%.2f", totalWorkHours));
        data.put("avgWorkHours",   String.format("%.2f", avgWorkHours));
        return data;
    }

    // ─────────────────────────────────────────────────────────────
    //  ATTENDANCE SUMMARY (dashboard)
    // ─────────────────────────────────────────────────────────────

    public Map<String, Object> getAttendanceSummary(Long employeeId) {
        validateEmployeeAccess(employeeId);
        LocalDate now       = LocalDate.now();
        LocalDate startDate = now.withDayOfMonth(1);
        LocalDate endDate   = now.withDayOfMonth(now.lengthOfMonth());
        List<AttendanceSession> sessions =
                attendanceSessionRepository.findByEmployeeIdAndDateRange(
                        employeeId, startDate, endDate);

        long fullDays = sessions.stream()
                .filter(s -> s.getInternalWorkSeconds() != null
                        && s.getInternalWorkSeconds() >= FULL_DAY_CREDIT_SECONDS)
                .map(s -> s.getStartTime().toLocalDate()).distinct().count();
        long halfDays = sessions.stream()
                .filter(s -> s.getInternalWorkSeconds() != null
                        && s.getInternalWorkSeconds() >= HALF_DAY_CREDIT_SECONDS
                        && s.getInternalWorkSeconds() < FULL_DAY_CREDIT_SECONDS)
                .map(s -> s.getStartTime().toLocalDate()).distinct().count();

        Map<String, Object> summary = new HashMap<>();
        summary.put("currentMonth",    now.getMonth().toString());
        summary.put("fullDays",        fullDays);
        summary.put("halfDays",        halfDays);
        summary.put("todayAttendance", getTodayAttendance(employeeId));
        return summary;
    }

    // ─────────────────────────────────────────────────────────────
    //  LEAVE & CORRECTION REQUESTS
    // ─────────────────────────────────────────────────────────────

    @Transactional
    public Leave submitLeaveRequest(LeaveRequest request) {
        if (request == null) throw new IllegalArgumentException("Leave request is required");
        validateEmployeeAccess(request.getEmployeeId());
        if (request.getStartDate() == null || request.getEndDate() == null)
            throw new RuntimeException("Start date and end date are required");
        if (request.getStartDate().isAfter(request.getEndDate()))
            throw new RuntimeException("Start date cannot be after end date");

        long totalDays = ChronoUnit.DAYS.between(
                request.getStartDate(), request.getEndDate()) + 1;

        Leave leave = new Leave();
        leave.setUserId(request.getEmployeeId());
        leave.setLeaveType(request.getType());
        leave.setStartDate(request.getStartDate());
        leave.setEndDate(request.getEndDate());
        leave.setReason(request.getReason());
        leave.setTotalDays((int) totalDays);
        leave.setStatus(Leave.LeaveStatus.PENDING);
        return leaveRepository.save(leave);
    }

    @Transactional
    public void submitCorrectionRequest(AttendanceRequest request) {
        if (request == null) throw new IllegalArgumentException("Attendance request is required");
        validateEmployeeAccess(request.getEmployeeId());
        LocalDate requestDate = request.getDate() != null ? request.getDate()
                : (request.getTimestamp() != null
                        ? request.getTimestamp().toLocalDate() : null);
        if (requestDate == null)
            throw new RuntimeException("Date is required for correction request");
        String action = request.getAction() == null || request.getAction().isBlank()
                ? "mark_present" : request.getAction().trim().toLowerCase();
        if (!action.equals("mark_present") && !action.equals("mark_half_day"))
            throw new IllegalArgumentException("Invalid correction action: " + action);
        if (request.getReason() == null || request.getReason().isBlank())
            throw new IllegalArgumentException("A reason is required for an attendance correction");
        if (correctionRequestRepository.existsByUserIdAndDateAndStatus(
                request.getEmployeeId(), requestDate, CorrectionRequest.CorrectionStatus.PENDING))
            throw new IllegalArgumentException("A correction request is already pending for this date");

        CorrectionRequest correction = new CorrectionRequest();
        correction.setUserId(request.getEmployeeId());
        correction.setDate(requestDate);
        correction.setReason(request.getReason().trim());
        correction.setRequestedAction(action);
        correction.setStatus(CorrectionRequest.CorrectionStatus.PENDING);
        correctionRequestRepository.save(correction);
    }

    // ─────────────────────────────────────────────────────────────
    //  ATTENDANCE HISTORY
    // ─────────────────────────────────────────────────────────────

    public List<AttendanceSession> getAttendanceHistory(
            Long employeeId, String startDateStr, String endDateStr) {
        validateEmployeeAccess(employeeId);
        if (startDateStr != null && endDateStr != null)
            return attendanceSessionRepository.findByEmployeeIdAndDateRange(
                    employeeId, LocalDate.parse(startDateStr), LocalDate.parse(endDateStr));
        LocalDate end   = LocalDate.now();
        LocalDate start = end.minusDays(30);
        return attendanceSessionRepository.findByEmployeeIdAndDateRange(
                employeeId, start, end);
    }

    // ─────────────────────────────────────────────────────────────
    //  PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────

    private int calculateNetWorkSeconds(AttendanceSession session) {
        LocalDateTime end = session.getEndTime() != null
                ? session.getEndTime() : LocalDateTime.now();
        int total = (int) ChronoUnit.SECONDS.between(session.getStartTime(), end);
        int breaks = breakRepository.findBySessionId(session.getId()).stream()
                .mapToInt(b -> b.getBreakEnd() != null ? b.getDurationSeconds()
                        : (int) ChronoUnit.SECONDS.between(b.getBreakStart(), LocalDateTime.now()))
                .sum();
        return total - breaks;
    }

    private int calculateInternalWorkHours(int netSecs) {
        if (netSecs < HALF_DAY_THRESHOLD_SECONDS) return HALF_DAY_CREDIT_SECONDS;
        if (netSecs <= MAX_WORK_SECONDS)           return FULL_DAY_CREDIT_SECONDS;
        return MAX_WORK_SECONDS;
    }

    private void autoSubmitTimesheet(AttendanceSession session, String remarks) {
        if (timesheetRepository.findBySessionId(session.getId()).isPresent()) return;
        Timesheet ts = new Timesheet();
        ts.setSessionId(session.getId());
        ts.setEmployeeId(session.getEmployeeId());
        ts.setTasks("Auto-generated: Work completed");
        ts.setRemarks(remarks);
        ts.setSubmittedAt(LocalDateTime.now());
        timesheetRepository.save(ts);
    }

    private AttendanceSession getActiveTodaySession(Long employeeId) {
        return attendanceSessionRepository.findActiveSessionByEmployeeId(employeeId)
                .orElseThrow(() -> new RuntimeException(
                        "No active session found for today. Please start work first."));
    }

    private AttendanceSession getLockedActiveTodaySession(Long employeeId) {
        return attendanceSessionRepository.findActiveSessionByEmployeeIdForUpdate(employeeId)
                .orElseThrow(() -> new RuntimeException(
                        "No active session found for today. Please start work first."));
    }

    private void validateEmployeeTenant(Long employeeId, String tenantCode) {
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        if (tenantCode == null || !tenantCode.equals(employee.getTenantCode())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Employee does not belong to the requested tenant");
        }
    }

    private User validateEmployeeAccess(Long employeeId) {
        if (employeeId == null) throw new IllegalArgumentException("Employee is required");
        User actor = userService.getCurrentUser();
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return employee;
        if (!java.util.Objects.equals(actor.getTenantCode(), employee.getTenantCode())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Employee is outside your tenant");
        }
        if (actor.getRole() == User.Role.EMPLOYEE) {
            if (!actor.getId().equals(employeeId)) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Employees can access only their own attendance");
            }
        } else if (actor.getCompanyId() == null
                || !actor.getCompanyId().equals(employee.getCompanyId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Employee is outside your company");
        }
        return employee;
    }

    private void validateCompanyScope(String tenantCode, Long companyId) {
        User actor = userService.getCurrentUser();
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return;
        if (actor.getRole() == User.Role.EMPLOYEE
                || tenantCode == null
                || !tenantCode.equals(actor.getTenantCode())
                || companyId == null
                || !companyId.equals(actor.getCompanyId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Attendance data is limited to your company");
        }
    }

    private Map<String, Object> buildMonthlyAttendanceSummary(
            List<AttendanceSession> sessions,
            List<Leave> approvedLeaves,
            Integer year, Integer month,
            LocalDate startDate, LocalDate endDate) {

        int  totalCalDays = startDate.lengthOfMonth();
        long weekendDays  = startDate.datesUntil(endDate.plusDays(1))
                .filter(d -> d.getDayOfWeek() == DayOfWeek.SATURDAY
                        || d.getDayOfWeek() == DayOfWeek.SUNDAY)
                .count();
        long workingDays  = totalCalDays - weekendDays;

        long fullDays = sessions.stream()
                .filter(s -> s.getInternalWorkSeconds() != null
                        && s.getInternalWorkSeconds() >= FULL_DAY_CREDIT_SECONDS)
                .map(s -> s.getStartTime().toLocalDate()).distinct().count();
        long halfDays = sessions.stream()
                .filter(s -> s.getInternalWorkSeconds() != null
                        && s.getInternalWorkSeconds() >= HALF_DAY_CREDIT_SECONDS
                        && s.getInternalWorkSeconds() < FULL_DAY_CREDIT_SECONDS)
                .map(s -> s.getStartTime().toLocalDate()).distinct().count();
        long leaveDays = approvedLeaves.stream()
                .mapToLong(l -> {
                    LocalDate ls = l.getStartDate().isBefore(startDate) ? startDate : l.getStartDate();
                    LocalDate le = l.getEndDate().isAfter(endDate)     ? endDate   : l.getEndDate();
                    return ChronoUnit.DAYS.between(ls, le) + 1;
                }).sum();
        long partialDays = sessions.stream()
                .filter(s -> s.getInternalWorkSeconds() != null
                        && s.getInternalWorkSeconds() > 0
                        && s.getInternalWorkSeconds() < HALF_DAY_CREDIT_SECONDS)
                .map(s -> s.getStartTime().toLocalDate()).distinct().count();

        LocalDate today      = LocalDate.now();
        LocalDate cutoff     = endDate.isAfter(today) ? today : endDate;
        long pastWorkingDays = startDate.datesUntil(cutoff.plusDays(1))
                .filter(d -> d.getDayOfWeek() != DayOfWeek.SATURDAY
                        && d.getDayOfWeek() != DayOfWeek.SUNDAY)
                .count();
        long absentDays = Math.max(
                0, pastWorkingDays - fullDays - halfDays - partialDays - leaveDays);

        int    totalIntSecs  = sessions.stream()
                .filter(s -> s.getInternalWorkSeconds() != null)
                .mapToInt(AttendanceSession::getInternalWorkSeconds).sum();
        double totalWorkHrs  = totalIntSecs / 3600.0;
        long   daysWorked    = fullDays + halfDays + partialDays;
        double avgWorkHrs    = daysWorked > 0 ? totalWorkHrs / daysWorked : 0;
        double effectiveDays = fullDays + (halfDays * 0.5) + (partialDays * 0.25);

        Map<String, Object> s = new HashMap<>();
        s.put("year",              year);
        s.put("month",             month);
        s.put("monthName",         startDate.getMonth().toString());
        s.put("totalCalendarDays", totalCalDays);
        s.put("weekendDays",       weekendDays);
        s.put("workingDays",       workingDays);
        s.put("fullDays",          fullDays);
        s.put("halfDays",          halfDays);
        s.put("partialDays",       partialDays);
        s.put("leaveDays",         leaveDays);
        s.put("absentDays",        absentDays);
        s.put("totalWorkHours",    totalWorkHrs);
        s.put("avgWorkHours",      Double.parseDouble(String.format("%.2f", avgWorkHrs)));
        s.put("effectiveDays",     Double.parseDouble(String.format("%.2f", effectiveDays)));
        return s;
    }

    private Map<String, Object> resolveArrangementForDate(Long employeeId, LocalDate date) {
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId).orElse(null);
        if (employee == null || employee.getTenantCode() == null || employee.getCompanyId() == null) return Map.of();
        EmployeeWorkAssignment assignment = assignmentRepository.findEffective(employeeId,
                employee.getTenantCode(), employee.getCompanyId(), date).stream().findFirst().orElse(null);
        if (assignment == null) return Map.of();
        String mode = assignment.getWorkMode();
        Long shiftId = assignment.getShiftId();
        try {
            com.fasterxml.jackson.databind.JsonNode schedule = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(assignment.getScheduleJson());
            boolean dateOverrideApplied = false;
            for (com.fasterxml.jackson.databind.JsonNode override : schedule.path("dateOverrides")) {
                LocalDate from = LocalDate.parse(override.path("from").asText());
                LocalDate to = override.hasNonNull("to") && !override.path("to").asText().isBlank()
                        ? LocalDate.parse(override.path("to").asText()) : from;
                if (!date.isBefore(from) && !date.isAfter(to)) {
                    mode = override.path("workMode").asText(mode).toUpperCase(java.util.Locale.ROOT);
                    if (override.hasNonNull("shiftId")) shiftId = override.path("shiftId").asLong();
                    dateOverrideApplied = true;
                    break;
                }
            }
            if (!dateOverrideApplied && "HYBRID".equals(assignment.getWorkMode())) {
                com.fasterxml.jackson.databind.JsonNode day = schedule.path(date.getDayOfWeek().name());
                String dailyMode = day.isObject() ? day.path("workMode").asText(day.path("mode").asText("")) : day.asText("");
                if (!dailyMode.isBlank()) mode = dailyMode.toUpperCase(java.util.Locale.ROOT);
                if (day.isObject() && day.hasNonNull("shiftId")) shiftId = day.path("shiftId").asLong();
            } else if (!dateOverrideApplied && "ROTATIONAL".equals(assignment.getWorkMode())) {
                com.fasterxml.jackson.databind.JsonNode rotation = schedule.path("rotation");
                if (rotation.isArray() && !rotation.isEmpty()) {
                    LocalDate anchor = schedule.hasNonNull("anchorDate")
                            ? LocalDate.parse(schedule.path("anchorDate").asText()) : assignment.getEffectiveFrom();
                    com.fasterxml.jackson.databind.JsonNode entry = rotation.get(WorkArrangementService.weeklyRotationIndex(anchor, date, rotation.size()));
                    mode = entry.path("workMode").asText(entry.path("mode").asText(mode)).toUpperCase(java.util.Locale.ROOT);
                    if (entry.hasNonNull("shiftId")) shiftId = entry.path("shiftId").asLong();
                } else {
                    String dailyMode = schedule.path(date.getDayOfWeek().name()).asText("");
                    if (!dailyMode.isBlank()) mode = dailyMode.toUpperCase(java.util.Locale.ROOT);
                }
            }
        } catch (Exception ignored) { }
        Map<String, Object> result = new HashMap<>();
        result.put("workMode", mode);
        if (shiftId != null) result.put("shiftId", shiftId);
        return result;
    }

    private List<Map<String, Object>> buildDailyRecords(Long employeeId,
            List<AttendanceSession> sessions,
            List<Leave> approvedLeaves,
            LocalDate startDate, LocalDate endDate) {

        Map<LocalDate, AttendanceSession> byDate = sessions.stream()
                .filter(s -> s.getStartTime() != null)
                .collect(Collectors.toMap(
                        s -> s.getStartTime().toLocalDate(), s -> s, (a, b) -> a));
        List<Long> sessionIds = sessions.stream().map(AttendanceSession::getId).filter(java.util.Objects::nonNull).collect(Collectors.toList());
        Map<Long, List<Break>> breaksBySession = sessionIds.isEmpty() ? new HashMap<>()
                : breakRepository.findAllBySessionIdIn(sessionIds).stream()
                        .collect(Collectors.groupingBy(Break::getSessionId));

        List<Map<String, Object>> records = new ArrayList<>();
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            final LocalDate currentDate = d;
            Map<String, Object> rec = new HashMap<>();
            rec.put("date",      d.toString());
            rec.put("dayOfWeek", d.getDayOfWeek().toString());
            rec.putAll(resolveArrangementForDate(employeeId, d));
            User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId).orElse(null);
            if (employee != null && employee.getTenantCode() != null && employee.getCompanyId() != null) {
                companyHolidayRepository.findByTenantCodeAndCompanyIdAndActiveTrue(employee.getTenantCode(), employee.getCompanyId())
                        .stream().filter(h -> h.getHolidayDate().equals(currentDate) || (h.isRepeatsAnnually()
                                && h.getHolidayDate().getMonth() == currentDate.getMonth()
                                && h.getHolidayDate().getDayOfMonth() == currentDate.getDayOfMonth()))
                        .findFirst().ifPresent(h -> rec.put("holidayName", h.getHolidayName()));
            }
            boolean isWknd   = isWeeklyOff(employeeId, d);
            boolean isFuture  = d.isAfter(LocalDate.now());
            final LocalDate fd = d;
            boolean isLeave   = approvedLeaves.stream().anyMatch(l ->
                    !fd.isBefore(l.getStartDate()) && !fd.isAfter(l.getEndDate()));

            AttendanceSession ses = byDate.get(d);
            if (ses != null) {
                int intSec = ses.getInternalWorkSeconds() != null ? ses.getInternalWorkSeconds() : 0;
                double hrs = intSec / 3600.0;
                rec.put("startTime", ses.getStartTime());
                rec.put("endTime", ses.getEndTime());
                rec.put("workHours", Double.parseDouble(String.format("%.2f", hrs)));
                rec.put("internalSeconds", intSec);
                rec.put("attendanceStatus", ses.getStatus() == null ? null : ses.getStatus().name());
                rec.put("workMode", ses.getWorkMode());
                rec.put("shiftId", ses.getShiftId());
                rec.put("officeId", ses.getOfficeId());
                rec.put("scheduledShiftStart", ses.getScheduledShiftStart());
                rec.put("scheduledShiftEnd", ses.getScheduledShiftEnd());
                rec.put("checkInLatitude", ses.getCheckInLatitude());
                rec.put("checkInLongitude", ses.getCheckInLongitude());
                rec.put("checkInAccuracyMeters", ses.getCheckInAccuracyMeters());
                rec.put("checkInDistanceMeters", ses.getCheckInDistanceMeters());
                rec.put("checkOutLatitude", ses.getCheckOutLatitude());
                rec.put("checkOutLongitude", ses.getCheckOutLongitude());
                List<Break> sessionBreaks = breaksBySession.getOrDefault(ses.getId(), java.util.Collections.emptyList());
                rec.put("breaks", sessionBreaks.stream().map(b -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("start", b.getBreakStart());
                    item.put("end", b.getBreakEnd());
                    item.put("durationSeconds", b.getDurationSeconds());
                    return item;
                }).toList());
                int breakSeconds = sessionBreaks.stream()
                        .mapToInt(b -> b.getDurationSeconds() != null ? b.getDurationSeconds()
                                : (b.getBreakStart() != null && ses.getStatus() == AttendanceSession.AttendanceStatus.ON_BREAK
                                        ? (int) ChronoUnit.SECONDS.between(b.getBreakStart(), LocalDateTime.now()) : 0))
                        .sum();
                rec.put("breakSeconds", breakSeconds);
                if (ses.getStatus() == AttendanceSession.AttendanceStatus.WORKING) {
                    rec.put("type", "WORKING"); rec.put("effectiveValue", 0.0);
                } else if (ses.getStatus() == AttendanceSession.AttendanceStatus.ON_BREAK) {
                    rec.put("type", "ON_BREAK"); rec.put("effectiveValue", 0.0);
                } else if (ses.getStatus() == AttendanceSession.AttendanceStatus.LATE) {
                    rec.put("type", "LATE"); rec.put("effectiveValue", 0.0);
                } else if (ses.getStatus() == AttendanceSession.AttendanceStatus.HOLIDAY) {
                    rec.put("type", "HOLIDAY"); rec.put("effectiveValue", 0.0);
                } else if (ses.getStatus() == AttendanceSession.AttendanceStatus.WEEK_OFF) {
                    rec.put("type", "WEEKEND"); rec.put("effectiveValue", 0.0);
                } else if (ses.getStatus() == AttendanceSession.AttendanceStatus.LEAVE) {
                    rec.put("type", "LEAVE"); rec.put("effectiveValue", 0.0);
                } else if (intSec >= FULL_DAY_CREDIT_SECONDS) {
                    rec.put("type", "FULL_DAY"); rec.put("effectiveValue", 1.0);
                } else if (intSec >= HALF_DAY_CREDIT_SECONDS) {
                    rec.put("type", "HALF_DAY"); rec.put("effectiveValue", 0.5);
                } else if (intSec > 0) {
                    rec.put("type", "PARTIAL"); rec.put("effectiveValue", 0.25);
                } else {
                    rec.put("type", "ABSENT"); rec.put("effectiveValue", 0.0);
                }
            } else if (isLeave)  { rec.put("type", "LEAVE");   rec.put("effectiveValue", 0.0); }
            else if (isCompanyHoliday(employeeId, d)) { rec.put("type", "HOLIDAY"); rec.put("effectiveValue", 0.0); }
            else if (isWknd)    { rec.put("type", "WEEKEND"); rec.put("effectiveValue", 0.0); }
            else if (isFuture)  { rec.put("type", "UPCOMING");rec.put("effectiveValue", 0.0); }
            else                { rec.put("type", "ABSENT");  rec.put("effectiveValue", 0.0); }
            records.add(rec);
        }
        return records;
    }

    private void applyCalendarColors(Map<String, Object> m, String status) {
        switch (status) {
            case "FULL":             set(m,"FULL",             "#16A34A","#FFFFFF"); break;
            case "HALF":             set(m,"HALF",             "#F97316","#FFFFFF"); break;
            case "PARTIAL":          set(m,"PARTIAL",          "#F59E0B","#000000"); break;
            case "WORKING":          set(m,"WORKING",          "#0EA5E9","#FFFFFF"); break;
            case "ON_BREAK":         set(m,"ON_BREAK",         "#06B6D4","#FFFFFF"); break;
            case "LEAVE":            set(m,"LEAVE",            "#FACC15","#000000"); break;
            case "COMPENSATION_OFF": set(m,"COMPENSATION_OFF", "#2563EB","#FFFFFF"); break;
            case "HOLIDAY_WORK":     set(m,"HOLIDAY_WORK",     "#7C3AED","#FFFFFF"); break;
            case "HOLIDAY":          set(m,"HOLIDAY",          "#374151","#FFFFFF"); break;
            case "WEEKLY_OFF":       set(m,"WEEKLY_OFF",       "#CBD5E1","#475569"); break;
            case "UPCOMING":         set(m,"UPCOMING",         "#E5E7EB","#6B7280"); break;
            default:                 set(m,"ABSENT",           "#DC2626","#FFFFFF"); break;
        }
    }

    private void set(Map<String,Object> m, String st, String bg, String txt) {
        m.put("status",      st);
        m.put("displayText", st);
        m.put("statusColor", bg);
        m.put("textColor",   txt);
    }

    private long toLong(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try { return Long.parseLong(v.toString()); } catch (Exception e) { return 0L; }
    }

    private double toDouble(Object v) {
        if (v == null) return 0.0;
        if (v instanceof Number) return ((Number) v).doubleValue();
        try { return Double.parseDouble(v.toString()); } catch (Exception e) { return 0.0; }
    }
}
