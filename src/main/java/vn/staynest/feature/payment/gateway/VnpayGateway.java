package vn.staynest.feature.payment.gateway;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import vn.staynest.feature.payment.*;

@Component
@ConditionalOnProperty(name = "app.payment.vnpay.enabled", havingValue = "true")
public class VnpayGateway implements PaymentGateway {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    private final String terminal;
    private final String secret;
    private final String returnUrl;
    private final Clock clock;

    public VnpayGateway(@Value("${app.payment.vnpay.terminal}") String terminal,
            @Value("${app.payment.vnpay.secret}") String secret,
            @Value("${app.payment.vnpay.return-url}") String returnUrl, Clock clock) {
        if (terminal == null || !terminal.matches("[A-Za-z0-9]{8}") || secret == null || secret.length() < 16
                || returnUrl == null || !returnUrl.matches("https?://[^?#]+")) {
            throw new IllegalArgumentException("Invalid VNPAY sandbox configuration");
        }
        this.terminal = terminal;
        this.secret = secret;
        this.returnUrl = returnUrl;
        this.clock = clock;
    }

    @Override
    public Payment.PaymentMethod method() {
        return Payment.PaymentMethod.VNPAY;
    }

    @Override
    public Result initiate(Request request) {
        if (!"VND".equals(request.currency()) || request.amount().signum() <= 0
                || !clock.instant().isBefore(request.expiresAt())) {
            return new Result(Outcome.REJECTED, null);
        }
        var fields = new TreeMap<String, String>();
        fields.put("vnp_Version", "2.1.0");
        fields.put("vnp_Command", "pay");
        fields.put("vnp_TmnCode", terminal);
        fields.put("vnp_Amount", request.amount().multiply(BigDecimal.valueOf(100)).toBigIntegerExact().toString());
        fields.put("vnp_CurrCode", "VND");
        fields.put("vnp_TxnRef", request.requestRef());
        fields.put("vnp_OrderInfo", "StayNest booking " + request.bookingId());
        fields.put("vnp_OrderType", "other");
        fields.put("vnp_Locale", "vn");
        fields.put("vnp_ReturnUrl", returnUrl + "?bookingId=" + request.bookingId());
        fields.put("vnp_CreateDate", DATE.format(clock.instant()));
        fields.put("vnp_ExpireDate", DATE.format(request.expiresAt()));
        var attributes = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        var ip = attributes instanceof org.springframework.web.context.request.ServletRequestAttributes servlet
                ? servlet.getRequest().getRemoteAddr() : "127.0.0.1";
        fields.put("vnp_IpAddr", ip.contains(":") ? "127.0.0.1" : ip);
        var query = canonical(fields);
        return new Result(Outcome.READY, "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?" + query
                + "&vnp_SecureHash=" + sign(query));
    }

    public VerifiedPaymentResult verify(Map<String, String[]> parameters) {
        if (parameters.size() > 40) throw new IllegalArgumentException("Invalid callback");
        var fields = new TreeMap<String, String>();
        for (var entry : parameters.entrySet()) {
            if (!entry.getKey().startsWith("vnp_") || entry.getValue().length != 1
                    || entry.getValue()[0].length() > 2000) throw new IllegalArgumentException("Invalid callback");
            fields.put(entry.getKey(), entry.getValue()[0]);
        }
        var hash = fields.remove("vnp_SecureHash");
        fields.remove("vnp_SecureHashType");
        if (hash == null || !hash.matches("[a-fA-F0-9]{128}")
                || !MessageDigest.isEqual(HexFormat.of().parseHex(hash), HexFormat.of().parseHex(sign(canonical(fields))))
                || !terminal.equals(fields.get("vnp_TmnCode"))) {
            throw new IllegalArgumentException("Invalid signature");
        }
        var amount = fields.getOrDefault("vnp_Amount", "");
        var response = fields.getOrDefault("vnp_ResponseCode", "");
        var status = fields.getOrDefault("vnp_TransactionStatus", "");
        if (!amount.matches("[0-9]{1,17}") || !response.matches("[0-9]{2}") || !status.matches("[0-9]{2}")) {
            throw new IllegalArgumentException("Invalid callback fields");
        }
        boolean success = response.equals("00") && status.equals("00");
        var transaction = fields.get("vnp_TransactionNo");
        if (success && (transaction == null || !transaction.matches("[0-9]{1,50}") || transaction.equals("0"))) {
            throw new IllegalArgumentException("Invalid transaction");
        }
        return new VerifiedPaymentResult(fields.get("vnp_TxnRef"), method(), new BigDecimal(amount).movePointLeft(2),
                "VND", success ? VerifiedPaymentResult.Outcome.SUCCESS : VerifiedPaymentResult.Outcome.FAILED,
                success ? transaction : null);
    }

    static String canonical(Map<String, String> fields) {
        return new TreeMap<>(fields).entrySet().stream().filter(e -> !e.getValue().isEmpty())
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue())).collect(Collectors.joining("&"));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.US_ASCII);
    }

    String sign(String data) {
        try {
            var mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("Cannot sign VNPAY request", ex);
        }
    }
}
