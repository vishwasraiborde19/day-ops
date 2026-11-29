package com.learninghub.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Date;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.ActiveProfiles("test")
class TopicApiTest {
    @Autowired MockMvc mvc;
    @Value("${learninghub.jwt.secret}") String secret;

    private String bearer(UUID user) {
        String token = Jwts.builder().subject(user.toString())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        return "Bearer " + token;
    }

    private String add(UUID user, String parentId, String title) throws Exception {
        String body = "{\"title\":\"" + title + "\"" + (parentId == null ? "" : ",\"parentId\":\"" + parentId + "\"") + "}";
        String json = mvc.perform(post("/api/learning/topics").header("Authorization", bearer(user))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(json, "$.id");
    }

    @Test
    void requestsWithoutAValidTokenAreRejected() throws Exception {
        mvc.perform(get("/api/learning/topics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/learning/topics").header("Authorization", "Bearer nonsense"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void topicsAndSubTopicsFormATree() throws Exception {
        UUID me = UUID.randomUUID();
        String java = add(me, null, "Java");
        add(me, java, "Streams");
        add(me, java, "Records");
        add(me, null, "Kafka");

        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Java"))
                .andExpect(jsonPath("$[0].children[*].title", contains("Streams", "Records")))
                .andExpect(jsonPath("$[1].title").value("Kafka"))
                .andExpect(jsonPath("$[1].children", hasSize(0)));
    }

    @Test
    void subTopicsCannotNestFurther() throws Exception {
        UUID me = UUID.randomUUID();
        String root = add(me, null, "Spring");
        String child = add(me, root, "Boot");
        mvc.perform(post("/api/learning/topics").header("Authorization", bearer(me))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Too deep\",\"parentId\":\"" + child + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deletingATopicDeletesItsSubTopics() throws Exception {
        UUID me = UUID.randomUUID();
        String root = add(me, null, "Docker");
        add(me, root, "Images");
        mvc.perform(delete("/api/learning/topics/" + root).header("Authorization", bearer(me)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void completingATopicRecordsTodaysDateAndIsRepeatable() throws Exception {
        UUID me = UUID.randomUUID();
        String id = add(me, null, "SQL");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/learning/topics/" + id + "/complete").header("Authorization", bearer(me)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DONE"))
                    .andExpect(jsonPath("$.completedOn").value(LocalDate.now().toString()));
        }
    }

    @Test
    void oneLearnerCannotSeeOrChangeAnothersTopics() throws Exception {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        String id = add(alice, null, "Private");
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(bob)))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(delete("/api/learning/topics/" + id).header("Authorization", bearer(bob)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/learning/topics/" + id + "/complete").header("Authorization", bearer(bob)))
                .andExpect(status().isNotFound());
    }

    @Test
    void resourceNoteAndReminderAreSavedPerTopicAndRemovedWithIt() throws Exception {
        UUID me = UUID.randomUUID();
        String id = add(me, null, "Kafka");
        mvc.perform(get("/api/learning/topics/" + id + "/detail").header("Authorization", bearer(me)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.note").doesNotExist());
        mvc.perform(put("/api/learning/topics/" + id + "/detail").header("Authorization", bearer(me))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refType\":\"VIDEO\",\"resourceTitle\":\"Intro\",\"url\":\"https://example.com/v\","
                                + "\"note\":\"partitions\",\"remindOn\":\"2030-01-02\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/learning/topics/" + id + "/detail").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$.refType").value("VIDEO"))
                .andExpect(jsonPath("$.note").value("partitions"))
                .andExpect(jsonPath("$.remindOn").value("2030-01-02"));
        mvc.perform(delete("/api/learning/topics/" + id).header("Authorization", bearer(me)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/learning/topics/" + id + "/detail").header("Authorization", bearer(me)))
                .andExpect(status().isNotFound());
    }

    @Test
    void detailRejectsNonWebLinksAndOtherUsers() throws Exception {
        UUID me = UUID.randomUUID();
        String id = add(me, null, "Security");
        mvc.perform(put("/api/learning/topics/" + id + "/detail").header("Authorization", bearer(me))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/learning/topics/" + id + "/detail").header("Authorization", bearer(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"x\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void aTokenFromLoginOpensTheLearningApi() throws Exception {
        mvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"flow.user\",\"password\":\"password123\",\"email\":\"f@x.io\"}"));
        String json = mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"flow.user\",\"password\":\"password123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(json, "$.token");
        mvc.perform(post("/api/learning/topics").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"First\"}"))
                .andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions reorder(UUID user, String parentId, String... ids) throws Exception {
        String list = java.util.Arrays.stream(ids).map(i -> "\"" + i + "\"").collect(java.util.stream.Collectors.joining(","));
        String body = "{" + (parentId == null ? "" : "\"parentId\":\"" + parentId + "\",") + "\"ids\":[" + list + "]}";
        return mvc.perform(put("/api/learning/topics/order").header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void topicsAreNumberedInTheOrderTheyWereAdded() throws Exception {
        UUID me = UUID.randomUUID();
        add(me, null, "First");
        add(me, null, "Second");
        add(me, null, "Third");
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[*].title", contains("First", "Second", "Third")))
                .andExpect(jsonPath("$[*].position", contains(0, 1, 2)));
    }

    @Test
    void topicsCanBeReorderedAndTheNewOrderIsKept() throws Exception {
        UUID me = UUID.randomUUID();
        String a = add(me, null, "A");
        String b = add(me, null, "B");
        String c = add(me, null, "C");
        reorder(me, null, c, a, b)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("C", "A", "B")))
                .andExpect(jsonPath("$[*].position", contains(0, 1, 2)));
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[*].title", contains("C", "A", "B")));
    }

    @Test
    void subTopicsAreReorderedWithinTheirOwnTopicOnly() throws Exception {
        UUID me = UUID.randomUUID();
        String java = add(me, null, "Java");
        String kafka = add(me, null, "Kafka");
        String streams = add(me, java, "Streams");
        String records = add(me, java, "Records");
        add(me, kafka, "Topics");
        reorder(me, java, records, streams)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Java"))
                .andExpect(jsonPath("$[0].children[*].title", contains("Records", "Streams")))
                .andExpect(jsonPath("$[1].children[*].title", contains("Topics")));
    }

    @Test
    void aStaleOrIncompleteListIsRejectedAndChangesNothing() throws Exception {
        UUID me = UUID.randomUUID();
        String a = add(me, null, "A");
        String b = add(me, null, "B");
        reorder(me, null, a).andExpect(status().isBadRequest());                       // missing one
        reorder(me, null, a, a).andExpect(status().isBadRequest());                    // duplicate
        reorder(me, null, a, b, UUID.randomUUID().toString()).andExpect(status().isBadRequest()); // unknown
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[*].title", contains("A", "B")));
    }

    @Test
    void youCannotReorderAnotherLearnersTopics() throws Exception {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        String a1 = add(alice, null, "A1");
        String a2 = add(alice, null, "A2");
        reorder(bob, null, a2, a1).andExpect(status().isBadRequest());
        reorder(bob, a1, a2).andExpect(status().isNotFound());
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(alice)))
                .andExpect(jsonPath("$[*].title", contains("A1", "A2")));
    }

    @Test
    void deletingATopicClosesTheGapAndNewTopicsGoToTheEnd() throws Exception {
        UUID me = UUID.randomUUID();
        add(me, null, "One");
        String two = add(me, null, "Two");
        add(me, null, "Three");
        mvc.perform(delete("/api/learning/topics/" + two).header("Authorization", bearer(me))).andExpect(status().isNoContent());
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[*].title", contains("One", "Three")))
                .andExpect(jsonPath("$[*].position", contains(0, 1)));
        add(me, null, "Four");
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[*].title", contains("One", "Three", "Four")))
                .andExpect(jsonPath("$[*].position", contains(0, 1, 2)));
    }

    private org.springframework.test.web.servlet.ResultActions rate(UUID user, String id, String body) throws Exception {
        return mvc.perform(put("/api/learning/topics/" + id + "/confidence").header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void topicsStartUnratedAndTheLearnerCanRateThemRedAmberGreen() throws Exception {
        UUID me = UUID.randomUUID();
        String id = add(me, null, "Kafka");
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[0].confidence").doesNotExist());
        for (String level : new String[]{"RED", "AMBER", "GREEN"}) {
            rate(me, id, "{\"confidence\":\"" + level + "\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.confidence").value(level));
            mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                    .andExpect(jsonPath("$[0].confidence").value(level));
        }
    }

    @Test
    void aRatingCanBeClearedAndIsIndependentOfCompletion() throws Exception {
        UUID me = UUID.randomUUID();
        String id = add(me, null, "SQL");
        rate(me, id, "{\"confidence\":\"RED\"}").andExpect(status().isOk());
        mvc.perform(post("/api/learning/topics/" + id + "/complete").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.confidence").value("RED")); // done, but still needs revising
        rate(me, id, "{\"confidence\":null}").andExpect(status().isOk()).andExpect(jsonPath("$.confidence").doesNotExist());
        rate(me, id, "{}").andExpect(status().isOk());
    }

    @Test
    void anUnknownRatingIsRejectedAndSubTopicsCanBeRatedToo() throws Exception {
        UUID me = UUID.randomUUID();
        String parent = add(me, null, "Java");
        String sub = add(me, parent, "Streams");
        rate(me, sub, "{\"confidence\":\"PURPLE\"}").andExpect(status().isBadRequest());
        rate(me, sub, "{\"confidence\":\"RED\"}").andExpect(status().isOk());
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[0].confidence").doesNotExist())
                .andExpect(jsonPath("$[0].children[0].confidence").value("RED"));
    }

    @Test
    void youCannotRateAnotherLearnersTopic() throws Exception {
        UUID alice = UUID.randomUUID();
        String id = add(alice, null, "Private");
        rate(UUID.randomUUID(), id, "{\"confidence\":\"GREEN\"}").andExpect(status().isNotFound());
        mvc.perform(get("/api/learning/topics").header("Authorization", bearer(alice)))
                .andExpect(jsonPath("$[0].confidence").doesNotExist());
    }

    @Test
    void blankTitlesAreRejected() throws Exception {
        mvc.perform(post("/api/learning/topics").header("Authorization", bearer(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }
}
