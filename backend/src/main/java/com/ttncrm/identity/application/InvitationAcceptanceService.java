package com.ttncrm.identity.application;

import com.ttncrm.identity.domain.UserEntity;
import com.ttncrm.identity.persistence.UserRepository;
import com.ttncrm.identity.web.AuthDtos.TenantSummary;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantRlsService;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.application.TenantProvisioningService;
import com.ttncrm.tenancy.domain.Role;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationAcceptanceService {

    public record InvitationPreview(
            String tenantName,
            String email,
            String role,
            Instant expiresAt,
            boolean userExists
    ) {}

    private final InvitationService invitationService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TenantRlsService tenantRlsService;
    private final TenantProvisioningService tenantProvisioningService;
    private final AuthService authService;

    public InvitationAcceptanceService(
            InvitationService invitationService,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TenantRlsService tenantRlsService,
            TenantProvisioningService tenantProvisioningService,
            AuthService authService
    ) {
        this.invitationService = invitationService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tenantRlsService = tenantRlsService;
        this.tenantProvisioningService = tenantProvisioningService;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public InvitationPreview preview(String rawToken) {
        var resolved = invitationService.resolveValidInvitation(rawToken);
        boolean userExists = userRepository.existsByEmailIgnoreCase(resolved.email());
        return new InvitationPreview(
                resolved.tenantName(),
                resolved.email(),
                resolved.role(),
                resolved.expiresAt(),
                userExists
        );
    }

    @Transactional
    public AuthService.AuthSessionResult accept(String rawToken, String fullName, String password) {
        var resolved = invitationService.resolveValidInvitation(rawToken);
        UserEntity user = userRepository.findByEmailIgnoreCase(resolved.email()).orElse(null);

        if (user == null) {
            if (fullName == null || fullName.trim().length() < 2) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "FULL_NAME_REQUIRED", "Full name is required");
            }
            if (password == null || password.length() < 8) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_SHORT", "Password must be at least 8 characters");
            }
            user = userRepository.save(new UserEntity(
                    UUID.randomUUID(),
                    resolved.email(),
                    passwordEncoder.encode(password),
                    fullName.trim()
            ));
        } else {
            if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid password for existing account");
            }
        }

        tenantRlsService.bindTenantToTransaction(resolved.tenantId());
        invitationService.markAccepted(resolved.id(), resolved.tenantId());
        tenantProvisioningService.addMemberToTenant(
                resolved.tenantId(),
                user.getId(),
                Role.valueOf(resolved.role())
        );

        return authService.issueSessionForUser(
                user,
                new TenantSummary(resolved.tenantId(), resolved.tenantName(), resolved.tenantSlug()),
                resolved.role()
        );
    }
}
