package com.ttncrm.tenancy.web;

import com.ttncrm.tenancy.application.MemberService;
import com.ttncrm.tenancy.domain.Role;
import com.ttncrm.tenancy.persistence.MemberQueryRepository.MemberRow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members")
public class MemberController {

    public record UpdateMemberRequest(
            Role role,
            @Pattern(regexp = "ACTIVE|INACTIVE") String status
    ) {}

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public ResponseEntity<List<MemberRow>> listMembers() {
        return ResponseEntity.ok(memberService.listMembers());
    }

    @PatchMapping("/{membershipId}")
    public ResponseEntity<Void> updateMember(
            @PathVariable UUID membershipId,
            @Valid @RequestBody UpdateMemberRequest request
    ) {
        memberService.updateMember(membershipId, request.role(), request.status());
        return ResponseEntity.noContent().build();
    }
}
