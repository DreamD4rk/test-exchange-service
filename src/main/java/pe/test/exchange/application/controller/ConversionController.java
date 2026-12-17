package pe.test.exchange.application.controller;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.test.exchange.application.dto.ConversionRequest;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.application.mapper.ConversionMapper;
import pe.test.exchange.application.service.ConversionApplicationService;

@RestController
@RequestMapping("/api/conversion")
public class ConversionController {
    private final ConversionApplicationService service;

    public ConversionController(ConversionApplicationService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ConversionResponse convertir(@Valid @RequestBody ConversionRequest request) {
        return ConversionMapper.toResponse(service.convertir(
                request.monto(), request.monedaOrigen(), request.monedaDestino()));
    }
}
