package pe.test.exchange.infrastructure.external;

import feign.Request;
import feign.RequestTemplate;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;

class ExchangeRateFeignConfigurationTest {
    private final ErrorDecoder decoder =
            new ExchangeRateFeignConfiguration().exchangeRateErrorDecoder(JsonMapper.builder().build());

    @Test
    void http503EsTransitorio() {
        assertThat(failure(503, "{}").isRetryable()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {408, 504})
    void tiemposDeEsperaHttpSonReintentables(int status) {
        var error = failure(status, "{}");
        assertThat(error.getReason()).isEqualTo(ExchangeRateException.Reason.TIMEOUT);
        assertThat(error.isRetryable()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 429})
    void credencialesYCuotaNoSeReintentan(int status) {
        assertThat(failure(status, "{}").isRetryable()).isFalse();
    }

    @Test
    void codigoNoSoportadoSeConservaComoErrorDeNegocio() {
        assertThat(decode(404, "{\"result\":\"error\",\"error-type\":\"unsupported-code\"}"))
                .isInstanceOf(UnsupportedCurrencyException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"https://provider.example/secret-key/latest/USD",
            "{\"result\":\"error\",\"error-type\":\"unexpected\"}"})
    void cuerposAusentesInvalidosODesconocidosProducenErrorSeguro(String body) {
        var error = failure(400, body);
        assertThat(error.getReason()).isEqualTo(ExchangeRateException.Reason.INVALID_RESPONSE);
        assertThat(error.isRetryable()).isFalse();
        assertThat(error.getMessage()).doesNotContain("secret-key", "https://");
    }

    private ExchangeRateException failure(int status, String body) {
        return (ExchangeRateException) decode(status, body);
    }

    private Exception decode(int status, String body) {
        Request request = Request.create(Request.HttpMethod.GET,
                "https://provider.example/secret-key/latest/USD", Map.of(), new byte[0],
                StandardCharsets.UTF_8, new RequestTemplate());
        Response.Builder response = Response.builder().status(status).reason("Provider error")
                .request(request).headers(Map.of());
        if (body != null) {
            response.body(body, StandardCharsets.UTF_8);
        }
        try (Response result = response.build()) {
            return decoder.decode("getLatestRates", result);
        }
    }
}
