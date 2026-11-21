package com.restaurant.app.modules.company.api;

public record PublicTenantMetadataDto(
    String slug,
    String commercialName,
    String logoUrl,
    boolean active,
    String businessVertical
) {
    public PublicTenantMetadataDto(
        String slug,
        String commercialName,
        String logoUrl,
        boolean active
    ) {
        this(slug, commercialName, logoUrl, active, "RESTAURANT");
    }
}
