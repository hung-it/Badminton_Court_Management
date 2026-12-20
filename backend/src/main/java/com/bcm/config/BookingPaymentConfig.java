package com.bcm.config;

import com.bcm.entity.PaymentMethod;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.EnumSet;
import java.util.Set;

/**
 * Đọc cấu hình các phương thức thanh toán của lượt đặt sân và thông số kết nối VNPay theo từng môi trường.
 */
@Configuration
@ConfigurationProperties(prefix = "booking.payment")
@Getter
@Setter
public class BookingPaymentConfig {
    private Set<PaymentMethod> enabledMethods = EnumSet.of(PaymentMethod.VNPAY);
    private String frontendResultUrl = "";
    private Vnpay vnpay = new Vnpay();
    /**
     * Khoảng thời gian một giao dịch PENDING giữ chỗ sau hạn thanh toán ban đầu.
     * Callback đã xác minh từ cổng thanh toán trong khoảng này vẫn chốt được lượt đặt sân,
     * để khách đang thanh toán vẫn có chỗ khi bị thu tiền. Khoảng thời gian phải lớn hơn 0.
     */
    private Duration inFlightGrace = Duration.ofMinutes(5);

    /**
     * Nhóm tham số của VNPay được nạp từ môi trường, gồm terminal, đường dẫn thanh toán và URL quay về.
     */
    @Getter
    @Setter
    public static class Vnpay {
        private String paymentUrl = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
        private String tmnCode = "";
        private String hashSecret = "";
        private String returnUrl = "";
    }

}
