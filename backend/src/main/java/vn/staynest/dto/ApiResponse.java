package vn.staynest.dto;

import java.time.Instant;

public record ApiResponse<T>(
        int statusCode,
        T data,
        String message,
        Instant timestamp) {

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, data, message, Instant.now());
    }

    public static <T> ApiResponse<T> created(String message, T data) {
        return new ApiResponse<>(201, data, message, Instant.now());
    }

    public static <T> ApiResponse<T> error(int statusCode, String message) {
        return new ApiResponse<>(statusCode, null, message, Instant.now());
    }
}
