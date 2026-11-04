# StayNest Backend

Spring Boot REST API, Java 25, Maven và MySQL. Source tại `src/main`, tests tại `src/test`.

Chạy từ thư mục này sau khi cấu hình biến môi trường theo [hướng dẫn chung](../RUNNING.md):

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS dùng `./mvnw spring-boot:run`.

Chạy unit/MVC từ thư mục gốc bằng `./scripts/verify-backend.ps1`. MySQL integration phải dùng runner cô lập trong `../scripts/`; không chạy create-drop trên database cá nhân.

Docker Compose chạy từ gốc repository: `docker compose up --build -d`. Maven output ở `backend/target/`; không đưa output và secrets lên Git.
