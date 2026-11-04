package vn.staynest.exception;

public class ActivePaymentConflictException extends ResourceConflictException {
    private final Long activePaymentId;
    public ActivePaymentConflictException(Long id) {super("Booking đã có một payment attempt PENDING");activePaymentId=id;}
    public Long getActivePaymentId() {return activePaymentId;}
}
