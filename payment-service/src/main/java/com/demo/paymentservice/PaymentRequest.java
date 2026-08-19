package com.demo.paymentservice;

import java.math.BigDecimal;

public record PaymentRequest(Long orderId, BigDecimal amount) {
}
