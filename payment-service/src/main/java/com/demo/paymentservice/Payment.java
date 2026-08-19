package com.demo.paymentservice;

import java.math.BigDecimal;

public record Payment(String paymentId,
                      Long orderId,
                      BigDecimal amount,
                      String status,
                      String servedByPod) {
}
