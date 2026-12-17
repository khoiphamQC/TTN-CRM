package com.ttncrm.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.attachment.application.AttachmentService;
import com.ttncrm.attachment.domain.AttachmentEntityType;
import com.ttncrm.attachment.persistence.FileAttachmentRepository;
import com.ttncrm.attachment.web.AttachmentDtos.AttachmentResponse;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.outsourcing.application.RequirementBriefService;
import com.ttncrm.outsourcing.domain.ProjectType;
import com.ttncrm.outsourcing.web.OutsourcingDtos.UpsertRequirementBriefRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantRlsService;
import com.ttncrm.tenancy.domain.Role;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Verifies Phase 2 File Attachments (Upload, Download, Delete, File Type Validation,
 * Tenant-Isolated Storage Key, and Cross-Tenant RLS) against PostgreSQL 16 + Flyway V9.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class AttachmentIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private OpportunityService opportunityService;

    @Autowired
    private RequirementBriefService briefService;

    @Autowired
    private AttachmentService attachmentService;

    @Autowired
    private FileAttachmentRepository attachmentRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private TenantRlsService tenantRlsService;

    @AfterEach
    void cleanupContext() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void uploadDownloadDeleteAndCrossTenantIsolationWork() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Admin A", "att-a-" + suffix + "@alpha.test", "StrongPass123!", "Attach Alpha " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Admin B", "att-b-" + suffix + "@beta.test", "StrongPass123!", "Attach Beta " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID adminA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID adminB = orgB.response().user().id();

        setAuth(tenantA, adminA, Role.ORG_ADMIN);
        var accA = accountService.createAccount(new CreateAccountRequest("Client " + suffix, "IT", null, "VN"));
        var oppA = opportunityService.createOpportunity(new CreateOpportunityRequest(
                accA.id(), null, null, "Deal " + suffix, BigDecimal.valueOf(20000), "USD", null, null
        ));
        var briefA = briefService.upsert(oppA.id(), new UpsertRequirementBriefRequest(
                ProjectType.DEDICATED_TEAM, "Need CRM", null, "Java", "3 months",
                BigDecimal.valueOf(10000), BigDecimal.valueOf(30000), "USD", null
        ));

        // 1. Reject unsupported dangerous file types
        MockMultipartFile exeFile = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", "MZ".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> attachmentService.upload(AttachmentEntityType.REQUIREMENT_BRIEF, briefA.id(), exeFile))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        // 2. Upload valid PDF file
        byte[] pdfBytes = "%PDF-1.4 sample requirement spec".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "../scope-brief.pdf", "application/pdf", pdfBytes
        );
        AttachmentResponse uploaded = attachmentService.upload(
                AttachmentEntityType.REQUIREMENT_BRIEF, briefA.id(), pdfFile
        );
        assertThat(uploaded.originalFilename()).isEqualTo("scope-brief.pdf");
        assertThat(uploaded.fileSize()).isEqualTo(pdfBytes.length);

        var entityInDb = transactionTemplate.execute(status -> {
            tenantRlsService.bindTenantToTransaction(tenantA);
            return attachmentRepository.findByIdAndTenantId(uploaded.id(), tenantA).orElseThrow();
        });
        assertThat(entityInDb).isNotNull();
        assertThat(entityInDb.getStorageKey()).startsWith(tenantA + "/requirement_brief/" + briefA.id() + "/");

        // 3. List & Download within Tenant A
        assertThat(attachmentService.list(AttachmentEntityType.REQUIREMENT_BRIEF, briefA.id())).hasSize(1);
        var downloaded = attachmentService.download(uploaded.id());
        assertThat(downloaded.content()).isEqualTo(pdfBytes);

        // 4. Cross-Tenant Isolation (Tenant B cannot list, upload, download, or delete Tenant A attachment)
        setAuth(tenantB, adminB, Role.ORG_ADMIN);
        assertThatThrownBy(() -> attachmentService.list(AttachmentEntityType.REQUIREMENT_BRIEF, briefA.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> attachmentService.download(uploaded.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> attachmentService.delete(uploaded.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        // 5. Delete as Tenant A
        setAuth(tenantA, adminA, Role.ORG_ADMIN);
        attachmentService.delete(uploaded.id());
        assertThat(attachmentService.list(AttachmentEntityType.REQUIREMENT_BRIEF, briefA.id())).isEmpty();
    }

    private static void setAuth(UUID tenantId, UUID userId, Role role) {
        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, role.name()));
        var auth = new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
