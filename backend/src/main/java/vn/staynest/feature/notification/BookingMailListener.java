package vn.staynest.feature.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.feature.booking.BookingRepository;
import vn.staynest.feature.payment.BookingPaymentConfirmed;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class BookingMailListener {
    private final JavaMailSender mail;
    private final BookingRepository bookings;
    private final TransactionTemplate read;
    private final String from;

    public BookingMailListener(
            JavaMailSender mail,
            BookingRepository bookings,
            PlatformTransactionManager manager,
            @Value("${app.mail.from}") String from) {
        this.mail = mail;
        this.bookings = bookings;
        this.from = from;
        if (from.isBlank() || from.contains("\r") || from.contains("\n"))
            throw new IllegalArgumentException("Invalid mail sender");
        read = new TransactionTemplate(manager);
        read.setReadOnly(true);
        read.setPropagationBehavior(
                org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    record Notice(
            Long id,
            String email,
            String name,
            LocalDate checkIn,
            LocalDate checkOut,
            BigDecimal total) {}

    @Async("bookingMailExecutor")
    @TransactionalEventListener(
            phase = org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT)
    public void confirmed(BookingPaymentConfirmed event) {
        try {
            var notice =
                    read.execute(
                            s ->
                                    bookings.findById(event.bookingId())
                                            .map(
                                                    b ->
                                                            new Notice(
                                                                    b.getId(),
                                                                    b.getContactEmail(),
                                                                    b.getContactName(),
                                                                    b.getCheckInDate(),
                                                                    b.getCheckOutDate(),
                                                                    b.getTotalPrice()))
                                            .orElse(null));
            if (notice == null) return;
            var message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(notice.email());
            message.setSubject("StayNest — Xác nhận đơn #" + notice.id());
            message.setText(
                    "Xin chào "
                            + notice.name()
                            + ",\nĐơn #"
                            + notice.id()
                            + " đã được xác nhận.\nNhận phòng: "
                            + notice.checkIn()
                            + "\nTrả phòng: "
                            + notice.checkOut()
                            + "\nTổng tiền: "
                            + notice.total().toPlainString()
                            + " VND\nVui lòng xem trạng thái mới nhất trong tài khoản StayNest.");
            mail.send(message);
        } catch (RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass())
                    .error("Booking confirmation mail failed for booking {}", event.bookingId());
        }
    }
}
