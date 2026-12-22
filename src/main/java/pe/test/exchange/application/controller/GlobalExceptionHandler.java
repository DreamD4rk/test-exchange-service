package pe.test.exchange.application.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import pe.test.exchange.application.dto.ErrorResponse;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.merge(error.getField(), error.getDefaultMessage(),
                        (left, right) -> left.compareTo(right) <= 0 ? left : right));
        return response(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", "Revisa los datos enviados", errors);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return response(HttpStatus.BAD_REQUEST, "JSON_INVALIDO",
                "El cuerpo debe ser un JSON válido con los tipos de datos esperados", Map.of());
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ErrorResponse error = new ErrorResponse(Instant.now(clock), status.value(),
                "SOLICITUD_INVALIDA", "La solicitud no se puede procesar", Map.of());
        return new ResponseEntity<>(error, headers, status);
    }

    @ExceptionHandler(InvalidConversionException.class)
    public ResponseEntity<Object> invalidConversion(InvalidConversionException exception) {
        return response(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(UnsupportedCurrencyException.class)
    public ResponseEntity<Object> unsupportedCurrency(UnsupportedCurrencyException exception) {
        return response(HttpStatus.UNPROCESSABLE_CONTENT, "MONEDA_NO_SOPORTADA", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(ExchangeRateException.class)
    public ResponseEntity<Object> exchangeRateFailure(ExchangeRateException exception) {
        return switch (exception.getReason()) {
            case TIMEOUT -> response(HttpStatus.GATEWAY_TIMEOUT, "PROVEEDOR_TIMEOUT",
                    "El proveedor de tipos de cambio tardó demasiado en responder", Map.of());
            case CIRCUIT_OPEN -> response(HttpStatus.SERVICE_UNAVAILABLE, "CIRCUITO_ABIERTO",
                    "El proveedor está temporalmente suspendido por fallos reiterados", Map.of());
            case UNAVAILABLE, TRANSIENT_FAILURE -> response(HttpStatus.SERVICE_UNAVAILABLE, "PROVEEDOR_NO_DISPONIBLE",
                    "El proveedor de tipos de cambio no está disponible", Map.of());
            case INVALID_RESPONSE -> response(HttpStatus.BAD_GATEWAY, "RESPUESTA_PROVEEDOR_INVALIDA",
                    "El proveedor devolvió una respuesta inválida", Map.of());
        };
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Object> persistenceFailure(DataAccessException exception) {
        log.error("No se pudo persistir la conversión: {}", exception.getClass().getSimpleName());
        return response(HttpStatus.SERVICE_UNAVAILABLE, "PERSISTENCIA_NO_DISPONIBLE",
                "No se pudo guardar la conversión", Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> unexpectedFailure(Exception exception) {
        log.error("Error inesperado al procesar la solicitud: {}", exception.getClass().getSimpleName());
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO",
                "Ocurrió un error interno", Map.of());
    }

    private ResponseEntity<Object> response(HttpStatus status, String code,
                                            String message, Map<String, String> errors) {
        return ResponseEntity.status(status).body(
                new ErrorResponse(Instant.now(clock), status.value(), code, message, errors));
    }
}
