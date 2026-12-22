package pe.test.exchange.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pe.test.exchange.domain.exception.InvalidConversionException;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;

class ExchangeRateTest {

    @ParameterizedTest
    @CsvSource({"3.7000,3.7", "1.000000000000000000000,1"})
    void normalizaCerosFinalesSinCambiarElValor(String original, String expected) {
        assertThat(new ExchangeRate(new BigDecimal(original)))
                .isEqualTo(new ExchangeRate(new BigDecimal(expected)));
    }

    @Test
    void rechazaTasaNula() {
        assertThatThrownBy(() -> new ExchangeRate(null))
                .isInstanceOf(InvalidConversionException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.000000000000000001", "999999999999999999.999999999999999999"})
    void admiteLosLimitesDePrecisionSinPerderDecimales(String rate) {
        BigDecimal value = new BigDecimal(rate);
        assertThat(new ExchangeRate(value).value()).isEqualByComparingTo(value);
    }
}
