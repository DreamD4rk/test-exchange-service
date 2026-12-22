# Desafío Técnico – API de Tipo de Cambio

## Descripción

Microservicio en Java para consumir un servicio externo de tipo de cambio y exponer una API REST que permita convertir montos entre distintas monedas.

---

## Stack Tecnológico

| Tecnología | Versión |
|---|---|
| Java | 17 |
| Spring Boot | 4.0.6 |
| Spring Cloud OpenFeign | 2025.1.1 |
| H2 (base de datos en memoria) | Runtime |
| Spring Data JPA | Incluido |
| Maven | Wrapper incluido |

---

## Lo que ya está configurado

### Cliente HTTP externo (OpenFeign)

El cliente Feign ya está implementado y apuntando a la API pública de tipo de cambio:

- **Interfaz:** `infrastructure/external/ExchangeRateApiClient.java`
- **DTO de respuesta:** `infrastructure/external/dto/ExchangeRateApiResponse.java`
- **API usada:** `https://v6.exchangerate-api.com/v6`
- **Endpoint:** `GET /{apiKey}/latest/{baseCurrency}`

La clase principal ya tiene habilitado `@EnableFeignClients`.

### Base de datos H2

Datasource, JPA y consola H2 listos en `application.yaml`:

| Parámetro | Valor |
|---|---|
| JDBC URL | `jdbc:h2:mem:testdb` |
| Usuario | `sa` |
| Password | `password` |
| Consola | `http://localhost:8080/h2-console` |
| DDL | `create-drop` (los datos se pierden al detener la aplicación) |

### Estructura de paquetes sugerida

```
pe.test.exchange
├── domain
│   ├── model           ← Entidades y objetos de valor
│   ├── repository      ← Interfaces de repositorio
│   ├── service         ← Contratos de dominio
│   └── exception       ← Excepciones de dominio
├── application
│   ├── controller      ← Endpoints REST
│   ├── service         ← Lógica de aplicación
│   └── dto             ← Request / Response
└── infrastructure
    ├── external        ← Cliente Feign (YA IMPLEMENTADO)
    └── persistence     ← Implementaciones de repositorio
```

---

## Lo que debes implementar

### 1. Endpoint de conversión

Exponer `POST /api/conversion` con el siguiente contrato:

**Request:**
```json
{
  "monto": 100,
  "monedaOrigen": "USD",
  "monedaDestino": "PEN"
}
```

**Response:**
```json
{
  "monto": 100,
  "montoConvertido": 370.00,
  "monedaOrigen": "USD",
  "monedaDestino": "PEN",
  "tipoCambio": 3.70
}
```

### 2. Integración con el cliente Feign existente

Usar `ExchangeRateApiClient` para obtener el tipo de cambio real desde:

```
https://v6.exchangerate-api.com/v6/{apiKey}/latest/{baseCurrency}
```

La API key se configura mediante la variable de entorno `EXCHANGE_RATE_API_KEY`, referenciada en `application.yaml` bajo `exchange-rate.api.key`.

### 3. Persistencia

Almacenar cada conversión en H2 con los siguientes datos:

- Monto original
- Moneda origen / destino
- Tipo de cambio aplicado
- Monto convertido
- Fecha de la operación

El monto convertido se almacena con precisión 38 y escala 2, dentro del máximo de precisión de SQL Server. El cálculo se realiza en Java con BigDecimal; la base del reto sigue siendo H2.

---

## Consideraciones de Diseño

- Aplicar **Domain-Driven Design (DDD)** con separación clara de capas
- Manejo adecuado de errores (moneda inválida, servicio externo no disponible)
- Código limpio y mantenible

---

## Cómo ejecutar

Se requiere Java 17 o superior y `JAVA_HOME` configurado.

En Windows (PowerShell):

```powershell
$env:EXCHANGE_RATE_API_KEY = 'TU_API_KEY'
.\mvnw.cmd spring-boot:run
```

En Linux o macOS:

```bash
export EXCHANGE_RATE_API_KEY='TU_API_KEY'
./mvnw spring-boot:run
```

En IntelliJ, configura `EXCHANGE_RATE_API_KEY` en **Run → Edit Configurations → Environment variables** y ejecuta `ExchangeServiceApplication`.

La aplicación levanta en `http://localhost:8080`.

Para acceder a la consola H2, configura también `H2_CONSOLE_ENABLED=true` antes de iniciar la aplicación. En PowerShell: `$env:H2_CONSOLE_ENABLED = 'true'`.

## Swagger y pruebas

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`. Abre `POST /api/conversion`, pulsa **Try it out** y luego **Execute**.
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`.
- Pruebas y empaquetado: `.\mvnw.cmd clean verify` en Windows o `./mvnw clean verify` en Linux/macOS. Las pruebas usan un proveedor local y no requieren una API key real.
- [Resultado de la ejecución completa](docs/resultado-pruebas.md), con el registro de Maven y los resúmenes originales de Surefire en [docs/evidencia](docs/evidencia/).

## Resiliencia

La consulta externa usa Resilience4j: hasta 3 intentos totales para conexión, timeout y HTTP 408/500/502/503/504, con espera exponencial de 200 y 400 ms. No se reintentan monedas no soportadas, credenciales rechazadas, cuota agotada ni respuestas inválidas. Los reintentos propios de Feign permanecen desactivados.

El Circuit Breaker usa una ventana de 10 consultas lógicas, un mínimo de 5 y un umbral de fallos del 50 %. Se abre durante 30 segundos y después permite 2 consultas de recuperación. Mientras está abierto devuelve HTTP 503 sin llamar al proveedor. El guardado no se reintenta. La configuración está en `exchange-rate.resilience` dentro de `application.yaml`.
