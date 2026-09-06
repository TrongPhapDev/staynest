package vn.staynest.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Cấu hình Web MVC:
 * 1. CORS — cho phép Next.js (localhost:3000) gọi API
 * 2. Static resource — serve file upload qua URL /uploads/**
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final UploadProperties uploadProperties;

    public WebMvcConfig(UploadProperties uploadProperties) {
        this.uploadProperties = uploadProperties;
    }

    /**
     * CORS Configuration.
     * Cho phép Next.js frontend (localhost:3000) gọi API Spring Boot (localhost:8080).
     * Trong production: thay origin bằng domain thật.
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                // Cho phép origin Next.js dev server
                .allowedOrigins(
                        "http://localhost:3000",
                        "http://localhost:3001"   // fallback nếu 3000 bị chiếm
                )
                // Các method HTTP được phép
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                // Cho phép tất cả header (bao gồm Authorization: Bearer <token>)
                .allowedHeaders("*")
                // Cho phép gửi cookie (cần cho refresh token qua HttpOnly Cookie)
                .allowCredentials(true)
                // Cache preflight response 1 giờ (giảm số request OPTIONS)
                .maxAge(3600);
    }

    /**
     * Serve uploaded files qua URL /uploads/**.
     * VD: GET /uploads/avatars/abc.jpg → ./uploads/avatars/abc.jpg
     *
     * Cần thiết vì Spring Boot mặc định không serve file ngoài classpath.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String baseDir = uploadProperties.getBaseDir();

        // Đảm bảo path kết thúc bằng /
        if (!baseDir.endsWith("/") && !baseDir.endsWith("\\")) {
            baseDir = baseDir + "/";
        }

        // Chuyển relative path → absolute file:// URL
        // "file:./uploads/" → Spring tự resolve thành absolute path
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + baseDir);
    }
}
