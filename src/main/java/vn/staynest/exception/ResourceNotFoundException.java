package vn.staynest.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message); // truyền messgae lên RuntimeException
    }
}
