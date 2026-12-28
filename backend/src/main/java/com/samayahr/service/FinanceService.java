package com.samayahr.service;

import com.samayahr.entity.Reimbursement;
import com.samayahr.entity.TaxDeclaration;
import com.samayahr.entity.User;
import com.samayahr.repository.ReimbursementRepository;
import com.samayahr.repository.TaxDeclarationRepository;
import com.samayahr.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class FinanceService {

    // FIX: removed @RequiredArgsConstructor — fields were not final so
    //      Lombok generated a no-arg constructor and nothing got injected.
    //      Using @Autowired field injection to match the rest of the codebase.
    @Autowired
    private ReimbursementRepository reimbursementRepository;

    @Autowired
    private TaxDeclarationRepository taxDeclarationRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    // ── Reimbursement ─────────────────────────────────────────────────────────

    public List<Reimbursement> getReimbursements() {
        return reimbursementRepository
                .findByUserId(userService.getCurrentUser().getId());
    }

    public List<Reimbursement> getAllReimbursements() {
        User actor = userService.getCurrentUser();
        return reimbursementRepository.findAll().stream()
                .filter(item -> isAccessibleUser(actor, item.getUserId())).toList();
    }

    @Transactional
    public Reimbursement createReimbursement(Reimbursement reimbursement) {
        reimbursement.setUserId(userService.getCurrentUser().getId());
        reimbursement.setStatus(Reimbursement.ReimbursementStatus.PENDING);
        return reimbursementRepository.save(reimbursement);
    }

    @Transactional
    public void approveReimbursement(Long id, Long approvedBy) {
        User actor = requireFinanceAdmin();
        Reimbursement reimbursement = accessibleReimbursement(id, actor);

        reimbursement.setStatus(Reimbursement.ReimbursementStatus.APPROVED);
        reimbursement.setApprovedBy(actor.getId());
        reimbursement.setApprovedAt(LocalDateTime.now());
        reimbursementRepository.save(reimbursement);
    }

    @Transactional
    public void rejectReimbursement(Long id, Long approvedBy, String reason) {
        User actor = requireFinanceAdmin();
        Reimbursement reimbursement = accessibleReimbursement(id, actor);

        reimbursement.setStatus(Reimbursement.ReimbursementStatus.REJECTED);
        reimbursement.setApprovedBy(actor.getId());
        reimbursement.setApprovedAt(LocalDateTime.now());
        reimbursement.setRejectionReason(reason);
        reimbursementRepository.save(reimbursement);
    }

    @Transactional
    public void markReimbursementAsPaid(Long id) {
        User actor = requireFinanceAdmin();
        Reimbursement reimbursement = accessibleReimbursement(id, actor);

        reimbursement.setStatus(Reimbursement.ReimbursementStatus.PAID);
        reimbursement.setPaymentDate(java.time.LocalDate.now());
        reimbursementRepository.save(reimbursement);
    }

    // ── Tax Declaration ───────────────────────────────────────────────────────

    public List<TaxDeclaration> getTaxDeclarations() {
        return taxDeclarationRepository
                .findByUserId(userService.getCurrentUser().getId());
    }

    public List<TaxDeclaration> getAllTaxDeclarations() {
        User actor = userService.getCurrentUser();
        return taxDeclarationRepository.findAll().stream()
                .filter(item -> isAccessibleUser(actor, item.getUserId())).toList();
    }

    @Transactional
    public TaxDeclaration createTaxDeclaration(TaxDeclaration taxDeclaration) {
        taxDeclaration.setUserId(userService.getCurrentUser().getId());
        taxDeclaration.setStatus(TaxDeclaration.TaxStatus.PENDING);
        return taxDeclarationRepository.save(taxDeclaration);
    }

    @Transactional
    public void approveTaxDeclaration(Long id, Long approvedBy) {
        User actor = requireFinanceAdmin();
        TaxDeclaration taxDeclaration = accessibleTaxDeclaration(id, actor);

        taxDeclaration.setStatus(TaxDeclaration.TaxStatus.APPROVED);
        taxDeclaration.setApprovedBy(actor.getId());
        taxDeclaration.setApprovedAt(LocalDateTime.now());
        taxDeclarationRepository.save(taxDeclaration);
    }

    @Transactional
    public void rejectTaxDeclaration(Long id, Long approvedBy, String reason) {
        User actor = requireFinanceAdmin();
        TaxDeclaration taxDeclaration = accessibleTaxDeclaration(id, actor);

        taxDeclaration.setStatus(TaxDeclaration.TaxStatus.REJECTED);
        taxDeclaration.setApprovedBy(actor.getId());
        taxDeclaration.setApprovedAt(LocalDateTime.now());
        taxDeclaration.setRejectionReason(reason);
        taxDeclarationRepository.save(taxDeclaration);
    }

    private Reimbursement accessibleReimbursement(Long id, User actor) {
        Reimbursement record = reimbursementRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Reimbursement not found"));
        if (!isAccessibleUser(actor, record.getUserId()))
            throw new org.springframework.security.access.AccessDeniedException("Reimbursement is outside your company");
        return record;
    }

    private TaxDeclaration accessibleTaxDeclaration(Long id, User actor) {
        TaxDeclaration record = taxDeclarationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Tax declaration not found"));
        if (!isAccessibleUser(actor, record.getUserId()))
            throw new org.springframework.security.access.AccessDeniedException("Tax declaration is outside your company");
        return record;
    }

    private boolean isAccessibleUser(User actor, Long userId) {
        if (actor == null || userId == null) return false;
        User target = userRepository.findByIdAndDeletedAtIsNull(userId).orElse(null);
        if (target == null) return false;
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return true;
        if (actor.getRole() == User.Role.EMPLOYEE) return actor.getId().equals(userId);
        return java.util.Objects.equals(actor.getTenantCode(), target.getTenantCode())
                && java.util.Objects.equals(actor.getCompanyId(), target.getCompanyId());
    }

    private User requireFinanceAdmin() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.GLOBAL_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Finance administrator access is required");
        return actor;
    }
}
