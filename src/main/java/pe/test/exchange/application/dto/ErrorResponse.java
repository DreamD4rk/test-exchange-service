package pe.test.exchange.application.dto;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(Instant fecha, int estado, String codigo,
                            String mensaje, Map<String, String> errores) {
}
