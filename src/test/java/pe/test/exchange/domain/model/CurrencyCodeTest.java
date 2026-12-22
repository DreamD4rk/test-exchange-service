package pe.test.exchange.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.util.Locale;
import static org.assertj.core.api.Assertions.assertThat;

class CurrencyCodeTest {

    @ParameterizedTest
    @CsvSource({"' usd ',USD,true", "USD,PEN,false"})
    void comparaMonedasPorSuValorNormalizado(String first, String second, boolean expected) {
        assertThat(new CurrencyCode(first).equals(new CurrencyCode(second))).isEqualTo(expected);
    }

    @Test
    void normalizacionNoDependeDelIdiomaDelSistema() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertThat(new CurrencyCode("inr").value()).isEqualTo("INR");
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void admiteCodigoConFormatoValidoSinInventarSoporteDelProveedor() {
        assertThat(new CurrencyCode("zzz").value()).isEqualTo("ZZZ");
    }
}
