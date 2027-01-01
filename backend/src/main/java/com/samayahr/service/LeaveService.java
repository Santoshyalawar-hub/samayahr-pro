package com.samayahr.service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.samayahr.entity.Leave;
import com.samayahr.entity.User;
import com.samayahr.repository.LeaveRepository;

@Service
public class LeaveService {

    @Autowired
    private LeaveRepository leaveRepository;

    @Autowired
    private UserService userService;

    // ✅ Injected with required=false — won't crash if LeaveBalanceService
    // is not yet present or has an issue during startup
    @Autowired(required = false)
    private LeaveBalanceService leaveBalanceService;

    // ── Read ──────────────────────────────────────────────────────────────────

    public List<Leave> getMyLeaves() {
        User currentUser = userService.getCurrentUser();
        return leaveRepository.findByUserIdOrderByCreatedAtDesc(
                currentUser.getId());
    }

    public List<Leave> getAllLeaves() {
        User caller = userService.getCurrentUser();
        requireAdmin(caller);
        if (caller.getRole() == User.Role.GLOBAL_ADMIN) return leaveRepository.findAll();
        if (caller.getRole() == User.Role.SUPER_ADMIN) return leaveRepository.findByTenantCode(caller.getTenantCode());
        return leaveRepository.findByTenantCompany(caller.getTenantCode(), caller.getCompanyId());
    }

    public List<Leave> getPendingLeaves() {
        User caller = userService.getCurrentUser();
        requireAdmin(caller);
        if (caller.getRole() == User.Role.GLOBAL_ADMIN) return leaveRepository.findByStatus(Leave.LeaveStatus.PENDING);
        if (caller.getRole() == User.Role.SUPER_ADMIN) return leaveRepository.findByTenantAndStatus(caller.getTenantCode(), Leave.LeaveStatus.PENDING);
        return leaveRepository.findByTenantCompanyAndStatus(caller.getTenantCode(), caller.getCompanyId(), Leave.LeaveStatus.PENDING);
    }

    public Leave getLeaveById(Long id) {
        Leave leave = leaveRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Leave not found"));
        authorizeLeaveAccess(leave, userService.getCurrentUser());
        return leave;
    }

    public List<Leave> getLeavesByUserId(Long userId) {
        User caller = userService.getCurrentUser();
        requireAdmin(caller);
        authorizeUserScope(userService.getUserById(userId), caller);
        return leaveRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    // ── Apply leave ───────────────────────────────────────────────────────────

    /**
     * Employee applies for leave.
     *
     * Flow:
     *  1. Set userId from current authenticated user
     *  2. Calculate total days
     *  3. Check leave balance — throws if insufficient
     *     (unpaid/LOP leaves skip balance check)
     *  4. Validate accrued balance without reserving pending days
     *  5. Save leave record as PENDING
     */
    @Transactional
    public Leave applyLeave(Leave leave) {
        User currentUser = userService.getCurrentUser();

        if (leave == null) throw new IllegalArgumentException("Leave request is required");
        String type = leave.getLeaveType() == null ? "" : leave.getLeaveType().trim().toUpperCase()
                .replace(' ', '_').replace('-', '_');
        leave.setLeaveType(switch (type) {
            case "ANNUAL", "ANNUAL_LEAVE", "EARNED", "PRIVILEGE", "PL", "EL" -> "EARNED";
            case "MEDICAL", "SICK", "SL" -> "SICK";
            case "CASUAL", "CL" -> "CASUAL";
            case "MATERNITY" -> "MATERNITY";
            case "PATERNITY" -> "PATERNITY";
            case "COMPENSATORY", "COMP", "COMP_OFF", "COMPOFF" -> "COMPENSATORY";
            case "UNPAID", "LOSS_OF_PAY", "LOP" -> "UNPAID";
            default -> throw new IllegalArgumentException("Choose a valid leave type");
        });
        if (leave.getStartDate() == null || leave.getEndDate() == null)
            throw new IllegalArgumentException("Start date and end date are required");
        if (leave.getEndDate().isBefore(leave.getStartDate()))
            throw new IllegalArgumentException("End date cannot be before start date");
        if (leave.getReason() == null || leave.getReason().trim().isEmpty())
            throw new IllegalArgumentException("A reason is required for a leave request");
        if (leaveRepository.existsActiveOverlap(currentUser.getId(),
                List.of(Leave.LeaveStatus.PENDING, Leave.LeaveStatus.APPROVED),
                leave.getStartDate(), leave.getEndDate()))
            throw new IllegalArgumentException("These dates overlap an existing pending or approved leave request");

        leave.setUserId(currentUser.getId());
        leave.setStatus(Leave.LeaveStatus.PENDING);
        leave.setReviewedBy(null);
        leave.setReviewedAt(null);
        leave.setReason(leave.getReason().trim());

        // Calculate total days
        if (leave.getStartDate() != null && leave.getEndDate() != null) {
            long days = ChronoUnit.DAYS.between(
                    leave.getStartDate(), leave.getEndDate()) + 1;
            leave.setTotalDays((int) days);
        }

        // Validate the current accrued balance; a pending request does not
        // reserve days or change the balance shown to the employee.
        if (leaveBalanceService == null) throw new IllegalStateException("Leave balance service is unavailable");
        leaveBalanceService.addToPending(leave);

        return leaveRepository.save(leave);
    }

    // ── Approve leave ─────────────────────────────────────────────────────────

    /**
     * Admin approves a leave request.
     *
     * Flow:
     *  1. Update leave status to APPROVED
     *  2. Deduct approved days from the accrued leave balance
     */
    @Transactional
    public Leave approveLeave(Long leaveId, Long reviewedBy) {
        Leave leave = getLeaveById(leaveId);
        User reviewer = userService.getCurrentUser();
        requireAdmin(reviewer);
        if (leave.getStatus() != Leave.LeaveStatus.PENDING)
            throw new IllegalStateException("Only pending leave requests can be approved");

        leave.setStatus(Leave.LeaveStatus.APPROVED);
        leave.setReviewedBy(reviewer.getId());
        leave.setReviewedAt(LocalDateTime.now());

        Leave saved = leaveRepository.save(leave);

        // ── Deduct approved leave ──────────────────────────────────────────────
        if (leaveBalanceService == null) throw new IllegalStateException("Leave balance service is unavailable");
        if (leaveBalanceService != null) {
            try {
                leaveBalanceService.deductOnApproval(saved);
            } catch (Exception e) {
                throw new IllegalStateException("Could not update leave balance", e);
            }
        }

        return saved;
    }

    // ── Reject leave ──────────────────────────────────────────────────────────

    /**
     * Admin rejects a leave request.
     *
     * Flow:
     *  1. Update leave status to REJECTED
     *  2. Remove days from pending — balance is restored
     */
    @Transactional
    public Leave rejectLeave(Long leaveId, Long reviewedBy, String reason) {
        Leave leave = getLeaveById(leaveId);
        User reviewer = userService.getCurrentUser();
        requireAdmin(reviewer);
        if (leave.getStatus() != Leave.LeaveStatus.PENDING)
            throw new IllegalStateException("Only pending leave requests can be rejected");

        leave.setStatus(Leave.LeaveStatus.REJECTED);
        leave.setReviewedBy(reviewer.getId());
        leave.setReviewedAt(LocalDateTime.now());
        if (reason != null) leave.setReason(reason);

        Leave saved = leaveRepository.save(leave);

        // ── Restore pending balance ───────────────────────────────────────────
        if (leaveBalanceService == null) throw new IllegalStateException("Leave balance service is unavailable");
        if (leaveBalanceService != null) {
            try {
                leaveBalanceService.removeFromPending(saved);
            } catch (Exception e) {
                throw new IllegalStateException("Could not update leave balance", e);
            }
        }

        return saved;
    }

    // ── Delete leave ──────────────────────────────────────────────────────────

    /**
     * Employee cancels / admin deletes a request. An upcoming approved leave
     * is reversed; an approved leave already underway or taken cannot be erased.
     */
    @Transactional
    public void deleteLeave(Long leaveId) {
        Leave leave = getLeaveById(leaveId);
        boolean pending = leave.getStatus() == Leave.LeaveStatus.PENDING;
        boolean approvedFuture = leave.getStatus() == Leave.LeaveStatus.APPROVED
                && leave.getStartDate() != null
                && leave.getStartDate().isAfter(java.time.LocalDate.now());
        if (!pending && !approvedFuture)
            throw new IllegalStateException("Only pending or future approved leave requests can be cancelled");

        // If still pending, restore the reserved balance
        if (leaveBalanceService == null) throw new IllegalStateException("Leave balance service is unavailable");
        if (pending) {
            try {
                leaveBalanceService.removeFromPending(leave);
            } catch (Exception e) {
                throw new IllegalStateException("Could not update leave balance", e);
            }
        } else {
            try {
                leaveBalanceService.reverseApprovedLeave(leave);
            } catch (Exception e) {
                throw new IllegalStateException("Could not reverse the approved leave balance", e);
            }
        }

        leaveRepository.delete(leave);
    }

    private void requireAdmin(User user) {
        if (user.getRole() != User.Role.ADMIN && user.getRole() != User.Role.COMPANY_ADMIN
                && user.getRole() != User.Role.SUPER_ADMIN && user.getRole() != User.Role.GLOBAL_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Administrator access required");
    }

    private void authorizeLeaveAccess(Leave leave, User caller) {
        if (java.util.Objects.equals(leave.getUserId(), caller.getId())) return;
        requireAdmin(caller);
        authorizeUserScope(userService.getUserById(leave.getUserId()), caller);
    }

    private void authorizeUserScope(User employee, User caller) {
        if (caller.getRole() == User.Role.GLOBAL_ADMIN || caller.getRole() == User.Role.SUPER_ADMIN) return;
        if (!java.util.Objects.equals(caller.getTenantCode(), employee.getTenantCode())
                || !java.util.Objects.equals(caller.getCompanyId(), employee.getCompanyId()))
            throw new org.springframework.security.access.AccessDeniedException("Employee is outside your company");
    }
}
