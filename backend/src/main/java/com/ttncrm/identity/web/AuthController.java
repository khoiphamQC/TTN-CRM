package com.ttncrm.identity.web;

import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.AuthResponse;
import com.ttncrm.identity.web.AuthDtos.LoginRequest;
import com.ttncrm.identity.web.AuthDtos.OrganizationMembershipResponse;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.identity.web.AuthDtos.SwitchTenantRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.security.JwtAuthenticationFilter;
import com.ttncrm.shared.tenancy.TenantContext;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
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
    private final AuthCookieWriter cookieWriter;

    public AuthController(AuthService authService, AuthCookieWriter cookieWriter) {
        this.authService = authService;
        this.cookieWriter = cookieWriter;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(
            @Valid @RequestBody SignupRequest request,
            HttpServletResponse response
    ) {
        var session = authService.signup(request);
        cookieWriter.writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.status(HttpStatus.CREATED).body(session.response());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response
    ) {
        var session = authService.login(request);
        cookieWriter.writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.ok(session.response());
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = JwtAuthenticationFilter.REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse response
    ) {
        var session = authService.refresh(refreshToken);
        cookieWriter.writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.ok(session.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = JwtAuthenticationFilter.REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse response
    ) {
        authService.logout(refreshToken);
        cookieWriter.clearAuthCookies(response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> me() {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        return ResponseEntity.ok(authService.me(principal));
    }

    @GetMapping("/organizations")
    public ResponseEntity<List<OrganizationMembershipResponse>> organizations() {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        return ResponseEntity.ok(authService.listOrganizations(principal));
    }

    @PostMapping("/switch-tenant")
    public ResponseEntity<AuthResponse> switchTenant(
            @Valid @RequestBody SwitchTenantRequest request,
            @CookieValue(name = JwtAuthenticationFilter.REFRESH_COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse response
    ) {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        var session = authService.switchTenant(principal, request.tenantId(), refreshToken);
        cookieWriter.writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.ok(session.response());
    }
}
