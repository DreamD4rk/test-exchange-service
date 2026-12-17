package pe.test.exchange.domain.model;

import pe.test.exchange.domain.exception.InvalidConversionException;
import java.math.BigDecimal;

public record ExchangeRate(BigDecimal value) {
    public ExchangeRate {
        if (value == null || value.signum() <= 0) {
            throw new InvalidConversionException("El tipo de cambio debe ser mayor que cero");
        }
        BigDecimal normalized = value.stripTrailingZeros();
        if (Math.max(normalized.scale(), 0) > 18
                || normalized.precision() - normalized.scale() > 18) {
            throw new InvalidConversionException("El tipo de cambio excede la precisión admitida");
        }
        value = normalized;
    }
}
