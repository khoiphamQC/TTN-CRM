package com.ttncrm.activities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.activities.application.CalendarAndEmailService;
import com.ttncrm.activities.domain.ActivityType;
import com.ttncrm.activities.web.ActivityDtos.ScheduleMeetingRequest;
import com.ttncrm.activities.web.ActivityDtos.SendCrmEmailRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.notification.application.EmailOutboxService;
import com.ttncrm.notification.domain.EmailEventType;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class CalendarAndEmailIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private AccountService accountService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private CalendarAndEmailService calendarAndEmailService;
    @Autowired private EmailOutboxService emailOutboxService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private void authenticate(UUID tenantId, UUID userId, String role) {
        var principal = new TenantContext.TenantPrincipal(tenantId, userId, role);
        TenantContext.set(principal);
        var auth = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void outboundEmailMeetingIcsExportAndCrossTenantIsolationWork() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Cal Admin A",
                "cal-a-" + suffix + "@alpha.test",
                "StrongPass123!",
                "Cal Org A " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Cal Admin B",
                "cal-b-" + suffix + "@beta.test",
                "StrongPass123!",
                "Cal Org B " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID userA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID userB = orgB.response().user().id();

        authenticate(tenantA, userA, "ORG_ADMIN");

        var account = accountService.createAccount(new CreateAccountRequest(
                "Cal Client " + suffix,
                "FinTech",
                null,
                null
        ));
        var opp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(),
                null,
                null,
                "Calendar Deal " + suffix,
                new BigDecimal("25000.00"),
                "USD",
                LocalDate.now(ZoneOffset.UTC).plusDays(15),
                userA
        ));

        // 1. Outbound CRM Email
        String recipient = "client-" + suffix + "@example.com";
        var emailActivity = calendarAndEmailService.sendCrmEmail(new SendCrmEmailRequest(
                "OPPORTUNITY",
                opp.id(),
                recipient,
                "Proposal Follow-up " + suffix,
                "Xin chào anh/chị,\nGửi anh/chị cập nhật tiến độ báo giá."
        ));
        assertThat(emailActivity.activityType()).isEqualTo(ActivityType.EMAIL);
        assertThat(emailActivity.description()).contains(recipient);

        // 2. Schedule Meeting & export .ics
        Instant startAt = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        var meetingActivity = calendarAndEmailService.scheduleMeeting(new ScheduleMeetingRequest(
                "OPPORTUNITY",
                opp.id(),
                "Technical Discovery Call " + suffix,
                "Discuss multi-tenant RLS, API contract; scope",
                startAt,
                45,
                recipient
        ));
        assertThat(meetingActivity.activityType()).isEqualTo(ActivityType.MEETING);

        // Verify email_outbox enqueued both CRM_OUTBOUND_EMAIL and MEETING_INVITE
        var outbox = emailOutboxService.listForCurrentTenant();
        assertThat(outbox).anyMatch(o ->
                o.eventType() == EmailEventType.CRM_OUTBOUND_EMAIL && recipient.equals(o.recipientEmail()));
        assertThat(outbox).anyMatch(o ->
                o.eventType() == EmailEventType.MEETING_INVITE && recipient.equals(o.recipientEmail()));

        // Verify RFC 5545 .ics export
        String ics = calendarAndEmailService.exportActivityIcs(meetingActivity.id());
        assertThat(ics)
                .contains("BEGIN:VCALENDAR\r\n")
                .contains("BEGIN:VEVENT\r\n")
                .contains("SUMMARY:Technical Discovery Call " + suffix)
                .contains("DTSTART:")
                .contains("DTEND:")
                .contains("END:VEVENT\r\n")
                .contains("END:VCALENDAR\r\n");

        // 3. Negative case: exporting .ics for EMAIL activity fails with 400 NOT_A_MEETING
        assertThatThrownBy(() -> calendarAndEmailService.exportActivityIcs(emailActivity.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(api.getCode()).isEqualTo("NOT_A_MEETING");
                });

        // 4. Cross-Tenant RLS Isolation
        authenticate(tenantB, userB, "ORG_ADMIN");
        assertThatThrownBy(() -> calendarAndEmailService.exportActivityIcs(meetingActivity.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> calendarAndEmailService.sendCrmEmail(new SendCrmEmailRequest(
                "OPPORTUNITY",
                opp.id(),
                "attacker@evil.test",
                "Cross tenant",
                "Should fail"
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
