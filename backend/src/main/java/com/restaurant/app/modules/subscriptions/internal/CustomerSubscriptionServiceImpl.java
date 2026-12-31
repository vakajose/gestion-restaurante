package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ValidatePinResponse;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.recovery.api.ProcessRecovery;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.customers.api.CustomerCreatedEvent;
import com.restaurant.app.modules.customers.api.CustomerDto;
import com.restaurant.app.modules.customers.api.CustomerPublicApi;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.pos.api.PosPublicApi;
import com.restaurant.app.modules.subscriptions.api.AccessAnalyticsSnapshotDto;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.CancelSubscriptionRequest;
import com.restaurant.app.modules.subscriptions.api.CatalogItemKind;
import com.restaurant.app.modules.subscriptions.api.CreateManualSubscriptionRequest;
import com.restaurant.app.modules.subscriptions.api.CustomerSubscriptionDto;
import com.restaurant.app.modules.subscriptions.api.FreezeSubscriptionRequest;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.SubscriptionFreezeDto;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPublicApi;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import com.restaurant.app.modules.subscriptions.api.SubscriptionSummaryKpisDto;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class CustomerSubscriptionServiceImpl implements SubscriptionPublicApi {

    private final CustomerSubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionPlanTriggerRepository triggerRepository;
    private final SubscriptionFreezeRepository freezeRepository;
    private final CustomerPublicApi customerPublicApi;
    private final BranchPublicApi branchPublicApi;
    private final ConfigurationPublicApi configurationPublicApi;
    private final AccessControlServiceImpl accessControlService;
    private final FinancePublicApi financePublicApi;
    private final PosPublicApi posPublicApi;
    private final ProcessRecovery processRecovery;

    CustomerSubscriptionServiceImpl(
        CustomerSubscriptionRepository subscriptionRepository,
        SubscriptionPlanRepository planRepository,
        SubscriptionPlanTriggerRepository triggerRepository,
        SubscriptionFreezeRepository freezeRepository,
        CustomerPublicApi customerPublicApi,
        BranchPublicApi branchPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        AccessControlServiceImpl accessControlService,
        FinancePublicApi financePublicApi,
        PosPublicApi posPublicApi,
        ProcessRecovery processRecovery
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.triggerRepository = triggerRepository;
        this.freezeRepository = freezeRepository;
        this.customerPublicApi = customerPublicApi;
        this.branchPublicApi = branchPublicApi;
        this.configurationPublicApi = configurationPublicApi;
        this.accessControlService = accessControlService;
        this.financePublicApi = financePublicApi;
        this.posPublicApi = posPublicApi;
        this.processRecovery = processRecovery;
    }

    @Override
    @Transactional(readOnly = true)
    public AccessAnalyticsSnapshotDto getAccessAnalytics(
        UUID tenantId,
        UUID branchId,
        Instant from,
        Instant to,
        String timezone,
        UUID customerId,
        Integer fromHour,
        Integer toHour,
        AccessDecision decision
    ) {
        return accessControlService.getAccessAnalytics(
            tenantId, branchId, from, to, timezone, customerId, fromHour, toHour, decision
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrantedAttendanceRecordDto> listGrantedAttendances(
        UUID tenantId,
        UUID branchId,
        Instant fromUtc,
        Instant toExclusiveUtc
    ) {
        return accessControlService.listGrantedAttendances(tenantId, branchId, fromUtc, toExclusiveUtc);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerSubscriptionDto> listCustomerSubscriptions(UUID tenantId, UUID customerId) {
        List<CustomerSubscription> subs = subscriptionRepository
            .findByTenantIdAndCustomerIdOrderByEndDateDescCreatedAtDesc(tenantId, customerId);
        UUID branchId = TenantContextHolder.getBranchId();
        return enrichDtos(tenantId, branchId, subs);
    }

    @Transactional(readOnly = true)
    public List<CustomerSubscriptionDto> listFiltered(UUID customerId, SubscriptionStatus status, boolean expiringSoonOnly) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID branchId = TenantContextHolder.getBranchId();
        List<CustomerSubscription> raw = customerId != null
            ? subscriptionRepository.findByTenantIdAndCustomerIdOrderByEndDateDescCreatedAtDesc(tenantId, customerId)
            : subscriptionRepository.findByTenantIdOrderByEndDateAscCreatedAtDesc(tenantId);

        List<CustomerSubscriptionDto> enriched = enrichDtos(tenantId, branchId, raw);
        return enriched.stream()
            .filter(dto -> status == null || dto.status() == status)
            .filter(dto -> !expiringSoonOnly || dto.expiringSoon())
            .toList();
    }

    @Transactional(readOnly = true)
    public SubscriptionSummaryKpisDto getKpis() {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID branchId = TenantContextHolder.getBranchId();
        List<CustomerSubscription> all = subscriptionRepository.findByTenantIdOrderByEndDateAscCreatedAtDesc(tenantId);
        List<CustomerSubscriptionDto> dtos = enrichDtos(tenantId, branchId, all);

        long active = dtos.stream().filter(s -> s.status() == SubscriptionStatus.ACTIVE).count();
        long scheduled = dtos.stream().filter(s -> s.status() == SubscriptionStatus.SCHEDULED).count();
        long frozen = dtos.stream().filter(s -> s.status() == SubscriptionStatus.FROZEN).count();
        long expiringSoon = dtos.stream().filter(CustomerSubscriptionDto::expiringSoon).count();
        long expired = dtos.stream().filter(s -> s.status() == SubscriptionStatus.EXPIRED).count();
        return new SubscriptionSummaryKpisDto(active, scheduled, frozen, expiringSoon, expired);
    }

    @Transactional
    public CustomerSubscriptionDto createManual(CreateManualSubscriptionRequest request) {
        return createManual(request, false);
    }

    @Transactional
    public CustomerSubscriptionDto createManual(CreateManualSubscriptionRequest request, boolean hasAssignWithoutPayment) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID effectiveBranchId = request.branchId() != null ? request.branchId() : TenantContextHolder.getBranchId();

        CustomerDto customer = customerPublicApi.findActiveById(tenantId, request.customerId())
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));
        SubscriptionPlan plan = planRepository.findByIdAndTenantIdAndDeletedAtIsNull(request.planId(), tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));

        validateManualAssignmentAuthorization(tenantId, effectiveBranchId, plan.getId(), request, hasAssignWithoutPayment);

        LocalDate branchToday = BranchDateSupport.nowInBranch(branchPublicApi, effectiveBranchId).toLocalDate();
        List<CustomerSubscription> existing = subscriptionRepository
            .findByTenantIdAndCustomerIdOrderByEndDateDescCreatedAtDesc(tenantId, customer.id());

        String startStrategy = configurationPublicApi.getString(
            SystemParameter.GYM_SUBSCRIPTION_DEFAULT_START_STRATEGY,
            effectiveBranchId,
            tenantId
        );
        LocalDate startDate = request.startDate() != null
            ? request.startDate()
            : SubscriptionStateEngine.resolveStartDate(branchToday, startStrategy, existing);

        CustomerSubscription created = buildAndSaveSubscription(
            tenantId,
            effectiveBranchId != null ? effectiveBranchId : customer.homeBranchId(),
            customer.id(),
            plan,
            null,
            null,
            startDate,
            branchToday,
            1,
            null
        );
        return enrichDtos(tenantId, effectiveBranchId, List.of(created)).getFirst();
    }

    @Transactional
    public CustomerSubscriptionDto rescheduleStartDate(UUID subscriptionId, LocalDate newStartDate) {
        UUID tenantId = TenantContextHolder.getTenantId();
        CustomerSubscription sub = subscriptionRepository.findByIdAndTenantId(subscriptionId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Suscripción no encontrada"));
        LocalDate branchToday = BranchDateSupport.nowInBranch(branchPublicApi, sub.getBranchId()).toLocalDate();

        SubscriptionStateEngine.rescheduleStartDate(sub, newStartDate, branchToday);
        CustomerSubscription saved = subscriptionRepository.save(sub);
        return enrichDtos(tenantId, saved.getBranchId(), List.of(saved)).getFirst();
    }

    @Transactional
    public CustomerSubscriptionDto freeze(UUID subscriptionId, FreezeSubscriptionRequest req) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID actorId = TenantContextHolder.getUserId();
        CustomerSubscription sub = subscriptionRepository.findByIdAndTenantId(subscriptionId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Suscripción no encontrada"));
        SubscriptionPlan plan = planRepository.findByIdAndTenantId(sub.getPlanId(), tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));
        List<SubscriptionFreeze> priorFreezes = freezeRepository
            .findByTenantIdAndSubscriptionIdOrderByCreatedAtDesc(tenantId, subscriptionId);

        SubscriptionFreeze freeze = SubscriptionStateEngine.freeze(
            sub,
            plan,
            priorFreezes,
            req.freezeStartDate(),
            req.freezeEndDate(),
            req.reason(),
            actorId
        );
        subscriptionRepository.save(sub);
        freezeRepository.save(freeze);
        return enrichDtos(tenantId, sub.getBranchId(), List.of(sub)).getFirst();
    }

    @Transactional
    public CustomerSubscriptionDto unfreeze(UUID subscriptionId) {
        UUID tenantId = TenantContextHolder.getTenantId();
        CustomerSubscription sub = subscriptionRepository.findByIdAndTenantId(subscriptionId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Suscripción no encontrada"));
        LocalDate branchToday = BranchDateSupport.nowInBranch(branchPublicApi, sub.getBranchId()).toLocalDate();

        SubscriptionStateEngine.unfreeze(sub, branchToday);
        subscriptionRepository.save(sub);
        return enrichDtos(tenantId, sub.getBranchId(), List.of(sub)).getFirst();
    }

    @Transactional
    public CustomerSubscriptionDto cancel(UUID subscriptionId, CancelSubscriptionRequest req, boolean hasCancelUsedPermission) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID actorId = TenantContextHolder.getUserId();
        CustomerSubscription sub = subscriptionRepository.findByIdAndTenantId(subscriptionId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Suscripción no encontrada"));

        String cancelPolicy = configurationPublicApi.getString(
            SystemParameter.GYM_SUBSCRIPTION_CANCEL_USED_POLICY,
            sub.getBranchId(),
            tenantId
        );
        SubscriptionStateEngine.cancel(sub, cancelPolicy, hasCancelUsedPermission, req.reason(), actorId, actorId);
        subscriptionRepository.save(sub);
        return enrichDtos(tenantId, sub.getBranchId(), List.of(sub)).getFirst();
    }

    @Transactional
    public void activateFromOrderPaid(OrderPaidEvent event) {
        if (event == null || event.customerId() == null || event.items().isEmpty()) {
            return;
        }
        UUID tenantId = event.tenantId();
        UUID customerId = event.customerId();
        if (customerPublicApi.findById(tenantId, customerId).isEmpty()) {
            return;
        }

        if (posPublicApi.isOrderCancelled(tenantId, event.orderId())) {
            return;
        }

        LocalDate branchToday = BranchDateSupport.nowInBranch(branchPublicApi, event.branchId()).toLocalDate();
        LocalDate earliestStart = earliestStart(event, branchToday);
        String startStrategy = configurationPublicApi.getString(
            SystemParameter.GYM_SUBSCRIPTION_DEFAULT_START_STRATEGY,
            event.branchId(),
            tenantId
        );

        for (OrderItemSummary item : event.items()) {
            UUID sourceItemId = item.orderItemId();
            if (sourceItemId != null
                && subscriptionRepository.findByTenantIdAndSourceOrderItemId(tenantId, sourceItemId).isPresent()) {
                continue;
            }

            UUID lookupItemId = item.comboId() != null ? item.comboId() : item.dishId();
            CatalogItemKind expectedKind = item.comboId() != null ? CatalogItemKind.COMBO : CatalogItemKind.DISH;
            if (lookupItemId == null) {
                continue;
            }

            List<SubscriptionPlanTrigger> matchingTriggers = triggerRepository
                .findByTenantIdAndTriggerSourceAndCatalogItemIdAndIsActiveTrue(tenantId, TriggerSource.CATALOG_ITEM, lookupItemId)
                .stream()
                .filter(t -> t.getCatalogItemKind() == null || t.getCatalogItemKind() == expectedKind)
                .toList();

            for (SubscriptionPlanTrigger trigger : matchingTriggers) {
                SubscriptionPlan plan = planRepository.findByIdAndTenantId(trigger.getPlanId(), tenantId).orElse(null);
                if (plan == null || !plan.isActive() || plan.isDeleted()) {
                    continue;
                }
                List<CustomerSubscription> existing = subscriptionRepository
                    .findByTenantIdAndCustomerIdOrderByEndDateDescCreatedAtDesc(tenantId, customerId);
                LocalDate startDate = SubscriptionStateEngine.resolveStartDate(earliestStart, startStrategy, existing);
                int qty = Math.max(1, item.quantity()) * Math.max(1, trigger.getQuantityMultiplier());
                BigDecimal rawPaid = item.subtotal() != null
                    ? item.subtotal()
                    : (item.unitPrice() != null
                        ? item.unitPrice().multiply(BigDecimal.valueOf(Math.max(1, item.quantity())))
                        : BigDecimal.ZERO);
                BigDecimal paidAmount = rawPaid.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

                buildAndSaveSubscription(
                    tenantId,
                    event.branchId(),
                    customerId,
                    plan,
                    event.orderId(),
                    sourceItemId,
                    startDate,
                    branchToday,
                    qty,
                    paidAmount
                );
            }
        }
    }

    /** Si la activación falló al cobrar, manda la opción guardada en ese momento, no la vigente. */
    private LocalDate earliestStart(OrderPaidEvent event, LocalDate branchToday) {
        LocalDate paymentDate = event.paidAt()
            .atZone(BranchDateSupport.resolveZone(branchPublicApi, event.branchId()))
            .toLocalDate();
        return processRecovery.policyAtFailure(SubscriptionRecovery.SALE_ACTIVATION, event.tenantId(), event.orderId())
            .filter("PAYMENT_DATE"::equals)
            .map(policy -> paymentDate)
            .orElse(branchToday);
    }

    @Transactional
    public void cancelFromOrderCancelled(OrderCancelledEvent event) {
        if (event == null || event.orderId() == null) {
            return;
        }
        List<CustomerSubscription> linked = subscriptionRepository
            .findByTenantIdAndSourceOrderId(event.tenantId(), event.orderId());
        for (CustomerSubscription sub : linked) {
            if (sub.getStatus() == SubscriptionStatus.CANCELLED) {
                continue;
            }
            if (sub.getUsedCount() == 0) {
                SubscriptionStateEngine.cancel(
                    sub,
                    "REQUIRE_ADMIN_AUTH",
                    true,
                    "Orden POS anulada: " + event.ticketNumber(),
                    event.cancelledBy(),
                    event.authorizedBy()
                );
                subscriptionRepository.save(sub);
            }
        }
        processRecovery.settle(SubscriptionRecovery.SALE_ACTIVATION, event.tenantId(), event.orderId());
    }

    @Transactional
    public void activateOnboardingTriggers(CustomerCreatedEvent event) {
        if (event == null || event.customerId() == null) {
            return;
        }
        UUID tenantId = event.tenantId();
        List<SubscriptionPlanTrigger> triggers = triggerRepository
            .findByTenantIdAndTriggerSourceAndIsActiveTrue(tenantId, TriggerSource.CUSTOMER_ONBOARDING);
        if (triggers.isEmpty()) {
            return;
        }

        UUID branchId = event.branchId();
        LocalDate branchToday = BranchDateSupport.nowInBranch(branchPublicApi, branchId).toLocalDate();

        for (SubscriptionPlanTrigger trigger : triggers) {
            if (subscriptionRepository.existsByTenantIdAndCustomerIdAndPlanId(tenantId, event.customerId(), trigger.getPlanId())) {
                continue;
            }
            SubscriptionPlan plan = planRepository.findByIdAndTenantId(trigger.getPlanId(), tenantId).orElse(null);
            if (plan == null || !plan.isActive() || plan.isDeleted()) {
                continue;
            }
            UUID resolvedBranch = branchId != null ? branchId : plan.getDefaultBranchId();
            if (resolvedBranch == null) {
                continue;
            }
            buildAndSaveSubscription(
                tenantId,
                resolvedBranch,
                event.customerId(),
                plan,
                null,
                null,
                branchToday,
                branchToday,
                Math.max(1, trigger.getQuantityMultiplier()),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            );
        }
    }

    private CustomerSubscription buildAndSaveSubscription(
        UUID tenantId,
        UUID branchId,
        UUID customerId,
        SubscriptionPlan plan,
        UUID sourceOrderId,
        UUID sourceOrderItemId,
        LocalDate startDate,
        LocalDate branchToday,
        int quantityMultiplier,
        BigDecimal paidAmount
    ) {
        LocalDate endDate = SubscriptionStateEngine.computeEndDate(
            plan.getPlanMode(),
            plan.getDurationDays(),
            startDate,
            quantityMultiplier
        );
        SubscriptionStatus status = SubscriptionStateEngine.resolveStatusForDate(startDate, branchToday);
        CustomerSubscription sub = new CustomerSubscription(
            tenantId,
            branchId,
            customerId,
            plan.getId(),
            status,
            startDate,
            endDate
        );
        sub.setSourceOrderId(sourceOrderId);
        sub.setSourceOrderItemId(sourceOrderItemId);
        sub.setPaidAmount(paidAmount);
        sub.setBillingDaysBasis((int) Math.max(1L, ChronoUnit.DAYS.between(startDate, endDate) + 1L));
        if (plan.getPlanMode() == PlanMode.SESSION_PACK && plan.getTotalSessions() != null) {
            int sessions = plan.getTotalSessions() * Math.max(1, quantityMultiplier);
            sub.setInitialSessions(sessions);
            sub.setRemainingSessions(sessions);
        }
        return subscriptionRepository.save(sub);
    }

    private List<CustomerSubscriptionDto> enrichDtos(
        UUID tenantId,
        UUID branchId,
        List<CustomerSubscription> subs
    ) {
        if (subs.isEmpty()) {
            return List.of();
        }
        Set<UUID> customerIds = subs.stream().map(CustomerSubscription::getCustomerId).collect(Collectors.toSet());
        Set<UUID> subIds = subs.stream().map(CustomerSubscription::getId).collect(Collectors.toSet());
        Set<UUID> planIds = subs.stream().map(CustomerSubscription::getPlanId).collect(Collectors.toSet());

        Map<UUID, CustomerDto> customerMap = customerPublicApi.findAllByIds(tenantId, customerIds).stream()
            .collect(Collectors.toMap(CustomerDto::id, c -> c));
        Map<UUID, SubscriptionPlan> planMap = planRepository.findAllById(planIds).stream()
            .collect(Collectors.toMap(SubscriptionPlan::getId, p -> p));
        Map<UUID, List<SubscriptionFreezeDto>> freezesBySub = freezeRepository
            .findByTenantIdAndSubscriptionIdInOrderByCreatedAtDesc(tenantId, subIds).stream()
            .collect(Collectors.groupingBy(
                SubscriptionFreeze::getSubscriptionId,
                Collectors.mapping(f -> new SubscriptionFreezeDto(
                    f.getId(),
                    f.getSubscriptionId(),
                    f.getFreezeStartDate(),
                    f.getFreezeEndDate(),
                    f.getDaysExtended(),
                    f.getReason(),
                    f.getCreatedBy(),
                    f.getCreatedAt()
                ), Collectors.toList())
            ));

        int warningDays = configurationPublicApi.getInt(
            SystemParameter.GYM_SUBSCRIPTION_EXPIRING_WARNING_DAYS,
            branchId,
            tenantId
        );
        LocalDate branchToday = BranchDateSupport.nowInBranch(branchPublicApi, branchId).toLocalDate();

        return subs.stream().map(s -> {
            CustomerDto cust = customerMap.get(s.getCustomerId());
            SubscriptionPlan plan = planMap.get(s.getPlanId());
            SubscriptionStatus effectiveStatus = computeEffectiveStatus(s, branchToday);
            long daysRemaining = branchToday.isAfter(s.getEndDate())
                ? 0L
                : ChronoUnit.DAYS.between(branchToday, s.getEndDate()) + 1;
            boolean expiringSoon = effectiveStatus == SubscriptionStatus.ACTIVE
                && warningDays > 0
                && daysRemaining > 0
                && daysRemaining <= warningDays;
            return new CustomerSubscriptionDto(
                s.getId(),
                s.getTenantId(),
                s.getBranchId(),
                s.getCustomerId(),
                cust != null ? cust.fullName() : "Socio",
                cust != null ? cust.documentNumber() : null,
                s.getPlanId(),
                plan != null ? plan.getName() : "Plan",
                plan != null ? plan.getPlanMode() : PlanMode.DURATION,
                s.getSourceOrderId(),
                s.getSourceOrderItemId(),
                effectiveStatus,
                s.getStartDate(),
                s.getEndDate(),
                s.getInitialSessions(),
                s.getRemainingSessions(),
                s.getUsedCount(),
                daysRemaining,
                expiringSoon,
                s.getCancelledReason(),
                s.getCancelledBy(),
                s.getCancelledAt(),
                freezesBySub.getOrDefault(s.getId(), List.of()),
                s.getCreatedAt(),
                s.getUpdatedAt()
            );
        }).toList();
    }

    private SubscriptionStatus computeEffectiveStatus(CustomerSubscription s, LocalDate branchToday) {
        if (s.getStatus() == SubscriptionStatus.ACTIVE && branchToday.isAfter(s.getEndDate())) {
            return SubscriptionStatus.EXPIRED;
        }
        return s.getStatus();
    }

    private void validateManualAssignmentAuthorization(
        UUID tenantId,
        UUID branchId,
        UUID planId,
        CreateManualSubscriptionRequest request,
        boolean hasAssignWithoutPayment
    ) {
        if (hasAssignWithoutPayment) {
            return;
        }

        List<SubscriptionPlanTrigger> activeTriggers = triggerRepository.findByPlanIdAndTenantId(planId, tenantId)
            .stream()
            .filter(SubscriptionPlanTrigger::isActive)
            .toList();
        boolean isOnboardingFreeOnly = !activeTriggers.isEmpty()
            && activeTriggers.stream().allMatch(t -> t.getTriggerSource() == TriggerSource.CUSTOMER_ONBOARDING);
        if (isOnboardingFreeOnly) {
            return;
        }

        if (request.supervisorPin() != null && !request.supervisorPin().isBlank()) {
            ValidatePinResponse pinValidation = financePublicApi.validateSupervisorPin(
                tenantId, branchId, request.supervisorPin().trim()
            );
            if (pinValidation == null || !pinValidation.valid()) {
                throw new BusinessRuleException(
                    "SUBSCRIPTION_AUTH_INVALID",
                    "PIN de supervisor inválido o sin permisos para autorizar suscripciones"
                );
            }
            if (request.authorizationRequestId() != null) {
                ShiftAuthorizationDto pending = requireUnpaidAuthorization(tenantId, planId, request.authorizationRequestId());
                if ("PENDING".equalsIgnoreCase(pending.status())) {
                    financePublicApi.approveAuthorizationWithPin(
                        tenantId, pending.id(), request.supervisorPin().trim(), "Suscripción autorizada con PIN de supervisor"
                    );
                }
            }
            return;
        }

        if (request.authorizationRequestId() != null) {
            ShiftAuthorizationDto auth = requireUnpaidAuthorization(tenantId, planId, request.authorizationRequestId());
            if (!"APPROVED".equalsIgnoreCase(auth.status())) {
                throw new BusinessRuleException(
                    "SUBSCRIPTION_AUTH_NOT_APPROVED",
                    "La autorización de supervisor aún está pendiente o fue rechazada"
                );
            }
            return;
        }

        throw new BusinessRuleException(
            "SUBSCRIPTION_PAYMENT_REQUIRED",
            "Se requiere cobrar este plan en POS o contar con autorización de supervisor para asignarlo sin pago"
        );
    }

    private ShiftAuthorizationDto requireUnpaidAuthorization(UUID tenantId, UUID planId, UUID authorizationId) {
        ShiftAuthorizationDto auth = financePublicApi.getAuthorization(tenantId, authorizationId)
            .orElseThrow(() -> new BusinessRuleException(
                "SUBSCRIPTION_AUTH_NOT_FOUND",
                "Solicitud de autorización no encontrada"
            ));
        if (!"SUBSCRIPTION_UNPAID".equalsIgnoreCase(auth.requestType())) {
            throw new BusinessRuleException(
                "SUBSCRIPTION_AUTH_INVALID_TYPE",
                "La solicitud de autorización no corresponde a una suscripción sin cobro"
            );
        }
        if (auth.referenceId() != null && !auth.referenceId().equals(planId)) {
            throw new BusinessRuleException(
                "SUBSCRIPTION_AUTH_PLAN_MISMATCH",
                "La autorización aprobada corresponde a otro plan de suscripción"
            );
        }
        return auth;
    }
}
