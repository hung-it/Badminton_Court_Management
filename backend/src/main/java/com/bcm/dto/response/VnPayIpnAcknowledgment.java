package com.bcm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Mã và thông báo xác nhận mà backend gửi lại cho VNPay sau khi nhận IPN.
 */
public record VnPayIpnAcknowledgment(@JsonProperty("RspCode") String code,
                                   @JsonProperty("Message") String message) {
    /**
     * Tạo cặp mã và thông báo xác nhận theo hợp đồng IPN của VNPay.
     */
    public static VnPayIpnAcknowledgment of(String code) {
        return new VnPayIpnAcknowledgment(code, switch (code) {
            case "00" -> "Confirm Success";
            case "01" -> "Order not found";
            case "02" -> "Order already confirmed";
            case "04" -> "invalid amount";
            case "97" -> "Invalid signature";
            default -> "Unknow error";
        });
    }
}
