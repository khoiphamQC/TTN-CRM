package com.ttncrm.shared.tenancy;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Automatically applies PostgreSQL transaction-local tenant context whenever a
 * @Transactional boundary executes with an active TenantContext.
 * Runs after Spring's transaction interceptor opens the DB transaction.
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class TenantRlsAspect {

    private final TenantRlsService tenantRlsService;

    public TenantRlsAspect(TenantRlsService tenantRlsService) {
        this.tenantRlsService = tenantRlsService;
    }

    @Around("@annotation(org.springframework.transaction.annotation.Transactional) || " +
            "@within(org.springframework.transaction.annotation.Transactional)")
    public Object applyTenantRls(ProceedingJoinPoint joinPoint) throws Throwable {
        TenantContext.get().ifPresent(principal ->
                tenantRlsService.bindTenantToTransaction(principal.tenantId())
        );
        return joinPoint.proceed();
    }
}
