package pe.test.exchange.infrastructure.external;

import feign.FeignException;
import feign.RetryableException;
import org.springframework.stereotype.Component;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import pe.test.exchange.domain.model.ExchangeRate;
import pe.test.exchange.domain.service.ExchangeRateProvider;
import pe.test.exchange.infrastructure.config.ExchangeRateProperties;
import pe.test.exchange.infrastructure.external.dto.ExchangeRateApiResponse;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;

@Component
public class ExchangeRateApiAdapter implements ExchangeRateProvider {
    private final ExchangeRateApiClient client;
    private final ExchangeRateProperties properties;
    private final ExchangeRateResilience resilience;

    public ExchangeRateApiAdapter(ExchangeRateApiClient client, ExchangeRateProperties properties,
                                  ExchangeRateResilience resilience) {
        this.client = client;
        this.properties = properties;
        this.resilience = resilience;
    }

    @Override
    public BigDecimal obtenerTipoCambio(String monedaOrigen, String monedaDestino) {
        return resilience.execute(() -> fetchRate(monedaOrigen, monedaDestino));
    }

    private BigDecimal fetchRate(String monedaOrigen, String monedaDestino) {
        ExchangeRateApiResponse response;
        try {
            response = client.getLatestRates(properties.key(), monedaOrigen);
        } catch (RetryableException exception) {
            throw new ExchangeRateException(isTimeout(exception)
                    ? ExchangeRateException.Reason.TIMEOUT : ExchangeRateException.Reason.TRANSIENT_FAILURE);
        } catch (FeignException exception) {
            throw new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
        }

        if (response == null) {
            throw new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
        }
        if ("error".equals(response.result())) {
            throw ExchangeRateErrors.fromErrorType(response.errorType());
        }
        if (!"success".equals(response.result()) || !monedaOrigen.equals(response.baseCode())
                || response.conversionRates() == null || response.conversionRates().isEmpty()) {
            throw new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
        }
        BigDecimal baseRate = response.conversionRates().get(monedaOrigen);
        if (baseRate == null || baseRate.compareTo(BigDecimal.ONE) != 0) {
            throw new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
        }
        if (!response.conversionRates().containsKey(monedaDestino)) {
            throw new UnsupportedCurrencyException("La moneda destino no está soportada por el proveedor");
        }
        try {
            return new ExchangeRate(response.conversionRates().get(monedaDestino)).value();
        } catch (InvalidConversionException exception) {
            throw new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
        }
    }

    private boolean isTimeout(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
