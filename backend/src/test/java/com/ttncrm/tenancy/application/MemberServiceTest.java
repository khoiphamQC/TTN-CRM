package com.ttncrm.tenancy.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.domain.Role;
import com.ttncrm.tenancy.domain.TenantMembershipEntity;
import com.ttncrm.tenancy.persistence.MemberQueryRepository;
import com.ttncrm.tenancy.persistence.TenantMembershipRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock private MemberQueryRepository memberQueryRepository;
    @Mock private TenantMembershipRepository membershipRepository;

    @InjectMocks private MemberService memberService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void blocksDemotingOrDeactivatingLastActiveOrgAdmin() {
        var tenantId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var membershipId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, "ORG_ADMIN"));

        var adminMembership = new TenantMembershipEntity(membershipId, tenantId, userId, Role.ORG_ADMIN);
        when(membershipRepository.findByIdAndTenantId(membershipId, tenantId)).thenReturn(Optional.of(adminMembership));
        when(membershipRepository.countByTenantIdAndRoleAndStatus(tenantId, Role.ORG_ADMIN, "ACTIVE")).thenReturn(1L);

        assertThatThrownBy(() -> memberService.updateMember(membershipId, Role.SALES_MANAGER, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        assertThatThrownBy(() -> memberService.updateMember(membershipId, null, "INACTIVE"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("LAST_ADMIN_REQUIRED"));
    }

    @Test
    void allowsDemotingWhenAnotherActiveOrgAdminExists() {
        var tenantId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var membershipId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, "ORG_ADMIN"));

        var adminMembership = new TenantMembershipEntity(membershipId, tenantId, userId, Role.ORG_ADMIN);
        when(membershipRepository.findByIdAndTenantId(membershipId, tenantId)).thenReturn(Optional.of(adminMembership));
        when(membershipRepository.countByTenantIdAndRoleAndStatus(tenantId, Role.ORG_ADMIN, "ACTIVE")).thenReturn(2L);

        memberService.updateMember(membershipId, Role.SALES_MANAGER, null);

        assertThat(adminMembership.getRole()).isEqualTo(Role.SALES_MANAGER);
    }
}
