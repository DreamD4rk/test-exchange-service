package pe.test.exchange.domain.exception;

public class ExchangeRateException extends RuntimeException {

    public enum Reason { UNAVAILABLE, TRANSIENT_FAILURE, TIMEOUT, INVALID_RESPONSE, CIRCUIT_OPEN }

    private final Reason reason;

    public ExchangeRateException(Reason reason) {
        super("No se pudo obtener el tipo de cambio");
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public boolean isRetryable() {
        return reason == Reason.TRANSIENT_FAILURE || reason == Reason.TIMEOUT;
    }
}
