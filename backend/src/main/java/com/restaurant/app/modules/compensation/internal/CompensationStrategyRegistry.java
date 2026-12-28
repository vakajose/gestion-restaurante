package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
class CompensationStrategyRegistry {

    private final Map<CompensationMode, CompensationStrategy> byMode = new EnumMap<>(CompensationMode.class);

    CompensationStrategyRegistry(List<CompensationStrategy> strategies) {
        if (strategies != null) {
            for (CompensationStrategy s : strategies) {
                byMode.put(s.supportedMode(), s);
            }
        }
    }

    CompensationStrategy get(CompensationMode mode) {
        CompensationMode key = mode != null ? mode : CompensationMode.MANUAL_ONLY;
        CompensationStrategy strategy = byMode.get(key);
        if (strategy != null) {
            return strategy;
        }
        return byMode.get(CompensationMode.MANUAL_ONLY);
    }
}

@Component
class ManualOnlyCompensationStrategy implements CompensationStrategy {
    @Override
    public CompensationMode supportedMode() {
        return CompensationMode.MANUAL_ONLY;
    }

    @Override
    public ShiftCalculationResult evaluateShift(ShiftCalculationContext context) {
        return ShiftCalculationResult.simple(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
    }
}

@Component
class FixedPeriodCompensationStrategy implements CompensationStrategy {
    @Override
    public CompensationMode supportedMode() {
        return CompensationMode.FIXED_PERIOD;
    }

    @Override
    public ShiftCalculationResult evaluateShift(ShiftCalculationContext context) {
        return ShiftCalculationResult.simple(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
    }

    @Override
    public BigDecimal evaluatePeriodBase(CompensationPolicySnapshot policy) {
        return policy.rateAmount().setScale(2, RoundingMode.HALF_UP);
    }
}

@Component
class HourlyCompensationStrategy implements CompensationStrategy {
    @Override
    public CompensationMode supportedMode() {
        return CompensationMode.HOURLY;
    }

    @Override
    public ShiftCalculationResult evaluateShift(ShiftCalculationContext context) {
        BigDecimal hours = context.hoursWorked() != null ? context.hoursWorked() : BigDecimal.ZERO;
        BigDecimal amount = hours.multiply(context.policy().rateAmount()).setScale(2, RoundingMode.HALF_UP);
        return ShiftCalculationResult.simple(amount);
    }
}

@Component
class FixedPerShiftCompensationStrategy implements CompensationStrategy {
    @Override
    public CompensationMode supportedMode() {
        return CompensationMode.FIXED_PER_SHIFT;
    }

    @Override
    public ShiftCalculationResult evaluateShift(ShiftCalculationContext context) {
        return ShiftCalculationResult.simple(context.policy().rateAmount().setScale(2, RoundingMode.HALF_UP));
    }
}

@Component
class PerAttendeeCompensationStrategy implements CompensationStrategy {
    @Override
    public CompensationMode supportedMode() {
        return CompensationMode.PER_ATTENDEE;
    }

    @Override
    public ShiftCalculationResult evaluateShift(ShiftCalculationContext context) {
        BigDecimal amount = context.policy().rateAmount()
            .multiply(BigDecimal.valueOf(context.validAttendances().size()))
            .setScale(2, RoundingMode.HALF_UP);
        return ShiftCalculationResult.simple(amount);
    }
}
