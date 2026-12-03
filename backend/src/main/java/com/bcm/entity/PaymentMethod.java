package com.bcm.entity;
public enum PaymentMethod {
    CASH,
    VNPAY,
    // Read existing protected history only; payment entry points reject this method.
    BANK_TRANSFER
}
