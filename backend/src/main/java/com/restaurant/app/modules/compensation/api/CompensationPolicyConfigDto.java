package com.restaurant.app.modules.compensation.api;

public record CompensationPolicyConfigDto(
    SessionValuationBasis sessionValuationBasis,
    Integer workingDaysDivisor,
    MultiAccessCapMode multiAccessCapMode
) {
    public CompensationPolicyConfigDto(SessionValuationBasis sessionValuationBasis, Integer workingDaysDivisor) {
        this(sessionValuationBasis, workingDaysDivisor, null);
    }

    public static CompensationPolicyConfigDto empty() {
        return new CompensationPolicyConfigDto(null, null, null);
    }

    public MultiAccessCapMode effectiveMultiAccessCapMode() {
        return multiAccessCapMode != null ? multiAccessCapMode : MultiAccessCapMode.DAILY_BUDGET_SPLIT;
    }

    public SessionValuationBasis effectiveSessionValuationBasis() {
        return sessionValuationBasis != null ? sessionValuationBasis : SessionValuationBasis.EFFECTIVE_ATTENDANCES;
    }
}
