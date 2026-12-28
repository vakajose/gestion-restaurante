package com.restaurant.app.modules.compensation.api;

public record CompensationPolicyConfigDto(
    SessionValuationBasis sessionValuationBasis,
    Integer workingDaysDivisor
) {
    public static CompensationPolicyConfigDto empty() {
        return new CompensationPolicyConfigDto(null, null);
    }

    public SessionValuationBasis effectiveSessionValuationBasis() {
        return sessionValuationBasis != null ? sessionValuationBasis : SessionValuationBasis.EFFECTIVE_ATTENDANCES;
    }
}
