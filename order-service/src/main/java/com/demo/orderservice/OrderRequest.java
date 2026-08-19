package com.demo.orderservice;

import java.math.BigDecimal;

public record OrderRequest(Long userId, String product, BigDecimal amount) {
}
