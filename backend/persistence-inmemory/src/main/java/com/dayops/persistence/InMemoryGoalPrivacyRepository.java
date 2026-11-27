package com.dayops.persistence;

import com.dayops.model.GoalPrivacy;
import com.dayops.social.GoalPrivacyRepository;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
class InMemoryGoalPrivacyRepository implements GoalPrivacyRepository {

    private final Map<String, GoalPrivacy> byTaskId = new ConcurrentHashMap<>();

    @Override
    public GoalPrivacy save(GoalPrivacy privacy) {
        byTaskId.put(privacy.taskId(), privacy);
        return privacy;
    }

    @Override
    public Optional<GoalPrivacy> findByTaskId(String taskId) {
        return Optional.ofNullable(byTaskId.get(taskId));
    }

    @Override
    public void deleteByTaskId(String taskId) {
        byTaskId.remove(taskId);
    }
}
