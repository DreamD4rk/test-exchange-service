package pe.test.exchange.infrastructure.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "exchange-rate.api")
public record ExchangeRateProperties(@NotBlank String baseUrl, @NotBlank String key) {
}
