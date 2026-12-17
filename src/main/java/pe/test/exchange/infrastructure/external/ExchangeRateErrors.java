package pe.test.exchange.infrastructure.external;

import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;

final class ExchangeRateErrors {
    private ExchangeRateErrors() {
    }

    static RuntimeException fromErrorType(String errorType) {
        if ("unsupported-code".equals(errorType) || "unknown-code".equals(errorType)) {
            return new UnsupportedCurrencyException("La moneda origen no está soportada por el proveedor");
        }
        if ("invalid-key".equals(errorType) || "inactive-account".equals(errorType)
                || "quota-reached".equals(errorType)) {
            return new ExchangeRateException(ExchangeRateException.Reason.UNAVAILABLE);
        }
        return new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
    }
}
