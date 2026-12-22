package pe.test.exchange.infrastructure.external;

import feign.Logger;
import feign.Retryer;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.infrastructure.external.dto.ExchangeRateApiResponse;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

public class ExchangeRateFeignConfiguration {
    @Bean
    public Retryer exchangeRateRetryer() {
        // Los reintentos se realizan únicamente en Resilience4j.
        return Retryer.NEVER_RETRY;
    }

    @Bean
    public Logger.Level exchangeRateLoggerLevel() {
        return Logger.Level.NONE;
    }

    @Bean
    public ErrorDecoder exchangeRateErrorDecoder(JsonMapper mapper) {
        return (methodKey, response) -> {
            if (response.status() == 408 || response.status() == 504) {
                return new ExchangeRateException(ExchangeRateException.Reason.TIMEOUT);
            }
            if (response.status() == 500 || response.status() == 502 || response.status() == 503) {
                return new ExchangeRateException(ExchangeRateException.Reason.TRANSIENT_FAILURE);
            }
            if (response.status() == 429 || response.status() >= 500
                    || response.status() == 401 || response.status() == 403) {
                return new ExchangeRateException(ExchangeRateException.Reason.UNAVAILABLE);
            }
            if (response.body() != null) {
                try (var stream = response.body().asInputStream()) {
                    ExchangeRateApiResponse body = mapper.readValue(stream, ExchangeRateApiResponse.class);
                    if (body != null) {
                        return ExchangeRateErrors.fromErrorType(body.errorType());
                    }
                } catch (IOException | RuntimeException exception) {
                    return new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
                }
            }
            return new ExchangeRateException(ExchangeRateException.Reason.INVALID_RESPONSE);
        };
    }
}
