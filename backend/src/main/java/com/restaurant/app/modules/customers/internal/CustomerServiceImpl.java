package com.restaurant.app.modules.customers.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.storage.api.MediaStorageService;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.customers.api.CreateCustomerRequest;
import com.restaurant.app.modules.customers.api.CustomerCreatedEvent;
import com.restaurant.app.modules.customers.api.CustomerDirectoryItemDto;
import com.restaurant.app.modules.customers.api.CustomerDocumentType;
import com.restaurant.app.modules.customers.api.CustomerDto;
import com.restaurant.app.modules.customers.api.CustomerFitnessProfileDto;
import com.restaurant.app.modules.customers.api.CustomerPublicApi;
import com.restaurant.app.modules.customers.api.CustomerStatus;
import com.restaurant.app.modules.customers.api.UpdateCustomerRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class CustomerServiceImpl implements CustomerPublicApi {

    private final CustomerRepository customerRepository;
    private final CustomerFitnessProfileRepository fitnessProfileRepository;
    private final BranchPublicApi branchPublicApi;
    private final MediaStorageService mediaStorageService;
    private final ApplicationEventPublisher eventPublisher;
    private final List<LifecycleDependencyContributor> lifecycleContributors;

    CustomerServiceImpl(
        CustomerRepository customerRepository,
        CustomerFitnessProfileRepository fitnessProfileRepository,
        BranchPublicApi branchPublicApi,
        MediaStorageService mediaStorageService,
        ApplicationEventPublisher eventPublisher
    ) {
        this(customerRepository, fitnessProfileRepository, branchPublicApi, mediaStorageService, eventPublisher, null);
    }

    @Autowired
    CustomerServiceImpl(
        CustomerRepository customerRepository,
        CustomerFitnessProfileRepository fitnessProfileRepository,
        BranchPublicApi branchPublicApi,
        MediaStorageService mediaStorageService,
        ApplicationEventPublisher eventPublisher,
        ObjectProvider<List<LifecycleDependencyContributor>> lifecycleContributorsProvider
    ) {
        this.customerRepository = customerRepository;
        this.fitnessProfileRepository = fitnessProfileRepository;
        this.branchPublicApi = branchPublicApi;
        this.mediaStorageService = mediaStorageService;
        this.eventPublisher = eventPublisher;
        List<LifecycleDependencyContributor> resolved = lifecycleContributorsProvider != null
            ? lifecycleContributorsProvider.getIfAvailable()
            : null;
        this.lifecycleContributors = resolved != null ? List.copyOf(resolved) : List.of();
    }

    @Transactional(readOnly = true)
    public Page<CustomerDto> search(String query, CustomerStatus status, UUID branchId, Pageable pageable) {
        UUID tenantId = TenantContextHolder.getTenantId();
        String trimmedQuery = query != null ? query.trim() : null;
        Page<Customer> page = customerRepository.searchCustomers(tenantId, trimmedQuery, status, branchId, pageable);

        List<UUID> customerIds = page.getContent().stream().map(Customer::getId).toList();
        Map<UUID, CustomerFitnessProfile> profilesByCustomer = customerIds.isEmpty()
            ? Map.of()
            : fitnessProfileRepository.findByTenantIdAndCustomerIdIn(tenantId, customerIds).stream()
                .collect(Collectors.toMap(CustomerFitnessProfile::getCustomerId, p -> p));

        List<CustomerDto> dtos = page.getContent().stream()
            .map(c -> toDto(c, profilesByCustomer.get(c.getId())))
            .toList();

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public CustomerDto getById(UUID customerId) {
        UUID tenantId = TenantContextHolder.getTenantId();
        Customer customer = customerRepository.findByIdAndTenantIdAndDeletedAtIsNull(customerId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));
        CustomerFitnessProfile profile = fitnessProfileRepository.findByCustomerIdAndTenantId(customerId, tenantId).orElse(null);
        return toDto(customer, profile);
    }

    @Transactional
    public CustomerDto create(CreateCustomerRequest request) {
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID branchId = resolveAndValidateBranch(tenantId, request.homeBranchId());
        String normalizedDoc = normalizeBlankToNull(request.documentNumber());
        validateUniqueDocument(tenantId, normalizedDoc, null);

        Customer customer = new Customer(
            tenantId,
            branchId,
            request.documentType() != null ? request.documentType() : CustomerDocumentType.CI,
            normalizedDoc,
            request.fullName().trim()
        );
        customer.setPhone(normalizeBlankToNull(request.phone()));
        customer.setEmail(normalizeBlankToNull(request.email()));
        customer.setAddress(normalizeBlankToNull(request.address()));
        customer.setBirthDate(request.birthDate());
        customer.setNotes(normalizeBlankToNull(request.notes()));

        Customer saved = customerRepository.save(customer);
        CustomerFitnessProfile savedProfile = saveOrUpdateFitnessProfile(saved, request.fitnessProfile());

        UUID eventBranchId = saved.getHomeBranchId() != null ? saved.getHomeBranchId() : TenantContextHolder.getBranchId();
        eventPublisher.publishEvent(new CustomerCreatedEvent(
            UUID.randomUUID(),
            tenantId,
            eventBranchId,
            saved.getId(),
            saved.getFullName(),
            saved.getCreatedAt()
        ));

        return toDto(saved, savedProfile);
    }

    @Transactional
    public CustomerDto update(UUID customerId, UpdateCustomerRequest request) {
        UUID tenantId = TenantContextHolder.getTenantId();
        Customer customer = customerRepository.findByIdAndTenantIdAndDeletedAtIsNull(customerId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));

        UUID branchId = resolveAndValidateBranch(tenantId, request.homeBranchId());
        String normalizedDoc = normalizeBlankToNull(request.documentNumber());
        validateUniqueDocument(tenantId, normalizedDoc, customerId);

        customer.setHomeBranchId(branchId);
        if (request.documentType() != null) {
            customer.setDocumentType(request.documentType());
        }
        customer.setDocumentNumber(normalizedDoc);
        customer.setFullName(request.fullName().trim());
        customer.setPhone(normalizeBlankToNull(request.phone()));
        customer.setEmail(normalizeBlankToNull(request.email()));
        customer.setAddress(normalizeBlankToNull(request.address()));
        customer.setBirthDate(request.birthDate());
        customer.setNotes(normalizeBlankToNull(request.notes()));

        Customer saved = customerRepository.save(customer);
        CustomerFitnessProfile profile = request.fitnessProfile() != null
            ? saveOrUpdateFitnessProfile(saved, request.fitnessProfile())
            : fitnessProfileRepository.findByCustomerIdAndTenantId(customerId, tenantId).orElse(null);

        return toDto(saved, profile);
    }

    @Transactional
    public CustomerDto updateStatus(UUID customerId, CustomerStatus status) {
        if (status == null) {
            throw new ValidationException("El estado del socio es obligatorio (ACTIVE o INACTIVE)");
        }
        UUID tenantId = TenantContextHolder.getTenantId();
        Customer customer = customerRepository.findByIdAndTenantIdAndDeletedAtIsNull(customerId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));
        customer.setStatus(status);
        Customer saved = customerRepository.save(customer);
        CustomerFitnessProfile profile = fitnessProfileRepository.findByCustomerIdAndTenantId(customerId, tenantId).orElse(null);
        return toDto(saved, profile);
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateImpact(UUID customerId, LifecycleAction action) {
        UUID tenantId = TenantContextHolder.getTenantId();
        Customer customer = customerRepository.findByIdAndTenantIdAndDeletedAtIsNull(customerId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.CUSTOMER,
            customer.getId(),
            customer.getFullName(),
            action
        );
        for (LifecycleDependencyContributor contributor : lifecycleContributors) {
            contributor.contributeImpact(tenantId, LifecycleEntityType.CUSTOMER, customerId, action, acc);
        }
        return acc.build();
    }

    @Transactional
    public void deleteCustomer(UUID customerId, LifecycleExecutionRequest execution) {
        UUID tenantId = TenantContextHolder.getTenantId();
        Customer customer = customerRepository.findByIdAndTenantIdAndDeletedAtIsNull(customerId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));

        LifecycleExecutionRequest effectiveRequest = execution != null ? execution : LifecycleExecutionRequest.empty();
        for (LifecycleDependencyContributor contributor : lifecycleContributors) {
            contributor.applyResolution(tenantId, LifecycleEntityType.CUSTOMER, customerId, LifecycleAction.DELETE, effectiveRequest);
        }
        customer.markDeleted(TenantContextHolder.getUserId());
        customerRepository.save(customer);
    }

    @Transactional(readOnly = true)
    List<Customer> listArchived(UUID tenantId) {
        return customerRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional(readOnly = true)
    Optional<String> findRestoreConflictReason(UUID tenantId, UUID customerId) {
        Optional<Customer> customerOpt = customerRepository.findByIdAndTenantId(customerId, tenantId);
        if (customerOpt.isEmpty() || !customerOpt.get().isDeleted()) {
            return Optional.empty();
        }
        String doc = normalizeBlankToNull(customerOpt.get().getDocumentNumber());
        if (doc == null) {
            return Optional.empty();
        }
        Optional<Customer> conflict = customerRepository.findByTenantIdAndNormalizedDocument(tenantId, doc.toUpperCase(Locale.ROOT));
        if (conflict.isPresent() && !conflict.get().getId().equals(customerId)) {
            return Optional.of("Ya existe un socio activo registrado con el documento '" + doc + "'.");
        }
        return Optional.empty();
    }

    @Transactional
    void restoreCustomer(UUID tenantId, UUID customerId) {
        Customer customer = customerRepository.findByIdAndTenantId(customerId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));
        if (!customer.isDeleted()) {
            return;
        }
        Optional<String> conflictReason = findRestoreConflictReason(tenantId, customerId);
        if (conflictReason.isPresent()) {
            throw new ResourceConflictException(conflictReason.get());
        }
        customer.restoreInactive();
        customerRepository.save(customer);
    }

    @Transactional
    public CustomerDto uploadPhoto(UUID customerId, MultipartFile file) {
        UUID tenantId = TenantContextHolder.getTenantId();
        Customer customer = customerRepository.findByIdAndTenantIdAndDeletedAtIsNull(customerId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Cliente / socio no encontrado"));

        String previousUrl = customer.getPhotoUrl();
        String newUrl = mediaStorageService.storeCustomerPhoto(tenantId, customerId, file);
        customer.setPhotoUrl(newUrl);
        Customer saved = customerRepository.save(customer);

        if (previousUrl != null && !previousUrl.equals(newUrl)) {
            mediaStorageService.deleteByUrl(previousUrl);
        }

        CustomerFitnessProfile profile = fitnessProfileRepository.findByCustomerIdAndTenantId(customerId, tenantId).orElse(null);
        return toDto(saved, profile);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerDto> findById(UUID tenantId, UUID customerId) {
        if (tenantId == null || customerId == null) {
            return Optional.empty();
        }
        return customerRepository.findByIdAndTenantId(customerId, tenantId)
            .map(c -> toDto(c, fitnessProfileRepository.findByCustomerIdAndTenantId(c.getId(), tenantId).orElse(null)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerDto> findActiveById(UUID tenantId, UUID customerId) {
        if (tenantId == null || customerId == null) {
            return Optional.empty();
        }
        return customerRepository.findByIdAndTenantIdAndDeletedAtIsNull(customerId, tenantId)
            .map(c -> toDto(c, fitnessProfileRepository.findByCustomerIdAndTenantId(c.getId(), tenantId).orElse(null)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerDto> findByDocumentNumber(UUID tenantId, String documentNumber) {
        String trimmed = normalizeBlankToNull(documentNumber);
        if (tenantId == null || trimmed == null) {
            return Optional.empty();
        }
        return customerRepository.findByTenantIdAndNormalizedDocument(tenantId, trimmed.toUpperCase(Locale.ROOT))
            .map(c -> toDto(c, fitnessProfileRepository.findByCustomerIdAndTenantId(c.getId(), tenantId).orElse(null)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerDto> findAllByIds(UUID tenantId, Collection<UUID> customerIds) {
        if (tenantId == null || customerIds == null || customerIds.isEmpty()) {
            return List.of();
        }
        List<Customer> customers = customerRepository.findByTenantIdAndIdIn(tenantId, customerIds);
        Map<UUID, CustomerFitnessProfile> profiles = fitnessProfileRepository.findByTenantIdAndCustomerIdIn(tenantId, customerIds).stream()
            .collect(Collectors.toMap(CustomerFitnessProfile::getCustomerId, p -> p));
        return customers.stream()
            .map(c -> toDto(c, profiles.get(c.getId())))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerDirectoryItemDto> listActiveDirectory(UUID tenantId) {
        if (tenantId == null) {
            return List.of();
        }
        return customerRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByFullNameAsc(tenantId, CustomerStatus.ACTIVE)
            .stream()
            .map(c -> new CustomerDirectoryItemDto(
                c.getId(),
                c.getHomeBranchId(),
                c.getDocumentType(),
                c.getDocumentNumber(),
                c.getFullName(),
                c.getPhone(),
                c.getPhotoUrl(),
                c.getStatus()
            ))
            .toList();
    }

    private UUID resolveAndValidateBranch(UUID tenantId, UUID requestedBranchId) {
        UUID branchId = requestedBranchId != null ? requestedBranchId : TenantContextHolder.getBranchId();
        if (branchId != null && branchPublicApi.findBranchById(tenantId, branchId).isEmpty()) {
            throw new EntityNotFoundException("La sucursal indicada no pertenece a la empresa actual");
        }
        return branchId;
    }

    private void validateUniqueDocument(UUID tenantId, String documentNumber, UUID excludeCustomerId) {
        if (documentNumber == null) {
            return;
        }
        String normalized = documentNumber.toUpperCase(Locale.ROOT);
        customerRepository.findByTenantIdAndNormalizedDocument(tenantId, normalized)
            .filter(existing -> excludeCustomerId == null || !existing.getId().equals(excludeCustomerId))
            .ifPresent(existing -> {
                throw new ResourceConflictException("Ya existe otro socio registrado con el documento '" + documentNumber + "'");
            });
    }

    private CustomerFitnessProfile saveOrUpdateFitnessProfile(Customer customer, CustomerFitnessProfileDto dto) {
        if (dto == null) {
            return fitnessProfileRepository.findByCustomerIdAndTenantId(customer.getId(), customer.getTenantId()).orElse(null);
        }
        CustomerFitnessProfile profile = fitnessProfileRepository
            .findByCustomerIdAndTenantId(customer.getId(), customer.getTenantId())
            .orElseGet(() -> new CustomerFitnessProfile(customer.getId(), customer.getTenantId()));

        profile.setEmergencyContactName(normalizeBlankToNull(dto.emergencyContactName()));
        profile.setEmergencyContactPhone(normalizeBlankToNull(dto.emergencyContactPhone()));
        profile.setMedicalNotes(normalizeBlankToNull(dto.medicalNotes()));
        profile.setMedicalClearanceUntil(dto.medicalClearanceUntil());
        return fitnessProfileRepository.save(profile);
    }

    private String normalizeBlankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private CustomerDto toDto(Customer c, CustomerFitnessProfile profile) {
        CustomerFitnessProfileDto profileDto = profile == null ? null : new CustomerFitnessProfileDto(
            profile.getEmergencyContactName(),
            profile.getEmergencyContactPhone(),
            profile.getMedicalNotes(),
            profile.getMedicalClearanceUntil(),
            profile.getUpdatedAt()
        );
        return new CustomerDto(
            c.getId(),
            c.getTenantId(),
            c.getHomeBranchId(),
            c.getDocumentType(),
            c.getDocumentNumber(),
            c.getFullName(),
            c.getPhone(),
            c.getEmail(),
            c.getAddress(),
            c.getBirthDate(),
            c.getPhotoUrl(),
            c.getNotes(),
            c.getStatus(),
            profileDto,
            c.getCreatedAt(),
            c.getUpdatedAt()
        );
    }
}
