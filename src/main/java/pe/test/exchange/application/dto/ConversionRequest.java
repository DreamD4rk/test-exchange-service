package pe.test.exchange.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ConversionRequest(
        @NotNull(message = "El monto es obligatorio")
        @DecimalMin(value = "0", inclusive = false, message = "El monto debe ser mayor que cero")
        @Digits(integer = 18, fraction = 8, message = "El monto admite hasta 18 enteros y 8 decimales")
        @Schema(example = "100", description = "Monto positivo; hasta 18 enteros y 8 decimales")
        BigDecimal monto,
        @NotBlank(message = "La moneda origen es obligatoria")
        @Size(max = 16, message = "La moneda origen es demasiado larga")
        @Pattern(regexp = "\\s*[a-zA-Z]{3}\\s*", message = "La moneda debe contener tres letras")
        @Schema(example = "USD", description = "Código de tres letras de la moneda origen")
        String monedaOrigen,
        @NotBlank(message = "La moneda destino es obligatoria")
        @Size(max = 16, message = "La moneda destino es demasiado larga")
        @Pattern(regexp = "\\s*[a-zA-Z]{3}\\s*", message = "La moneda debe contener tres letras")
        @Schema(example = "PEN", description = "Código de tres letras de la moneda destino")
        String monedaDestino) {
}
