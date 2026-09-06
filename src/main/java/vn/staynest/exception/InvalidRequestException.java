package vn.staynest.exception;

public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message); // truyền message lên RuntimeException
    }
}
