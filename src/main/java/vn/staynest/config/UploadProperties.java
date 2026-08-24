package vn.staynest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.List;

/**
 * Bind cấu hình app.upload.* từ application.yml vào class này.
 * Dùng @ConfigurationProperties thay vì @Value riêng lẻ cho clean code.
 *
 * application.yml:
 *   app:
 *     upload:
 *       base-dir: ./uploads
 *       max-file-size: 5242880
 *       allowed-extensions: [jpg, jpeg, png, gif, webp]
 *       allowed-folders: [avatars, properties, rooms]
 */
@Component
@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {

    /** Thư mục gốc lưu file upload (relative hoặc absolute path) */
    private String baseDir = "./uploads";

    /** Kích thước tối đa mỗi file (bytes). Default: 5MB */
    private long maxFileSize = 5_242_880L;

    /** Các extension được phép upload */
    private List<String> allowedExtensions = List.of("jpg", "jpeg", "png", "gif", "webp");

    /** Các sub-folder được phép (avatars, properties, rooms) */
    private List<String> allowedFolders = List.of("avatars", "properties", "rooms");

    // --- Getters and Setters (required by @ConfigurationProperties) ---

    public String getBaseDir() {
        return baseDir;
    }

    public void setBaseDir(String baseDir) {
        this.baseDir = baseDir;
    }

    public long getMaxFileSize() {
        return maxFileSize;
    }

    public void setMaxFileSize(long maxFileSize) {
        this.maxFileSize = maxFileSize;
    }

    public List<String> getAllowedExtensions() {
        return allowedExtensions;
    }

    public void setAllowedExtensions(List<String> allowedExtensions) {
        this.allowedExtensions = allowedExtensions;
    }

    public List<String> getAllowedFolders() {
        return allowedFolders;
    }

    public void setAllowedFolders(List<String> allowedFolders) {
        this.allowedFolders = allowedFolders;
    }
}
