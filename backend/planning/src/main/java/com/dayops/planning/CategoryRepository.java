package com.dayops.planning;

import com.dayops.model.Category;
import java.util.List;
import java.util.Optional;

/** Storage contract owned by planning; implementations must store and return copies. */
public interface CategoryRepository {

    Category save(Category category);

    Optional<Category> findById(String id);

    List<Category> findByOwner(String ownerId);

    void delete(String id);
}
