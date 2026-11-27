package com.dayops.persistence;

import com.dayops.model.Task;
import com.dayops.planning.TaskRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
class InMemoryTaskRepository implements TaskRepository {

    private final Map<String, Task> byId = new ConcurrentHashMap<>();

    @Override
    public Task save(Task task) {
        byId.put(task.id(), task.copy());
        return task.copy();
    }

    @Override
    public Optional<Task> findById(String id) {
        return Optional.ofNullable(byId.get(id)).map(Task::copy);
    }

    @Override
    public List<Task> findByOwner(String ownerId) {
        return byId.values().stream().filter(t -> t.ownerId().equals(ownerId)).map(Task::copy).toList();
    }

    @Override
    public void delete(String id) {
        byId.remove(id);
    }
}
