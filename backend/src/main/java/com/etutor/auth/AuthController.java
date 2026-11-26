package com.etutor.auth;

import com.etutor.auth.dto.AuthResponse;
import com.etutor.auth.dto.LoginRequest;
import com.etutor.auth.dto.RegisterRequest;
import com.etutor.common.config.AppProperties;
import com.etutor.common.exception.TooManyRequestsException;
import com.etutor.common.ratelimit.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Register, login, refresh token rotation, and logout")
public class AuthController {

    public static final String REFRESH_COOKIE_NAME = "refresh_token";
    private static final String REFRESH_COOKIE_PATH = "/api/v1/auth";
    private static final int AUTH_RATE_LIMIT_MAX = 20;
    private static final Duration AUTH_RATE_LIMIT_WINDOW = Duration.ofMinutes(1);

    private final AuthService authService;
    private final AppProperties appProperties;
    private final RateLimiter rateLimiter;

    public AuthController(
            AuthService authService,
            AppProperties appProperties,
            RateLimiter rateLimiter
    ) {
        this.authService = authService;
        this.appProperties = appProperties;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new student or tutor account")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        enforceRateLimit("auth:register:" + clientIp(httpRequest));
        AuthService.AuthResult result = authService.register(request);
        setRefreshCookie(httpResponse, result.rawRefreshToken());
        return ResponseEntity.status(HttpStatus.CREATED).body(result.response());
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email/username and password")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        enforceRateLimit("auth:login:" + clientIp(httpRequest));
        AuthService.AuthResult result = authService.login(request);
        setRefreshCookie(httpResponse, result.rawRefreshToken());
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token cookie and issue a new access token")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        enforceRateLimit("auth:refresh:" + clientIp(httpRequest));
        AuthService.AuthResult result = authService.refresh(refreshToken);
        setRefreshCookie(httpResponse, result.rawRefreshToken());
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke refresh token family and clear cookie")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse httpResponse
    ) {
        authService.logout(refreshToken);
        clearRefreshCookie(httpResponse);
        return ResponseEntity.noContent().build();
    }

    private void enforceRateLimit(String key) {
        if (!rateLimiter.tryConsume(key, AUTH_RATE_LIMIT_MAX, AUTH_RATE_LIMIT_WINDOW)) {
            throw new TooManyRequestsException("Too many authentication requests. Please try again later.");
        }
    }

    private void setRefreshCookie(HttpServletResponse response, String rawToken) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, rawToken)
                .httpOnly(true)
                .secure(appProperties.cookie().secure())
                .sameSite("Lax")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(Duration.ofDays(appProperties.jwt().refreshExpirationDays()))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(appProperties.cookie().secure())
                .sameSite("Lax")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
