# Resultado de la ejecución completa de pruebas

- Fecha de finalización: 2026-12-22 19:50:49 UTC.
- Java: 17.0.14.
- Comando: `mvnw.cmd -B -ntp clean verify`.
- Resultado Maven: **BUILD SUCCESS** (código de salida 0).
- Métodos de prueba: **60**.
- Ejecuciones: **113**; exitosas: **113**; fallidas: **0**; errores: **0**; omitidas: **0**.

El conteo de métodos corresponde a los métodos anotados con @Test o @ParameterizedTest. Las ejecuciones incluyen cada entrada parametrizada; ambos totales se distinguen expresamente.

| Clase | Métodos | Ejecuciones | Exitosas | Fallidas | Errores | Omitidas |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| ConversionApplicationServiceTest | 5 | 5 | 5 | 0 | 0 | 0 |
| ConversionApiIntegrationTest | 21 | 48 | 48 | 0 | 0 | 0 |
| ConversionTest | 11 | 25 | 25 | 0 | 0 | 0 |
| CurrencyCodeTest | 3 | 4 | 4 | 0 | 0 | 0 |
| ExchangeRateTest | 3 | 5 | 5 | 0 | 0 | 0 |
| ExchangeRateApiAdapterTest | 1 | 3 | 3 | 0 | 0 | 0 |
| ExchangeRateFeignConfigurationTest | 5 | 9 | 9 | 0 | 0 | 0 |
| ExchangeRateResilienceTest | 11 | 14 | 14 | 0 | 0 | 0 |

## Evidencia original

- [Registro completo de Maven](evidencia/maven-verify.log).
- Resúmenes originales de Surefire:
  - [pe.test.exchange.application.service.ConversionApplicationServiceTest.txt](evidencia/pe.test.exchange.application.service.ConversionApplicationServiceTest.txt).
  - [pe.test.exchange.ConversionApiIntegrationTest.txt](evidencia/pe.test.exchange.ConversionApiIntegrationTest.txt).
  - [pe.test.exchange.domain.model.ConversionTest.txt](evidencia/pe.test.exchange.domain.model.ConversionTest.txt).
  - [pe.test.exchange.domain.model.CurrencyCodeTest.txt](evidencia/pe.test.exchange.domain.model.CurrencyCodeTest.txt).
  - [pe.test.exchange.domain.model.ExchangeRateTest.txt](evidencia/pe.test.exchange.domain.model.ExchangeRateTest.txt).
  - [pe.test.exchange.infrastructure.external.ExchangeRateApiAdapterTest.txt](evidencia/pe.test.exchange.infrastructure.external.ExchangeRateApiAdapterTest.txt).
  - [pe.test.exchange.infrastructure.external.ExchangeRateFeignConfigurationTest.txt](evidencia/pe.test.exchange.infrastructure.external.ExchangeRateFeignConfigurationTest.txt).
  - [pe.test.exchange.infrastructure.external.ExchangeRateResilienceTest.txt](evidencia/pe.test.exchange.infrastructure.external.ExchangeRateResilienceTest.txt).

Los informes XML originales permanecen en target/surefire-reports. El ZIP de entrega incluye este reporte, el log de Maven y los resúmenes de Surefire enlazados.

## Verificación de precisión

Se mantiene H2 como base de datos del reto. La columna monto_convertido usa precisión 38 y escala 2; monto usa 26/8 y tipo_cambio usa 36/18. La prueba persiste el mayor monto y la mayor tasa admitidos, verifica que ambos se conserven y comprueba en el esquema generado la precisión 38 y la escala 2 del resultado.

El cálculo y el redondeo se realizan en Java con BigDecimal. Esta ejecución verifica el almacenamiento y los límites en H2; no equivale a una integración probada contra SQL Server real.

Referencia del máximo de precisión: [Microsoft Learn: Precision, scale, and length](https://learn.microsoft.com/en-us/sql/t-sql/data-types/precision-scale-and-length-transact-sql).

## Escenarios

Se comprobaron reglas del dominio, validaciones, precisión y redondeo, coordinación del caso de uso, errores de red y del proveedor, reintentos, estados del circuito, contrato REST, OpenAPI/Swagger y persistencia en H2, incluido el rollback ante un fallo de inserción.

Las pruebas de integración usan Feign real contra un servidor HTTP local y H2 real. No requieren credenciales reales ni consumen cuota del proveedor. Los escenarios half-open fuerzan la transición para no depender de esperas de 30 segundos.

Para reproducir la verificación: `mvnw.cmd clean verify` en Windows o `./mvnw clean verify` en Linux/macOS.
