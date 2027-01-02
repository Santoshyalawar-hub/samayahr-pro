package com.samayahr.controller;

import java.util.List;
import java.time.LocalDate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.samayahr.dto.request.WorkArrangementRequests;
import com.samayahr.dto.request.TemporaryWorkLocationRequest;
import com.samayahr.dto.response.ApiResponse;
import com.samayahr.dto.response.WorkArrangementEmployeePage;
import com.samayahr.entity.CompanyShift;
import com.samayahr.entity.CompanyHoliday;
import com.samayahr.entity.EmployeeWorkAssignment;
import com.samayahr.entity.OfficeLocation;
import com.samayahr.entity.TenantWorkPolicy;
import com.samayahr.entity.EmployeeTemporaryWorkLocation;
import com.samayahr.service.WorkArrangementService;
import com.samayahr.service.TemporaryWorkLocationService;

@RestController
@RequestMapping("/api/work-arrangements")
public class WorkArrangementController {
    private final WorkArrangementService service;
    private final TemporaryWorkLocationService temporaryWorkLocationService;

    public WorkArrangementController(WorkArrangementService service,
            TemporaryWorkLocationService temporaryWorkLocationService) {
        this.service = service;
        this.temporaryWorkLocationService = temporaryWorkLocationService;
    }

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<TenantWorkPolicy>> getPolicy() {
        return ResponseEntity.ok(ApiResponse.success("Company Work Policy Fetched", service.getPolicy()));
    }

    @PutMapping("/policy")
    public ResponseEntity<ApiResponse<TenantWorkPolicy>> savePolicy(@Valid @RequestBody WorkArrangementRequests.Policy request) {
        return ResponseEntity.ok(ApiResponse.success("Company Work Policy Saved", service.savePolicy(request)));
    }

    @GetMapping("/offices")
    public ResponseEntity<ApiResponse<List<OfficeLocation>>> offices() {
        return ResponseEntity.ok(ApiResponse.success("Company Offices Fetched", service.offices()));
    }

    @PostMapping("/offices")
    public ResponseEntity<ApiResponse<OfficeLocation>> createOffice(@Valid @RequestBody WorkArrangementRequests.Office request) {
        return ResponseEntity.ok(ApiResponse.success("Office Created", service.saveOffice(null, request)));
    }

    @PutMapping("/offices/{id}")
    public ResponseEntity<ApiResponse<OfficeLocation>> updateOffice(@PathVariable Long id,
            @Valid @RequestBody WorkArrangementRequests.Office request) {
        return ResponseEntity.ok(ApiResponse.success("Office Updated", service.saveOffice(id, request)));
    }

    @DeleteMapping("/offices/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteOffice(@PathVariable Long id) {
        service.deleteOffice(id);
        return ResponseEntity.ok(ApiResponse.success("Office Removed", null));
    }

    @GetMapping("/shifts")
    public ResponseEntity<ApiResponse<List<CompanyShift>>> shifts() {
        return ResponseEntity.ok(ApiResponse.success("Company Shifts Fetched", service.shifts()));
    }

    @GetMapping("/employees")
    public ResponseEntity<ApiResponse<WorkArrangementEmployeePage>> employeeAssignments(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "") String search,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "ALL") String mode,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") int page) {
        return ResponseEntity.ok(ApiResponse.success("Employee Work Arrangements Fetched",
                service.employeeAssignmentPage(search, mode, page)));
    }

    @GetMapping("/departments")
    public ResponseEntity<ApiResponse<List<java.util.Map<String, Object>>>> departments() {
        return ResponseEntity.ok(ApiResponse.success("Company Departments Fetched", service.departments()));
    }

    @PostMapping("/assignments/bulk")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> bulkAssign(
            @Valid @RequestBody WorkArrangementRequests.BulkAssignment request) {
        return ResponseEntity.ok(ApiResponse.success("Bulk Work Assignments Saved", service.bulkAssign(request)));
    }

    @PostMapping("/shifts")
    public ResponseEntity<ApiResponse<CompanyShift>> createShift(@Valid @RequestBody WorkArrangementRequests.Shift request) {
        return ResponseEntity.ok(ApiResponse.success("Shift Created", service.saveShift(null, request)));
    }

    @PutMapping("/shifts/{id}")
    public ResponseEntity<ApiResponse<CompanyShift>> updateShift(@PathVariable Long id,
            @Valid @RequestBody WorkArrangementRequests.Shift request) {
        return ResponseEntity.ok(ApiResponse.success("Shift Updated", service.saveShift(id, request)));
    }

    @DeleteMapping("/shifts/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteShift(@PathVariable Long id) {
        service.deleteShift(id);
        return ResponseEntity.ok(ApiResponse.success("Shift Deactivated", null));
    }

    @GetMapping("/holidays")
    public ResponseEntity<ApiResponse<List<CompanyHoliday>>> holidays() {
        return ResponseEntity.ok(ApiResponse.success("Company Holidays Fetched", service.holidays()));
    }

    @PostMapping("/holidays")
    public ResponseEntity<ApiResponse<CompanyHoliday>> createHoliday(@Valid @RequestBody WorkArrangementRequests.Holiday request) {
        return ResponseEntity.ok(ApiResponse.success("Holiday Created", service.saveHoliday(null, request)));
    }

    @PutMapping("/holidays/{id}")
    public ResponseEntity<ApiResponse<CompanyHoliday>> updateHoliday(@PathVariable Long id,
            @Valid @RequestBody WorkArrangementRequests.Holiday request) {
        return ResponseEntity.ok(ApiResponse.success("Holiday Updated", service.saveHoliday(id, request)));
    }

    @DeleteMapping("/holidays/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteHoliday(@PathVariable Long id) {
        service.deleteHoliday(id);
        return ResponseEntity.ok(ApiResponse.success("Holiday Deactivated", null));
    }

    @GetMapping("/employees/{employeeId}/assignments")
    public ResponseEntity<ApiResponse<List<EmployeeWorkAssignment>>> assignments(@PathVariable Long employeeId) {
        return ResponseEntity.ok(ApiResponse.success("Employee Assignments Fetched", service.assignments(employeeId)));
    }

    @GetMapping("/me/assignments")
    public ResponseEntity<ApiResponse<List<EmployeeWorkAssignment>>> myAssignments() {
        return ResponseEntity.ok(ApiResponse.success("Your Work Assignment History Fetched", service.myAssignments()));
    }

    @GetMapping("/employees/{employeeId}/temporary-locations")
    public ResponseEntity<ApiResponse<List<EmployeeTemporaryWorkLocation>>> temporaryLocations(@PathVariable Long employeeId) {
        return ResponseEntity.ok(ApiResponse.success("Temporary Work Locations Fetched",
                temporaryWorkLocationService.list(employeeId)));
    }

    @PostMapping("/employees/{employeeId}/temporary-locations")
    public ResponseEntity<ApiResponse<EmployeeTemporaryWorkLocation>> createTemporaryLocation(
            @PathVariable Long employeeId, @Valid @RequestBody TemporaryWorkLocationRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Temporary Work Location Saved",
                temporaryWorkLocationService.save(employeeId, null, request)));
    }

    @PutMapping("/employees/{employeeId}/temporary-locations/{locationId}")
    public ResponseEntity<ApiResponse<EmployeeTemporaryWorkLocation>> updateTemporaryLocation(
            @PathVariable Long employeeId, @PathVariable Long locationId,
            @Valid @RequestBody TemporaryWorkLocationRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Temporary Work Location Updated",
                temporaryWorkLocationService.save(employeeId, locationId, request)));
    }

    @GetMapping("/me/effective")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> myEffectiveAssignment() {
        return ResponseEntity.ok(ApiResponse.success("Effective Work Assignment Fetched", service.myEffectiveAssignment()));
    }

    @GetMapping("/admin-permissions")
    public ResponseEntity<ApiResponse<List<java.util.Map<String, Object>>>> adminPermissions() {
        return ResponseEntity.ok(ApiResponse.success("Admin Permissions Fetched", service.adminPermissions()));
    }

    @PutMapping("/admin-permissions/{adminId}")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> setAdminPermission(
            @PathVariable Long adminId, @RequestBody java.util.Map<String, Boolean> body) {
        return ResponseEntity.ok(ApiResponse.success("Admin Permission Updated",
                service.setAdminPermission(adminId, Boolean.TRUE.equals(body.get("canManageWorkArrangements")))));
    }

    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<com.samayahr.entity.WorkArrangementChangeRequest>> submitChangeRequest(
            @Valid @RequestBody WorkArrangementRequests.ChangeRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Work Arrangement Request Submitted", service.submitChangeRequest(request)));
    }

    @GetMapping("/requests/mine")
    public ResponseEntity<ApiResponse<List<com.samayahr.entity.WorkArrangementChangeRequest>>> myChangeRequests() {
        return ResponseEntity.ok(ApiResponse.success("Your Work Arrangement Requests Fetched", service.myChangeRequests()));
    }

    @GetMapping("/requests/pending")
    public ResponseEntity<ApiResponse<List<com.samayahr.entity.WorkArrangementChangeRequest>>> pendingChangeRequests() {
        return ResponseEntity.ok(ApiResponse.success("Pending Work Arrangement Requests Fetched", service.pendingChangeRequests()));
    }

    @PutMapping("/requests/{requestId}/decision")
    public ResponseEntity<ApiResponse<com.samayahr.entity.WorkArrangementChangeRequest>> decideChangeRequest(
            @PathVariable Long requestId, @Valid @RequestBody WorkArrangementRequests.Decision decision) {
        return ResponseEntity.ok(ApiResponse.success("Work Arrangement Request Updated", service.decideChangeRequest(requestId, decision)));
    }

    @PostMapping("/assignments")
    public ResponseEntity<ApiResponse<EmployeeWorkAssignment>> assign(@Valid @RequestBody WorkArrangementRequests.Assignment request) {
        return ResponseEntity.ok(ApiResponse.success("Employee Work Assignment Saved", service.assign(request)));
    }

    @PutMapping("/assignments/{assignmentId}")
    public ResponseEntity<ApiResponse<EmployeeWorkAssignment>> updateFutureAssignment(
            @PathVariable Long assignmentId, @Valid @RequestBody WorkArrangementRequests.Assignment request) {
        return ResponseEntity.ok(ApiResponse.success("Future Employee Work Assignment Updated",
                service.updateFutureAssignment(assignmentId, request)));
    }

    @PutMapping("/assignments/{assignmentId}/end-date")
    public ResponseEntity<ApiResponse<EmployeeWorkAssignment>> endAssignment(
            @PathVariable Long assignmentId, @RequestBody java.util.Map<String, LocalDate> body) {
        return ResponseEntity.ok(ApiResponse.success("Employee Work Arrangement End Date Saved",
                service.endAssignment(assignmentId, body.get("effectiveTo"))));
    }
}
