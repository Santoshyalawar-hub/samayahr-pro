package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.Company;
import com.samayahr.entity.User;
import com.samayahr.service.CompanyService;
import com.samayahr.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/company-profile")
@CrossOrigin(origins = "*")
public class CompanyProfileController {
    @Autowired private CompanyService companyService;
    @Autowired private UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<Company>> getMyCompany() {
        return ResponseEntity.ok(ApiResponse.success("Company Profile Fetched", scopedCompany()));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<Company>> updateMyCompany(@RequestBody Map<String, Object> body) {
        Company current = scopedCompany();
        Company changes = new Company();
        if (body.containsKey("displayName")) changes.setDisplayName(value(body, "displayName"));
        if (body.containsKey("officialEmail")) changes.setOfficialEmail(value(body, "officialEmail"));
        if (body.containsKey("phone")) changes.setPhoneNumber(value(body, "phone"));
        if (body.containsKey("phoneNumber")) changes.setPhoneNumber(value(body, "phoneNumber"));
        if (body.containsKey("website")) changes.setWebsite(value(body, "website"));
        if (body.containsKey("industry")) changes.setIndustry(value(body, "industry"));
        if (body.containsKey("address")) changes.setAddress(value(body, "address"));
        if (body.containsKey("city")) changes.setCity(value(body, "city"));
        if (body.containsKey("state")) changes.setState(value(body, "state"));
        if (body.containsKey("country")) changes.setCountry(value(body, "country"));
        if (body.containsKey("pincode")) changes.setPincode(value(body, "pincode"));
        Company updated = companyService.update(current.getId(), changes);
        return ResponseEntity.ok(ApiResponse.success("Company Profile Updated", updated));
    }

    @PutMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Company>> uploadLogo(@RequestParam("file") MultipartFile file) throws Exception {
        Company current = scopedCompany();
        Company updated = companyService.uploadLogo(current.getId(), file);
        return ResponseEntity.ok(ApiResponse.success("Company Logo Updated", updated));
    }

    private Company scopedCompany() {
        User caller = userService.getCurrentUser();
        User.Role role = caller.getRole();
        if (role != User.Role.COMPANY_ADMIN && role != User.Role.ADMIN && role != User.Role.SUPER_ADMIN)
            throw new AccessDeniedException("Company administrator access is required");
        if (caller.getCompanyId() == null)
            throw new AccessDeniedException("No company is linked to this account");
        Company company = companyService.getById(caller.getCompanyId());
        if (!java.util.Objects.equals(company.getTenantCode(), caller.getTenantCode()))
            throw new AccessDeniedException("Company tenant does not match this account");
        return company;
    }

    private String value(Map<String, Object> body, String key) {
        Object raw = body.get(key);
        return raw == null ? null : raw.toString();
    }
}
