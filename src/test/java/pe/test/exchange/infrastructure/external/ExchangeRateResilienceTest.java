package pe.test.exchange.infrastructure.external;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import pe.test.exchange.infrastructure.config.ExchangeRateResilienceConfiguration;
import pe.test.exchange.infrastructure.config.ExchangeRateResilienceProperties;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExchangeRateResilienceTest {
    @Mock private Supplier<BigDecimal> request;
    private CircuitBreaker circuit;
    private ExchangeRateResilience resilience;

    @BeforeEach
    void setUp() {
        var properties = new ExchangeRateResilienceProperties(
                3, Duration.ofMillis(1), 2, 2, 50, Duration.ofSeconds(30), 1);
        var configuration = new ExchangeRateResilienceConfiguration();
        Retry retry = configuration.exchangeRateRetry(properties);
        circuit = configuration.exchangeRateCircuitBreaker(properties);
        resilience = new ExchangeRateResilience(retry, circuit);
    }

    @Test
    void agotaIntentosYConservaElErrorDeTimeout() {
        var error = failure(ExchangeRateException.Reason.TIMEOUT);
        when(request.get()).thenThrow(error);
        assertThatThrownBy(() -> resilience.execute(request)).isSameAs(error);
        verify(request, times(3)).get();
    }

    @Test
    void monedasNoSoportadasNoContaminanElCircuito() {
        when(request.get()).thenThrow(new UnsupportedCurrencyException("Moneda no soportada"));
        for (int call = 0; call < 3; call++) {
            assertThatThrownBy(() -> resilience.execute(request))
                    .isInstanceOf(UnsupportedCurrencyException.class);
        }
        assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(circuit.getMetrics().getNumberOfBufferedCalls()).isZero();
        verify(request, times(3)).get();
    }

    @Test
    void erroresDeEntradaNoContaminanElCircuito() {
        when(request.get()).thenThrow(new InvalidConversionException("Entrada inválida"));
        assertThatThrownBy(() -> resilience.execute(request)).isInstanceOf(InvalidConversionException.class);
        assertThat(circuit.getMetrics().getNumberOfBufferedCalls()).isZero();
        verify(request).get();
    }

    @Test
    void noAbreAntesDelMinimoDeConsultas() {
        when(request.get()).thenThrow(failure(ExchangeRateException.Reason.TRANSIENT_FAILURE));
        assertThatThrownBy(() -> resilience.execute(request)).isInstanceOf(ExchangeRateException.class);
        assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void abreTrasFallosYCuentaConsultasEnLugarDeIntentos() {
        when(request.get()).thenThrow(failure(ExchangeRateException.Reason.TRANSIENT_FAILURE));
        assertThatThrownBy(() -> resilience.execute(request)).isInstanceOf(ExchangeRateException.class);
        assertThatThrownBy(() -> resilience.execute(request)).isInstanceOf(ExchangeRateException.class);
        assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(circuit.getMetrics().getNumberOfFailedCalls()).isEqualTo(2);
        verify(request, times(6)).get();
    }

    @Test
    void unCircuitoAbiertoRechazaSinConsultarAlProveedor() {
        circuit.transitionToOpenState();
        ExchangeRateException error = catchThrowableOfType(ExchangeRateException.class,
                () -> resilience.execute(request));
        assertThat(error.getReason()).isEqualTo(ExchangeRateException.Reason.CIRCUIT_OPEN);
        verifyNoInteractions(request);
    }

    @Test
    void cierraElCircuitoTrasRecuperacionEnHalfOpen() {
        circuit.transitionToOpenState();
        circuit.transitionToHalfOpenState();
        when(request.get()).thenReturn(BigDecimal.ONE);
        assertThat(resilience.execute(request)).isEqualTo(BigDecimal.ONE);
        assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void vuelveAAbrirSiFallaLaConsultaEnHalfOpen() {
        circuit.transitionToOpenState();
        circuit.transitionToHalfOpenState();
        when(request.get()).thenThrow(failure(ExchangeRateException.Reason.TRANSIENT_FAILURE));
        assertThatThrownBy(() -> resilience.execute(request)).isInstanceOf(ExchangeRateException.class);
        assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(request, times(3)).get();
    }

    @Test
    void respuestasInvalidasPersistentesTambienAbrenElCircuito() {
        when(request.get()).thenThrow(failure(ExchangeRateException.Reason.INVALID_RESPONSE));
        assertThatThrownBy(() -> resilience.execute(request)).isInstanceOf(ExchangeRateException.class);
        assertThatThrownBy(() -> resilience.execute(request)).isInstanceOf(ExchangeRateException.class);
        assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(request, times(2)).get();
    }


    @ParameterizedTest
    @CsvSource({"TRANSIENT_FAILURE,2", "TIMEOUT,2", "TRANSIENT_FAILURE,3"})
    void recuperaConsultasDentroDelLimiteYLasRegistraComoExitosas(
            ExchangeRateException.Reason reason, int successfulAttempt) {
        AtomicInteger attempts = new AtomicInteger();
        when(request.get()).thenAnswer(invocation -> {
            if (attempts.incrementAndGet() < successfulAttempt) {
                throw failure(reason);
            }
            return BigDecimal.TEN;
        });

        assertThat(resilience.execute(request)).isEqualTo(BigDecimal.TEN);
        verify(request, times(successfulAttempt)).get();
        assertThat(circuit.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
        assertThat(circuit.getMetrics().getNumberOfFailedCalls()).isZero();
    }

    @ParameterizedTest
    @EnumSource(value = ExchangeRateException.Reason.class, names = {"UNAVAILABLE", "INVALID_RESPONSE"})
    void erroresNoTransitoriosSePropaganSinReintentos(ExchangeRateException.Reason reason) {
        var error = failure(reason);
        when(request.get()).thenThrow(error);
        assertThatThrownBy(() -> resilience.execute(request)).isSameAs(error);
        verify(request).get();
    }

    private ExchangeRateException failure(ExchangeRateException.Reason reason) {
        return new ExchangeRateException(reason);
    }
}
