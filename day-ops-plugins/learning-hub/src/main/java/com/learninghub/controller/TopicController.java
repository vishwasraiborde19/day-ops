package com.learninghub.controller;

import com.learninghub.model.dto.AddTopicRequest;
import com.learninghub.model.dto.ConfidenceRequest;
import com.learninghub.model.dto.DetailRequest;
import com.learninghub.model.dto.DetailView;
import com.learninghub.model.dto.ReorderRequest;
import com.learninghub.model.dto.TopicNode;
import com.learninghub.security.JwtAuthFilter;
import com.learninghub.service.TopicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/learning/topics")
public class TopicController {

    private final TopicService service;

    public TopicController(TopicService service) {
        this.service = service;
    }

    @GetMapping
    public List<TopicNode> tree(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId) {
        return service.tree(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TopicNode add(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId, @Valid @RequestBody AddTopicRequest request) {
        return service.add(userId, request.parentId(), request.title());
    }

    @PutMapping("/order")
    public List<TopicNode> reorder(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId,
                                   @Valid @RequestBody ReorderRequest request) {
        return service.reorder(userId, request.parentId(), request.ids());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId, @PathVariable UUID id) {
        service.delete(userId, id);
    }

    @PostMapping("/{id}/complete")
    public TopicNode complete(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId, @PathVariable UUID id) {
        return service.complete(userId, id);
    }

    @PutMapping("/{id}/confidence")
    public TopicNode rate(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId, @PathVariable UUID id,
                          @RequestBody ConfidenceRequest request) {
        return service.rate(userId, id, request.confidence());
    }

    @GetMapping("/{id}/detail")
    public DetailView detail(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId, @PathVariable UUID id) {
        return service.detail(userId, id);
    }

    @PutMapping("/{id}/detail")
    public DetailView saveDetail(@RequestAttribute(JwtAuthFilter.USER_ID) UUID userId, @PathVariable UUID id,
                                 @Valid @RequestBody DetailRequest request) {
        return service.saveDetail(userId, id, request);
    }
}
