package com.samayahr.controller;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.samayahr.dto.request.WorkArrangementRequests;
import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.CompanyShift;
import com.samayahr.entity.CompanyHoliday;
import com.samayahr.entity.EmployeeWorkAssignment;
import com.samayahr.entity.OfficeLocation;
import com.samayahr.entity.TenantWorkPolicy;
import com.samayahr.service.WorkArrangementService;

@RestController
@RequestMapping("/api/work-arrangements")
public class WorkArrangementController {
    private final WorkArrangementService service;

    public WorkArrangementController(WorkArrangementService service) {
        this.service = service;
    }

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<TenantWorkPolicy>> getPolicy() {
        return ResponseEntity.ok(ApiResponse.success("Company work policy fetched", service.getPolicy()));
    }

    @PutMapping("/policy")
    public ResponseEntity<ApiResponse<TenantWorkPolicy>> savePolicy(@Valid @RequestBody WorkArrangementRequests.Policy request) {
        return ResponseEntity.ok(ApiResponse.success("Company work policy saved", service.savePolicy(request)));
    }

    @GetMapping("/offices")
    public ResponseEntity<ApiResponse<List<OfficeLocation>>> offices() {
        return ResponseEntity.ok(ApiResponse.success("Company offices fetched", service.offices()));
    }

    @PostMapping("/offices")
    public ResponseEntity<ApiResponse<OfficeLocation>> createOffice(@Valid @RequestBody WorkArrangementRequests.Office request) {
        return ResponseEntity.ok(ApiResponse.success("Office created", service.saveOffice(null, request)));
    }

    @PutMapping("/offices/{id}")
    public ResponseEntity<ApiResponse<OfficeLocation>> updateOffice(@PathVariable Long id,
            @Valid @RequestBody WorkArrangementRequests.Office request) {
        return ResponseEntity.ok(ApiResponse.success("Office updated", service.saveOffice(id, request)));
    }

    @GetMapping("/shifts")
    public ResponseEntity<ApiResponse<List<CompanyShift>>> shifts() {
        return ResponseEntity.ok(ApiResponse.success("Company shifts fetched", service.shifts()));
    }

    @PostMapping("/shifts")
    public ResponseEntity<ApiResponse<CompanyShift>> createShift(@Valid @RequestBody WorkArrangementRequests.Shift request) {
        return ResponseEntity.ok(ApiResponse.success("Shift created", service.saveShift(null, request)));
    }

    @PutMapping("/shifts/{id}")
    public ResponseEntity<ApiResponse<CompanyShift>> updateShift(@PathVariable Long id,
            @Valid @RequestBody WorkArrangementRequests.Shift request) {
        return ResponseEntity.ok(ApiResponse.success("Shift updated", service.saveShift(id, request)));
    }

    @GetMapping("/holidays")
    public ResponseEntity<ApiResponse<List<CompanyHoliday>>> holidays() {
        return ResponseEntity.ok(ApiResponse.success("Company holidays fetched", service.holidays()));
    }

    @PostMapping("/holidays")
    public ResponseEntity<ApiResponse<CompanyHoliday>> createHoliday(@Valid @RequestBody WorkArrangementRequests.Holiday request) {
        return ResponseEntity.ok(ApiResponse.success("Holiday created", service.saveHoliday(null, request)));
    }

    @PutMapping("/holidays/{id}")
    public ResponseEntity<ApiResponse<CompanyHoliday>> updateHoliday(@PathVariable Long id,
            @Valid @RequestBody WorkArrangementRequests.Holiday request) {
        return ResponseEntity.ok(ApiResponse.success("Holiday updated", service.saveHoliday(id, request)));
    }

    @GetMapping("/employees/{employeeId}/assignments")
    public ResponseEntity<ApiResponse<List<EmployeeWorkAssignment>>> assignments(@PathVariable Long employeeId) {
        return ResponseEntity.ok(ApiResponse.success("Employee assignments fetched", service.assignments(employeeId)));
    }

    @GetMapping("/me/effective")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> myEffectiveAssignment() {
        return ResponseEntity.ok(ApiResponse.success("Effective work assignment fetched", service.myEffectiveAssignment()));
    }

    @GetMapping("/admin-permissions")
    public ResponseEntity<ApiResponse<List<java.util.Map<String, Object>>>> adminPermissions() {
        return ResponseEntity.ok(ApiResponse.success("Admin permissions fetched", service.adminPermissions()));
    }

    @PutMapping("/admin-permissions/{adminId}")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> setAdminPermission(
            @PathVariable Long adminId, @RequestBody java.util.Map<String, Boolean> body) {
        return ResponseEntity.ok(ApiResponse.success("Admin permission updated",
                service.setAdminPermission(adminId, Boolean.TRUE.equals(body.get("canManageWorkArrangements")))));
    }

    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<com.samayahr.entity.WorkArrangementChangeRequest>> submitChangeRequest(
            @Valid @RequestBody WorkArrangementRequests.ChangeRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Work arrangement request submitted", service.submitChangeRequest(request)));
    }

    @GetMapping("/requests/mine")
    public ResponseEntity<ApiResponse<List<com.samayahr.entity.WorkArrangementChangeRequest>>> myChangeRequests() {
        return ResponseEntity.ok(ApiResponse.success("Your work arrangement requests fetched", service.myChangeRequests()));
    }

    @GetMapping("/requests/pending")
    public ResponseEntity<ApiResponse<List<com.samayahr.entity.WorkArrangementChangeRequest>>> pendingChangeRequests() {
        return ResponseEntity.ok(ApiResponse.success("Pending work arrangement requests fetched", service.pendingChangeRequests()));
    }

    @PutMapping("/requests/{requestId}/decision")
    public ResponseEntity<ApiResponse<com.samayahr.entity.WorkArrangementChangeRequest>> decideChangeRequest(
            @PathVariable Long requestId, @Valid @RequestBody WorkArrangementRequests.Decision decision) {
        return ResponseEntity.ok(ApiResponse.success("Work arrangement request updated", service.decideChangeRequest(requestId, decision)));
    }

    @PostMapping("/assignments")
    public ResponseEntity<ApiResponse<EmployeeWorkAssignment>> assign(@Valid @RequestBody WorkArrangementRequests.Assignment request) {
        return ResponseEntity.ok(ApiResponse.success("Employee work assignment saved", service.assign(request)));
    }
}
