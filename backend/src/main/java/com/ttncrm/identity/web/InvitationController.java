package com.ttncrm.identity.web;

import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.application.InvitationAcceptanceService.InvitationPreview;
import com.ttncrm.identity.web.AuthDtos.AuthResponse;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.application.InvitationService.CreatedInvitation;
import com.ttncrm.tenancy.application.InvitationService.PendingInvitationSummary;
import com.ttncrm.tenancy.domain.Role;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/invitations")
public class InvitationController {

    public record CreateInvitationRequest(
            @NotBlank @Email String email,
            @NotNull Role role
    ) {}

    public record AcceptInvitationRequest(
            @NotBlank String token,
            String fullName,
            @NotBlank String password
    ) {}

    private final InvitationService invitationService;
    private final InvitationAcceptanceService acceptanceService;
    private final AuthCookieWriter cookieWriter;

    public InvitationController(
            InvitationService invitationService,
            InvitationAcceptanceService acceptanceService,
            AuthCookieWriter cookieWriter
    ) {
        this.invitationService = invitationService;
        this.acceptanceService = acceptanceService;
        this.cookieWriter = cookieWriter;
    }

    @GetMapping
    public ResponseEntity<List<PendingInvitationSummary>> listPending() {
        return ResponseEntity.ok(invitationService.listPendingInvitations());
    }

    @PostMapping
    public ResponseEntity<CreatedInvitation> create(@Valid @RequestBody CreateInvitationRequest request) {
        var created = invitationService.createInvitation(request.email(), request.role());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{invitationId}")
    public ResponseEntity<Void> revoke(@PathVariable UUID invitationId) {
        invitationService.revokeInvitation(invitationId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/preview")
    public ResponseEntity<InvitationPreview> preview(@RequestParam String token) {
        return ResponseEntity.ok(acceptanceService.preview(token));
    }

    @PostMapping("/accept")
    public ResponseEntity<AuthResponse> accept(
            @Valid @RequestBody AcceptInvitationRequest request,
            HttpServletResponse response
    ) {
        var session = acceptanceService.accept(request.token(), request.fullName(), request.password());
        cookieWriter.writeAuthCookies(response, session.accessToken(), session.refreshToken());
        return ResponseEntity.ok(session.response());
    }
}
