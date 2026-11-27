package com.dayops.persistence;

import com.dayops.model.Circle;
import com.dayops.social.CircleRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
class InMemoryCircleRepository implements CircleRepository {

    private final Map<String, Circle> byId = new ConcurrentHashMap<>();

    @Override
    public Circle save(Circle circle) {
        byId.put(circle.id(), circle.copy());
        return circle.copy();
    }

    @Override
    public Optional<Circle> findById(String id) {
        return Optional.ofNullable(byId.get(id)).map(Circle::copy);
    }

    @Override
    public List<Circle> findByMember(String userId) {
        return byId.values().stream().filter(c -> c.has(userId)).map(Circle::copy).toList();
    }
}
