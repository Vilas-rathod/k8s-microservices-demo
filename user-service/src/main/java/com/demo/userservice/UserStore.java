package com.demo.userservice;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory store. No database on purpose - Phase 1 is about getting a
 * Spring Boot app into a Pod, not about persistence.
 *
 * Note the consequence: each Pod has its OWN copy of this map. If you scale
 * to 2 replicas later (Phase 4), a user created on Pod A will not be visible
 * on Pod B. That is not a bug - it is the lesson about stateless services.
 */
@Component
public class UserStore {

    private final Map<Long, User> users = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    public UserStore() {
        save(new User(null, "Vilas Rathod", "vilas@example.com"));
        save(new User(null, "Asha Patil", "asha@example.com"));
        save(new User(null, "Rohit Shinde", "rohit@example.com"));
    }

    public User save(User user) {
        long id = sequence.incrementAndGet();
        User saved = new User(id, user.name(), user.email());
        users.put(id, saved);
        return saved;
    }

    public List<User> findAll() {
        return users.values().stream()
                .sorted((a, b) -> Long.compare(a.id(), b.id()))
                .toList();
    }

    public Optional<User> findById(Long id) {
        return Optional.ofNullable(users.get(id));
    }
}
