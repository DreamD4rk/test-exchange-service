package pe.test.exchange.application.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.test.exchange.application.dto.ConversionRequest;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.application.dto.ErrorResponse;
import pe.test.exchange.application.mapper.ConversionMapper;
import pe.test.exchange.application.service.ConversionApplicationService;

@RestController
@RequestMapping("/api/conversion")
@Tag(name = "Conversiones", description = "Conversión y registro de operaciones")
public class ConversionController {
    private final ConversionApplicationService service;

    public ConversionController(ConversionApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "Convierte un monto entre dos monedas",
            description = "Consulta la tasa del proveedor y guarda la conversión antes de responder. "
                    + "El resultado se redondea a dos decimales con HALF_UP.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conversión guardada",
                    content = @Content(schema = @Schema(implementation = ConversionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos de entrada o JSON inválidos",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Moneda no soportada",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "502", description = "Respuesta inválida del proveedor",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Proveedor, circuito o persistencia no disponibles",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "504", description = "Tiempo de espera del proveedor agotado",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Error interno",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ConversionResponse convertir(@Valid @RequestBody ConversionRequest request) {
        return ConversionMapper.toResponse(service.convertir(
                request.monto(), request.monedaOrigen(), request.monedaDestino()));
    }
}
