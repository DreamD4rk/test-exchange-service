package pe.test.exchange.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.test.exchange.domain.model.Conversion;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "conversiones")
public class ConversionJpaEntity {
    @Id
    private UUID id;

    @Column(nullable = false, precision = 26, scale = 8)
    private BigDecimal monto;

    @Column(name = "moneda_origen", nullable = false, length = 3)
    private String monedaOrigen;

    @Column(name = "moneda_destino", nullable = false, length = 3)
    private String monedaDestino;

    @Column(name = "tipo_cambio", nullable = false, precision = 36, scale = 18)
    private BigDecimal tipoCambio;

    @Column(name = "monto_convertido", nullable = false, precision = 60, scale = 2)
    private BigDecimal montoConvertido;

    @Column(name = "fecha_operacion", nullable = false)
    private Instant fechaOperacion;

    protected ConversionJpaEntity() {
    }

    static ConversionJpaEntity fromDomain(Conversion conversion) {
        ConversionJpaEntity entity = new ConversionJpaEntity();
        entity.id = conversion.getId();
        entity.monto = conversion.getMonto();
        entity.monedaOrigen = conversion.getMonedaOrigen();
        entity.monedaDestino = conversion.getMonedaDestino();
        entity.tipoCambio = conversion.getTipoCambio();
        entity.montoConvertido = conversion.getMontoConvertido();
        entity.fechaOperacion = conversion.getFechaOperacion();
        return entity;
    }
}
