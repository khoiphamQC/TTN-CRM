package com.ttncrm.identity.web;

import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.AuthResponse;
import com.ttncrm.identity.web.AuthDtos.LoginRequest;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.security.CookieProperties;
import com.ttncrm.shared.security.JwtAuthenticationFilter;
import com.ttncrm.shared.security.JwtProperties;
import com.ttncrm.shared.tenancy.TenantContext;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtProperties jwtProperties;
    private final CookieProperties cookieProperties;

    public AuthController(
            AuthService authService,
            JwtProperties jwtProperties,
            CookieProperties cookieProperties
    ) {
        this.authService = authService;
        this.jwtProperties = jwtProperties;
        this.cookieProperties = cookieProperties;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(
            @Valid @RequestBody SignupRequest request,
            HttpServletResponse response
    ) {
        var session = authService.signup(request);
        writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.status(HttpStatus.CREATED).body(session.response());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response
    ) {
        var session = authService.login(request);
        writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.ok(session.response());
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = JwtAuthenticationFilter.REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse response
    ) {
        var session = authService.refresh(refreshToken);
        writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.ok(session.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = JwtAuthenticationFilter.REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse response
    ) {
        authService.logout(refreshToken);
        clearAuthCookies(response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> me() {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        return ResponseEntity.ok(authService.me(principal));
    }

    private void writeAuthCookies(HttpServletResponse response, String accessToken, String refreshToken) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                JwtAuthenticationFilter.ACCESS_COOKIE_NAME,
                accessToken,
                jwtProperties.accessTtlSeconds()
        ).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                JwtAuthenticationFilter.REFRESH_COOKIE_NAME,
                refreshToken,
                jwtProperties.refreshTtlSeconds()
        ).toString());
    }

    private void clearAuthCookies(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "", 0).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(JwtAuthenticationFilter.REFRESH_COOKIE_NAME, "", 0).toString());
    }

    private ResponseCookie buildCookie(String name, String value, long maxAgeSeconds) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path("/")
                .maxAge(maxAgeSeconds)
                .build();
    }
}
