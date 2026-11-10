package vn.staynest.feature.catalog;

import io.minio.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;

@Component
public class ObjectStorage {
    private final MinioClient client;
    private final String bucket;

    public ObjectStorage(
            @Value("${app.media.endpoint:}") String endpoint,
            @Value("${app.media.access-key:}") String access,
            @Value("${app.media.secret-key:}") String secret,
            @Value("${app.media.bucket:staynest-images}") String bucket) {
        this.bucket = bucket;
        this.client =
                endpoint.isBlank()
                        ? null
                        : MinioClient.builder()
                                .endpoint(endpoint)
                                .credentials(access, secret)
                                .build();
    }

    public void put(String key, byte[] bytes, String type) {
        requireConfigured();
        try {
            client.putObject(
                    PutObjectArgs.builder().bucket(bucket).object(key).stream(
                                    new ByteArrayInputStream(bytes), (long) bytes.length, -1L)
                            .contentType(type)
                            .build());
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Kho ảnh tạm thời không khả dụng", ex);
        }
    }

    public byte[] get(String key) {
        requireConfigured();
        try (var stream =
                client.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
            return stream.readAllBytes();
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Chưa tải được ảnh", ex);
        }
    }

    public void delete(String key) {
        requireConfigured();
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Chưa xóa được ảnh tải dở", ex);
        }
    }

    private void requireConfigured() {
        if (client == null)
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Kho ảnh chưa được cấu hình");
    }
}
