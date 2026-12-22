package pe.test.exchange.infrastructure.external;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import feign.Request;
import feign.RequestTemplate;
import feign.RetryableException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.infrastructure.config.ExchangeRateProperties;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExchangeRateApiAdapterTest {

    @ParameterizedTest
    @MethodSource("networkFailures")
    void traduceErroresDeRedSinExponerLaUrl(Throwable cause, ExchangeRateException.Reason expected) {
        ExchangeRateApiClient client = mock(ExchangeRateApiClient.class);
        Request request = Request.create(Request.HttpMethod.GET,
                "https://provider.example/test-key/latest/USD", Map.of(), new byte[0],
                StandardCharsets.UTF_8, new RequestTemplate());
        when(client.getLatestRates("test-key", "USD")).thenThrow(new RetryableException(
                -1, request.url(), Request.HttpMethod.GET, cause, (Long) null, request));
        var adapter = new ExchangeRateApiAdapter(client,
                new ExchangeRateProperties("https://provider.example", "test-key"),
                new ExchangeRateResilience(Retry.of("adapter-test",
                        RetryConfig.custom().maxAttempts(1).build()),
                        CircuitBreaker.ofDefaults("adapter-test")));

        ExchangeRateException exception = catchThrowableOfType(ExchangeRateException.class,
                () -> adapter.obtenerTipoCambio("USD", "PEN"));
        assertThat(exception.getReason()).isEqualTo(expected);
        assertThat(exception.getMessage()).doesNotContain("test-key", "https://");
    }

    static Stream<Arguments> networkFailures() {
        return Stream.of(
                Arguments.of(new ConnectException(), ExchangeRateException.Reason.TRANSIENT_FAILURE),
                Arguments.of(new SocketTimeoutException(), ExchangeRateException.Reason.TIMEOUT),
                Arguments.of(new HttpTimeoutException("timeout"), ExchangeRateException.Reason.TIMEOUT));
    }
}
