package pe.test.exchange.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.test.exchange.domain.exception.ExchangeRateException;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.repository.ConversionRepository;
import pe.test.exchange.domain.service.ExchangeRateProvider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConversionApplicationServiceTest {
    @Mock private ExchangeRateProvider provider;
    @Mock private ConversionRepository repository;
    private ConversionApplicationService service;
    private static final Instant DATE = Instant.parse("2026-01-01T12:00:00Z");

    @BeforeEach
    void setUp() {
        service = new ConversionApplicationService(provider, repository, Clock.fixed(DATE, ZoneOffset.UTC));
    }

    @Test
    void obtieneTasaYGuardaAntesDeRetornar() {
        when(provider.obtenerTipoCambio("USD", "PEN")).thenReturn(new BigDecimal("3.70"));
        Conversion result = service.convertir(new BigDecimal("100"), " usd ", "pen");
        var order = inOrder(provider, repository);
        order.verify(provider).obtenerTipoCambio("USD", "PEN");
        order.verify(repository).guardar(result);
        assertThat(result.getMontoConvertido()).isEqualByComparingTo("370");
        assertThat(result.getFechaOperacion()).isEqualTo(DATE);
    }

    @Test
    void validaAntesDeConsultarElProveedor() {
        assertThatThrownBy(() -> service.convertir(BigDecimal.ZERO, "USD", "PEN"))
                .isInstanceOf(InvalidConversionException.class);
        assertThatThrownBy(() -> service.convertir(BigDecimal.TEN, "U$D", "PEN"))
                .isInstanceOf(InvalidConversionException.class);
        verifyNoInteractions(provider, repository);
    }

    @Test
    void noPersisteSiFallaElProveedor() {
        when(provider.obtenerTipoCambio("USD", "PEN"))
                .thenThrow(new ExchangeRateException(ExchangeRateException.Reason.UNAVAILABLE));
        assertThatThrownBy(() -> service.convertir(BigDecimal.TEN, "USD", "PEN"))
                .isInstanceOf(ExchangeRateException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void propagaFalloAlGuardar() {
        when(provider.obtenerTipoCambio("USD", "PEN")).thenReturn(BigDecimal.ONE);
        doThrow(new IllegalStateException("No se pudo guardar")).when(repository).guardar(any());
        assertThatThrownBy(() -> service.convertir(BigDecimal.TEN, "USD", "PEN"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void consultaTambienMonedasIgualesParaValidarSoporte() {
        when(provider.obtenerTipoCambio("USD", "USD")).thenReturn(BigDecimal.ONE);
        Conversion result = service.convertir(BigDecimal.TEN, "USD", "USD");
        verify(provider).obtenerTipoCambio("USD", "USD");
        verify(repository).guardar(result);
        assertThat(result.getMontoConvertido()).isEqualByComparingTo("10");
    }
}
