package com.dayops.dao;

import com.dayops.model.Task;
import java.util.List;
import java.util.Optional;

/** Storage contract owned by planning; implementations must store and return copies. */
public interface TaskRepository {

    Task save(Task task);

    Optional<Task> findById(String id);

    List<Task> findByOwner(String ownerId);

    void delete(String id);
}
