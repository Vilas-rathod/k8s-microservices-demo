package com.demo.userservice;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserStore store;

    public UserController(UserStore store) {
        this.store = store;
    }

    /**
     * Returns the Pod name that handled this request.
     *
     * Kubernetes sets a Pod's hostname to the Pod name, so this is the single
     * most useful endpoint in the whole project: hit it repeatedly after
     * scaling up and you will see the Service load balancing between Pods.
     */
    @GetMapping("/whoami")
    public Map<String, String> whoami() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("service", "user-service");
        info.put("pod", hostname());
        return info;
    }

    @GetMapping
    public Map<String, Object> findAll() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("servedByPod", hostname());
        body.put("count", store.findAll().size());
        body.put("users", store.findAll());
        return body;
    }

    @GetMapping("/{id}")
    public ResponseEntity<User> findById(@PathVariable Long id) {
        return store.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<User> create(@RequestBody User user) {
        return ResponseEntity.ok(store.save(user));
    }

    private String hostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
