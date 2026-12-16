package com.ttncrm.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.application.MemberService;
import com.ttncrm.tenancy.domain.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Verifies Slice 2 Invitation & Member rules (TC003, TC004, cross-tenant isolation)
 * against live PostgreSQL 16 with FORCE ROW LEVEL SECURITY.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class InvitationIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private InvitationService invitationService;
    @Autowired private InvitationAcceptanceService acceptanceService;
    @Autowired private MemberService memberService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void invitationLifecycleEnforcesSingleUseAndCrossTenantIsolation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Admin A", "admin-a-" + suffix + "@alpha.test", "StrongPass123!", "Alpha " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Admin B", "admin-b-" + suffix + "@beta.test", "StrongPass123!", "Beta " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID adminA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID adminB = orgB.response().user().id();

        // Act as ORG_ADMIN of Tenant A
        setAuth(tenantA, adminA, "ORG_ADMIN");
        String invitedEmail = "sales-" + suffix + "@alpha.test";
        var createdInvite = invitationService.createInvitation(invitedEmail, Role.SALES_REP);
        assertThat(createdInvite.rawToken()).isNotBlank();

        // Cross-tenant check: Tenant B cannot see or revoke Tenant A's invitation
        setAuth(tenantB, adminB, "ORG_ADMIN");
        assertThat(invitationService.listPendingInvitations()).isEmpty();
        assertThatThrownBy(() -> invitationService.revokeInvitation(createdInvite.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        // Clear auth for public preview & accept (TC003)
        cleanup();
        var preview = acceptanceService.preview(createdInvite.rawToken());
        assertThat(preview.email()).isEqualTo(invitedEmail);
        assertThat(preview.role()).isEqualTo("SALES_REP");
        assertThat(preview.userExists()).isFalse();

        var acceptedSession = acceptanceService.accept(createdInvite.rawToken(), "Sales Rep 1", "StrongPass123!");
        assertThat(acceptedSession.response().tenant().id()).isEqualTo(tenantA);
        assertThat(acceptedSession.response().role()).isEqualTo("SALES_REP");

        // Single-use token cannot be replayed
        assertThatThrownBy(() -> acceptanceService.preview(createdInvite.rawToken()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVITATION_ALREADY_USED"));

        // BR-TEN-03: Cannot invite an already active member
        setAuth(tenantA, adminA, "ORG_ADMIN");
        assertThatThrownBy(() -> invitationService.createInvitation(invitedEmail, Role.PRESALES))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("MEMBER_ALREADY_EXISTS"));

        // TC004: Cannot demote last active ORG_ADMIN in Tenant A
        var membersA = memberService.listMembers();
        assertThat(membersA).hasSize(2);
        UUID adminAMembershipId = membersA.stream()
                .filter(m -> m.userId().equals(adminA))
                .findFirst()
                .orElseThrow()
                .membershipId();

        assertThatThrownBy(() -> memberService.updateMember(adminAMembershipId, Role.SALES_MANAGER, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("LAST_ADMIN_REQUIRED"));
    }

    private static void setAuth(UUID tenantId, UUID userId, String role) {
        var principal = new TenantContext.TenantPrincipal(tenantId, userId, role);
        TenantContext.set(principal);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))
                )
        );
    }
}
