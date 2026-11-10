package vn.staynest.feature.catalog;

import vn.staynest.exception.InvalidRequestException;

public final class ImageValidation {
    private ImageValidation() {}

    public static String contentType(byte[] bytes) {
        if (bytes.length == 0 || bytes.length > 2 * 1024 * 1024)
            throw new InvalidRequestException("Ảnh phải có dung lượng từ 1 byte đến 2 MB");
        if (bytes.length >= 12
                && bytes[0] == 'R'
                && bytes[1] == 'I'
                && bytes[2] == 'F'
                && bytes[3] == 'F'
                && bytes[8] == 'W'
                && bytes[9] == 'E'
                && bytes[10] == 'B'
                && bytes[11] == 'P') return "image/webp";
        if (bytes.length >= 8
                && (bytes[0] & 255) == 137
                && bytes[1] == 'P'
                && bytes[2] == 'N'
                && bytes[3] == 'G'
                && bytes[4] == 13
                && bytes[5] == 10
                && bytes[6] == 26
                && bytes[7] == 10) return "image/png";
        if (bytes.length >= 3
                && (bytes[0] & 255) == 255
                && (bytes[1] & 255) == 216
                && (bytes[2] & 255) == 255) return "image/jpeg";
        throw new InvalidRequestException("Chỉ chấp nhận ảnh JPEG, PNG hoặc WebP");
    }
}
