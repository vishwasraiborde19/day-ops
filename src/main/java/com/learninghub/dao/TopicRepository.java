package com.learninghub.dao;

import com.learninghub.model.Topic;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TopicRepository extends JpaRepository<Topic, UUID> {
    List<Topic> findByUserIdOrderByPositionAsc(UUID userId);
    Optional<Topic> findByIdAndUserId(UUID id, UUID userId);
}
