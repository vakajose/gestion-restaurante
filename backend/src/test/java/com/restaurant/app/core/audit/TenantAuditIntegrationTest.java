package com.restaurant.app.core.audit;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.ImmediateSecurityAuditEvent;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.audit.api.TenantAuditLogDto;
import com.restaurant.app.core.audit.api.TenantAuditPublicApi;
import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.api.SessionPublicApi;
import com.restaurant.app.core.security.api.SessionPublicApi.RefreshRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class TenantAuditIntegrationTest {

    @Autowired
    private TenantAuditPublicApi tenantAuditPublicApi;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private SessionPublicApi sessionPublicApi;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldPersistSuspiciousTokenReuseEvenWhenRefreshThrowsBadCredentialsException() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Tenant tenant = tenantRepository.save(new Tenant("Audit Test " + suffix, "audit-" + suffix, null));
        Branch branch = branchRepository.save(new Branch(tenant.getId(), "Central", "America/La_Paz"));
        AppUser user = appUserRepository.save(new AppUser(
            tenant.getId(),
            branch.getId(),
            "auditor_" + suffix,
            "auditor_" + suffix + "@test.local",
            passwordEncoder.encode("secret123"),
            "CASHIER"
        ));

        String rawRefresh1 = sessionPublicApi.issueRefreshToken(tenant.getId(), user.getId(), "198.51.100.10", "JUnit");
        // Rotar una vez para revocar rawRefresh1
        sessionPublicApi.refreshSession(new RefreshRequest(rawRefresh1), "198.51.100.10", "JUnit");

        // Reusar el token ya revocado debe lanzar BadCredentialsException y registrar SUSPICIOUS_TOKEN_REUSE_DETECTED en REQUIRES_NEW
        assertThatThrownBy(() -> sessionPublicApi.refreshSession(new RefreshRequest(rawRefresh1), "198.51.100.11", "Attacker"))
            .isInstanceOf(BadCredentialsException.class);

        Page<TenantAuditLogDto> page = awaitAuditAction(
            tenant.getId(),
            "SUSPICIOUS_TOKEN_REUSE_DETECTED",
            Duration.ofSeconds(5)
        );

        assertThat(page.getContent()).isNotEmpty();
        TenantAuditLogDto logEntry = page.getContent().getFirst();
        assertThat(logEntry.category()).isEqualTo(AuditCategory.SESSION);
        assertThat(logEntry.severity()).isEqualTo(AuditSeverity.CRITICAL);
        assertThat(logEntry.ipAddress()).isEqualTo("198.51.100.11");
    }

    @Test
    void shouldPersistImmediateAndCommittedEventsAndFilterByTenantAndCategory() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();

        eventPublisher.publishEvent(new ImmediateSecurityAuditEvent(TenantAuditEvent.critical(
            tenantId,
            branchId,
            null,
            "rate-probe",
            "RATE_LIMIT_EXCEEDED",
            AuditCategory.SECURITY,
            AuditSeverity.WARN,
            "ENDPOINT",
            "/api/v1/auth/login",
            Map.of("retryAfterSeconds", 42),
            "203.0.113.5",
            "TestAgent"
        )));

        Page<TenantAuditLogDto> found = awaitAuditAction(tenantId, "RATE_LIMIT_EXCEEDED", Duration.ofSeconds(5));
        assertThat(found.getContent()).hasSize(1);
        assertThat(found.getContent().getFirst().detailsJson()).contains("retryAfterSeconds");

        Page<TenantAuditLogDto> wrongCategory = tenantAuditPublicApi.searchLogs(
            tenantId,
            "RATE_LIMIT_EXCEEDED",
            AuditCategory.POS,
            Instant.now().minusSeconds(60),
            Instant.now().plusSeconds(60),
            PageRequest.of(0, 10)
        );
        assertThat(wrongCategory.getContent()).isEmpty();
    }

    private Page<TenantAuditLogDto> awaitAuditAction(UUID tenantId, String action, Duration timeout)
        throws InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            Page<TenantAuditLogDto> page = tenantAuditPublicApi.searchLogs(
                tenantId,
                action,
                null,
                null,
                null,
                PageRequest.of(0, 10)
            );
            if (!page.getContent().isEmpty()) {
                return page;
            }
            Thread.sleep(50);
        }
        return tenantAuditPublicApi.searchLogs(tenantId, action, null, null, null, PageRequest.of(0, 10));
    }
}
