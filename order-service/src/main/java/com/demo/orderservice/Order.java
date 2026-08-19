package com.demo.orderservice;

import java.math.BigDecimal;

public record Order(Long id,
                    Long userId,
                    String userName,
                    String product,
                    BigDecimal amount,
                    String status,
                    String paymentId,
                    String servedByPod) {
}
