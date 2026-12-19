package com.expensemanager.api;

import com.expensemanager.dto.AuthDtos.*;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.security.AppProperties;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.security.FirebaseTokenVerifier;
import com.expensemanager.security.FirebaseTokenVerifier.FirebaseTokenInvalidException;
import com.expensemanager.security.FirebaseTokenVerifier.VerifiedFirebaseToken;
import com.expensemanager.security.JwtService;
import com.expensemanager.security.OAuth2AuthenticationSuccessHandler;
import com.expensemanager.service.AuthService;
import com.expensemanager.service.AuthService.AuthResult;
import com.expensemanager.service.FirebaseIdentityService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final String REFRESH_COOKIE_NAME = "refresh_token";

    private final AuthService authService;
    private final CurrentUserService currentUserService;
    private final JwtService jwtService;
    private final AppProperties appProperties;
    private final FirebaseTokenVerifier firebaseTokenVerifier;
    private final FirebaseIdentityService firebaseIdentityService;

    public AuthController(AuthService authService,
                          CurrentUserService currentUserService,
                          JwtService jwtService,
                          AppProperties appProperties,
                          FirebaseTokenVerifier firebaseTokenVerifier,
                          FirebaseIdentityService firebaseIdentityService) {
        this.authService = authService;
        this.currentUserService = currentUserService;
        this.jwtService = jwtService;
        this.appProperties = appProperties;
        this.firebaseTokenVerifier = firebaseTokenVerifier;
        this.firebaseIdentityService = firebaseIdentityService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req,
                                                 HttpServletResponse response) {
        AuthResult result = authService.register(req);
        addRefreshCookie(response, result.rawRefreshToken(),
                Duration.ofDays(appProperties.getJwt().getRefreshTtlDays()));
        return ResponseEntity.status(HttpStatus.CREATED).body(result.response());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req,
                                              HttpServletResponse response) {
        AuthResult result = authService.login(req);
        addRefreshCookie(response, result.rawRefreshToken(),
                Duration.ofDays(appProperties.getJwt().getRefreshTtlDays()));
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse response) {
        AuthResult result = authService.refresh(refreshToken);
        addRefreshCookie(response, result.rawRefreshToken(),
                Duration.ofDays(appProperties.getJwt().getRefreshTtlDays()));
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse response) {
        authService.logout(refreshToken);
        addRefreshCookie(response, "", Duration.ZERO);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public Map<String, String> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        authService.requestPasswordReset(req.email());
        return Map.of("message", "If an account with that email exists, a password reset link has been sent.");
    }

    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        authService.resetPassword(req);
        return Map.of("message", "Password has been reset successfully.");
    }

    @GetMapping("/me")
    public UserProfile me() {
        UserEntity user = currentUserService.requireUser();
        return new UserProfile(user.getId(), user.getEmail(), user.getFullName());
    }

    @GetMapping("/identities")
    public List<Map<String, Object>> identities() {
        return authService.listIdentities(currentUserService.requireUserId());
    }

    @PostMapping("/firebase/link")
    public ResponseEntity<?> linkFirebaseAccount(@RequestBody Map<String, String> body) {
        String idToken = body != null ? body.get("idToken") : null;
        if (idToken == null || idToken.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Firebase idToken is required."));
        }
        try {
            VerifiedFirebaseToken verified = firebaseTokenVerifier.verifyIdToken(idToken.trim());
            if (verified == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(Map.of("error", "Firebase token verification is not configured."));
            }
            UserEntity user = firebaseIdentityService.linkFirebaseIdentity(
                    currentUserService.requireUserId(), verified);
            return ResponseEntity.ok(new UserProfile(user.getId(), user.getEmail(), user.getFullName()));
        } catch (FirebaseTokenInvalidException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid, expired, or revoked Firebase ID token."));
        }
    }

    @PostMapping("/google/link-intent")
    public Map<String, String> googleLinkIntent(HttpServletResponse response) {
        String linkToken = jwtService.generateOAuthLinkToken(currentUserService.requireUserId());
        ResponseCookie cookie = ResponseCookie.from(OAuth2AuthenticationSuccessHandler.OAUTH_LINK_COOKIE, linkToken)
                .httpOnly(true)
                .secure(appProperties.getCookie().isSecure())
                .path("/api/auth")
                .sameSite("Lax")
                .maxAge(Duration.ofMinutes(5))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return Map.of("authorizeUrl", "/api/auth/oauth2/authorization/google");
    }

    private void addRefreshCookie(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(appProperties.getCookie().isSecure())
                .path("/api/auth")
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
