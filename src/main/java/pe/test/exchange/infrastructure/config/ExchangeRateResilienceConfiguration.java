package pe.test.exchange.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;

@Configuration
@EnableConfigurationProperties(ExchangeRateResilienceProperties.class)
public class ExchangeRateResilienceConfiguration {

    @Bean
    public Retry exchangeRateRetry(ExchangeRateResilienceProperties properties) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(properties.maxAttempts())
                .intervalFunction(IntervalFunction.ofExponentialBackoff(properties.waitDuration(), 2))
                .retryOnException(error -> error instanceof ExchangeRateException failure
                        && failure.isRetryable())
                .build();
        return Retry.of("exchangeRate", config);
    }

    @Bean
    public CircuitBreaker exchangeRateCircuitBreaker(ExchangeRateResilienceProperties properties) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(properties.slidingWindowSize())
                .minimumNumberOfCalls(properties.minimumNumberOfCalls())
                .failureRateThreshold(properties.failureRateThreshold())
                .waitDurationInOpenState(properties.openStateDuration())
                .permittedNumberOfCallsInHalfOpenState(properties.halfOpenCalls())
                .ignoreExceptions(UnsupportedCurrencyException.class, InvalidConversionException.class)
                .recordException(error -> error instanceof ExchangeRateException)
                .build();
        return CircuitBreaker.of("exchangeRate", config);
    }
}
