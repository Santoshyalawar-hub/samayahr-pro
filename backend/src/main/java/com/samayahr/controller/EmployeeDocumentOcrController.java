package com.samayahr.controller;

import java.io.IOException;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.service.EmployeeDocumentOcrService;

@RestController
@RequestMapping("/api/admin/employee-registration/ocr")
@PreAuthorize("hasAnyAuthority('ADMIN', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'GLOBAL_ADMIN')")
public class EmployeeDocumentOcrController {
    private final EmployeeDocumentOcrService ocrService;

    public EmployeeDocumentOcrController(EmployeeDocumentOcrService ocrService) {
        this.ocrService = ocrService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, String>>> extract(
            @RequestPart("file") MultipartFile file,
            @RequestPart("documentType") String documentType) {
        try {
            Map<String, String> fields = ocrService.extract(file, documentType);
            return ResponseEntity.ok(ApiResponse.success("Document scanned. Review the suggested fields before applying them.", fields));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(e.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("The document could not be processed. Please try another file."));
        }
    }
}
