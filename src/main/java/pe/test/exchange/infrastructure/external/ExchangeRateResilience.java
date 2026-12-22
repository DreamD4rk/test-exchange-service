package pe.test.exchange.infrastructure.external;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import org.springframework.stereotype.Component;
import pe.test.exchange.domain.exception.ExchangeRateException;

import java.math.BigDecimal;
import java.util.function.Supplier;

@Component
public class ExchangeRateResilience {
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;

    public ExchangeRateResilience(Retry retry, CircuitBreaker circuitBreaker) {
        this.retry = retry;
        this.circuitBreaker = circuitBreaker;
    }

    public BigDecimal execute(Supplier<BigDecimal> request) {
        try {
            // El circuito contabiliza una consulta lógica, no cada reintento HTTP.
            return circuitBreaker.executeSupplier(() -> retry.executeSupplier(request));
        } catch (CallNotPermittedException exception) {
            throw new ExchangeRateException(ExchangeRateException.Reason.CIRCUIT_OPEN);
        }
    }
}
