package pe.test.exchange;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ConversionApiIntegrationTest.FixedClockConfiguration.class)
class ConversionApiIntegrationTest {
    private static final Instant DATE = Instant.parse("2026-01-01T12:00:00Z");
    private static final String REQUEST = """
            {"monto":100,"monedaOrigen":"USD","monedaDestino":"PEN"}
            """;
    private static final String SUCCESS = """
            {"result":"success","base_code":"USD","documentation":"ignored",
             "conversion_rates":{"USD":1,"PEN":3.70,"EUR":0.92}}
            """;
    private static final AtomicReference<StubResponse> RESPONSE = new AtomicReference<>();
    private static final AtomicReference<String> LAST_PATH = new AtomicReference<>();
    private static final AtomicInteger CALLS = new AtomicInteger();
    private static final Queue<StubResponse> SEQUENCE = new ConcurrentLinkedQueue<>();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4);
    private static final HttpServer PROVIDER = startProvider();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JsonMapper mapper;
    @Autowired private CircuitBreaker circuit;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("exchange-rate.api.key", () -> "test-key");
        registry.add("exchange-rate.api.base-url",
                () -> "http://127.0.0.1:" + PROVIDER.getAddress().getPort() + "/v6");
        registry.add("spring.cloud.openfeign.client.config.exchangeRateApi.readTimeout", () -> 500);
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:conversion-integration");
        registry.add("spring.h2.console.enabled", () -> false);
        registry.add("exchange-rate.resilience.wait-duration", () -> "1ms");
        registry.add("exchange-rate.resilience.half-open-calls", () -> 1);
    }

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM conversiones");
        circuit.reset();
        SEQUENCE.clear();
        RESPONSE.set(new StubResponse(200, SUCCESS, 0));
        LAST_PATH.set(null);
        CALLS.set(0);
    }

    @AfterAll
    static void stopProvider() {
        PROVIDER.stop(0);
        EXECUTOR.shutdownNow();
    }

    @Test
    void convierteConFeignRealYPersisteTodosLosCampos() throws Exception {
        HttpResponse<String> response = post(REQUEST);
        assertThat(response.statusCode()).isEqualTo(200);
        var json = mapper.readTree(response.body());
        assertThat(json.size()).isEqualTo(5);
        assertThat(json.get("monto").decimalValue()).isEqualByComparingTo("100");
        assertThat(json.get("montoConvertido").decimalValue()).isEqualByComparingTo("370.00");
        assertThat(json.get("tipoCambio").decimalValue()).isEqualByComparingTo("3.70");
        assertThat(json.get("monedaOrigen").asString()).isEqualTo("USD");
        assertThat(json.get("monedaDestino").asString()).isEqualTo("PEN");
        assertThat(LAST_PATH.get()).isEqualTo("/v6/test-key/latest/USD");
        assertThat(CALLS.get()).isEqualTo(1);

        var row = jdbc.queryForMap("SELECT * FROM conversiones");
        assertThat(row.get("ID")).isNotNull();
        assertThat((BigDecimal) row.get("MONTO")).isEqualByComparingTo("100");
        assertThat((BigDecimal) row.get("TIPO_CAMBIO")).isEqualByComparingTo("3.70");
        assertThat((BigDecimal) row.get("MONTO_CONVERTIDO")).isEqualByComparingTo("370.00");
        assertThat(row.get("MONEDA_ORIGEN")).isEqualTo("USD");
        assertThat(row.get("MONEDA_DESTINO")).isEqualTo("PEN");
        Instant stored = jdbc.queryForObject("SELECT fecha_operacion FROM conversiones",
                (rs, index) -> rs.getTimestamp(1).toInstant());
        assertThat(stored).isEqualTo(DATE);
    }

    @Test
    void normalizaMonedasYConvierteMonedasIguales() throws Exception {
        var response = post("""
                {"monto":10.125,"monedaOrigen":" usd ","monedaDestino":"usd"}
                """);
        assertThat(response.statusCode()).isEqualTo(200);
        var json = mapper.readTree(response.body());
        assertThat(json.get("monedaOrigen").asString()).isEqualTo("USD");
        assertThat(json.get("tipoCambio").decimalValue()).isEqualByComparingTo("1");
        assertThat(json.get("montoConvertido").decimalValue()).isEqualByComparingTo("10.13");
        assertThat(count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "null", "", "{", "[]",
            "{\"monto\":0,\"monedaOrigen\":\"USD\",\"monedaDestino\":\"PEN\"}",
            "{\"monto\":-1,\"monedaOrigen\":\"USD\",\"monedaDestino\":\"PEN\"}",
            "{\"monto\":1,\"monedaOrigen\":\"US\",\"monedaDestino\":\"PEN\"}",
            "{\"monto\":1,\"monedaOrigen\":\"USD\",\"monedaDestino\":null}",
            "{\"monto\":\"abc\",\"monedaOrigen\":\"USD\",\"monedaDestino\":\"PEN\"}",
            "{\"monto\":0.000000001,\"monedaOrigen\":\"USD\",\"monedaDestino\":\"PEN\"}",
            "{\"monto\":1000000000000000000,\"monedaOrigen\":\"USD\",\"monedaDestino\":\"PEN\"}"
    })
    void rechazaEntradasInvalidasSinLlamarAlProveedor(String body) throws Exception {
        var response = post(body);
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(mapper.readTree(response.body()).has("codigo")).isTrue();
        assertThat(CALLS.get()).isZero();
        assertThat(count()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"200,unsupported-code,422", "404,unknown-code,422",
            "200,invalid-key,503", "403,invalid-key,503", "200,inactive-account,503",
            "200,quota-reached,503", "429,quota-reached,503", "500,other,503",
            "400,malformed-request,502", "200,unknown-error,502"})
    void traduceErroresDelProveedorSinExponerSuRespuesta(int status, String error, int expected) throws Exception {
        RESPONSE.set(new StubResponse(status,
                "{\"result\":\"error\",\"error-type\":\"" + error + "\",\"secret\":\"test-key\"}", 0));
        var response = post(REQUEST);
        assertThat(response.statusCode()).isEqualTo(expected);
        assertThat(response.body()).doesNotContain("test-key", "secret", "http://");
        assertThat(count()).isZero();
    }

    @Test
    void rechazaMonedaDestinoNoSoportada() throws Exception {
        var response = post(REQUEST.replace("PEN", "ZZZ"));
        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-json", "null", "{}",
            "{\"result\":\"success\",\"base_code\":\"EUR\",\"conversion_rates\":{\"USD\":1,\"PEN\":3.7}}",
            "{\"result\":\"success\",\"base_code\":\"USD\",\"conversion_rates\":{}}",
            "{\"result\":\"success\",\"base_code\":\"USD\",\"conversion_rates\":{\"USD\":1,\"PEN\":0}}",
            "{\"result\":\"success\",\"base_code\":\"USD\",\"conversion_rates\":{\"USD\":1,\"PEN\":null}}",
            "{\"result\":\"success\",\"base_code\":\"USD\",\"conversion_rates\":{\"USD\":2,\"PEN\":3.7}}"
    })
    void rechazaRespuestasExternasInvalidas(String body) throws Exception {
        RESPONSE.set(new StubResponse(200, body, 0));
        assertThat(post(REQUEST).statusCode()).isEqualTo(502);
        assertThat(count()).isZero();
    }

    @Test
    void devuelveTimeoutTrasAgotarIntentosSinGuardar() throws Exception {
        RESPONSE.set(new StubResponse(200, SUCCESS, 1500));
        assertThat(post(REQUEST).statusCode()).isEqualTo(504);
        assertThat(CALLS.get()).isEqualTo(3);
        assertThat(count()).isZero();
    }

    @Test
    void persisteMontosYTiposDeCambioEnSusLimites() throws Exception {
        RESPONSE.set(new StubResponse(200, SUCCESS.replace("3.70", "999999999999999999.999999999999999999"), 0));
        var response = post(REQUEST.replace("100", "999999999999999999.99999999"));
        assertThat(response.statusCode()).isEqualTo(200);
        BigDecimal expected = new BigDecimal("999999999999999999.99999999")
                .multiply(new BigDecimal("999999999999999999.999999999999999999"))
                .setScale(2, java.math.RoundingMode.HALF_UP);
        assertThat(jdbc.queryForObject("SELECT monto_convertido FROM conversiones", BigDecimal.class))
                .isEqualByComparingTo(expected);
        assertThat(jdbc.queryForObject("SELECT monto FROM conversiones", BigDecimal.class))
                .isEqualByComparingTo("999999999999999999.99999999");
        assertThat(jdbc.queryForObject("SELECT tipo_cambio FROM conversiones", BigDecimal.class))
                .isEqualByComparingTo("999999999999999999.999999999999999999");

        var column = jdbc.queryForMap("""
                SELECT numeric_precision, numeric_scale
                FROM information_schema.columns
                WHERE table_schema = 'PUBLIC' AND table_name = 'CONVERSIONES'
                  AND column_name = 'MONTO_CONVERTIDO'
                """);
        assertThat(((Number) column.get("NUMERIC_PRECISION")).intValue()).isEqualTo(38);
        assertThat(((Number) column.get("NUMERIC_SCALE")).intValue()).isEqualTo(2);
    }

    @Test
    void respetaMetodoYTipoDeContenido() throws Exception {
        var get = http.send(HttpRequest.newBuilder(endpoint()).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(get.statusCode()).isEqualTo(405);
        var text = http.send(HttpRequest.newBuilder(endpoint()).header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(REQUEST)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(text.statusCode()).isEqualTo(415);
        assertThat(CALLS.get()).isZero();
    }

    @Test
    void noDevuelveExitoSiFallaLaPersistenciaYRevierteLaTransaccion() throws Exception {
        jdbc.execute("ALTER TABLE conversiones ADD CONSTRAINT test_failure CHECK (monto < 0)");
        try {
            var response = post(REQUEST);
            assertThat(response.statusCode()).isEqualTo(503);
            assertThat(mapper.readTree(response.body()).get("codigo").asString())
                    .isEqualTo("PERSISTENCIA_NO_DISPONIBLE");
            assertThat(count()).isZero();
        } finally {
            jdbc.execute("ALTER TABLE conversiones DROP CONSTRAINT test_failure");
        }
    }


    @Test
    void reintentaUnFalloTransitorioYGuardaUnaSolaOperacion() throws Exception {
        SEQUENCE.add(new StubResponse(503, "{}", 0));
        assertThat(post(REQUEST).statusCode()).isEqualTo(200);
        assertThat(CALLS.get()).isEqualTo(2);
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void agotaLosIntentosTransitoriosSinPersistir() throws Exception {
        RESPONSE.set(new StubResponse(503, "{}", 0));
        assertThat(post(REQUEST).statusCode()).isEqualTo(503);
        assertThat(CALLS.get()).isEqualTo(3);
        assertThat(count()).isZero();
    }

    @Test
    void noReintentaUnaCuotaAgotadaEnRespuestaExitosaHttp() throws Exception {
        RESPONSE.set(new StubResponse(200, "{\"result\":\"error\",\"error-type\":\"quota-reached\"}", 0));
        assertThat(post(REQUEST).statusCode()).isEqualTo(503);
        assertThat(CALLS.get()).isEqualTo(1);
        assertThat(count()).isZero();
    }

    @Test
    void noReintentaUnaCredencialRechazada() throws Exception {
        RESPONSE.set(new StubResponse(401, "{\"result\":\"error\",\"error-type\":\"invalid-key\"}", 0));
        assertThat(post(REQUEST).statusCode()).isEqualTo(503);
        assertThat(CALLS.get()).isEqualTo(1);
        assertThat(count()).isZero();
    }

    @Test
    void circuitoAbiertoDevuelveErrorControladoSinLlamadaHttp() throws Exception {
        circuit.transitionToOpenState();
        var response = post(REQUEST);
        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(mapper.readTree(response.body()).get("codigo").asString()).isEqualTo("CIRCUITO_ABIERTO");
        assertThat(CALLS.get()).isZero();
        assertThat(count()).isZero();
    }

    @Test
    void recuperaElServicioDesdeHalfOpenYPersiste() throws Exception {
        circuit.transitionToOpenState();
        circuit.transitionToHalfOpenState();
        assertThat(post(REQUEST).statusCode()).isEqualTo(200);
        assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void monedaNoSoportadaNoAbreNiRegistraFallosDelCircuito() throws Exception {
        assertThat(post(REQUEST.replace("PEN", "ZZZ")).statusCode()).isEqualTo(422);
        assertThat(circuit.getMetrics().getNumberOfBufferedCalls()).isZero();
        assertThat(CALLS.get()).isEqualTo(1);
    }

    @Test
    void solicitudesRepetidasGeneranOperacionesIndependientes() throws Exception {
        assertThat(post(REQUEST).statusCode()).isEqualTo(200);
        assertThat(post(REQUEST).statusCode()).isEqualTo(200);
        assertThat(count()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(DISTINCT id) FROM conversiones", Integer.class))
                .isEqualTo(2);
    }

    @Test
    void conservaOchoDecimalesDeEntradaEnLaBase() throws Exception {
        assertThat(post(REQUEST.replace("100", "0.12345678")).statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT monto FROM conversiones", BigDecimal.class))
                .isEqualByComparingTo("0.12345678");
    }

    @Test
    void openApiDescribeLaSolicitudYLosResultadosDelEndpoint() throws Exception {
        var response = http.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/v3/api-docs")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        var document = mapper.readTree(response.body());
        var operation = document.get("paths").get("/api/conversion").get("post");
        assertThat(operation.get("requestBody").get("required").asBoolean()).isTrue();
        for (String status : new String[]{"200", "400", "422", "500", "502", "503", "504"}) {
            assertThat(operation.get("responses").has(status)).as("Respuesta " + status).isTrue();
        }
        assertThat(document.get("components").get("schemas").get("ConversionRequest")
                .get("properties").get("monedaOrigen").get("example").asString()).isEqualTo("USD");
        assertThat(response.body()).doesNotContain("test-key");
        assertThat(CALLS.get()).isZero();
    }

    @Test
    void swaggerUiSeSirveSinConsultarAlProveedor() throws Exception {
        var response = http.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/swagger-ui/index.html")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("swagger-ui");
        assertThat(CALLS.get()).isZero();
    }

    private int count() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM conversiones", Integer.class);
    }

    private URI endpoint() {
        return URI.create("http://127.0.0.1:" + port + "/api/conversion");
    }

    private HttpResponse<String> post(String body) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(endpoint()).timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static HttpServer startProvider() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(EXECUTOR);
            server.createContext("/", exchange -> {
                CALLS.incrementAndGet();
                LAST_PATH.set(exchange.getRequestURI().getPath());
                StubResponse queued = SEQUENCE.poll();
                StubResponse response = queued != null ? queued : RESPONSE.get();
                try {
                    if (response.delayMillis() > 0) {
                        Thread.sleep(response.delayMillis());
                    }
                    byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(response.status(), bytes.length);
                    exchange.getResponseBody().write(bytes);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (IOException ignored) {
                    // El cliente puede cerrar la conexión al agotar el tiempo de espera.
                } finally {
                    exchange.close();
                }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record StubResponse(int status, String body, long delayMillis) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(DATE, ZoneOffset.UTC);
        }
    }
}
