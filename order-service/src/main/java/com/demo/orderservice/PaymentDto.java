package com.demo.orderservice;

import java.math.BigDecimal;

/** Shape of the response we expect back from payment-service. */
public record PaymentDto(String paymentId,
                         Long orderId,
                         BigDecimal amount,
                         String status,
                         String servedByPod) {
}
