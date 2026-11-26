package vn.staynest.feature.catalog;

import io.minio.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class ObjectStorage {
    private static final String CLASSPATH_PREFIX = "seed-media/";

    private final MinioClient client;
    private final String bucket;
    private final boolean localFallback;
    private final Path localDir;

    public ObjectStorage(
            @Value("${app.media.endpoint:}") String endpoint,
            @Value("${app.media.access-key:}") String access,
            @Value("${app.media.secret-key:}") String secret,
            @Value("${app.media.bucket:staynest-images}") String bucket,
            @Value("${app.media.local-fallback:false}") boolean localFallback,
            @Value("${app.upload.base-dir:./uploads}") String uploadDir) {
        this.bucket = bucket;
        this.localFallback = localFallback;
        this.localDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.client =
                endpoint.isBlank()
                        ? null
                        : MinioClient.builder()
                                .endpoint(endpoint)
                                .credentials(access, secret)
                                .build();
    }

    public void put(String key, byte[] bytes, String type) {
        if (client == null && localFallback) {
            try {
                Path target = resolveLocal(key);
                Files.createDirectories(target.getParent());
                Files.write(target, bytes);
                return;
            } catch (Exception ex) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE, "Kho ảnh cục bộ tạm thời không khả dụng", ex);
            }
        }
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
        if (key != null && key.startsWith(CLASSPATH_PREFIX) && !key.contains("..")) {
            var resource = new ClassPathResource(key);
            if (resource.exists()) {
                try {
                    return resource.getContentAsByteArray();
                } catch (Exception ex) {
                    throw new ResponseStatusException(
                            HttpStatus.SERVICE_UNAVAILABLE, "Chưa tải được ảnh", ex);
                }
            }
        }
        if (client == null && localFallback) {
            try {
                Path target = resolveLocal(key);
                if (!Files.exists(target)) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy ảnh");
                }
                return Files.readAllBytes(target);
            } catch (ResponseStatusException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE, "Chưa tải được ảnh", ex);
            }
        }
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
        if (key != null && key.startsWith(CLASSPATH_PREFIX)) {
            return;
        }
        if (client == null && localFallback) {
            try {
                Files.deleteIfExists(resolveLocal(key));
                return;
            } catch (Exception ex) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE, "Chưa xóa được ảnh tải dở", ex);
            }
        }
        requireConfigured();
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Chưa xóa được ảnh tải dở", ex);
        }
    }

    private Path resolveLocal(String key) {
        Path resolved = localDir.resolve(key).normalize();
        if (!resolved.startsWith(localDir)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đường dẫn ảnh không hợp lệ");
        }
        return resolved;
    }

    private void requireConfigured() {
        if (client == null)
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Kho ảnh chưa được cấu hình");
    }
}
