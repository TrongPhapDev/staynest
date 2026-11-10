import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.yaml.snakeyaml.Yaml;

                                                                                
public class GrantDemoAdmin {
    private static final String EMAIL = "demo.admin@example.test";
    private static final String PASSWORD = "DemoPass123!";

    private static String resolve(Object raw) {
        String value = raw == null ? "" : raw.toString();
        if (value.startsWith("${") && value.endsWith("}")) {
            String expression = value.substring(2, value.length() - 1);
            int colon = expression.indexOf(':');
            String variable = colon < 0 ? expression : expression.substring(0, colon);
            String configured = System.getenv(variable);
            if (configured != null) return configured;
            if (colon >= 0) return expression.substring(colon + 1);
            throw new IllegalStateException("Missing datasource environment variable");
        }
        return value;
    }

    public static void main(String[] args) throws Exception {
        if (!"grant-local-demo-admin".equals(System.getenv("STAYNEST_DEMO_BOOTSTRAP")))
            throw new IllegalStateException("Explicit local demo bootstrap opt-in required");
        long expectedId = Long.parseLong(args[0]);
        if (expectedId <= 0) throw new IllegalArgumentException("Positive demo user ID required");
        Map<?, ?> config;
        try (var input = Files.newInputStream(Path.of("backend/src/main/resources/application.yml"))) {
            config = new Yaml().load(input);
        }
        var spring = (Map<?, ?>) config.get("spring");
        var datasource = (Map<?, ?>) spring.get("datasource");
        String url = resolve(datasource.get("url"));
        if (!url.matches("^jdbc:mysql://(?:127\\.0\\.0\\.1|localhost)(?::3306)?/staynest(?:\\?.*)?$"))
            throw new IllegalStateException("Refusing database outside local staynest development schema");
        try (Connection connection = DriverManager.getConnection(url,
                resolve(datasource.get("username")), resolve(datasource.get("password")))) {
            connection.setAutoCommit(false);
            try {
                String role;
                try (var statement = connection.prepareStatement(
                        "SELECT password_hash, role, status FROM users WHERE id = ? AND email = ? FOR UPDATE")) {
                    statement.setLong(1, expectedId);
                    statement.setString(2, EMAIL);
                    try (var row = statement.executeQuery()) {
                        if (!row.next() || !new BCryptPasswordEncoder().matches(PASSWORD, row.getString("password_hash"))
                                || !"ACTIVE".equals(row.getString("status")))
                            throw new IllegalStateException("Demo account identity/password/status does not match; no changes made");
                        role = row.getString("role");
                    }
                }
                if (!"GUEST".equals(role) && !"ADMIN".equals(role))
                    throw new IllegalStateException("Refusing to replace an existing Partner role");
                if ("GUEST".equals(role)) {
                    try (var statement = connection.prepareStatement(
                            "UPDATE users SET role = 'ADMIN', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND email = ? AND role = 'GUEST'")) {
                        statement.setLong(1, expectedId);
                        statement.setString(2, EMAIL);
                        if (statement.executeUpdate() != 1) throw new IllegalStateException("Concurrent account change; rolled back");
                    }
                }
                connection.commit();
                System.out.println("Local demo Admin ready; only the verified demo account role was changed.");
            } catch (Exception error) {
                connection.rollback();
                throw error;
            }
        }
    }
}
