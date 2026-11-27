package com.dayops.social;

import com.dayops.model.GoalPrivacy;
import java.util.Optional;

/** Storage contract owned by social. */
public interface GoalPrivacyRepository {

    GoalPrivacy save(GoalPrivacy privacy);

    Optional<GoalPrivacy> findByTaskId(String taskId);

    void deleteByTaskId(String taskId);
}
