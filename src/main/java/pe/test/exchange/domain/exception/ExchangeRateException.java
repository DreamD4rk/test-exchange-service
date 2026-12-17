package pe.test.exchange.domain.exception;

public class ExchangeRateException extends RuntimeException {

    public enum Reason { UNAVAILABLE, TIMEOUT, INVALID_RESPONSE }

    private final Reason reason;

    public ExchangeRateException(Reason reason) {
        super("No se pudo obtener el tipo de cambio");
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
