package com.ttncrm.identity.application;

import com.ttncrm.identity.domain.RefreshTokenEntity;
import com.ttncrm.identity.domain.UserEntity;
import com.ttncrm.identity.persistence.LoginMembershipLookupRepository;
import com.ttncrm.identity.persistence.RefreshTokenRepository;
import com.ttncrm.identity.persistence.UserRepository;
import com.ttncrm.identity.web.AuthDtos.AuthResponse;
import com.ttncrm.identity.web.AuthDtos.LoginRequest;
import com.ttncrm.identity.web.AuthDtos.OrganizationMembershipResponse;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.identity.web.AuthDtos.TenantSummary;
import com.ttncrm.identity.web.AuthDtos.UserSummary;
import com.ttncrm.sales.application.PipelineStageSeedService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.security.JwtProperties;
import com.ttncrm.shared.security.JwtService;
import com.ttncrm.shared.security.TokenUtil;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.TenantProvisioningService;
import com.ttncrm.tenancy.domain.Role;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    public record AuthSessionResult(AuthResponse response, String accessToken, String refreshToken) {}

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginMembershipLookupRepository membershipLookupRepository;
    private final TenantProvisioningService tenantProvisioningService;
    private final PipelineStageSeedService pipelineStageSeedService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            LoginMembershipLookupRepository membershipLookupRepository,
            TenantProvisioningService tenantProvisioningService,
            PipelineStageSeedService pipelineStageSeedService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.membershipLookupRepository = membershipLookupRepository;
        this.tenantProvisioningService = tenantProvisioningService;
        this.pipelineStageSeedService = pipelineStageSeedService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public AuthSessionResult signup(SignupRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Email is already registered");
        }

        UUID userId = UUID.randomUUID();
        UserEntity user = userRepository.save(new UserEntity(
                userId,
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.fullName().trim()
        ));

        var tenant = tenantProvisioningService.createOrganizationWithOwner(request.organizationName(), user.getId());
        pipelineStageSeedService.seedDefaultStages(tenant.id());

        return issueSession(user, new TenantSummary(tenant.id(), tenant.name(), tenant.slug()), Role.ORG_ADMIN.name());
    }

    @Transactional
    public AuthSessionResult login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(u -> "ACTIVE".equals(u.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }

        var membership = membershipLookupRepository.findPrimaryMembership(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "NO_ACTIVE_MEMBERSHIP", "No active organization membership"));

        return issueSession(
                user,
                new TenantSummary(membership.tenantId(), membership.tenantName(), membership.tenantSlug()),
                membership.role()
        );
    }

    @Transactional
    public AuthSessionResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Refresh token is missing");
        }

        RefreshTokenEntity tokenEntity = refreshTokenRepository.findByTokenHash(TokenUtil.sha256Hex(rawRefreshToken))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Invalid refresh token"));

        Instant now = Instant.now();
        if (!tokenEntity.isUsable(now)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "EXPIRED_REFRESH_TOKEN", "Refresh token has expired or been revoked");
        }

        tokenEntity.revoke(now);

        UserEntity user = userRepository.findById(tokenEntity.getUserId())
                .filter(u -> "ACTIVE".equals(u.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_INACTIVE", "User is not active"));

        var membership = membershipLookupRepository.findMembershipInTenant(user.getId(), tokenEntity.getTenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "MEMBERSHIP_INACTIVE", "Membership is not active"));

        return issueSession(
                user,
                new TenantSummary(membership.tenantId(), membership.tenantName(), membership.tenantSlug()),
                membership.role()
        );
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(TokenUtil.sha256Hex(rawRefreshToken))
                .ifPresent(token -> token.revoke(Instant.now()));
    }

    @Transactional(readOnly = true)
    public AuthResponse me(TenantContext.TenantPrincipal principal) {
        UserEntity user = userRepository.findById(principal.userId())
                .filter(u -> "ACTIVE".equals(u.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_INACTIVE", "User is not active"));

        var tenant = tenantProvisioningService.requireActiveTenant(principal.tenantId());
        return new AuthResponse(
                new UserSummary(user.getId(), user.getFullName(), user.getEmail()),
                new TenantSummary(tenant.id(), tenant.name(), tenant.slug()),
                principal.role()
        );
    }

    @Transactional(readOnly = true)
    public List<OrganizationMembershipResponse> listOrganizations(TenantContext.TenantPrincipal principal) {
        return membershipLookupRepository.findAllMemberships(principal.userId()).stream()
                .map(m -> new OrganizationMembershipResponse(
                        m.tenantId(),
                        m.tenantName(),
                        m.tenantSlug(),
                        m.role(),
                        m.tenantId().equals(principal.tenantId())
                ))
                .toList();
    }

    @Transactional
    public AuthSessionResult switchTenant(
            TenantContext.TenantPrincipal principal,
            UUID targetTenantId,
            String currentRefreshToken
    ) {
        UserEntity user = userRepository.findById(principal.userId())
                .filter(u -> "ACTIVE".equals(u.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_INACTIVE", "User is not active"));

        var membership = membershipLookupRepository.findMembershipInTenant(principal.userId(), targetTenantId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "TENANT_ACCESS_DENIED",
                        "Bạn không có quyền truy cập vào Organization này"
                ));

        if (currentRefreshToken != null && !currentRefreshToken.isBlank()) {
            refreshTokenRepository.findByTokenHash(TokenUtil.sha256Hex(currentRefreshToken))
                    .ifPresent(token -> token.revoke(Instant.now()));
        }

        return issueSession(
                user,
                new TenantSummary(membership.tenantId(), membership.tenantName(), membership.tenantSlug()),
                membership.role()
        );
    }

    public AuthSessionResult issueSessionForUser(UserEntity user, TenantSummary tenant, String role) {
        return issueSession(user, tenant, role);
    }

    private AuthSessionResult issueSession(UserEntity user, TenantSummary tenant, String role) {
        String accessToken = jwtService.issueAccessToken(user.getId(), tenant.id(), role);
        String rawRefreshToken = TokenUtil.generateOpaqueToken();
        refreshTokenRepository.save(new RefreshTokenEntity(
                UUID.randomUUID(),
                user.getId(),
                tenant.id(),
                TokenUtil.sha256Hex(rawRefreshToken),
                Instant.now().plusSeconds(jwtProperties.refreshTtlSeconds())
        ));

        var response = new AuthResponse(
                new UserSummary(user.getId(), user.getFullName(), user.getEmail()),
                tenant,
                role
        );
        return new AuthSessionResult(response, accessToken, rawRefreshToken);
    }
}
