package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.service.PlatformBillingService;
import com.samayahr.service.PlatformBillingService.InvoiceInput;
import com.samayahr.service.PlatformBillingService.PaymentInput;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/global-admin/billing")
public class PlatformBillingController {
    private final PlatformBillingService billing;
    public PlatformBillingController(PlatformBillingService billing) { this.billing = billing; }

    @GetMapping("/invoices")
    public ResponseEntity<ApiResponse<List<Map<String,Object>>>> invoices(@RequestParam(required = false) Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("Invoices Fetched", billing.list(companyId)));
    }
    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<List<Map<String,Object>>>> allPayments() {
        return ResponseEntity.ok(ApiResponse.success("Recorded Payments Fetched", billing.allPayments()));
    }
    @PostMapping("/companies/{companyId}/invoices")
    public ResponseEntity<ApiResponse<Map<String,Object>>> create(@PathVariable Long companyId, @RequestBody InvoiceInput input) {
        return ResponseEntity.ok(ApiResponse.success("Invoice Issued", billing.create(companyId, input)));
    }
    @GetMapping("/invoices/{invoiceId}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long invoiceId, @RequestParam(defaultValue = "false") boolean inline) {
        byte[] file = billing.pdf(invoiceId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, (inline ? "inline" : "attachment") + "; filename=\"invoice-" + invoiceId + ".pdf\"")
            .body(file);
    }
    @PostMapping("/invoices/{invoiceId}/payments")
    public ResponseEntity<ApiResponse<Map<String,Object>>> payment(@PathVariable Long invoiceId, @RequestBody PaymentInput input) {
        return ResponseEntity.ok(ApiResponse.success("Manual Payment Recorded", billing.recordPayment(invoiceId, input)));
    }
    @PostMapping("/invoices/{invoiceId}/issue")
    public ResponseEntity<ApiResponse<Map<String,Object>>> issue(@PathVariable Long invoiceId) {
        return ResponseEntity.ok(ApiResponse.success("Invoice Issued", billing.issue(invoiceId)));
    }
    @GetMapping("/invoices/{invoiceId}/payments")
    public ResponseEntity<ApiResponse<List<Map<String,Object>>>> payments(@PathVariable Long invoiceId) {
        return ResponseEntity.ok(ApiResponse.success("Payment History Fetched", billing.payments(invoiceId)));
    }
    @PostMapping("/invoices/{invoiceId}/send")
    public ResponseEntity<ApiResponse<Map<String,Object>>> send(@PathVariable Long invoiceId) {
        return ResponseEntity.ok(ApiResponse.success("Invoice Email Submission Attempted", billing.send(invoiceId)));
    }
    @PatchMapping("/invoices/{invoiceId}/cancel")
    public ResponseEntity<ApiResponse<Map<String,Object>>> cancel(@PathVariable Long invoiceId, @RequestBody(required = false) Map<String,String> input) {
        return ResponseEntity.ok(ApiResponse.success("Invoice Cancelled", billing.cancel(invoiceId, input == null ? null : input.get("notes"))));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> badRequest(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(ApiResponse.error(error.getMessage()));
    }
}
