package com.demo.paymentservice;

import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final List<Payment> payments = new CopyOnWriteArrayList<>();

    @GetMapping("/whoami")
    public Map<String, String> whoami() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("service", "payment-service");
        info.put("pod", hostname());
        return info;
    }

    /**
     * Fake payment authorisation. Anything up to 5000 is approved, above that
     * is declined - just enough logic to make the order flow interesting.
     */
    @PostMapping
    public Payment pay(@RequestBody PaymentRequest request) {
        String status = request.amount().compareTo(new BigDecimal("5000")) <= 0
                ? "APPROVED"
                : "DECLINED";

        Payment payment = new Payment(
                "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                request.orderId(),
                request.amount(),
                status,
                hostname());

        payments.add(payment);
        return payment;
    }

    @GetMapping
    public Map<String, Object> findAll() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("servedByPod", hostname());
        body.put("count", payments.size());
        body.put("payments", payments);
        return body;
    }

    private String hostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
