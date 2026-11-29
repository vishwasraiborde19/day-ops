package com.learninghub.service;

import com.learninghub.dao.TopicDetailRepository;
import com.learninghub.dao.TopicRepository;
import com.learninghub.model.Topic;
import com.learninghub.model.TopicDetail;
import com.learninghub.model.dto.DetailRequest;
import com.learninghub.model.dto.DetailView;
import com.learninghub.model.dto.TopicNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

/**
 * A learner's topic tree. Two levels only, as in the wireframe: topics and their sub-topics.
 * Every operation is scoped to the calling user; another user's topic looks like it does not exist.
 */
@Service
@Transactional
public class TopicService {

    private final TopicRepository topics;
    private final TopicDetailRepository details;
    private final Clock clock;

    public TopicService(TopicRepository topics, TopicDetailRepository details, Clock clock) {
        this.topics = topics;
        this.details = details;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<TopicNode> tree(UUID userId) {
        Map<UUID, List<Topic>> byParent = new HashMap<>();
        for (Topic t : topics.findByUserIdOrderByPositionAsc(userId)) {
            byParent.computeIfAbsent(t.getParentId(), k -> new ArrayList<>()).add(t);
        }
        return nodes(byParent, null);
    }

    /** A new topic goes to the end of its level. */
    public TopicNode add(UUID userId, UUID parentId, String title) {
        if (parentId != null && owned(userId, parentId).getParentId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sub-topics cannot have their own sub-topics");
        }
        int position = siblings(topics.findByUserIdOrderByPositionAsc(userId), parentId).stream()
                .mapToInt(Topic::getPosition).max().orElse(-1) + 1;
        return TopicNode.of(topics.save(new Topic(userId, parentId, title.trim(), position)), List.of());
    }

    /** Deleting a topic deletes its sub-topics, and the topics after it move up to close the gap. */
    public void delete(UUID userId, UUID id) {
        Topic topic = owned(userId, id);
        List<Topic> all = topics.findByUserIdOrderByPositionAsc(userId);
        List<Topic> doomed = new ArrayList<>(siblings(all, id));
        doomed.add(topic);
        details.deleteAllById(doomed.stream().map(Topic::getId).toList());
        topics.deleteAll(doomed);
        renumber(siblings(all, topic.getParentId()).stream().filter(t -> !t.getId().equals(id)).toList());
    }

    /**
     * Puts the topics of one level in the given order. The list must name exactly the topics at that level,
     * each once; anything else is rejected so a stale screen can never lose or duplicate a topic.
     */
    public List<TopicNode> reorder(UUID userId, UUID parentId, List<UUID> ids) {
        if (parentId != null) {
            owned(userId, parentId);
        }
        Map<UUID, Topic> level = new HashMap<>();
        siblings(topics.findByUserIdOrderByPositionAsc(userId), parentId).forEach(t -> level.put(t.getId(), t));
        if (ids.size() != level.size() || !level.keySet().equals(new HashSet<>(ids))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The list must contain exactly the topics at this level, each once. Reload and try again.");
        }
        renumber(ids.stream().map(level::get).toList());
        return tree(userId);
    }

    public TopicNode complete(UUID userId, UUID id) {
        Topic topic = owned(userId, id);
        if (topic.getStatus() == Topic.Status.TODO) {
            topic.complete(LocalDate.now(clock));
        }
        return TopicNode.of(topic, List.of());
    }

    /** The learner's own confidence in a topic. Null clears it. Independent of whether the topic is completed. */
    public TopicNode rate(UUID userId, UUID id, Topic.Confidence confidence) {
        Topic topic = owned(userId, id);
        topic.rate(confidence);
        return TopicNode.of(topic, List.of());
    }

    @Transactional(readOnly = true)
    public DetailView detail(UUID userId, UUID id) {
        owned(userId, id);
        return details.findById(id).map(DetailView::of).orElse(DetailView.EMPTY);
    }

    public DetailView saveDetail(UUID userId, UUID id, DetailRequest in) {
        owned(userId, id);
        String url = in.url() == null || in.url().isBlank() ? null : in.url();
        TopicDetail d = details.findById(id).orElseGet(() -> new TopicDetail(id));
        d.replace(in.refType(), in.resourceTitle(), url, in.note(), in.remindOn());
        return DetailView.of(details.save(d));
    }

    private static List<Topic> siblings(List<Topic> all, UUID parentId) {
        return all.stream().filter(t -> Objects.equals(t.getParentId(), parentId)).toList();
    }

    private static void renumber(List<Topic> inOrder) {
        for (int i = 0; i < inOrder.size(); i++) {
            inOrder.get(i).moveTo(i);
        }
    }

    private Topic owned(UUID userId, UUID id) {
        return topics.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Topic not found"));
    }

    private static List<TopicNode> nodes(Map<UUID, List<Topic>> byParent, UUID parent) {
        return byParent.getOrDefault(parent, List.of()).stream()
                .map(t -> TopicNode.of(t, nodes(byParent, t.getId())))
                .toList();
    }
}
