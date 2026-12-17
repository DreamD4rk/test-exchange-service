package pe.test.exchange.domain.model;

import pe.test.exchange.domain.exception.InvalidConversionException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class Conversion {

    private final UUID id;
    private final BigDecimal monto;
    private final CurrencyCode monedaOrigen;
    private final CurrencyCode monedaDestino;
    private final ExchangeRate tipoCambio;
    private final BigDecimal montoConvertido;
    private final Instant fechaOperacion;

    private Conversion(BigDecimal monto, String monedaOrigen, String monedaDestino,
                       BigDecimal tipoCambio, Instant fechaOperacion) {
        validarMonto(monto);
        this.id = UUID.randomUUID();
        this.monto = monto;
        this.monedaOrigen = new CurrencyCode(monedaOrigen);
        this.monedaDestino = new CurrencyCode(monedaDestino);
        this.tipoCambio = new ExchangeRate(tipoCambio);
        if (this.monedaOrigen.equals(this.monedaDestino)
                && tipoCambio.compareTo(BigDecimal.ONE) != 0) {
            throw new InvalidConversionException("La tasa entre monedas iguales debe ser uno");
        }
        this.fechaOperacion = Objects.requireNonNull(fechaOperacion, "La fecha es obligatoria");
        this.montoConvertido = monto.multiply(tipoCambio).setScale(2, RoundingMode.HALF_UP);
    }

    public static Conversion crear(BigDecimal monto, String monedaOrigen, String monedaDestino,
                                   BigDecimal tipoCambio, Instant fechaOperacion) {
        return new Conversion(monto, monedaOrigen, monedaDestino, tipoCambio, fechaOperacion);
    }

    public static void validarMonto(BigDecimal monto) {
        if (monto == null || monto.signum() <= 0) {
            throw new InvalidConversionException("El monto debe ser mayor que cero");
        }
        if (Math.max(monto.scale(), 0) > 8 || monto.precision() - monto.scale() > 18) {
            throw new InvalidConversionException("El monto admite hasta 18 enteros y 8 decimales");
        }
    }

    public static String normalizarMoneda(String moneda) {
        return new CurrencyCode(moneda).value();
    }

    public UUID getId() { return id; }
    public BigDecimal getMonto() { return monto; }
    public String getMonedaOrigen() { return monedaOrigen.value(); }
    public String getMonedaDestino() { return monedaDestino.value(); }
    public BigDecimal getTipoCambio() { return tipoCambio.value(); }
    public BigDecimal getMontoConvertido() { return montoConvertido; }
    public Instant getFechaOperacion() { return fechaOperacion; }
}
