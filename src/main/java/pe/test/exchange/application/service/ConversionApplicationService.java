package pe.test.exchange.application.service;

import org.springframework.stereotype.Service;
import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.repository.ConversionRepository;
import pe.test.exchange.domain.service.ExchangeRateProvider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class ConversionApplicationService {
    private final ExchangeRateProvider exchangeRateProvider;
    private final ConversionRepository conversionRepository;
    private final Clock clock;

    public ConversionApplicationService(ExchangeRateProvider exchangeRateProvider,
                                        ConversionRepository conversionRepository, Clock clock) {
        this.exchangeRateProvider = exchangeRateProvider;
        this.conversionRepository = conversionRepository;
        this.clock = clock;
    }

    public Conversion convertir(BigDecimal monto, String monedaOrigen, String monedaDestino) {
        Conversion.validarMonto(monto);
        String origen = Conversion.normalizarMoneda(monedaOrigen);
        String destino = Conversion.normalizarMoneda(monedaDestino);
        BigDecimal tasa = exchangeRateProvider.obtenerTipoCambio(origen, destino);
        Conversion conversion = Conversion.crear(monto, origen, destino, tasa, Instant.now(clock));
        conversionRepository.guardar(conversion);
        return conversion;
    }
}
