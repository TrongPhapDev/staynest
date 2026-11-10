package vn.staynest.feature.notification;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

@ExtendWith(MockitoExtension.class)
class SmtpDeliveryTest {
    @Test
    void confirmationTraversesLocalSmtpWithoutExternalEmail() throws Exception {
        try (var server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
                var pool = Executors.newSingleThreadExecutor()) {
            var delivery =
                    pool.submit(
                            () -> {
                                try (var socket = server.accept()) {
                                    socket.setSoTimeout(5000);
                                    var in =
                                            new BufferedReader(
                                                    new InputStreamReader(
                                                            socket.getInputStream(),
                                                            StandardCharsets.UTF_8));
                                    var out =
                                            new PrintWriter(
                                                    new OutputStreamWriter(
                                                            socket.getOutputStream(),
                                                            StandardCharsets.UTF_8),
                                                    true);
                                    out.print("220 localhost SMTP test\r\n");
                                    out.flush();
                                    String line;
                                    var body = new StringBuilder();
                                    boolean data = false;
                                    while ((line = in.readLine()) != null) {
                                        if (data) {
                                            if (line.equals(".")) {
                                                data = false;
                                                out.print("250 accepted\r\n");
                                                out.flush();
                                            } else body.append(line).append('\n');
                                            continue;
                                        }
                                        if (line.startsWith("EHLO") || line.startsWith("HELO"))
                                            out.print("250 localhost\r\n");
                                        else if (line.startsWith("MAIL FROM:")
                                                || line.startsWith("RCPT TO:")
                                                || line.equals("RSET")) out.print("250 OK\r\n");
                                        else if (line.equals("DATA")) {
                                            data = true;
                                            out.print("354 end with dot\r\n");
                                        } else if (line.equals("QUIT")) {
                                            out.print("221 bye\r\n");
                                            out.flush();
                                            break;
                                        } else out.print("500 unsupported\r\n");
                                        out.flush();
                                    }
                                    return body.toString();
                                }
                            });
            var sender = new JavaMailSenderImpl();
            sender.setHost("127.0.0.1");
            sender.setPort(server.getLocalPort());
            sender.setDefaultEncoding("UTF-8");
            sender.getJavaMailProperties().put("mail.smtp.connectiontimeout", "5000");
            sender.getJavaMailProperties().put("mail.smtp.timeout", "5000");
            var message = new SimpleMailMessage();
            message.setFrom("staynest@example.test");
            message.setTo("guest@example.test");
            message.setSubject("Booking #42 confirmed");
            message.setText("Booking #42 confirmed; check-in 2026-11-05.");
            sender.send(message);
            String received = delivery.get(8, TimeUnit.SECONDS);
            assertTrue(received.contains("guest@example.test"));
            assertTrue(received.contains("Booking #42 confirmed"));
        }
    }
}
