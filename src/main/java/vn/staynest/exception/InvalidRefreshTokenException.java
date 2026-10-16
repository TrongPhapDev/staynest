package vn.staynest.exception;

// Lỗi xác thực refresh
public class InvalidRefreshTokenException extends RuntimeException {
    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}
