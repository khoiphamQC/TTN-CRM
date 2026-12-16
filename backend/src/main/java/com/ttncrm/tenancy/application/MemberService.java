package com.ttncrm.tenancy.application;

import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.domain.Role;
import com.ttncrm.tenancy.domain.TenantMembershipEntity;
import com.ttncrm.tenancy.persistence.MemberQueryRepository;
import com.ttncrm.tenancy.persistence.MemberQueryRepository.MemberRow;
import com.ttncrm.tenancy.persistence.TenantMembershipRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {

    private final MemberQueryRepository memberQueryRepository;
    private final TenantMembershipRepository membershipRepository;

    public MemberService(
            MemberQueryRepository memberQueryRepository,
            TenantMembershipRepository membershipRepository
    ) {
        this.memberQueryRepository = memberQueryRepository;
        this.membershipRepository = membershipRepository;
    }

    @Transactional(readOnly = true)
    public List<MemberRow> listMembers() {
        return memberQueryRepository.findAllMembersInCurrentTenant();
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public void updateMember(UUID membershipId, Role newRole, String newStatus) {
        UUID tenantId = TenantContext.requireTenantId();
        TenantMembershipEntity membership = membershipRepository.findByIdAndTenantId(membershipId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "Member not found"));

        boolean currentlyActiveAdmin =
                membership.getRole() == Role.ORG_ADMIN && "ACTIVE".equals(membership.getStatus());

        Role targetRole = newRole != null ? newRole : membership.getRole();
        String targetStatus = newStatus != null ? newStatus : membership.getStatus();
        boolean remainsActiveAdmin = targetRole == Role.ORG_ADMIN && "ACTIVE".equals(targetStatus);

        // BR-TEN-02: Never demote or deactivate the last active ORG_ADMIN
        if (currentlyActiveAdmin && !remainsActiveAdmin) {
            long activeAdmins = membershipRepository.countByTenantIdAndRoleAndStatus(
                    tenantId, Role.ORG_ADMIN, "ACTIVE"
            );
            if (activeAdmins <= 1) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "LAST_ADMIN_REQUIRED",
                        "At least one active ORG_ADMIN is required"
                );
            }
        }

        if (newRole != null) {
            membership.updateRole(newRole);
        }
        if (newStatus != null) {
            membership.updateStatus(newStatus);
        }
    }
}
