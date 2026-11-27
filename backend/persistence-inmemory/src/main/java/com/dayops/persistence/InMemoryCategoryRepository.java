package com.dayops.persistence;

import com.dayops.model.Category;
import com.dayops.planning.CategoryRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
class InMemoryCategoryRepository implements CategoryRepository {

    private final Map<String, Category> byId = new ConcurrentHashMap<>();

    @Override
    public Category save(Category category) {
        byId.put(category.id(), category.copy());
        return category.copy();
    }

    @Override
    public Optional<Category> findById(String id) {
        return Optional.ofNullable(byId.get(id)).map(Category::copy);
    }

    @Override
    public List<Category> findByOwner(String ownerId) {
        return byId.values().stream().filter(c -> c.ownerId().equals(ownerId)).map(Category::copy).toList();
    }

    @Override
    public void delete(String id) {
        byId.remove(id);
    }
}
