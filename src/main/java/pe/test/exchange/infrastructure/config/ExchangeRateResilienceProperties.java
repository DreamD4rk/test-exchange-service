package pe.test.exchange.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties(prefix = "exchange-rate.resilience")
public record ExchangeRateResilienceProperties(
        @DefaultValue("3") int maxAttempts,
        @DefaultValue("200ms") Duration waitDuration,
        @DefaultValue("10") int slidingWindowSize,
        @DefaultValue("5") int minimumNumberOfCalls,
        @DefaultValue("50") float failureRateThreshold,
        @DefaultValue("30s") Duration openStateDuration,
        @DefaultValue("2") int halfOpenCalls) {
}
