package com.ttncrm.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ttncrm.identity.domain.UserEntity;
import com.ttncrm.identity.persistence.LoginMembershipLookupRepository;
import com.ttncrm.identity.persistence.RefreshTokenRepository;
import com.ttncrm.identity.persistence.UserRepository;
import com.ttncrm.identity.web.AuthDtos.LoginRequest;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.sales.application.PipelineStageSeedService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.security.JwtProperties;
import com.ttncrm.shared.security.JwtService;
import com.ttncrm.tenancy.application.TenantProvisioningService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private LoginMembershipLookupRepository membershipLookupRepository;
    @Mock private TenantProvisioningService tenantProvisioningService;
    @Mock private PipelineStageSeedService pipelineStageSeedService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private AuthService authService;

    @BeforeEach
    void setUp() {
        var jwtProps = new JwtProperties("test-only-jwt-secret-key-at-least-32-bytes-long", 900, 604800);
        var jwtService = new JwtService(jwtProps);
        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                membershipLookupRepository,
                tenantProvisioningService,
                pipelineStageSeedService,
                passwordEncoder,
                jwtService,
                jwtProps
        );
    }

    @Test
    void signupCreatesUserTenantAndSeedsDefaultStages() {
        var tenantId = UUID.randomUUID();
        when(userRepository.existsByEmailIgnoreCase("admin@alpha.com")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tenantProvisioningService.createOrganizationWithOwner(any(), any()))
                .thenReturn(new TenantProvisioningService.TenantInfo(tenantId, "Alpha Software", "alpha-software"));

        var result = authService.signup(new SignupRequest(
                "Nguyen Van A",
                "Admin@Alpha.com",
                "StrongPass123!",
                "Alpha Software"
        ));

        assertThat(result.response().user().email()).isEqualTo("admin@alpha.com");
        assertThat(result.response().tenant().id()).isEqualTo(tenantId);
        assertThat(result.response().role()).isEqualTo("ORG_ADMIN");
        assertThat(result.accessToken()).isNotBlank();
        assertThat(result.refreshToken()).isNotBlank();
        verify(pipelineStageSeedService).seedDefaultStages(tenantId);
    }

    @Test
    void signupRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("admin@alpha.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.signup(new SignupRequest(
                "Nguyen Van A",
                "admin@alpha.com",
                "StrongPass123!",
                "Alpha Software"
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void loginRejectsWrongPasswordWithGenericUnauthorized() {
        var user = new UserEntity(
                UUID.randomUUID(),
                "admin@alpha.com",
                passwordEncoder.encode("StrongPass123!"),
                "Nguyen Van A"
        );
        when(userRepository.findByEmailIgnoreCase("admin@alpha.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("admin@alpha.com", "WrongPassword")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    var apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(apiEx.getMessage()).isEqualTo("Invalid email or password");
                });
    }
}
