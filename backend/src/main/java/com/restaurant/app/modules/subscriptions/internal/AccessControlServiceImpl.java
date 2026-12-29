package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.customers.api.CustomerDto;
import com.restaurant.app.modules.customers.api.CustomerPublicApi;
import com.restaurant.app.modules.customers.api.CustomerStatus;
import com.restaurant.app.modules.subscriptions.api.AccessAnalyticsSnapshotDto;
import com.restaurant.app.modules.subscriptions.api.AccessCheckInRecordedEvent;
import com.restaurant.app.modules.subscriptions.api.AccessCredentialDto;
import com.restaurant.app.modules.subscriptions.api.AccessCredentialType;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.AccessLabelResolver;
import com.restaurant.app.modules.subscriptions.api.ActivePlanExpiryDto;
import com.restaurant.app.modules.subscriptions.api.AttendanceLogDto;
import com.restaurant.app.modules.subscriptions.api.CatalogItemKind;
import com.restaurant.app.modules.subscriptions.api.CheckInCredentialType;
import com.restaurant.app.modules.subscriptions.api.CheckInRequest;
import com.restaurant.app.modules.subscriptions.api.CheckInResultDto;
import com.restaurant.app.modules.subscriptions.api.DailyAccessPointDto;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import com.restaurant.app.modules.subscriptions.api.HourlyAccessPointDto;
import com.restaurant.app.modules.subscriptions.api.OfflineCheckInBatchRequest;
import com.restaurant.app.modules.subscriptions.api.OfflineCheckInSyncResultDto;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class AccessControlServiceImpl {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String HEX_CHARS = "0123456789ABCDEF";

    private final AccessCredentialRepository credentialRepository;
    private final CustomerSubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionPlanBranchRepository planBranchRepository;
    private final SubscriptionPlanTriggerRepository triggerRepository;
    private final AttendanceLogRepository attendanceLogRepository;
    private final CustomerPublicApi customerPublicApi;
    private final BranchPublicApi branchPublicApi;
    private final ConfigurationPublicApi configurationPublicApi;
    private final ObjectProvider<CatalogPublicApi> catalogPublicApiProvider;
    private final ApplicationEventPublisher eventPublisher;

    AccessControlServiceImpl(
        AccessCredentialRepository credentialRepository,
        CustomerSubscriptionRepository subscriptionRepository,
        SubscriptionPlanRepository planRepository,
        SubscriptionPlanBranchRepository planBranchRepository,
        SubscriptionPlanTriggerRepository triggerRepository,
        AttendanceLogRepository attendanceLogRepository,
        CustomerPublicApi customerPublicApi,
        BranchPublicApi branchPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        ObjectProvider<CatalogPublicApi> catalogPublicApiProvider,
        ApplicationEventPublisher eventPublisher
    ) {
        this.credentialRepository = credentialRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.planBranchRepository = planBranchRepository;
        this.triggerRepository = triggerRepository;
        this.attendanceLogRepository = attendanceLogRepository;
        this.customerPublicApi = customerPublicApi;
        this.branchPublicApi = branchPublicApi;
        this.configurationPublicApi = configurationPublicApi;
        this.catalogPublicApiProvider = catalogPublicApiProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public List<AccessCredentialDto> getOrEnsureCustomerCredentials(UUID customerId) {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (customerPublicApi.findActiveById(tenantId, customerId).isEmpty()) {
            throw new EntityNotFoundException("Cliente / socio no encontrado");
        }
        ensureActiveQrForCustomer(tenantId, customerId);
        return credentialRepository.findByTenantIdAndCustomerIdOrderByIsActiveDescIssuedAtDesc(tenantId, customerId)
            .stream()
            .map(this::toCredentialDto)
            .toList();
    }

    @Transactional
    public void ensureActiveQrForCustomer(UUID tenantId, UUID customerId) {
        List<AccessCredential> existing = credentialRepository
            .findByTenantIdAndCustomerIdAndCredentialTypeAndIsActiveTrue(tenantId, customerId, AccessCredentialType.QR_DIGITAL);
        if (existing.isEmpty()) {
            String token = generateUniqueQrToken(tenantId);
            credentialRepository.save(new AccessCredential(tenantId, customerId, AccessCredentialType.QR_DIGITAL, token, "QR Principal"));
        }
    }

    @Transactional
    public AccessCredentialDto regenerateQr(UUID customerId) {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (customerPublicApi.findActiveById(tenantId, customerId).isEmpty()) {
            throw new EntityNotFoundException("Cliente / socio no encontrado");
        }
        Instant now = Instant.now();
        List<AccessCredential> activeQrs = credentialRepository
            .findByTenantIdAndCustomerIdAndCredentialTypeAndIsActiveTrue(tenantId, customerId, AccessCredentialType.QR_DIGITAL);
        for (AccessCredential cred : activeQrs) {
            cred.revoke(now);
            credentialRepository.save(cred);
        }
        AccessCredential fresh = new AccessCredential(
            tenantId,
            customerId,
            AccessCredentialType.QR_DIGITAL,
            generateUniqueQrToken(tenantId),
            "QR Principal"
        );
        return toCredentialDto(credentialRepository.save(fresh));
    }

    @Transactional
    public CheckInResultDto checkIn(CheckInRequest req) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID branchId = req.branchId() != null ? req.branchId() : TenantContextHolder.getBranchId();
        UUID actorUserId = TenantContextHolder.getUserId();

        if (req.clientEventId() != null) {
            Optional<AttendanceLog> existing = attendanceLogRepository.findByTenantIdAndClientEventId(tenantId, req.clientEventId());
            if (existing.isPresent()) {
                return toResultFromLog(tenantId, branchId, existing.get());
            }
        }

        Optional<CustomerDto> customerOpt = resolveCustomer(tenantId, req.credentialType(), req.credentialValue());
        ZonedDateTime branchNow = BranchDateSupport.nowInBranch(branchPublicApi, branchId);
        Instant nowUtc = Instant.now();
        String maskedCredential = maskCredential(req.credentialValue());

        if (customerOpt.isEmpty()) {
            AttendanceLog deniedLog = attendanceLogRepository.save(new AttendanceLog(
                tenantId,
                branchId,
                null,
                null,
                req.credentialType(),
                maskedCredential,
                AccessDecision.DENIED,
                "CUSTOMER_NOT_FOUND",
                req.clientEventId(),
                nowUtc,
                actorUserId
            ));
            publishAccessEvent(deniedLog, "Desconocido", null, null, 0, null);
            return new CheckInResultDto(
                deniedLog.getId(),
                AccessDecision.DENIED,
                "CUSTOMER_NOT_FOUND",
                "Socio o credencial no encontrado",
                null,
                "Desconocido",
                null,
                null,
                null,
                0,
                null,
                false,
                deniedLog.getCheckedInAt()
            );
        }

        CustomerDto customer = customerOpt.get();
        if (customer.status() == CustomerStatus.INACTIVE) {
            AttendanceLog deniedLog = attendanceLogRepository.save(new AttendanceLog(
                tenantId,
                branchId,
                customer.id(),
                null,
                req.credentialType(),
                maskedCredential,
                AccessDecision.DENIED,
                "CUSTOMER_INACTIVE",
                req.clientEventId(),
                nowUtc,
                actorUserId
            ));
            publishAccessEvent(deniedLog, customer.fullName(), null, null, 0, null);
            return new CheckInResultDto(
                deniedLog.getId(),
                AccessDecision.DENIED,
                "CUSTOMER_INACTIVE",
                "Socio inactivo: acceso denegado",
                customer.id(),
                customer.fullName(),
                customer.photoUrl(),
                null,
                null,
                0,
                null,
                false,
                deniedLog.getCheckedInAt()
            );
        }

        List<CustomerSubscription> subs = subscriptionRepository
            .findByTenantIdAndCustomerIdOrderByEndDateDescCreatedAtDesc(tenantId, customer.id());

        CheckInPolicyEngine.PolicyConfig policyConfig = new CheckInPolicyEngine.PolicyConfig(
            configurationPublicApi.getInt(SystemParameter.GYM_ACCESS_GRACE_DAYS, branchId, tenantId),
            configurationPublicApi.getInt(SystemParameter.GYM_SUBSCRIPTION_EXPIRING_WARNING_DAYS, branchId, tenantId),
            configurationPublicApi.getInt(SystemParameter.GYM_ACCESS_ANTIPASSBACK_MINUTES, branchId, tenantId),
            configurationPublicApi.getString(SystemParameter.GYM_ACCESS_ANTIPASSBACK_MODE, branchId, tenantId),
            configurationPublicApi.getString(SystemParameter.GYM_ACCESS_MULTIPLAN_SELECTION_STRATEGY, branchId, tenantId)
        );

        Instant dayStartUtc = BranchDateSupport.startOfTodayUtc(branchPublicApi, branchId);
        List<AttendanceLog> recentLogs = attendanceLogRepository
            .findByTenantIdAndCustomerIdAndCheckedInAtGreaterThanEqualOrderByCheckedInAtDesc(
                tenantId,
                customer.id(),
                dayStartUtc.minusSeconds(Math.max(3600L, policyConfig.antipassbackMinutes() * 60L))
            );

        Instant lastCustomerGrantedAt = recentLogs.stream()
            .filter(l -> isGranted(l.getDecision()))
            .map(AttendanceLog::getCheckedInAt)
            .findFirst()
            .orElse(null);

        Set<UUID> planIds = subs.stream().map(CustomerSubscription::getPlanId).collect(Collectors.toSet());
        Map<UUID, SubscriptionPlan> planMap = planIds.isEmpty()
            ? Map.of()
            : planRepository.findAllById(planIds).stream().collect(Collectors.toMap(SubscriptionPlan::getId, p -> p));
        Map<UUID, Set<UUID>> selectedBranchesByPlan = planIds.isEmpty()
            ? Map.of()
            : planBranchRepository.findByTenantIdAndPlanIdIn(tenantId, planIds).stream()
                .collect(Collectors.groupingBy(
                    SubscriptionPlanBranch::getPlanId,
                    Collectors.mapping(SubscriptionPlanBranch::getBranchId, Collectors.toSet())
                ));

        List<CheckInPolicyEngine.PlanCandidate> candidates = new ArrayList<>();
        for (CustomerSubscription sub : subs) {
            SubscriptionPlan plan = planMap.get(sub.getPlanId());
            if (plan == null) continue;
            long todayCount = recentLogs.stream()
                .filter(l -> sub.getId().equals(l.getSubscriptionId())
                    && isGranted(l.getDecision())
                    && !l.getCheckedInAt().isBefore(dayStartUtc))
                .count();
            Instant lastSubAt = recentLogs.stream()
                .filter(l -> sub.getId().equals(l.getSubscriptionId()) && isGranted(l.getDecision()))
                .map(AttendanceLog::getCheckedInAt)
                .findFirst()
                .orElse(null);
            candidates.add(new CheckInPolicyEngine.PlanCandidate(
                sub,
                plan,
                selectedBranchesByPlan.getOrDefault(plan.getId(), Set.of()),
                todayCount,
                lastSubAt
            ));
        }

        CheckInPolicyEngine.EvaluationOutcome outcome = CheckInPolicyEngine.evaluate(
            customer.status(),
            candidates,
            policyConfig,
            branchId,
            LocalDate.from(branchNow),
            LocalTime.from(branchNow),
            nowUtc,
            lastCustomerGrantedAt
        );

        CustomerSubscription chosenSub = outcome.selectedSubscription();
        SubscriptionPlan chosenPlan = outcome.selectedPlan();

        if (isGranted(outcome.decision()) && chosenSub != null) {
            chosenSub.setUsedCount(chosenSub.getUsedCount() + 1);
            if (chosenPlan != null && chosenPlan.getPlanMode() == PlanMode.SESSION_PACK && chosenSub.getRemainingSessions() != null) {
                int nextRemaining = Math.max(0, chosenSub.getRemainingSessions() - 1);
                chosenSub.setRemainingSessions(nextRemaining);
                if (nextRemaining == 0) {
                    chosenSub.setStatus(SubscriptionStatus.EXPIRED);
                }
            }
            subscriptionRepository.save(chosenSub);
        }

        AttendanceLog log = attendanceLogRepository.save(new AttendanceLog(
            tenantId,
            branchId,
            customer.id(),
            chosenSub != null ? chosenSub.getId() : null,
            req.credentialType(),
            maskedCredential,
            outcome.decision(),
            outcome.denialReason(),
            req.clientEventId(),
            nowUtc,
            actorUserId
        ));

        String planName = chosenPlan != null ? chosenPlan.getName() : null;
        List<ActivePlanExpiryDto> activePlans = CheckInPolicyEngine.extractDisplayPlans(
            candidates,
            LocalDate.from(branchNow),
            policyConfig.graceDays(),
            chosenSub
        );
        publishAccessEvent(
            log,
            customer.fullName(),
            customer.photoUrl(),
            planName,
            outcome.daysRemaining(),
            outcome.remainingSessions()
        );

        return new CheckInResultDto(
            log.getId(),
            outcome.decision(),
            outcome.denialReason(),
            outcome.message(),
            customer.id(),
            customer.fullName(),
            customer.photoUrl(),
            chosenSub != null ? chosenSub.getId() : null,
            planName,
            outcome.daysRemaining(),
            outcome.remainingSessions(),
            outcome.expiringSoon(),
            log.getCheckedInAt(),
            AccessLabelResolver.decisionLabel(outcome.decision()),
            AccessLabelResolver.denialReasonLabel(outcome.denialReason()),
            activePlans
        );
    }

    @Transactional
    public OfflineCheckInSyncResultDto syncOfflineBatch(OfflineCheckInBatchRequest batch) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID defaultBranchId = TenantContextHolder.getBranchId();
        UUID actorUserId = TenantContextHolder.getUserId();

        List<CheckInResultDto> results = new ArrayList<>();
        for (OfflineCheckInBatchRequest.OfflineCheckInItem item : batch.events()) {
            Optional<AttendanceLog> existing = attendanceLogRepository.findByTenantIdAndClientEventId(tenantId, item.clientEventId());
            if (existing.isPresent()) {
                results.add(toResultFromLog(tenantId, existing.get().getBranchId(), existing.get()));
                continue;
            }
            UUID branchId = item.branchId() != null ? item.branchId() : defaultBranchId;
            CustomerDto cust = item.customerId() != null
                ? customerPublicApi.findById(tenantId, item.customerId()).orElse(null)
                : null;
            AttendanceLog log = attendanceLogRepository.save(new AttendanceLog(
                tenantId,
                branchId,
                cust != null ? cust.id() : item.customerId(),
                null,
                CheckInCredentialType.OFFLINE_SYNC,
                maskCredential(item.credentialValue()),
                AccessDecision.OFFLINE_OPTIMISTIC,
                null,
                item.clientEventId(),
                item.checkedInAt() != null ? item.checkedInAt() : Instant.now(),
                actorUserId
            ));
            String name = cust != null ? cust.fullName() : "Socio offline";
            String photo = cust != null ? cust.photoUrl() : null;
            publishAccessEvent(log, name, photo, "Contingencia Offline", 0, null);
            results.add(new CheckInResultDto(
                log.getId(),
                AccessDecision.OFFLINE_OPTIMISTIC,
                null,
                "Asistencia offline sincronizada",
                log.getCustomerId(),
                name,
                photo,
                null,
                "Contingencia Offline",
                0,
                null,
                false,
                log.getCheckedInAt()
            ));
        }
        return new OfflineCheckInSyncResultDto(batch.events().size(), results.size(), results);
    }

    @Transactional(readOnly = true)
    public Page<AttendanceLogDto> searchLogs(UUID branchId, UUID customerId, Instant fromInstant, Pageable pageable) {
        UUID tenantId = TenantContextHolder.getTenantId();
        Page<AttendanceLog> page = attendanceLogRepository.searchLogs(tenantId, branchId, customerId, fromInstant, pageable);
        List<AttendanceLog> logs = page.getContent();

        Set<UUID> custIds = logs.stream().map(AttendanceLog::getCustomerId).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, CustomerDto> custMap = customerPublicApi.findAllByIds(tenantId, custIds).stream()
            .collect(Collectors.toMap(CustomerDto::id, c -> c));

        List<AttendanceLogDto> dtos = logs.stream().map(l -> {
            CustomerDto c = l.getCustomerId() != null ? custMap.get(l.getCustomerId()) : null;
            return new AttendanceLogDto(
                l.getId(),
                l.getTenantId(),
                l.getBranchId(),
                l.getCustomerId(),
                c != null ? c.fullName() : "Desconocido",
                c != null ? c.photoUrl() : null,
                l.getSubscriptionId(),
                null,
                l.getCredentialType(),
                l.getCredentialValueMasked(),
                l.getDecision(),
                l.getDenialReason(),
                l.getClientEventId(),
                l.getCheckedInAt(),
                l.getRegisteredBy()
            );
        }).toList();
        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public long countTodayGranted(UUID branchId) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        Instant dayStart = BranchDateSupport.startOfTodayUtc(branchPublicApi, effectiveBranchId);
        return attendanceLogRepository.countTodayGrantedForBranch(tenantId, effectiveBranchId, dayStart);
    }

    @Transactional(readOnly = true)
    public AccessAnalyticsSnapshotDto getAccessAnalytics(
        UUID tenantId,
        UUID branchId,
        Instant from,
        Instant toExclusive,
        String timezone
    ) {
        return getAccessAnalytics(tenantId, branchId, from, toExclusive, timezone, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public AccessAnalyticsSnapshotDto getAccessAnalytics(
        UUID tenantId,
        UUID branchId,
        Instant from,
        Instant toExclusive,
        String timezone,
        UUID customerId,
        Integer fromHour,
        Integer toHour,
        AccessDecision decision
    ) {
        ZoneId zone;
        try {
            zone = ZoneId.of(timezone != null && !timezone.isBlank() ? timezone.trim() : "America/La_Paz");
        } catch (Exception _) {
            zone = ZoneId.of("America/La_Paz");
        }

        List<AttendanceLog> logs = attendanceLogRepository.searchAnalyticsRange(tenantId, branchId, from, toExclusive);
        Set<UUID> custIds = logs.stream()
            .map(AttendanceLog::getCustomerId)
            .filter(java.util.Objects::nonNull)
            .collect(Collectors.toSet());
        Map<UUID, CustomerDto> custMap = custIds.isEmpty()
            ? Map.of()
            : customerPublicApi.findAllByIds(tenantId, custIds).stream()
                .collect(Collectors.toMap(CustomerDto::id, c -> c));

        long totalMatched = 0L;
        long grantedCount = 0L;
        long graceCount = 0L;
        long deniedCount = 0L;
        long offlineCount = 0L;
        Set<UUID> uniqueMembers = new HashSet<>();
        Map<LocalDate, DailyAccessAccumulator> dailyMap = new TreeMap<>();
        long[] hourCounts = new long[24];
        List<AttendanceLogDto> recentLogs = new ArrayList<>();

        for (AttendanceLog l : logs) {
            ZonedDateTime zdt = l.getCheckedInAt() != null ? l.getCheckedInAt().atZone(zone) : null;
            if (!matchesAnalyticsFilters(l, zdt, customerId, fromHour, toHour, decision)) {
                continue;
            }
            totalMatched++;
            if (l.getCustomerId() != null) {
                uniqueMembers.add(l.getCustomerId());
            }
            if (l.getDecision() == AccessDecision.GRANTED) {
                grantedCount++;
            } else if (l.getDecision() == AccessDecision.GRANTED_GRACE) {
                graceCount++;
            } else if (l.getDecision() == AccessDecision.DENIED) {
                deniedCount++;
            } else if (l.getDecision() == AccessDecision.OFFLINE_OPTIMISTIC) {
                offlineCount++;
            }

            if (zdt != null) {
                LocalDate localDate = zdt.toLocalDate();
                int hour = zdt.getHour();
                hourCounts[hour]++;
                DailyAccessAccumulator acc = dailyMap.computeIfAbsent(localDate, k -> new DailyAccessAccumulator());
                acc.total++;
                if (l.getDecision() == AccessDecision.DENIED) {
                    acc.denied++;
                } else if (l.getDecision() == AccessDecision.GRANTED_GRACE) {
                    acc.grace++;
                } else {
                    acc.granted++;
                }
            }

            if (recentLogs.size() < 200) {
                CustomerDto c = l.getCustomerId() != null ? custMap.get(l.getCustomerId()) : null;
                recentLogs.add(new AttendanceLogDto(
                    l.getId(),
                    l.getTenantId(),
                    l.getBranchId(),
                    l.getCustomerId(),
                    c != null ? c.fullName() : "Desconocido",
                    c != null ? c.photoUrl() : null,
                    l.getSubscriptionId(),
                    null,
                    l.getCredentialType(),
                    l.getCredentialValueMasked(),
                    l.getDecision(),
                    l.getDenialReason(),
                    l.getClientEventId(),
                    l.getCheckedInAt(),
                    l.getRegisteredBy()
                ));
            }
        }

        List<DailyAccessPointDto> dailySeries = dailyMap.entrySet().stream()
            .map(e -> new DailyAccessPointDto(
                e.getKey(),
                e.getValue().total,
                e.getValue().granted,
                e.getValue().grace,
                e.getValue().denied
            ))
            .toList();

        List<HourlyAccessPointDto> hourlyDistribution = new ArrayList<>(24);
        for (int h = 0; h < 24; h++) {
            hourlyDistribution.add(new HourlyAccessPointDto(h, hourCounts[h]));
        }

        return new AccessAnalyticsSnapshotDto(
            totalMatched,
            grantedCount,
            graceCount,
            deniedCount,
            offlineCount,
            uniqueMembers.size(),
            dailySeries,
            hourlyDistribution,
            recentLogs
        );
    }

    @Transactional(readOnly = true)
    public List<GrantedAttendanceRecordDto> listGrantedAttendances(
        UUID tenantId,
        UUID branchId,
        Instant fromUtc,
        Instant toExclusiveUtc
    ) {
        List<GrantedAttendanceProjection> rows = attendanceLogRepository.findGrantedWithSubscriptionMeta(
            tenantId,
            branchId,
            fromUtc,
            toExclusiveUtc
        );
        if (rows.isEmpty()) {
            return List.of();
        }

        Set<UUID> fallbackPlanIds = rows.stream()
            .filter(r -> r.subscriptionPaidAmount() == null && r.planId() != null)
            .map(GrantedAttendanceProjection::planId)
            .collect(Collectors.toSet());

        Map<UUID, BigDecimal> fallbackPricesByPlan = resolveCatalogFallbackPrices(tenantId, branchId, fallbackPlanIds);

        return rows.stream()
            .map(r -> {
                BigDecimal paidAmount = r.subscriptionPaidAmount();
                boolean fallbackUsed = false;
                if (paidAmount == null && r.planId() != null) {
                    BigDecimal fallback = fallbackPricesByPlan.get(r.planId());
                    if (fallback != null) {
                        paidAmount = fallback;
                        fallbackUsed = true;
                    } else {
                        paidAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    }
                }
                return new GrantedAttendanceRecordDto(
                    r.id(),
                    r.customerId(),
                    r.subscriptionId(),
                    r.checkedInAt(),
                    r.decision(),
                    r.planId(),
                    r.planName(),
                    r.planMode(),
                    r.subscriptionStartDate(),
                    r.subscriptionEndDate(),
                    paidAmount,
                    r.subscriptionInitialSessions(),
                    r.planDurationDays(),
                    fallbackUsed
                );
            })
            .toList();
    }

    private Map<UUID, BigDecimal> resolveCatalogFallbackPrices(UUID tenantId, UUID branchId, Set<UUID> planIds) {
        Map<UUID, BigDecimal> result = new HashMap<>();
        if (planIds == null || planIds.isEmpty()) {
            return result;
        }
        CatalogPublicApi catalogApi = catalogPublicApiProvider != null ? catalogPublicApiProvider.getIfAvailable() : null;
        if (catalogApi == null) {
            return result;
        }
        List<SubscriptionPlanTrigger> triggers = triggerRepository.findByTenantIdAndPlanIdIn(tenantId, planIds);
        for (SubscriptionPlanTrigger trigger : triggers) {
            if (!trigger.isActive()
                || trigger.getTriggerSource() != TriggerSource.CATALOG_ITEM
                || trigger.getCatalogItemId() == null
                || result.containsKey(trigger.getPlanId())) {
                continue;
            }
            BigDecimal resolvedPrice = null;
            if (trigger.getCatalogItemKind() == CatalogItemKind.COMBO) {
                resolvedPrice = catalogApi.findComboById(trigger.getCatalogItemId())
                    .map(ComboDto::basePrice)
                    .orElse(null);
            } else {
                try {
                    resolvedPrice = catalogApi.getEffectiveDishPrice(trigger.getCatalogItemId(), branchId);
                } catch (RuntimeException ignored) {
                    resolvedPrice = catalogApi.findDishById(trigger.getCatalogItemId())
                        .map(d -> d.salePrice())
                        .orElse(null);
                }
            }
            if (resolvedPrice != null) {
                result.put(trigger.getPlanId(), resolvedPrice.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
            }
        }
        return result;
    }

    private boolean matchesAnalyticsFilters(
        AttendanceLog log,
        ZonedDateTime zdt,
        UUID customerId,
        Integer fromHour,
        Integer toHour,
        AccessDecision decision
    ) {
        if (customerId != null && !customerId.equals(log.getCustomerId())) {
            return false;
        }
        if (decision != null && decision != log.getDecision()) {
            return false;
        }
        if (fromHour != null || toHour != null) {
            if (zdt == null) {
                return false;
            }
            int hour = zdt.getHour();
            if (fromHour != null && hour < fromHour) {
                return false;
            }
            if (toHour != null && hour > toHour) {
                return false;
            }
        }
        return true;
    }

    private static final class DailyAccessAccumulator {
        long total = 0L;
        long granted = 0L;
        long grace = 0L;
        long denied = 0L;
    }

    private Optional<CustomerDto> resolveCustomer(UUID tenantId, CheckInCredentialType type, String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return Optional.empty();
        }
        String trimmed = rawValue.trim();
        if (type == CheckInCredentialType.QR_CAMERA) {
            return credentialRepository.findByTenantIdAndCredentialValueAndIsActiveTrue(tenantId, trimmed)
                .flatMap(cred -> customerPublicApi.findById(tenantId, cred.getCustomerId()));
        }
        Optional<CustomerDto> byDoc = customerPublicApi.findByDocumentNumber(tenantId, trimmed);
        if (byDoc.isPresent()) {
            return byDoc;
        }
        try {
            UUID uuid = UUID.fromString(trimmed);
            return customerPublicApi.findById(tenantId, uuid);
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private String generateUniqueQrToken(UUID tenantId) {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("GYM-QR-");
            for (int i = 0; i < 20; i++) {
                sb.append(HEX_CHARS.charAt(SECURE_RANDOM.nextInt(HEX_CHARS.length())));
            }
            String token = sb.toString();
            if (!credentialRepository.existsByTenantIdAndCredentialValueAndIsActiveTrue(tenantId, token)) {
                return token;
            }
        }
        return "GYM-QR-" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
    }

    private String maskCredential(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() <= 4) {
            return trimmed;
        }
        return "***" + trimmed.substring(trimmed.length() - 4);
    }

    private boolean isGranted(AccessDecision decision) {
        return decision == AccessDecision.GRANTED
            || decision == AccessDecision.GRANTED_GRACE
            || decision == AccessDecision.OFFLINE_OPTIMISTIC;
    }

    private void publishAccessEvent(
        AttendanceLog log,
        String customerName,
        String customerPhotoUrl,
        String planName,
        long daysRemaining,
        Integer remainingSessions
    ) {
        eventPublisher.publishEvent(new AccessCheckInRecordedEvent(
            log.getId(),
            log.getTenantId(),
            log.getBranchId(),
            log.getCustomerId(),
            customerName,
            customerPhotoUrl,
            log.getCredentialType(),
            log.getDecision(),
            log.getDenialReason(),
            planName,
            daysRemaining,
            remainingSessions,
            log.getCheckedInAt()
        ));
    }

    private CheckInResultDto toResultFromLog(UUID tenantId, UUID branchId, AttendanceLog log) {
        CustomerDto c = log.getCustomerId() != null
            ? customerPublicApi.findById(tenantId, log.getCustomerId()).orElse(null)
            : null;
        return new CheckInResultDto(
            log.getId(),
            log.getDecision(),
            log.getDenialReason(),
            log.getDecision() == AccessDecision.DENIED ? "Acceso denegado" : "Asistencia registrada",
            log.getCustomerId(),
            c != null ? c.fullName() : "Socio",
            c != null ? c.photoUrl() : null,
            log.getSubscriptionId(),
            null,
            0,
            null,
            false,
            log.getCheckedInAt()
        );
    }

    private AccessCredentialDto toCredentialDto(AccessCredential c) {
        return new AccessCredentialDto(
            c.getId(),
            c.getCustomerId(),
            c.getCredentialType(),
            c.getCredentialValue(),
            c.getLabel(),
            c.isActive(),
            c.getIssuedAt(),
            c.getRevokedAt()
        );
    }
}
