package pe.test.exchange.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import pe.test.exchange.domain.exception.InvalidConversionException;
import java.math.BigDecimal;
import java.time.Instant;
import static org.assertj.core.api.Assertions.*;

class ConversionTest {
    private static final Instant DATE = Instant.parse("2026-01-01T12:00:00Z");

    @Test
    void calculaConPrecisionDecimalYNormalizaMonedas() {
        Conversion conversion = Conversion.crear(new BigDecimal("100"), " usd ", "pen",
                new BigDecimal("3.70"), DATE);

        assertThat(conversion.getId()).isNotNull();
        assertThat(conversion.getMonedaOrigen()).isEqualTo("USD");
        assertThat(conversion.getMonedaDestino()).isEqualTo("PEN");
        assertThat(conversion.getMontoConvertido()).isEqualByComparingTo("370.00");
        assertThat(conversion.getFechaOperacion()).isEqualTo(DATE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "0.000000001", "1000000000000000000", "1E+100"})
    void rechazaMontosFueraDelRango(String monto) {
        assertThatThrownBy(() -> Conversion.crear(new BigDecimal(monto), "USD", "PEN",
                BigDecimal.ONE, DATE)).isInstanceOf(InvalidConversionException.class);
    }

    @Test
    void rechazaMontoNulo() {
        assertThatThrownBy(() -> Conversion.validarMonto(null))
                .isInstanceOf(InvalidConversionException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "US", "USDD", "123", "U$D"})
    void rechazaCodigosInvalidos(String codigo) {
        assertThatThrownBy(() -> new CurrencyCode(codigo))
                .isInstanceOf(InvalidConversionException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1E+18", "1E-19"})
    void rechazaTasasInvalidas(String tasa) {
        assertThatThrownBy(() -> new ExchangeRate(new BigDecimal(tasa)))
                .isInstanceOf(InvalidConversionException.class);
    }

    @Test
    void aceptaLimitesDePrecisionYMontosPequenos() {
        Conversion conversion = Conversion.crear(new BigDecimal("999999999999999999.99999999"),
                "USD", "PEN", new BigDecimal("999999999999999999.999999999999999999"), DATE);
        assertThat(conversion.getMontoConvertido()).isPositive();
        assertThat(Conversion.crear(new BigDecimal("0.00000001"), "USD", "PEN",
                new BigDecimal("0.01"), DATE).getMontoConvertido()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void exigeTasaUnoParaMonedasIguales() {
        assertThatThrownBy(() -> Conversion.crear(BigDecimal.TEN, "USD", "usd",
                new BigDecimal("2"), DATE)).isInstanceOf(InvalidConversionException.class);
    }

    @Test
    void operacionesConLosMismosDatosTienenIdentidadesDistintas() {
        Conversion first = Conversion.crear(BigDecimal.TEN, "USD", "PEN", BigDecimal.ONE, DATE);
        Conversion second = Conversion.crear(BigDecimal.TEN, "USD", "PEN", BigDecimal.ONE, DATE);
        assertThat(first.getId()).isNotEqualTo(second.getId());
    }

    @Test
    void conservaElMontoOriginalSinRedondearlo() {
        BigDecimal monto = new BigDecimal("1.12345678");
        Conversion conversion = Conversion.crear(monto, "USD", "PEN", BigDecimal.ONE, DATE);
        assertThat(conversion.getMonto()).isEqualTo(monto);
        assertThat(conversion.getMontoConvertido()).isEqualTo(new BigDecimal("1.12"));
    }

    @Test
    void noPermiteOperacionesSinFecha() {
        assertThatThrownBy(() -> Conversion.crear(BigDecimal.TEN, "USD", "PEN", BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class);
    }


    @ParameterizedTest
    @CsvSource({"0.1,1.05,0.11", "1,1.0049,1.00"})
    void redondeaUnaSolaVezConHalfUp(String amount, String rate, String expected) {
        Conversion conversion = Conversion.crear(new BigDecimal(amount), "USD", "PEN",
                new BigDecimal(rate), DATE);
        assertThat(conversion.getMontoConvertido()).isEqualTo(new BigDecimal(expected));
        assertThat(conversion.getTipoCambio()).isEqualByComparingTo(rate);
    }

}
