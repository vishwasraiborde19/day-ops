package com.dayops;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Drives the real application (security, wiring, in-memory storage) through its REST API. */
@SpringBootTest
@AutoConfigureMockMvc
class EndToEndTest {

    private static final String API = "/api/v1";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;

    // ------------------------------------------------------------------ helpers

    private String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().substring(0, 8);
    }

    private JsonNode call(MockHttpServletRequestBuilder request, String token, Object body, int expectedStatus)
            throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        MvcResult result = mvc.perform(request).andExpect(status().is(expectedStatus)).andReturn();
        String content = result.getResponse().getContentAsString();
        return content.isBlank() ? json.createObjectNode() : json.readTree(content);
    }

    private String register(String username) throws Exception {
        return call(post(API + "/auth/register"), null,
                java.util.Map.of("username", username, "password", "password123", "displayName", username), 201)
                .get("token").asString("");
    }

    private String createCategory(String token, String name) throws Exception {
        return call(post(API + "/categories"), token, java.util.Map.of("name", name), 201).get("id").asString("");
    }

    private JsonNode createTask(String token, String categoryId, String title, LocalDate start, LocalDate target)
            throws Exception {
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("categoryId", categoryId);
        body.put("title", title);
        if (start != null) {
            body.put("startDate", start.toString());
        }
        if (target != null) {
            body.put("targetDate", target.toString());
        }
        return call(post(API + "/tasks"), token, body, 201);
    }

    private JsonNode addSteps(String token, String taskId, String... titles) throws Exception {
        var steps = java.util.Arrays.stream(titles).map(t -> java.util.Map.of("title", t)).toList();
        return call(post(API + "/tasks/" + taskId + "/steps"), token, java.util.Map.of("steps", steps), 201);
    }

    // ------------------------------------------------------------------ tests

    @Test
    void protectedEndpointsNeedLogin() throws Exception {
        mvc.perform(get(API + "/tasks")).andExpect(status().isUnauthorized());
        mvc.perform(get(API + "/timeline")).andExpect(status().isUnauthorized());
    }

    @Test
    void featureTogglesArePublic() throws Exception {
        JsonNode features = call(get(API + "/features"), null, null, 200);
        assertThat(features.get("social").asBoolean(false)).isTrue();
        assertThat(features.get("timeline").asBoolean(false)).isTrue();
    }

    @Test
    void loginFailsWithoutRevealingWhichPartWasWrong() throws Exception {
        String user = unique("login");
        register(user);

        JsonNode wrongPassword = call(post(API + "/auth/login"), null,
                java.util.Map.of("username", user, "password", "wrong-password"), 401);
        JsonNode unknownUser = call(post(API + "/auth/login"), null,
                java.util.Map.of("username", unique("nobody"), "password", "wrong-password"), 401);

        assertThat(wrongPassword.get("detail")).isEqualTo(unknownUser.get("detail"));
        call(post(API + "/auth/login"), null, java.util.Map.of("username", user, "password", "password123"), 200);
    }

    @Test
    void duplicateUsernamesAreRejected() throws Exception {
        String user = unique("dup");
        register(user);
        call(post(API + "/auth/register"), null,
                java.util.Map.of("username", user, "password", "password123", "displayName", "x"), 409);
    }

    @Test
    void invalidInputGetsAFriendlyBadRequest() throws Exception {
        String token = register(unique("val"));
        call(post(API + "/categories"), token, java.util.Map.of("name", " "), 400);
        call(post(API + "/auth/register"), null,
                java.util.Map.of("username", "ab", "password", "password123", "displayName", "x"), 400);
    }

    @Test
    void learnPythonFromGoalToDoneEarnsXp() throws Exception {
        String token = register(unique("learner"));
        String learning = createCategory(token, "learning");
        JsonNode task = createTask(token, learning, "Python", null, null);
        String taskId = task.get("id").asString("");
        assertThat(task.get("status").asString("")).isEqualTo("NOT_STARTED");

        // AI drafts are suggestions only: nothing is saved yet.
        JsonNode drafts = call(post(API + "/tasks/" + taskId + "/step-drafts"), token, null, 200);
        assertThat(drafts.get("source").asString("")).isEqualTo("AI");
        assertThat(drafts.get("drafts").size()).isGreaterThanOrEqualTo(4);
        assertThat(call(get(API + "/tasks/" + taskId), token, null, 200).get("steps")).isEmpty();

        // The user keeps the first two (editing one) and that is all that gets saved.
        JsonNode accepted = call(post(API + "/tasks/" + taskId + "/step-drafts/accept"), token,
                java.util.Map.of("steps", java.util.List.of(
                        java.util.Map.of("title", "Set up tools (my edit)", "estimateMinutes", 30),
                        java.util.Map.of("title", "Learn the basics", "estimateMinutes", 60))), 201);
        assertThat(accepted.get("steps")).hasSize(2);

        // Today suggests the next step.
        JsonNode today = call(get(API + "/today"), token, null, 200);
        assertThat(today).hasSize(1);
        assertThat(today.get(0).get("taskId").asString("")).isEqualTo(taskId);

        String s1 = accepted.get("steps").get(0).get("id").asString("");
        String s2 = accepted.get("steps").get(1).get("id").asString("");
        JsonNode half = call(post(API + "/tasks/" + taskId + "/steps/" + s1 + "/complete"), token, null, 200);
        assertThat(half.get("progress").asDouble(0.0)).isEqualTo(0.5);
        assertThat(half.get("status").asString("")).isEqualTo("IN_PROGRESS");

        // Retrying the same call is safe.
        call(post(API + "/tasks/" + taskId + "/steps/" + s1 + "/complete"), token, null, 200);

        JsonNode done = call(post(API + "/tasks/" + taskId + "/steps/" + s2 + "/complete"), token, null, 200);
        assertThat(done.get("status").asString("")).isEqualTo("DONE");
    }

    @Test
    void aRetriedCreateWithTheSameKeyDoesNotCreateADuplicate() throws Exception {
        String token = register(unique("retry"));
        String other = register(unique("retryb"));
        java.util.Map<String, String> body = java.util.Map.of("name", "health");

        JsonNode first = call(post(API + "/categories").header("Idempotency-Key", "key-1"), token, body, 201);
        MvcResult replay = mvc.perform(post(API + "/categories").header("Idempotency-Key", "key-1")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated()).andReturn();

        assertThat(replay.getResponse().getHeader("Idempotent-Replay")).isEqualTo("true");
        assertThat(json.readTree(replay.getResponse().getContentAsString()).get("id").asString(""))
                .isEqualTo(first.get("id").asString(""));
        assertThat(call(get(API + "/categories"), token, null, 200)).hasSize(1);

        // Another user using the same key is unaffected, and a new key is a new request (here: a real conflict).
        call(post(API + "/categories").header("Idempotency-Key", "key-1"), other, body, 201);
        call(post(API + "/categories").header("Idempotency-Key", "key-2"), token, body, 409);
    }

    @Test
    void invitationsNeedAnAnswerBeforeAnyoneJoins() throws Exception {
        String owner = register(unique("host"));
        String guest = register(unique("guest"));
        String stranger = register(unique("stranger"));
        String guestName = call(get(API + "/me"), guest, null, 200).get("username").asString("");
        String circleId = call(post(API + "/circles"), owner, java.util.Map.of("name", "Crew"), 201).get("id").asString("");

        // Not a member until the invitation is accepted.
        JsonNode invitation = call(post(API + "/circles/" + circleId + "/invitations"), owner,
                java.util.Map.of("username", guestName, "role", "FRIEND"), 201);
        assertThat(call(get(API + "/circles"), guest, null, 200)).isEmpty();
        assertThat(call(get(API + "/invitations"), guest, null, 200)).hasSize(1);
        call(post(API + "/invitations/" + invitation.get("id").asString("") + "/accept"), stranger, null, 404);
        call(post(API + "/invitations/" + invitation.get("id").asString("") + "/accept"), guest, null, 200);

        assertThat(call(get(API + "/circles"), guest, null, 200)).hasSize(1);
    }

    @Test
    void peopleCannotTouchEachOthersGoals() throws Exception {
        String owner = register(unique("owner"));
        String intruder = register(unique("intruder"));
        String taskId = createTask(owner, createCategory(owner, "private-stuff"), "Mine", null, null)
                .get("id").asString("");

        call(get(API + "/tasks/" + taskId), intruder, null, 404);
        call(post(API + "/tasks/" + taskId + "/complete"), intruder, null, 404);
        call(delete(API + "/tasks/" + taskId), intruder, null, 404);
        call(put(API + "/tasks/" + taskId + "/privacy"), intruder, java.util.Map.of("mode", "SHARED_ALL"), 404);
        call(get(API + "/tasks"), intruder, null, 200).forEach(t -> assertThat(t.get("id").asString("")).isNotEqualTo(taskId));
    }

    @Test
    void aCategoryWithTasksCannotBeDeletedWithoutConfirmation() throws Exception {
        String token = register(unique("cat"));
        String category = createCategory(token, "health");
        createTask(token, category, "Run", null, null);

        call(delete(API + "/categories/" + category), token, null, 409);
        mvc.perform(delete(API + "/categories/" + category + "?deleteTasks=true")
                .header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());
        assertThat(call(get(API + "/tasks"), token, null, 200)).isEmpty();
    }

    @Test
    void familyTimelineShowsStatusAndRespectsPrivacy() throws Exception {
        String parent = register(unique("mum"));
        String friend = register(unique("pal"));
        String friendName = json.readTree(mvc.perform(get(API + "/me").header("Authorization", "Bearer " + friend))
                .andReturn().getResponse().getContentAsString()).get("username").asString("");

        // The parent creates a child profile (auto-joins a Family circle) and adds the friend.
        String childName = unique("kid");
        JsonNode child = call(post(API + "/children"), parent,
                java.util.Map.of("displayName", "Kiddo", "username", childName, "pin", "1234"), 201);
        JsonNode circles = call(get(API + "/circles"), parent, null, 200);
        assertThat(circles).hasSize(1);
        String circleId = circles.get(0).get("id").asString("");
        JsonNode invitation = call(post(API + "/circles/" + circleId + "/invitations"), parent,
                java.util.Map.of("username", friendName, "role", "FRIEND"), 201);
        call(post(API + "/invitations/" + invitation.get("id").asString("") + "/accept"), friend, null, 200);

        // The child signs in with the PIN and starts a goal that is behind schedule.
        String childToken = call(post(API + "/auth/login"), null,
                java.util.Map.of("username", childName, "password", "1234"), 200).get("token").asString("");
        LocalDate today = LocalDate.now();
        JsonNode kidGoal = createTask(childToken, createCategory(childToken, "school"), "Read 5 books",
                today.minusDays(20), today.plusDays(10));
        addSteps(childToken, kidGoal.get("id").asString(""), "Book 1", "Book 2", "Book 3", "Book 4", "Book 5");

        // The friend has a private goal and a shared goal.
        String friendCategory = createCategory(friend, "money");
        JsonNode secret = createTask(friend, friendCategory, "Surprise gift", null, null);
        call(put(API + "/tasks/" + secret.get("id").asString("") + "/privacy"), friend,
                java.util.Map.of("mode", "PRIVATE", "appearance", "STATUS_ONLY"), 200);
        createTask(friend, friendCategory, "Learn guitar", null, null);

        JsonNode timeline = call(get(API + "/timeline"), parent, null, 200);
        assertThat(timeline.get("lanes")).hasSize(3);

        JsonNode kidLane = lane(timeline, "Kiddo");
        JsonNode kidGoalOnTimeline = kidLane.get("goals").get(0);
        assertThat(kidGoalOnTimeline.get("title").asString("")).isEqualTo("Read 5 books");
        assertThat(kidGoalOnTimeline.get("status").asString("")).isEqualTo("BEHIND");
        assertThat(kidGoalOnTimeline.get("statusLabel").asString("")).isEqualTo("Needs a boost");
        assertThat(kidGoalOnTimeline.get("steps")).hasSize(5);

        // The friend's private goal is visible only as status, with no title or steps.
        JsonNode friendLane = lane(timeline, friendName);
        assertThat(friendLane.get("goals")).hasSize(2);
        JsonNode masked = null;
        for (JsonNode goal : friendLane.get("goals")) {
            if ("STATUS_ONLY".equals(goal.get("visibility").asString(""))) {
                masked = goal;
            }
        }
        assertThat(masked).isNotNull();
        assertThat(masked.get("title").asString("")).isEqualTo("Private goal");
        assertThat(masked.get("steps")).isEmpty();
        assertThat(timeline.toString()).doesNotContain("Surprise gift");

        // The friend can see the parent but must not see the child's goal as FULL unless shared (default is shared).
        JsonNode friendView = call(get(API + "/timeline"), friend, null, 200);
        assertThat(friendView.get("lanes")).hasSize(3);
        assertThat(child.get("type").asString("")).isEqualTo("CHILD");
    }

    @Test
    void aChildCannotCreateChildrenOrCircles() throws Exception {
        String parent = register(unique("p"));
        String childName = unique("c");
        call(post(API + "/children"), parent,
                java.util.Map.of("displayName", "Kid", "username", childName, "pin", "4321"), 201);
        String childToken = call(post(API + "/auth/login"), null,
                java.util.Map.of("username", childName, "password", "4321"), 200).get("token").asString("");

        call(post(API + "/circles"), childToken, java.util.Map.of("name", "Mine"), 403);
        call(post(API + "/children"), childToken,
                java.util.Map.of("displayName", "X", "username", unique("x"), "pin", "1111"), 403);
    }

    private JsonNode lane(JsonNode timeline, String displayNameOrUsername) {
        for (JsonNode lane : timeline.get("lanes")) {
            if (lane.get("displayName").asString("").equals(displayNameOrUsername)) {
                return lane;
            }
        }
        throw new AssertionError("No lane for " + displayNameOrUsername + " in " + timeline);
    }
}
