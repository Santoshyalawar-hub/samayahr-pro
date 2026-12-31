package com.samayahr.controller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.samayahr.dto.request.LoginRequest;
import com.samayahr.dto.request.RegisterRequest;
import com.samayahr.dto.response.ApiResponse;
import com.samayahr.dto.response.AuthResponse;
import com.samayahr.service.AuthService;
import com.samayahr.service.PasswordResetService;
import com.samayahr.service.ActivityLogService;
import com.samayahr.repository.UserRepository;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

	@Autowired
    private AuthService authService;

    @Autowired(required = false)
    private PasswordResetService passwordResetService;

    @Autowired private ActivityLogService activityLogService;
    @Autowired private UserRepository userRepository;
    @Value("${app.email.google.client-id:}") private String googleClientId;

    @GetMapping("/google/config")
    public ResponseEntity<ApiResponse<Map<String, String>>> googleConfig() {
        return ResponseEntity.ok(ApiResponse.success("Google Sign-In Configuration Fetched",
                Map.of("clientId", googleClientId == null ? "" : googleClientId)));
    }

    @PostMapping("/google")
    public ResponseEntity<ApiResponse<AuthResponse>> googleLogin(@RequestBody Map<String, String> request) {
        try {
            AuthResponse response = authService.loginWithGoogle(request == null ? null : request.get("credential"));
            logLogin(response.getEmail(), "AUTH_GOOGLE_LOGIN_SUCCESS", "success");
            return ResponseEntity.ok(ApiResponse.success("Google Sign-In Successful", response));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(401).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@RequestBody RegisterRequest request) {
        try {
            AuthResponse response = authService.register(request);
            String message = response.isEmailSent()
                    ? "Registration successful. Account verification email sent."
                    : "Account created, but verification email could not be sent. Check mail configuration and resend it.";
            return ResponseEntity.ok(ApiResponse.success(message, response));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@RequestBody LoginRequest request) {
        try {
            AuthResponse response = authService.login(request);
            logLogin(request.getEmail(), "AUTH_LOGIN_SUCCESS", "success");
            return ResponseEntity.ok(ApiResponse.success("Login Successful", response));
        } catch (Exception e) {
            logLogin(request.getEmail(), "AUTH_LOGIN_FAILED", "warning");
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    private void logLogin(String email, String eventType, String severity) {
        try {
            var user = email == null ? null : userRepository.findByEmail(email.trim()).orElse(null);
            activityLogService.log(eventType, eventType.equals("AUTH_LOGIN_SUCCESS") ? "Account sign-in succeeded" : "Account sign-in failed",
                    severity, "Auth", user == null ? null : user.getCompanyId(), user == null ? null : user.getTenantCode(),
                    user == null ? null : user.getId(), user == null ? "Unrecognized account" : user.getFullName());
        } catch (Exception ignored) {
            // Authentication responses must not fail because telemetry is unavailable.
        }
    }

    @GetMapping("/validate")
    public ResponseEntity<ApiResponse<String>> validateToken() {
        return ResponseEntity.ok(ApiResponse.success("Token Is Valid", null));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<String>> logout() {
        return ResponseEntity.ok(ApiResponse.success("Logged Out Successfully", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<?>> getCurrentUser() {
        try {
            var user = authService.getCurrentUser();
            return ResponseEntity.ok(ApiResponse.success("User Fetched", user));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /**
     * POST /api/auth/forgot-password
     * Body: { "email": "user@company.com" }
     * Always returns success to prevent email enumeration.
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<String>> forgotPassword(@RequestBody Map<String, String> body) {
        try {
            if (passwordResetService != null) {
                passwordResetService.requestPasswordReset(body.get("email"));
            }
        } catch (Exception ignored) {
            // Silently ignore — always return 200 to prevent enumeration
        }
        return ResponseEntity.ok(ApiResponse.success(
            "If That Email Is Registered, A Reset Link Has Been Sent.", null));
    }

    /**
     * POST /api/auth/reset-password
     * Body: { "token": "uuid", "newPassword": "..." }
     */
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<String>> resetPassword(@RequestBody Map<String, String> body) {
        try {
            if (passwordResetService == null)
                throw new RuntimeException("Password reset service is not available.");
            passwordResetService.resetPassword(body.get("token"), body.get("newPassword"));
            return ResponseEntity.ok(ApiResponse.success("Password Has Been Reset Successfully.", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/verify-email")
    public ResponseEntity<ApiResponse<String>> verifyEmail(@RequestParam("token") String token) {
        try {
            if (passwordResetService == null)
                throw new RuntimeException("Email verification service is not available.");
            passwordResetService.verifyEmail(token);
            return ResponseEntity.ok(ApiResponse.success("Email Verified. Your Account Is Active.", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<ApiResponse<String>> resendVerification(@RequestBody Map<String, String> body) {
        try {
            if (passwordResetService != null)
                passwordResetService.resendVerificationEmail(body.get("email"));
        } catch (Exception ignored) {
            // Keep the response generic to avoid revealing account existence.
        }
        return ResponseEntity.ok(ApiResponse.success(
                "If The Account Needs Verification, A New Link Has Been Sent.", null));
    }
}
