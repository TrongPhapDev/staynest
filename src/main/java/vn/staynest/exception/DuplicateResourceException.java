package vn.staynest.exception;

public class DuplicateResourceException extends RuntimeException {
    // extends RuntimeException = Unchecked exception
    // Không cần khai báo throws
    // Spring Transaction tự rollback khi RuntimeException bay ra
    public DuplicateResourceException(String message) {
        super(message); // truyền message lên RuntimeException
    }
}
