package vn.staynest.exception;

public class PaymentUnavailableException extends RuntimeException {
    public PaymentUnavailableException() {super("Cổng thanh toán chưa khả dụng, vui lòng thử lại sau");}
}
