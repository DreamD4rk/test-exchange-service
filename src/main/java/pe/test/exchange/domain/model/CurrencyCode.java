package pe.test.exchange.domain.model;

import pe.test.exchange.domain.exception.InvalidConversionException;
import java.util.Locale;

public record CurrencyCode(String value) {
    public CurrencyCode {
        if (value == null) {
            throw new InvalidConversionException("La moneda es obligatoria");
        }
        value = value.trim().toUpperCase(Locale.ROOT);
        if (!value.matches("[A-Z]{3}")) {
            throw new InvalidConversionException("La moneda debe contener tres letras");
        }
    }
}
