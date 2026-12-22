package pe.test.exchange.infrastructure.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(title = "API de Tipo de Cambio", version = "1.0",
        description = "Conversión de monedas con tasas externas y registro en H2."))
public class OpenApiConfiguration {
}
