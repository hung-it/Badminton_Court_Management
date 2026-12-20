package com.bcm.service;

import com.bcm.config.BookingPaymentConfig;
import com.bcm.dto.response.PaymentAttemptResponse;
import com.bcm.dto.response.PaymentAttemptResponse.GatewayPreparation;
import com.bcm.entity.PaymentMethod;
import com.bcm.exception.BadRequestException;
import com.bcm.exception.PaymentInitiationException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.TreeMap;

/**
 * Tạo dữ liệu và liên kết thanh toán đúng cấu hình VNPay, gồm đổi đơn vị số tiền và chuẩn bị chữ ký.
 */
@Component
public class VnPayGateway {
    private static final String SANDBOX_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
    private static final ZoneId VNPAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private final BookingPaymentConfig config;
    private final Clock clock;

    /**
     * Nhận cấu hình, bộ ký và đồng hồ để dựng yêu cầu thanh toán VNPay.
     */
    public VnPayGateway(BookingPaymentConfig config, @Qualifier("bookingExpirationClock") Clock clock) {
        this.config = config;
        this.clock = clock;
    }

    /**
     * Kiểm tra các cấu hình VNPay cần thiết trước khi tạo URL thanh toán.
     */
    public void validateConfiguration() {
        var settings = config.getVnpay();
        if (settings == null || !SANDBOX_URL.equals(settings.getPaymentUrl())
                || settings.getTmnCode() == null || !settings.getTmnCode().matches("[A-Za-z0-9]{8}")
                || settings.getHashSecret() == null || settings.getHashSecret().isBlank()
                || !validReturnUrl(settings.getReturnUrl())) {
            throw new PaymentInitiationException(HttpStatus.SERVICE_UNAVAILABLE, "VNPay sandbox configuration is unavailable");
        }
    }

    /**
     * Kiểm tra địa chỉ nhận điều hướng từ trình duyệt có phù hợp với yêu cầu cấu hình.
     */
    private boolean validReturnUrl(String value) {
        if (value == null || value.length() < 10 || value.length() > 255) { return false; }
        try {
            URI uri = URI.create(value);
            return ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) && uri.getHost() != null
                    && uri.getUserInfo() == null && uri.getFragment() == null;
        } catch (IllegalArgumentException ex) { return false; }
    }

    /**
     * Đổi số tiền sang đơn vị VNPay yêu cầu và kiểm tra khả năng biểu diễn.
     */
    public static String providerAmount(BigDecimal amount) {
        try {
            String value = amount.movePointRight(2).toBigIntegerExact().toString();
            if (amount.signum() <= 0 || value.length() > 12) { throw new ArithmeticException(); }
            return value;
        } catch (ArithmeticException ex) {
            throw new BadRequestException("Amount is not representable by VNPay");
        }
    }

    /**
     * Tạo tham số, ký dữ liệu và trả URL VNPay cho lần thử thanh toán.
     */
    public GatewayPreparation initiate(PaymentAttemptResponse attempt, String remoteAddress) {
        validateConfiguration();
        if (remoteAddress == null || remoteAddress.length() < 7 || remoteAddress.length() > 45
                || !remoteAddress.matches("[0-9a-fA-F:.]+")) {
            throw new BadRequestException("A valid remote IP address is required for VNPay");
        }
        var created = clock.instant().atZone(VNPAY_ZONE).truncatedTo(ChronoUnit.SECONDS);
        // TIMESTAMP của lượt đặt dùng múi giờ của Clock ứng dụng. Chuyển thời điểm đó sang GMT+7 một cách tường minh.
        var deadline = attempt.bookingExpiresAt().atZone(clock.getZone()).withZoneSameInstant(VNPAY_ZONE)
                .truncatedTo(ChronoUnit.SECONDS);
        if (!deadline.isAfter(created)) {
            throw new BadRequestException("Booking deadline is too close for VNPay checkout");
        }
        var settings = config.getVnpay();
        var fields = new TreeMap<String, String>();
        fields.put("vnp_Version", "2.1.0");
        fields.put("vnp_Command", "pay");
        fields.put("vnp_TmnCode", settings.getTmnCode());
        fields.put("vnp_Amount", providerAmount(attempt.amount()));
        fields.put("vnp_CurrCode", "VND");
        fields.put("vnp_TxnRef", attempt.paymentAttemptId().toString().replace("-", ""));
        fields.put("vnp_OrderInfo", "Thanh toan booking " + attempt.paymentAttemptId().toString().replace("-", ""));
        fields.put("vnp_OrderType", "other");
        fields.put("vnp_Locale", "vn");
        fields.put("vnp_ReturnUrl", settings.getReturnUrl());
        fields.put("vnp_IpAddr", remoteAddress);
        fields.put("vnp_CreateDate", DATE_FORMAT.format(created));
        fields.put("vnp_ExpireDate", DATE_FORMAT.format(deadline));
        String data = VnPaySigner.canonicalData(fields);
        String url = settings.getPaymentUrl() + "?" + data + "&vnp_SecureHash=" + VnPaySigner.sign(settings.getHashSecret(), data);
        return new GatewayPreparation(PaymentMethod.VNPAY, attempt.paymentAttemptId().toString(), attempt.amount(),
                true, url, null, null);
    }
}
