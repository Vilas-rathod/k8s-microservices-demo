package com.demo.orderservice;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Order service - the one place where services talk to each other.
 *
 * Creating an order does three hops:
 *   1. ask user-service whether the user exists
 *   2. ask payment-service to authorise the amount
 *   3. store the result
 *
 * Both calls go through Kubernetes Services, not Pod IPs.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final RestClient userClient;
    private final RestClient paymentClient;

    private final List<Order> orders = new CopyOnWriteArrayList<>();
    private final AtomicLong sequence = new AtomicLong(0);

    public OrderController(@Qualifier("userClient") RestClient userClient,
                           @Qualifier("paymentClient") RestClient paymentClient) {
        this.userClient = userClient;
        this.paymentClient = paymentClient;
    }

    @GetMapping("/whoami")
    public Map<String, String> whoami() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("service", "order-service");
        info.put("pod", hostname());
        return info;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody OrderRequest request) {
        UserDto user;
        try {
            user = userClient.get()
                    .uri("/api/users/{id}", request.userId())
                    .retrieve()
                    // a 404 means "no such user", which is a normal answer here,
                    // not a transport failure - swallow it so body() returns null
                    .onStatus(status -> status.value() == 404, (req, res) -> { })
                    .body(UserDto.class);
        } catch (RestClientException e) {
            return error(HttpStatus.BAD_GATEWAY,
                    "Could not reach user-service. Is its Deployment running? " + e.getMessage());
        }

        if (user == null) {
            return error(HttpStatus.NOT_FOUND, "User " + request.userId() + " does not exist");
        }

        PaymentDto payment;
        try {
            payment = paymentClient.post()
                    .uri("/api/payments")
                    .body(Map.of("orderId", sequence.get() + 1, "amount", request.amount()))
                    .retrieve()
                    .body(PaymentDto.class);
        } catch (RestClientException e) {
            return error(HttpStatus.BAD_GATEWAY,
                    "Could not reach payment-service. Is its Deployment running? " + e.getMessage());
        }

        String status = payment != null && "APPROVED".equals(payment.status())
                ? "CONFIRMED"
                : "PAYMENT_FAILED";

        Order order = new Order(
                sequence.incrementAndGet(),
                user.id(),
                user.name(),
                request.product(),
                request.amount(),
                status,
                payment != null ? payment.paymentId() : null,
                hostname());

        orders.add(order);
        return ResponseEntity.ok(order);
    }

    @GetMapping
    public Map<String, Object> findAll() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("servedByPod", hostname());
        body.put("count", orders.size());
        body.put("orders", orders);
        return body;
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> findById(@PathVariable Long id) {
        return orders.stream()
                .filter(o -> o.id().equals(id))
                .findFirst()
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> error(HttpStatus.NOT_FOUND, "Order " + id + " not found"));
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", message);
        body.put("servedByPod", hostname());
        return ResponseEntity.status(status).body(body);
    }

    private String hostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
