package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.Reimbursement;
import com.samayahr.entity.TaxDeclaration;
import com.samayahr.service.FinanceService;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finance")
@CrossOrigin(origins = "*")
public class FinanceController {
    
	@Autowired
    private  FinanceService financeService;
    
    
    @GetMapping("/reimbursements")
    public ResponseEntity<ApiResponse<List<Reimbursement>>> getReimbursements() {
        try {
            List<Reimbursement> reimbursements = financeService.getReimbursements();
            return ResponseEntity.ok(ApiResponse.success("Reimbursements Fetched", reimbursements));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @GetMapping("/reimbursements/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<Reimbursement>>> getAllReimbursements() {
        try {
            List<Reimbursement> reimbursements = financeService.getAllReimbursements();
            return ResponseEntity.ok(ApiResponse.success("All Reimbursements Fetched", reimbursements));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @PostMapping("/reimbursements")
    public ResponseEntity<ApiResponse<Reimbursement>> createReimbursement(@RequestBody Reimbursement reimbursement) {
        try {
            Reimbursement created = financeService.createReimbursement(reimbursement);
            return ResponseEntity.ok(ApiResponse.success("Reimbursement Created", created));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @PutMapping("/reimbursements/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> approveReimbursement(
            @PathVariable Long id,
            @RequestBody Map<String, Long> request) {
        try {
            Long approvedBy = request.get("approvedBy");
            financeService.approveReimbursement(id, approvedBy);
            return ResponseEntity.ok(ApiResponse.success("Reimbursement Approved", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @PutMapping("/reimbursements/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> rejectReimbursement(
            @PathVariable Long id,
            @RequestBody Map<String, Object> request) {
        try {
            Long approvedBy = Long.parseLong(request.get("approvedBy").toString());
            String reason = (String) request.getOrDefault("rejectionReason", request.get("reason"));
            financeService.rejectReimbursement(id, approvedBy, reason);
            return ResponseEntity.ok(ApiResponse.success("Reimbursement Rejected", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @PutMapping("/reimbursements/{id}/mark-paid")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> markReimbursementAsPaid(@PathVariable Long id) {
        try {
            financeService.markReimbursementAsPaid(id);
            return ResponseEntity.ok(ApiResponse.success("Reimbursement Marked As Paid", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    
    @GetMapping("/tax-declarations")
    public ResponseEntity<ApiResponse<List<TaxDeclaration>>> getTaxDeclarations() {
        try {
            List<TaxDeclaration> declarations = financeService.getTaxDeclarations();
            return ResponseEntity.ok(ApiResponse.success("Tax Declarations Fetched", declarations));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @GetMapping("/tax-declarations/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<TaxDeclaration>>> getAllTaxDeclarations() {
        try {
            List<TaxDeclaration> declarations = financeService.getAllTaxDeclarations();
            return ResponseEntity.ok(ApiResponse.success("All Tax Declarations Fetched", declarations));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @PostMapping("/tax-declarations")
    public ResponseEntity<ApiResponse<TaxDeclaration>> createTaxDeclaration(@RequestBody TaxDeclaration taxDeclaration) {
        try {
            TaxDeclaration created = financeService.createTaxDeclaration(taxDeclaration);
            return ResponseEntity.ok(ApiResponse.success("Tax Declaration Created", created));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @PutMapping("/tax-declarations/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> approveTaxDeclaration(
            @PathVariable Long id,
            @RequestBody Map<String, Long> request) {
        try {
            Long approvedBy = request.get("approvedBy");
            financeService.approveTaxDeclaration(id, approvedBy);
            return ResponseEntity.ok(ApiResponse.success("Tax Declaration Approved", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @PutMapping("/tax-declarations/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> rejectTaxDeclaration(
            @PathVariable Long id,
            @RequestBody Map<String, Object> request) {
        try {
            Long approvedBy = Long.parseLong(request.get("approvedBy").toString());
            String reason = (String) request.get("reason");
            financeService.rejectTaxDeclaration(id, approvedBy, reason);
            return ResponseEntity.ok(ApiResponse.success("Tax Declaration Rejected", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}
