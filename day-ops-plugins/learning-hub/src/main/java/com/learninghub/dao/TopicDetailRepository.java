package com.learninghub.dao;

import com.learninghub.model.TopicDetail;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface TopicDetailRepository extends JpaRepository<TopicDetail, UUID> {
}
