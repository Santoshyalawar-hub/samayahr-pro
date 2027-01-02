package com.samayahr.service;


import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.samayahr.dto.request.BulkActionRequest;
import com.samayahr.dto.request.ManualAttendanceRequest;
import com.samayahr.dto.response.DashboardStatsResponse;
import com.samayahr.entity.AttendanceSession;
import com.samayahr.entity.Break;
import com.samayahr.entity.CorrectionRequest;
import com.samayahr.entity.Leave;
import com.samayahr.entity.Timesheet;
import com.samayahr.entity.User;
import com.samayahr.repository.AttendanceSessionRepository;
import com.samayahr.repository.BreakRepository;
import com.samayahr.repository.CorrectionRequestRepository;
import com.samayahr.repository.LeaveRepository;
import com.samayahr.repository.TimesheetRepository;
import com.samayahr.repository.UserRepository;

@Service
public class AdminAttendanceService {
    
    private  AttendanceSessionRepository attendanceSessionRepository;
    private  BreakRepository breakRepository;
    private  LeaveRepository leaveRepository;
    private  CorrectionRequestRepository correctionRequestRepository;
    private  UserRepository userRepository;
    private  TimesheetRepository timesheetRepository;

    @Autowired
    private UserService userService;

    @Autowired(required = false)
    private LeaveBalanceService leaveBalanceService;

    @Autowired
    public AdminAttendanceService(
            AttendanceSessionRepository attendanceSessionRepository,
            BreakRepository breakRepository,
            LeaveRepository leaveRepository,
            CorrectionRequestRepository correctionRequestRepository,
            UserRepository userRepository,
            TimesheetRepository timesheetRepository
    ) {
        this.attendanceSessionRepository = attendanceSessionRepository;
        this.breakRepository = breakRepository;
        this.leaveRepository = leaveRepository;
        this.correctionRequestRepository = correctionRequestRepository;
        this.userRepository = userRepository;
        this.timesheetRepository = timesheetRepository;
    }
    

    public DashboardStatsResponse getDashboardStats() {
        DashboardStatsResponse stats = new DashboardStatsResponse();
        
        // Total employees
        long totalEmployees = userRepository.countByRole(User.Role.EMPLOYEE);
        stats.setTotalEmployees(totalEmployees);
        
        // Present today
        long presentToday = attendanceSessionRepository.countPresentToday();
        stats.setPresentToday(presentToday);
        
        // On break
        long onBreak = breakRepository.countActiveBreaks();
        stats.setOnBreak(onBreak);
        
        // Working now
        long workingNow = attendanceSessionRepository.countByStatusToday(
            AttendanceSession.AttendanceStatus.WORKING
        );
        stats.setWorkingNow(workingNow);
        
        // Late today
        long lateToday = attendanceSessionRepository.countByStatusToday(
            AttendanceSession.AttendanceStatus.LATE
        );
        stats.setLateToday(lateToday);
        
        // Absent
        stats.setAbsentToday(totalEmployees - presentToday);
        
        // Pending requests
        long pendingLeaves = leaveRepository.countPendingLeaves();
        long pendingCorrections = correctionRequestRepository.countPendingCorrections();
        stats.setPendingRequests(pendingLeaves + pendingCorrections);
        
        return stats;
    }
    

    @Transactional
    public void applyLeave(Long employeeId, LocalDate startDate, LocalDate endDate, 
                          String leaveType, String reason) {
        // Validate employee exists
        User employee = userRepository.findById(employeeId)
            .orElseThrow(() -> new RuntimeException("Employee not found with ID: " + employeeId));
        validateEmployeeAccess(employee);
        
        // Create attendance sessions for each day in the date range
        LocalDate currentDate = startDate;
        while (!currentDate.isAfter(endDate)) {
            // Check if session already exists for this date
            List<AttendanceSession> existingSessions = attendanceSessionRepository
                .findByEmployeeIdAndDate(employeeId, currentDate);
            
            if (existingSessions.isEmpty()) {
                // Create new session
                AttendanceSession session = new AttendanceSession();
                session.setEmployeeId(employeeId);
                session.setStartTime(currentDate.atStartOfDay());
                session.setEndTime(currentDate.atTime(23, 59, 59));
                session.setStatus(AttendanceSession.AttendanceStatus.LEAVE);
                session.setTotalSeconds(0);
                
                attendanceSessionRepository.save(session);
            }
            
            currentDate = currentDate.plusDays(1);
        }
        
        // Also create leave record
        Leave leave = new Leave();
        leave.setUserId(employeeId);
        leave.setLeaveType(leaveType);
        leave.setStartDate(startDate);
        leave.setEndDate(endDate);
        leave.setTotalDays((int) ChronoUnit.DAYS.between(startDate, endDate) + 1);
        leave.setReason(reason);
        leave.setStatus(Leave.LeaveStatus.APPROVED);
        
        leaveRepository.save(leave);
    }
    

    @Transactional
    public void applyLeaveAll(LocalDate startDate, LocalDate endDate, 
                             String leaveType, String reason) {
        User actor = userService.getCurrentUser();
        List<User> employees = actor.getRole() == User.Role.GLOBAL_ADMIN
                ? userRepository.findByRole(User.Role.EMPLOYEE)
                : userRepository.findEmployeesByTenantCompany(
                        actor.getTenantCode(), actor.getCompanyId());
        
        for (User employee : employees) {
            applyLeave(employee.getId(), startDate, endDate, leaveType, reason);
        }
    }
    

    @Transactional
    public void forcePunchIn(Long employeeId, LocalDateTime timestamp) {
        // Validate employee exists
        User employee = userRepository.findById(employeeId)
            .orElseThrow(() -> new RuntimeException("Employee not found with ID: " + employeeId));
        validateEmployeeAccess(employee);
        
        Optional<AttendanceSession> activeSession = attendanceSessionRepository
            .findActiveSessionByEmployeeId(employeeId);
        
        if (activeSession.isPresent()) {
            throw new RuntimeException("Active session already exists for employee");
        }
        
        AttendanceSession session = new AttendanceSession();
        session.setEmployeeId(employeeId);
        session.setStartTime(timestamp != null ? timestamp : LocalDateTime.now());
        session.setStatus(AttendanceSession.AttendanceStatus.WORKING);
        
        attendanceSessionRepository.save(session);
    }
    

    @Transactional
    public void forcePunchOut(Long employeeId, LocalDateTime timestamp) {
        // Validate employee exists
        User employee = userRepository.findById(employeeId)
            .orElseThrow(() -> new RuntimeException("Employee not found with ID: " + employeeId));
        validateEmployeeAccess(employee);
        
        AttendanceSession session = attendanceSessionRepository
            .findActiveSessionByEmployeeId(employeeId)
            .orElseThrow(() -> new RuntimeException("No active session found for employee"));
        
        LocalDateTime endTime = timestamp != null ? timestamp : LocalDateTime.now();
        session.setEndTime(endTime);
        session.setTotalSeconds((int) ChronoUnit.SECONDS.between(session.getStartTime(), endTime));
        session.setStatus(AttendanceSession.AttendanceStatus.COMPLETED);
        
        attendanceSessionRepository.save(session);
    }
    

    public List<Map<String, Object>> getLiveAttendance() {
        List<User> allEmployees = scopedEmployees();
        java.util.Set<Long> employeeIds = allEmployees.stream().map(User::getId)
                .collect(java.util.stream.Collectors.toSet());
        List<AttendanceSession> todaySessions = attendanceSessionRepository.findTodaysSessions().stream()
                .filter(session -> employeeIds.contains(session.getEmployeeId())).toList();
        
        List<Map<String, Object>> liveData = new ArrayList<>();
        
        for (User employee : allEmployees) {
            Map<String, Object> employeeData = new HashMap<>();
            employeeData.put("employeeId", employee.getId());
            employeeData.put("employeeCode", employee.getEmployeeId());
            employeeData.put("employeeName", employee.getFullName());
            employeeData.put("email", employee.getEmail());
            
            // Find today's session for this employee
            Optional<AttendanceSession> sessionOpt = todaySessions.stream()
                .filter(s -> s.getEmployeeId().equals(employee.getId()))
                .findFirst();
            
            if (sessionOpt.isPresent()) {
                AttendanceSession session = sessionOpt.get();
                employeeData.put("status", session.getStatus().name());
                employeeData.put("startTime", session.getStartTime());
                employeeData.put("endTime", session.getEndTime());
                
                // Calculate work duration
                if (session.getTotalSeconds() != null) {
                    employeeData.put("workDuration", formatDuration(session.getTotalSeconds()));
                } else if (session.getStartTime() != null) {
                    int seconds = (int) ChronoUnit.SECONDS.between(session.getStartTime(), LocalDateTime.now());
                    employeeData.put("workDuration", formatDuration(seconds));
                }
                
                // Get break info
                List<Break> breaks = breakRepository.findBySessionId(session.getId());
                int totalBreakSeconds = breaks.stream()
                    .filter(b -> b.getDurationSeconds() != null)
                    .mapToInt(Break::getDurationSeconds)
                    .sum();
                employeeData.put("breakDuration", formatDuration(totalBreakSeconds));
            } else {
                employeeData.put("status", "ABSENT");
                employeeData.put("workDuration", "00:00:00");
                employeeData.put("breakDuration", "00:00:00");
            }
            
            liveData.add(employeeData);
        }
        
        return liveData;
    }
    

    public Map<String, Object> getReports(Integer month, Integer year) {
        LocalDate startDate;
        LocalDate endDate;
        
        if (month != null && year != null) {
            startDate = LocalDate.of(year, month, 1);
            endDate = startDate.withDayOfMonth(startDate.lengthOfMonth());
        } else {
            startDate = LocalDate.now().withDayOfMonth(1);
            endDate = startDate.withDayOfMonth(startDate.lengthOfMonth());
        }
        
        List<User> employees = scopedEmployees();
        List<Map<String, Object>> reports = new ArrayList<>();
        
        for (User employee : employees) {
            List<AttendanceSession> sessions = attendanceSessionRepository
                .findByEmployeeIdAndDateRange(employee.getId(), startDate, endDate);
            
            Map<String, Object> report = new HashMap<>();
            report.put("employeeId", employee.getId());
            report.put("employeeName", employee.getFullName());
            report.put("email", employee.getEmail());
            
            long presentDays = sessions.stream()
                .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.PRESENT ||
                           s.getStatus() == AttendanceSession.AttendanceStatus.COMPLETED)
                .count();
            
            long absentDays = sessions.stream()
                .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.ABSENT)
                .count();
            
            long lateDays = sessions.stream()
                .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.LATE)
                .count();
            
            long leaveDays = sessions.stream()
                .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.LEAVE)
                .count();
            
            int totalWorkSeconds = sessions.stream()
                .filter(s -> s.getTotalSeconds() != null)
                .mapToInt(AttendanceSession::getTotalSeconds)
                .sum();
            
            report.put("presentDays", presentDays);
            report.put("absentDays", absentDays);
            report.put("lateDays", lateDays);
            report.put("leaveDays", leaveDays);
            report.put("totalWorkHours", String.format("%.2f", totalWorkSeconds / 3600.0));
            
            reports.add(report);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("month", month != null ? month : LocalDate.now().getMonthValue());
        result.put("year", year != null ? year : LocalDate.now().getYear());
        result.put("reports", reports);
        
        return result;
    }
    

    public List<Map<String, Object>> getTimesheets() {
        java.util.Set<Long> employeeIds = scopedEmployees().stream().map(User::getId)
                .collect(java.util.stream.Collectors.toSet());
        List<Timesheet> timesheets = timesheetRepository.findAll().stream()
                .filter(timesheet -> employeeIds.contains(timesheet.getEmployeeId())).toList();
        List<Map<String, Object>> result = new ArrayList<>();
        
        for (Timesheet timesheet : timesheets) {
            Map<String, Object> data = new HashMap<>();
            data.put("id", timesheet.getId());
            data.put("employeeId", timesheet.getEmployeeId());
            data.put("sessionId", timesheet.getSessionId());
            data.put("tasks", timesheet.getTasks());
            data.put("remarks", timesheet.getRemarks());
            data.put("submittedAt", timesheet.getSubmittedAt());
            
            // Get employee details
            userRepository.findById(timesheet.getEmployeeId()).ifPresent(user -> {
                data.put("employeeName", user.getFullName());
                data.put("email", user.getEmail());
            });
            
            result.add(data);
        }
        
        return result;
    }
    

    public Map<String, Object> getPendingRequests() {
        List<Leave> pendingLeaves = leaveRepository.findByStatus(Leave.LeaveStatus.PENDING).stream()
                .filter(leave -> isAccessibleEmployee(leave.getUserId())).toList();
        List<CorrectionRequest> pendingCorrections = correctionRequestRepository
                .findByStatus(CorrectionRequest.CorrectionStatus.PENDING).stream()
                .filter(request -> isAccessibleEmployee(request.getUserId())).toList();
        
        Map<String, Object> result = new HashMap<>();
        result.put("pendingLeaves", pendingLeaves);
        result.put("pendingCorrections", pendingCorrections);
        result.put("totalPending", pendingLeaves.size() + pendingCorrections.size());
        
        return result;
    }
    

    @Transactional
    public void approveRequest(Long id, String type) {
        if ("leave".equalsIgnoreCase(type)) {
            Leave leave = leaveRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Leave request not found"));
            User employee = userRepository.findById(leave.getUserId())
                .orElseThrow(() -> new RuntimeException("Employee not found"));
            validateEmployeeAccess(employee);
            if (leave.getStatus() != Leave.LeaveStatus.PENDING)
                throw new IllegalStateException("Only pending leave requests can be approved");
            if (leaveBalanceService == null)
                throw new IllegalStateException("Leave balance service is unavailable");
            leaveBalanceService.deductOnApproval(leave);
            leave.setStatus(Leave.LeaveStatus.APPROVED);
            leaveRepository.save(leave);

            for (LocalDate date = leave.getStartDate(); !date.isAfter(leave.getEndDate()); date = date.plusDays(1)) {
                if (attendanceSessionRepository.findByEmployeeIdAndDate(leave.getUserId(), date).isEmpty()) {
                    AttendanceSession session = new AttendanceSession();
                    session.setEmployeeId(leave.getUserId());
                    session.setStartTime(date.atStartOfDay());
                    session.setEndTime(date.atTime(23, 59, 59));
                    session.setStatus(AttendanceSession.AttendanceStatus.LEAVE);
                    session.setTotalSeconds(0);
                    attendanceSessionRepository.save(session);
                }
            }
        } else if ("correction".equalsIgnoreCase(type)) {
            CorrectionRequest correction = correctionRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Correction request not found"));
            User employee = userRepository.findById(correction.getUserId())
                .orElseThrow(() -> new RuntimeException("Employee not found"));
            validateEmployeeAccess(employee);
            if (correction.getStatus() != CorrectionRequest.CorrectionStatus.PENDING)
                throw new IllegalStateException("Only pending correction requests can be approved");
            correction.setStatus(CorrectionRequest.CorrectionStatus.APPROVED);
            correction.setReviewedBy(userService.getCurrentUser().getId());
            correction.setReviewedAt(LocalDateTime.now());
            correctionRequestRepository.save(correction);
            
            // Apply the correction
            List<AttendanceSession> sessions = attendanceSessionRepository
                .findByEmployeeIdAndDate(correction.getUserId(), correction.getDate());
            
            AttendanceSession session = sessions.isEmpty() ? new AttendanceSession() : sessions.get(0);
            if (sessions.isEmpty()) {
                session.setEmployeeId(correction.getUserId());
                session.setStartTime(correction.getDate().atStartOfDay());
            }
            if ("mark_half_day".equalsIgnoreCase(correction.getRequestedAction())) {
                session.setStatus(AttendanceSession.AttendanceStatus.HALF_DAY);
                session.setInternalWorkSeconds(5 * 60 * 60);
                session.setTotalSeconds(5 * 60 * 60);
            } else {
                session.setStatus(AttendanceSession.AttendanceStatus.PRESENT);
                session.setInternalWorkSeconds(8 * 60 * 60);
                session.setTotalSeconds(8 * 60 * 60);
            }
            attendanceSessionRepository.save(session);
        } else {
            throw new RuntimeException("Invalid request type: " + type);
        }
    }
    

    @Transactional
    public void rejectRequest(Long id, String type, String reason) {
        if ("leave".equalsIgnoreCase(type)) {
            Leave leave = leaveRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Leave request not found"));
            validateEmployeeAccess(userRepository.findById(leave.getUserId())
                .orElseThrow(() -> new RuntimeException("Employee not found")));
            if (leave.getStatus() != Leave.LeaveStatus.PENDING)
                throw new IllegalStateException("Only pending leave requests can be rejected");
            if (leaveBalanceService == null)
                throw new IllegalStateException("Leave balance service is unavailable");
            leaveBalanceService.removeFromPending(leave);
            leave.setStatus(Leave.LeaveStatus.REJECTED);
            leave.setReason(reason);
            leaveRepository.save(leave);
        } else if ("correction".equalsIgnoreCase(type)) {
            CorrectionRequest correction = correctionRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Correction request not found"));
            validateEmployeeAccess(userRepository.findById(correction.getUserId())
                .orElseThrow(() -> new RuntimeException("Employee not found")));
            if (correction.getStatus() != CorrectionRequest.CorrectionStatus.PENDING)
                throw new IllegalStateException("Only pending correction requests can be rejected");
            correction.setStatus(CorrectionRequest.CorrectionStatus.REJECTED);
            correction.setReviewedBy(userService.getCurrentUser().getId());
            correction.setReviewedAt(LocalDateTime.now());
            correction.setReason(reason);
            correctionRequestRepository.save(correction);
        } else {
            throw new RuntimeException("Invalid request type: " + type);
        }
    }
    

    public List<AttendanceSession> getRecords(Long userId, String date, String status, 
                                              String startDate, String endDate) {
        if (userId != null) {
            User employee = userRepository.findById(userId)
                    .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
            validateEmployeeAccess(employee);
        }
        if (userId != null && startDate != null && endDate != null) {
            LocalDate start = LocalDate.parse(startDate);
            LocalDate end = LocalDate.parse(endDate);
            return attendanceSessionRepository.findByEmployeeIdAndDateRange(userId, start, end);
        } else if (userId != null && date != null) {
            LocalDate filterDate = LocalDate.parse(date);
            return attendanceSessionRepository.findByEmployeeIdAndDate(userId, filterDate);
        } else if (startDate != null && endDate != null) {
            // Get all sessions for date range
            LocalDate start = LocalDate.parse(startDate);
            LocalDate end = LocalDate.parse(endDate);
        List<User> employees = scopedEmployees();
            List<AttendanceSession> allSessions = new ArrayList<>();
            for (User employee : employees) {
                allSessions.addAll(attendanceSessionRepository.findByEmployeeIdAndDateRange(employee.getId(), start, end));
            }
            return allSessions;
        } else {
            List<AttendanceSession> sessions = new ArrayList<>();
            for (User employee : scopedEmployees()) {
                sessions.addAll(attendanceSessionRepository.findByEmployeeIdAndDate(
                        employee.getId(), LocalDate.now()));
            }
            return sessions;
        }
    }
    public Map<String, Object> getCalendar(Long userId, Integer year, Integer month) {
        User employee = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        validateEmployeeAccess(employee);
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate = startDate.withDayOfMonth(startDate.lengthOfMonth());
        
        List<AttendanceSession> sessions = attendanceSessionRepository
            .findByEmployeeIdAndDateRange(userId, startDate, endDate);
        
        Map<LocalDate, List<AttendanceSession>> sessionsByDate = sessions.stream()
            .collect(Collectors.groupingBy(session -> session.getStartTime().toLocalDate()));
        
        List<Map<String, Object>> days = new ArrayList<>();
        
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            Map<String, Object> dayData = new HashMap<>();
            dayData.put("date", date.toString());
            
            List<AttendanceSession> daySessions = sessionsByDate.getOrDefault(date, new ArrayList<>());
            
            if (!daySessions.isEmpty()) {
                AttendanceSession session = daySessions.get(0);
                dayData.put("status", session.getStatus().name());
                dayData.put("startTime", session.getStartTime());
                dayData.put("endTime", session.getEndTime());
                
                if (session.getTotalSeconds() != null) {
                    dayData.put("workHours", String.format("%.2f", session.getTotalSeconds() / 3600.0));
                }
            } else {
                dayData.put("status", "ABSENT");
                dayData.put("workHours", "0.00");
            }
            
            days.add(dayData);
        }
        
        Map<String, Object> calendar = new HashMap<>();
        calendar.put("year", year);
        calendar.put("month", month);
        calendar.put("days", days);
        return calendar;
    }

public Map<String, Object> getAttendanceAnalytics() {
    List<User> employees = scopedEmployees();
    java.util.Set<Long> employeeIds = employees.stream().map(User::getId)
            .collect(java.util.stream.Collectors.toSet());
    List<AttendanceSession> todaySessions = attendanceSessionRepository.findTodaysSessions().stream()
            .filter(session -> employeeIds.contains(session.getEmployeeId())).toList();
    long totalEmployees = employees.size();
    
    Map<String, Object> analytics = new HashMap<>();
    
    long present = todaySessions.stream()
        .filter(s -> s.getStatus() != AttendanceSession.AttendanceStatus.ABSENT)
        .map(AttendanceSession::getEmployeeId)
        .distinct()
        .count();
    
    long absent = totalEmployees - present;
    
    long late = todaySessions.stream()
        .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.LATE)
        .count();
    
    long onLeave = todaySessions.stream()
        .filter(s -> s.getStatus() == AttendanceSession.AttendanceStatus.LEAVE)
        .count();
    
    analytics.put("totalEmployees", totalEmployees);
    analytics.put("present", present);
    analytics.put("absent", absent);
    analytics.put("late", late);
    analytics.put("onLeave", onLeave);
    analytics.put("presentPercentage", totalEmployees > 0 ? (present * 100.0 / totalEmployees) : 0);
    
    return analytics;
}


public List<Map<String, Object>> getUsers() {
    List<User> employees = scopedEmployees();
    List<Map<String, Object>> users = new ArrayList<>();
    
    for (User employee : employees) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("id", employee.getId());
        userData.put("fullName", employee.getFullName());
        userData.put("email", employee.getEmail());
        userData.put("phone", employee.getPhone());
        userData.put("role", employee.getRole());
        
        users.add(userData);
    }
    
    return users;
}


@Transactional
public void applyBulkActionForUser(BulkActionRequest request) {
    // Validate employee exists
    User employee = userRepository.findById(request.getEmployeeId())
        .orElseThrow(() -> new RuntimeException("Employee not found with ID: " + request.getEmployeeId()));
    validateEmployeeAccess(employee);
    
    LocalDate startDate = request.getStartDate();
    LocalDate endDate = request.getEndDate();
    
    LocalDate currentDate = startDate;
    while (!currentDate.isAfter(endDate)) {
        // Check if session already exists
        List<AttendanceSession> existingSessions = attendanceSessionRepository
            .findByEmployeeIdAndDate(request.getEmployeeId(), currentDate);
        
        if (!existingSessions.isEmpty()) {
            // Update existing session
            AttendanceSession session = existingSessions.get(0);
            session.setStatus(AttendanceSession.AttendanceStatus.valueOf(request.getStatus()));
            attendanceSessionRepository.save(session);
        } else {
            // Create new session
            AttendanceSession session = new AttendanceSession();
            session.setEmployeeId(request.getEmployeeId());
            session.setStartTime(currentDate.atStartOfDay());
            session.setEndTime(currentDate.atTime(23, 59, 59));
            session.setStatus(AttendanceSession.AttendanceStatus.valueOf(request.getStatus()));
            session.setTotalSeconds(0);
            
            attendanceSessionRepository.save(session);
        }
        
        currentDate = currentDate.plusDays(1);
    }
}


@Transactional
public void applyManualAttendance(Long employeeId, ManualAttendanceRequest request) {
    // The admin "Assign" action is also used to correct an existing day's
    // attendance. Reuse the upsert path so a date range can contain both new
    // and already-recorded days without failing on the first existing session.
    updateManualAttendance(employeeId, request);
}


@Transactional
public void updateManualAttendance(Long employeeId, ManualAttendanceRequest request) {
    // Validate employee exists
    User employee = userRepository.findById(employeeId)
        .orElseThrow(() -> new RuntimeException("Employee not found with ID: " + employeeId));
    validateEmployeeAccess(employee);
    
    // Validate dates
    if (request.getStartDate() == null || request.getEndDate() == null) {
        throw new RuntimeException("Start date and end date are required");
    }
    
    if (request.getStartDate().isAfter(request.getEndDate())) {
        throw new RuntimeException("Start date cannot be after end date");
    }
    
    // Validate status
    try {
        AttendanceSession.AttendanceStatus.valueOf(request.getLeaveType());
    } catch (IllegalArgumentException e) {
        throw new RuntimeException("Invalid attendance status: " + request.getLeaveType());
    }
    
    // Update attendance sessions for each day in the date range
    LocalDate currentDate = request.getStartDate();
    while (!currentDate.isAfter(request.getEndDate())) {
        // Find existing session for this date
        List<AttendanceSession> existingSessions = attendanceSessionRepository
            .findByEmployeeIdAndDate(employeeId, currentDate);
        
        if (existingSessions.isEmpty()) {
            // Create new session if doesn't exist
            AttendanceSession session = new AttendanceSession();
            session.setEmployeeId(employeeId);
            session.setStartTime(currentDate.atStartOfDay());
            session.setEndTime(currentDate.atTime(23, 59, 59));
            session.setStatus(AttendanceSession.AttendanceStatus.valueOf(request.getLeaveType()));
            
            // Set total seconds based on status
            if (request.getLeaveType().equals("PRESENT") || 
                request.getLeaveType().equals("WORKING") ||
                request.getLeaveType().equals("COMPLETED")) {
                session.setTotalSeconds(8 * 60 * 60);
            } else if (request.getLeaveType().equals("HALF_DAY")) {
                session.setTotalSeconds(4 * 60 * 60);
            } else {
                session.setTotalSeconds(0);
            }
            
            attendanceSessionRepository.save(session);
        } else {
            // Update existing session
            AttendanceSession session = existingSessions.get(0);
            session.setStatus(AttendanceSession.AttendanceStatus.valueOf(request.getLeaveType()));
            
            // Update total seconds based on new status
            if (request.getLeaveType().equals("PRESENT") || 
                request.getLeaveType().equals("WORKING") ||
                request.getLeaveType().equals("COMPLETED")) {
                session.setTotalSeconds(8 * 60 * 60);
            } else if (request.getLeaveType().equals("HALF_DAY")) {
                session.setTotalSeconds(4 * 60 * 60);
            } else {
                session.setTotalSeconds(0);
            }
            
            attendanceSessionRepository.save(session);
        }
        
        currentDate = currentDate.plusDays(1);
    }
    
    
}


private String formatDuration(int seconds) {
    int hours = seconds / 3600;
    int minutes = (seconds % 3600) / 60;
    int secs = seconds % 60;
    return String.format("%02d:%02d:%02d", hours, minutes, secs);
}

public List<Map<String, Object>> getAllAdmins() {
    // ✅ Uses custom query - gets BOTH role=ADMIN AND isAdmin=true users
    User actor = userService.getCurrentUser();
    List<User> admins = userRepository.findAllAdmins(User.Role.ADMIN).stream()
            .filter(admin -> actor.getRole() == User.Role.GLOBAL_ADMIN
                    || (java.util.Objects.equals(actor.getTenantCode(), admin.getTenantCode())
                        && java.util.Objects.equals(actor.getCompanyId(), admin.getCompanyId())))
            .toList();
    List<Map<String, Object>> adminList = new ArrayList<>();
    
    for (User admin : admins) {
        Map<String, Object> adminData = new HashMap<>();
        adminData.put("id", admin.getId());
        adminData.put("fullName", admin.getFullName());
        adminData.put("email", admin.getEmail());
        adminData.put("phone", admin.getPhone() != null ? admin.getPhone() : admin.getMobile());
        adminData.put("role", admin.getRole().name());
        adminData.put("department", admin.getDepartment());
        adminData.put("status", admin.getStatus().name());
        adminData.put("isActive", admin.getIsActive());           // ✅ Uses your method
        adminData.put("isAdmin", admin.getIsAdmin());             // ✅ Uses your method  
        adminData.put("adminRole", admin.getAdminRole());
        adminData.put("lastLoginAt", admin.getLastLoginAt());
        adminData.put("isVerified", admin.getIsVerified());
        adminData.put("onboardingStatus", admin.getOnboardingStatus().name());
        
        adminList.add(adminData);
    }
    
    return adminList;
}

//✅ ADD THESE METHODS to your AdminAttendanceService

	@Transactional
	public void deleteAdmin(Long id) {
	 User admin = userRepository.findById(id)
	     .filter(this::isAdminUser)  // Only admins can be deleted
	     .orElseThrow(() -> new RuntimeException("Admin not found with ID: " + id));
	 validateEmployeeAccess(admin);
	 
	 // Soft delete
	 admin.setStatus(User.Status.INACTIVE);
	 admin.setDeletedAt(LocalDateTime.now());
	 userRepository.save(admin);
	}
	
	@Transactional
	public void updateAdmin(Long id, String fullName, String email, String phone, 
	                    String department, String position, Boolean isAdmin) {
	 User admin = userRepository.findById(id)
	     .filter(this::isAdminUser)
	     .orElseThrow(() -> new RuntimeException("Admin not found with ID: " + id));
	 validateEmployeeAccess(admin);
	 
	 if (fullName != null) admin.setFullName(fullName);
	 if (email != null) admin.setEmail(email);
	 if (phone != null) admin.setPhone(phone);
	 if (department != null) admin.setDepartment(department);
	 if (position != null) admin.setPosition(position);
	 if (isAdmin != null) admin.setIsAdmin(isAdmin);
	 
	 userRepository.save(admin);
	}
	
	public Map<String, Object> getAdminById(Long id) {
	 User admin = userRepository.findById(id)
	     .filter(this::isAdminUser)
	     .orElseThrow(() -> new RuntimeException("Admin not found with ID: " + id));
	 validateEmployeeAccess(admin);
	 
	 Map<String, Object> adminData = new HashMap<>();
	 adminData.put("id", admin.getId());
	 adminData.put("fullName", admin.getFullName());
	 adminData.put("email", admin.getEmail());
	 adminData.put("phone", admin.getPhone());
	 adminData.put("department", admin.getDepartment());
	 adminData.put("position", admin.getPosition());
	 adminData.put("isAdmin", admin.getIsAdmin());
	 adminData.put("status", admin.getStatus().name());
	 return adminData;
	}
	
	//✅ Helper method
	private boolean isAdminUser(User user) {
	 return User.Role.ADMIN.equals(user.getRole()) || Boolean.TRUE.equals(user.getIsAdmin());
	}
	
    
    public List<Timesheet> getAllTimesheets() {
        java.util.Set<Long> employeeIds = scopedEmployees().stream().map(User::getId)
                .collect(java.util.stream.Collectors.toSet());
        return timesheetRepository.findAll().stream()
                .filter(timesheet -> employeeIds.contains(timesheet.getEmployeeId())).toList();
    }
    
    public Timesheet getTimesheetById(Long id) {
        Timesheet timesheet = timesheetRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Timesheet not found with id: " + id));
        User employee = userRepository.findById(timesheet.getEmployeeId())
                .orElseThrow(() -> new RuntimeException("Employee not found"));
        validateEmployeeAccess(employee);
        return timesheet;
    }
    
    public Timesheet updateTimesheet(Long id, String task, String remarks) {
        Timesheet timesheet = getTimesheetById(id);
        if (task != null) timesheet.setTasks(task);
        if (remarks != null) timesheet.setRemarks(remarks);
        return timesheetRepository.save(timesheet);
    }
    
    public void deleteTimesheet(Long id) {
        getTimesheetById(id);
        timesheetRepository.deleteById(id);
    }
    
    public Optional<Timesheet> getTimesheetsByEmployee(Long employeeId) {
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));
        validateEmployeeAccess(employee);
        return timesheetRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream().findFirst();
    }

    private void validateEmployeeAccess(User employee) {
        User actor = userService.getCurrentUser();
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return;
        if (actor.getRole() != User.Role.ADMIN
                && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.SUPER_ADMIN) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access required");
        }
        if (!java.util.Objects.equals(actor.getTenantCode(), employee.getTenantCode())
                || !java.util.Objects.equals(actor.getCompanyId(), employee.getCompanyId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Employee is outside your company");
        }
    }

    private List<User> scopedEmployees() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) {
            return userRepository.findByRole(User.Role.EMPLOYEE);
        }
        if (actor.getRole() != User.Role.ADMIN
                && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.SUPER_ADMIN) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access required");
        }
        return userRepository.findEmployeesByTenantCompany(
                actor.getTenantCode(), actor.getCompanyId());
    }

    private boolean isAccessibleEmployee(Long employeeId) {
        try {
            User employee = userRepository.findById(employeeId).orElse(null);
            if (employee == null) return false;
            validateEmployeeAccess(employee);
            return true;
        } catch (org.springframework.security.access.AccessDeniedException denied) {
            return false;
        }
    }
    public DashboardStatsResponse getDashboardStats(String tenantCode, Long companyId) {
        validateRequestedCompanyScope(tenantCode, companyId);
        DashboardStatsResponse stats = new DashboardStatsResponse();

        long totalEmployees = userRepository.countEmployeesByTenantCompany(tenantCode, companyId);
        stats.setTotalEmployees(totalEmployees);

        long presentToday = attendanceSessionRepository.countPresentTodayByTenantCompany(tenantCode, companyId);
        stats.setPresentToday(presentToday);

        long onBreak = breakRepository.countActiveBreaksByTenantCompany(tenantCode, companyId);
        stats.setOnBreak(onBreak);

        long workingNow = attendanceSessionRepository.countByStatusTodayByTenantCompany(
                AttendanceSession.AttendanceStatus.WORKING, tenantCode, companyId
        );
        stats.setWorkingNow(workingNow);

        long lateToday = attendanceSessionRepository.countByStatusTodayByTenantCompany(
                AttendanceSession.AttendanceStatus.LATE, tenantCode, companyId
        );
        stats.setLateToday(lateToday);

        stats.setAbsentToday(Math.max(0, totalEmployees - presentToday));

        long pendingLeaves = leaveRepository.findByStatus(Leave.LeaveStatus.PENDING).stream()
                .filter(leave -> isAccessibleEmployee(leave.getUserId())).count();
        long pendingCorrections = correctionRequestRepository.findByStatus(CorrectionRequest.CorrectionStatus.PENDING).stream()
                .filter(request -> isAccessibleEmployee(request.getUserId())).count();
        stats.setPendingRequests(pendingLeaves + pendingCorrections);

        return stats;
    }
    public List<Map<String, Object>> getLiveAttendance(String tenantCode, Long companyId) {
        validateRequestedCompanyScope(tenantCode, companyId);

        List<AttendanceSession> todaySessions =
                attendanceSessionRepository.findTodaysSessionsByTenantCompany(tenantCode, companyId);

        List<User> employees =
                userRepository.findEmployeesByTenantCompany(tenantCode, companyId);

        List<Map<String, Object>> liveData = new ArrayList<>();

        for (User employee : employees) {
            Map<String, Object> employeeData = new HashMap<>();
            employeeData.put("employeeId", employee.getId());
            employeeData.put("employeeName", employee.getFullName());
            employeeData.put("employeeCode", employee.getEmployeeId());
            employeeData.put("email", employee.getEmail());
            employeeData.put("department", employee.getDepartment());
            employeeData.put("designation", employee.getPosition());
            employeeData.put("profilePhotoUrl", employee.getProfilePhotoUrl());
            employeeData.put("companyId", employee.getCompanyId());
            employeeData.put("tenantCode", employee.getTenantCode());

            Optional<AttendanceSession> sessionOpt = todaySessions.stream()
                    .filter(s -> s.getEmployeeId().equals(employee.getId()))
                    .findFirst();

            if (sessionOpt.isPresent()) {
                AttendanceSession session = sessionOpt.get();
                employeeData.put("status", session.getStatus().name());
                employeeData.put("startTime", session.getStartTime());
                employeeData.put("endTime", session.getEndTime());
                employeeData.put("workMode", session.getWorkMode());
                employeeData.put("shiftId", session.getShiftId());
                employeeData.put("scheduledShiftStart", session.getScheduledShiftStart());
                employeeData.put("scheduledShiftEnd", session.getScheduledShiftEnd());
                employeeData.put("checkInLatitude", session.getCheckInLatitude());
                employeeData.put("checkInLongitude", session.getCheckInLongitude());
                employeeData.put("checkInAccuracyMeters", session.getCheckInAccuracyMeters());
                employeeData.put("checkInDistanceMeters", session.getCheckInDistanceMeters());
                employeeData.put("checkOutLatitude", session.getCheckOutLatitude());
                employeeData.put("checkOutLongitude", session.getCheckOutLongitude());

                int seconds = session.getTotalSeconds() != null
                        ? session.getTotalSeconds()
                        : (session.getStartTime() != null
                            ? (int) ChronoUnit.SECONDS.between(session.getStartTime(), LocalDateTime.now())
                            : 0);

                employeeData.put("workDuration", formatDuration(seconds));

                List<Break> breaks = breakRepository.findBySessionId(session.getId());
                int totalBreakSeconds = breaks.stream()
                        .filter(b -> b.getDurationSeconds() != null)
                        .mapToInt(Break::getDurationSeconds)
                        .sum();

                employeeData.put("breakDuration", formatDuration(totalBreakSeconds));
            } else {
                employeeData.put("status", "ABSENT");
                employeeData.put("workDuration", "00:00:00");
                employeeData.put("breakDuration", "00:00:00");
            }

            liveData.add(employeeData);
        }

        return liveData;
    }
    
    public List<Map<String, Object>> getWeeklyAttendance(String from, String to, String tenantCode) {
        List<Map<String, Object>> result = new ArrayList<>();
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.GLOBAL_ADMIN
                && !java.util.Objects.equals(actor.getTenantCode(), tenantCode)) {
            throw new org.springframework.security.access.AccessDeniedException("Requested tenant is not authorized");
        }
        java.util.Set<Long> employeeIds = scopedEmployees().stream().map(User::getId)
                .collect(java.util.stream.Collectors.toSet());
        LocalDate fromDate = LocalDate.parse(from);
        LocalDate toDate = LocalDate.parse(to);
        if (toDate.isBefore(fromDate)) throw new IllegalArgumentException("End date cannot be before start date");
        if (ChronoUnit.DAYS.between(fromDate, toDate) > 366)
            throw new IllegalArgumentException("Weekly attendance range cannot exceed 367 days");
        List<AttendanceSession> sessions = attendanceSessionRepository.findAll().stream()
                .filter(s -> employeeIds.contains(s.getEmployeeId())).toList();
        for (LocalDate day = fromDate; !day.isAfter(toDate); day = day.plusDays(1)) {
            LocalDateTime start = day.atStartOfDay();
            LocalDateTime end = day.atTime(23, 59, 59);
            long present = sessions.stream()
                    .filter(s -> s.getStartTime() != null && !s.getStartTime().isBefore(start) && !s.getStartTime().isAfter(end)
                            && s.getStatus() != AttendanceSession.AttendanceStatus.ABSENT
                            && s.getStatus() != AttendanceSession.AttendanceStatus.LEAVE)
                    .map(AttendanceSession::getEmployeeId).distinct().count();
            Map<String, Object> entry = new HashMap<>();
            entry.put("date", day.toString()); entry.put("presentCount", present);
            result.add(entry);
        }
        return result;
    }

    public List<Map<String, Object>> getTimesheets(String tenantCode, Long companyId) {
        validateRequestedCompanyScope(tenantCode, companyId);
        List<Timesheet> timesheets = timesheetRepository.findAllByTenantCompany(tenantCode, companyId);

        List<Map<String, Object>> result = new ArrayList<>();

        for (Timesheet timesheet : timesheets) {
            Map<String, Object> data = new HashMap<>();
            data.put("id", timesheet.getId());
            data.put("employeeId", timesheet.getEmployeeId());
            data.put("sessionId", timesheet.getSessionId());
            data.put("tasks", timesheet.getTasks());
            data.put("remarks", timesheet.getRemarks());
            data.put("submittedAt", timesheet.getSubmittedAt());

            userRepository.findById(timesheet.getEmployeeId()).ifPresent(user -> {
                data.put("employeeName", user.getFullName());
                data.put("email", user.getEmail());
                data.put("department", user.getDepartment());
            });

            result.add(data);
        }

        return result;
    }

    private void validateRequestedCompanyScope(String tenantCode, Long companyId) {
        User actor = userService.getCurrentUser();
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return;
        if (actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.SUPER_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Administrator access required");
        if (!java.util.Objects.equals(actor.getTenantCode(), tenantCode)
                || !java.util.Objects.equals(actor.getCompanyId(), companyId))
            throw new org.springframework.security.access.AccessDeniedException("Requested attendance scope is outside your company");
    }




}
