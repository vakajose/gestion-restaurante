package com.restaurant.app.modules.customers.api;

import java.util.UUID;

public record CustomerDirectoryItemDto(
    UUID id,
    UUID homeBranchId,
    CustomerDocumentType documentType,
    String documentNumber,
    String fullName,
    String phone,
    String photoUrl,
    CustomerStatus status
) {
}
