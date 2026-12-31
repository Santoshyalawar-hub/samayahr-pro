package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import com.samayahr.entity.OfficeLocation;
import com.samayahr.entity.AttendanceSession;
import com.samayahr.entity.Break;
import com.samayahr.entity.EmployeeWorkAssignment;
import com.samayahr.entity.EmployeeTemporaryWorkLocation;
import com.samayahr.entity.TenantWorkPolicy;
import com.samayahr.entity.User;
import com.samayahr.repository.AttendanceSessionRepository;
import com.samayahr.repository.BreakRepository;
import com.samayahr.repository.UserRepository;
import com.samayahr.repository.EmployeeWorkAssignmentRepository;
import com.samayahr.repository.CompanyHolidayRepository;
import com.samayahr.repository.LeaveRepository;
import com.samayahr.repository.OfficeLocationRepository;
import com.samayahr.repository.TenantWorkPolicyRepository;
import com.samayahr.repository.EmployeeTemporaryWorkLocationRepository;

import static org.mockito.Mockito.mock;

class AttendanceGeofenceTest {
    private final AttendanceService service = new AttendanceService();
    private final UserService userService = mock(UserService.class);
    private final TenantWorkPolicyRepository policyRepository = mock(TenantWorkPolicyRepository.class);
    private final OfficeLocationRepository officeRepository = mock(OfficeLocationRepository.class);
    private final AttendanceSessionRepository sessionRepository = mock(AttendanceSessionRepository.class);
    private final BreakRepository breakRepository = mock(BreakRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final EmployeeWorkAssignmentRepository assignmentRepository = mock(EmployeeWorkAssignmentRepository.class);
    private final EmployeeTemporaryWorkLocationRepository temporaryLocationRepository = mock(EmployeeTemporaryWorkLocationRepository.class);
    private final CompanyHolidayRepository holidayRepository = mock(CompanyHolidayRepository.class);
    private final User employee = user(9L, User.Role.EMPLOYEE);
    private final OfficeLocation office = office(21L, 12.0, 77.0, 100);
    private TenantWorkPolicy policy;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "userService", userService);
        ReflectionTestUtils.setField(service, "workPolicyRepository", policyRepository);
        ReflectionTestUtils.setField(service, "officeLocationRepository", officeRepository);
        ReflectionTestUtils.setField(service, "attendanceSessionRepository", sessionRepository);
        ReflectionTestUtils.setField(service, "breakRepository", breakRepository);
        ReflectionTestUtils.setField(service, "userRepository", userRepository);
        ReflectionTestUtils.setField(service, "assignmentRepository", assignmentRepository);
        ReflectionTestUtils.setField(service, "temporaryWorkLocationRepository", temporaryLocationRepository);
        ReflectionTestUtils.setField(service, "companyHolidayRepository", holidayRepository);
        ReflectionTestUtils.setField(service, "leaveRepository", mock(LeaveRepository.class));
        policy = new TenantWorkPolicy();
        policy.setTenantCode("tenant-a");
        policy.setCompanyId(5L);
        policy.setGeofenceEnabled(true);
        policy.setDefaultGeofenceRadiusMeters(100);
        when(userService.getCurrentUser()).thenReturn(employee);
        when(userRepository.findByIdAndDeletedAtIsNull(9L)).thenReturn(Optional.of(employee));
        when(userRepository.findByIdAndDeletedAtIsNullForUpdate(9L)).thenReturn(Optional.of(employee));
        when(policyRepository.findByTenantCodeAndCompanyId("tenant-a", 5L)).thenReturn(Optional.of(policy));
        when(officeRepository.findByTenantCodeAndCompanyIdOrderByOfficeNameAsc("tenant-a", 5L)).thenReturn(List.of(office));
        when(officeRepository.findByIdAndTenantCodeAndCompanyId(21L, "tenant-a", 5L)).thenReturn(Optional.of(office));
        when(temporaryLocationRepository.findFirstByTenantCodeAndCompanyIdAndEmployeeIdAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
                org.mockito.ArgumentMatchers.eq("tenant-a"), org.mockito.ArgumentMatchers.eq(5L), org.mockito.ArgumentMatchers.eq(9L),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(Optional.empty());
    }

    @Test
    void employeeInsidePermittedRadiusIsAccepted() {
        assertDoesNotThrow(() -> validate("WFO", 12.0, 77.0001, 10.0));
    }

    @Test
    void employeeOutsidePermittedRadiusIsRejected() {
        assertThrows(AccessDeniedException.class, () -> validate("WFO", 12.01, 77.0, 10.0));
    }

    @Test
    void assignedOfficeMustBeTheOfficeThatIsChecked() {
        assertThrows(IllegalStateException.class, () -> service.validateEmployeeAttendanceLocation(
                employee, 999L, "WFO", LocalDate.now(), 12.0, 77.0, 10.0));
    }

    @Test
    void missingGpsAndPoorAccuracyAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> validate("WFO", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> validate("WFO", 12.0, 77.0, 101.0));
    }

    @Test
    void invalidCoordinatesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> validate("WFO", 91.0, 77.0, 10.0));
        assertThrows(IllegalArgumentException.class, () -> validate("WFO", Double.NaN, 77.0, 10.0));
    }

    @Test
    void disabledCompanyPolicyDoesNotRequireGps() {
        policy.setGeofenceEnabled(false);
        assertDoesNotThrow(() -> validate("WFO", null, null, null));
    }

    @Test
    void wfhDoesNotRequireOfficeGpsWhenCompanyGeofenceIsEnabled() {
        assertDoesNotThrow(() -> validate("WFH", null, null, null));
    }

    @Test
    void hybridWfoDayEnforcesOfficeGeofenceAndHybridWfhDayDoesNot() {
        assertDoesNotThrow(() -> validate("WFO", 12.0, 77.0001, 10.0));
        assertThrows(AccessDeniedException.class, () -> validate("WFO", 12.01, 77.0, 10.0));
        assertDoesNotThrow(() -> validate("WFH", null, null, null));
    }

    @Test
    void hybridOffDayKeepsExistingOffDayAttendanceBehaviorWithoutOfficeGps() {
        EmployeeWorkAssignment assignment = assignmentForToday("OFF");
        AttendanceSession session = startAssigned(assignment, null, null, null);
        assertEquals("OFF", session.getWorkMode());
        assertEquals(null, session.getCheckInLatitude());
    }

    @Test
    void temporaryLocationTakesPrecedenceForWfhAndUsesItsOwnRadius() {
        EmployeeTemporaryWorkLocation temporary = new EmployeeTemporaryWorkLocation();
        temporary.setLatitude(BigDecimal.valueOf(13));
        temporary.setLongitude(BigDecimal.valueOf(78));
        temporary.setRadiusMeters(50);
        when(temporaryLocationRepository.findFirstByTenantCodeAndCompanyIdAndEmployeeIdAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
                "tenant-a", 5L, 9L, LocalDate.now(), LocalDate.now())).thenReturn(Optional.of(temporary));
        assertDoesNotThrow(() -> validate("WFH", 13.0, 78.0001, 10.0));
        assertThrows(AccessDeniedException.class, () -> validate("WFH", 13.0, 78.001, 10.0));
        assertThrows(IllegalArgumentException.class, () -> validate("OFF", null, null, null));
    }

    @Test
    void temporaryLocationIsGatedByCompanySwitchButNotOfficeSwitch() {
        EmployeeTemporaryWorkLocation temporary = new EmployeeTemporaryWorkLocation();
        temporary.setLatitude(BigDecimal.valueOf(13));
        temporary.setLongitude(BigDecimal.valueOf(78));
        temporary.setRadiusMeters(50);
        when(temporaryLocationRepository.findFirstByTenantCodeAndCompanyIdAndEmployeeIdAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
                "tenant-a", 5L, 9L, LocalDate.now(), LocalDate.now())).thenReturn(Optional.of(temporary));
        office.setGeofenceEnabled(false);
        assertDoesNotThrow(() -> validate("WFH", 13.0, 78.0001, 10.0));
        assertDoesNotThrow(() -> validate("WFO", 13.0, 78.0001, 10.0));
        when(temporaryLocationRepository.findFirstByTenantCodeAndCompanyIdAndEmployeeIdAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
                "tenant-a", 5L, 9L, LocalDate.now(), LocalDate.now())).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> validate("WFO", null, null, null));
        policy.setGeofenceEnabled(false);
        assertDoesNotThrow(() -> validate("WFH", null, null, null));
    }

    @Test
    void administrativeRoleIsNotGeofenced() {
        for (User.Role role : List.of(User.Role.GLOBAL_ADMIN, User.Role.SUPER_ADMIN,
                User.Role.COMPANY_ADMIN, User.Role.ADMIN)) {
            when(userService.getCurrentUser()).thenReturn(user(30L, role));
            assertDoesNotThrow(() -> validate("WFO", null, null, null));
        }
    }

    @Test
    void allFourEmployeeAttendanceActionsAcceptValidGpsInSequence() {
        EmployeeWorkAssignment assignment = new EmployeeWorkAssignment();
        assignment.setId(44L);
        assignment.setEmployeeId(employee.getId());
        assignment.setTenantCode(employee.getTenantCode());
        assignment.setCompanyId(employee.getCompanyId());
        assignment.setWorkMode("WFH");
        assignment.setEffectiveFrom(LocalDate.now());
        when(assignmentRepository.findEffective(employee.getId(), employee.getTenantCode(), employee.getCompanyId(), LocalDate.now()))
                .thenReturn(List.of(assignment), List.of());
        when(sessionRepository.findActiveSessionByEmployeeId(employee.getId())).thenReturn(Optional.empty());
        when(sessionRepository.findByEmployeeIdAndDate(org.mockito.ArgumentMatchers.eq(employee.getId()), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new ArrayList<>());
        when(sessionRepository.save(org.mockito.ArgumentMatchers.any(AttendanceSession.class))).thenAnswer(invocation -> {
            AttendanceSession saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(77L);
            return saved;
        });
        when(breakRepository.findActiveBreakBySessionId(org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(Optional.empty());
        when(breakRepository.findBySessionId(org.mockito.ArgumentMatchers.anyLong())).thenReturn(List.of());
        when(breakRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(holidayRepository.findByTenantCodeAndCompanyIdAndActiveTrue("tenant-a", 5L)).thenReturn(List.of());

        AttendanceSession session = service.startWork(employee.getId(), null, null, null);
        when(sessionRepository.findActiveSessionByEmployeeIdForUpdate(employee.getId())).thenReturn(Optional.of(session));
        Break breakEntry = new Break();
        breakEntry.setSessionId(session.getId());
        breakEntry.setBreakStart(LocalDateTime.now());
        when(breakRepository.findActiveBreakBySessionId(session.getId()))
                .thenReturn(Optional.of(breakEntry), Optional.empty());

        service.startBreak(employee.getId(), null, null, null);
        service.resumeWork(employee.getId(), null, null, null);
        service.endWork(employee.getId(), null, null, null);
    }

    @Test
    void hybridScheduleResolvesWfoAndWfhModesForToday() {
        EmployeeWorkAssignment wfo = assignmentForToday("WFO");
        AttendanceSession officeSession = startAssigned(wfo, 12.0, 77.0001, 10.0);
        assertEquals("WFO", officeSession.getWorkMode());

        EmployeeWorkAssignment wfh = assignmentForToday("WFH");
        AttendanceSession homeSession = startAssigned(wfh, null, null, null);
        assertEquals("WFH", homeSession.getWorkMode());
        assertEquals(null, homeSession.getCheckInLatitude());
    }

    private void validate(String effectiveMode, Double latitude, Double longitude, Double accuracy) {
        service.validateEmployeeAttendanceLocation(employee, office.getId(), effectiveMode, latitude, longitude, accuracy);
    }

    private EmployeeWorkAssignment assignmentForToday(String dailyMode) {
        EmployeeWorkAssignment assignment = new EmployeeWorkAssignment();
        assignment.setId(44L);
        assignment.setEmployeeId(employee.getId());
        assignment.setTenantCode(employee.getTenantCode());
        assignment.setCompanyId(employee.getCompanyId());
        assignment.setWorkMode("HYBRID");
        assignment.setEffectiveFrom(LocalDate.now());
        assignment.setPrimaryOfficeId(office.getId());
        assignment.setScheduleJson("{\"" + LocalDate.now().getDayOfWeek().name() + "\":\"" + dailyMode + "\"}");
        return assignment;
    }

    private AttendanceSession startAssigned(EmployeeWorkAssignment assignment, Double latitude, Double longitude, Double accuracy) {
        when(assignmentRepository.findEffective(employee.getId(), employee.getTenantCode(), employee.getCompanyId(), LocalDate.now()))
                .thenReturn(List.of(assignment));
        when(sessionRepository.findActiveSessionByEmployeeId(employee.getId())).thenReturn(Optional.empty());
        when(sessionRepository.findByEmployeeIdAndDate(org.mockito.ArgumentMatchers.eq(employee.getId()), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new ArrayList<>());
        when(sessionRepository.save(org.mockito.ArgumentMatchers.any(AttendanceSession.class))).thenAnswer(invocation -> {
            AttendanceSession saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(77L);
            return saved;
        });
        when(holidayRepository.findByTenantCodeAndCompanyIdAndActiveTrue("tenant-a", 5L)).thenReturn(List.of());
        return service.startWork(employee.getId(), latitude, longitude, accuracy);
    }

    private static User user(Long id, User.Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setTenantCode("tenant-a");
        user.setCompanyId(5L);
        return user;
    }

    private static OfficeLocation office(Long id, double latitude, double longitude, int radius) {
        OfficeLocation office = new OfficeLocation();
        office.setId(id);
        office.setTenantCode("tenant-a");
        office.setCompanyId(5L);
        office.setOfficeName("Main Office");
        office.setLatitude(BigDecimal.valueOf(latitude));
        office.setLongitude(BigDecimal.valueOf(longitude));
        office.setGeofenceRadiusMeters(radius);
        office.setGeofenceEnabled(true);
        office.setActive(true);
        return office;
    }
}
