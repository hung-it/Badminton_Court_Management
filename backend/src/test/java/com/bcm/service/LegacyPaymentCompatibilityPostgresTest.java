package com.bcm.service;
import com.bcm.entity.PaymentMethod;
import com.bcm.config.BookingPaymentConfig;
import com.bcm.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class LegacyPaymentCompatibilityPostgresTest {
 @Test void historicalBankTransfersRemainReadable(){
  assertThat(PaymentMethod.valueOf("BANK_TRANSFER")).isEqualTo(PaymentMethod.BANK_TRANSFER);
 }
 @Test void historicalMethodCannotCreateOnlineOrCounterPayments(){
  var config=new BookingPaymentConfig();
  config.setEnabledMethods(java.util.EnumSet.allOf(PaymentMethod.class));
  var gateway=new PaymentGatewayPreparation(config);
  assertThatThrownBy(()->gateway.validateMethod(PaymentMethod.BANK_TRANSFER))
   .isInstanceOf(BadRequestException.class).hasMessageContaining("only support VNPAY");
  var pos=mock(PosService.class,CALLS_REAL_METHODS);
  assertThatThrownBy(()->pos.manualMethod("BANK_TRANSFER"))
   .isInstanceOf(BadRequestException.class).hasMessageContaining("CASH or VNPAY");
  assertThat(pos.manualMethod("CASH")).isEqualTo("CASH");
  assertThat(pos.manualMethod("VNPAY")).isEqualTo("VNPAY");
 }
}
