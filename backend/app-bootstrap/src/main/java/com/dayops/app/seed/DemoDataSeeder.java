package com.dayops.app.seed;

import com.dayops.identity.IdentityService;
import com.dayops.model.User;
import com.dayops.model.Category;
import com.dayops.planning.PlanningService;
import com.dayops.model.StepInput;
import com.dayops.model.Task;
import com.dayops.model.TaskDetails;
import com.dayops.model.Circle;
import com.dayops.model.CircleRole;
import com.dayops.model.PrivateAppearance;
import com.dayops.model.ShareMode;
import com.dayops.social.SocialService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Loads a small demo family when {@code dayops.seed.enabled=true} (the "demo" profile).
 * Logins: alex / password123 (parent), sam / password123 (friend), mia / PIN 1234 (child).
 */
@Component
@ConditionalOnProperty(prefix = "dayops.seed", name = "enabled", havingValue = "true")
class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final IdentityService identity;
    private final PlanningService planning;
    private final ObjectProvider<SocialService> social;
    private final Clock clock;

    DemoDataSeeder(IdentityService identity, PlanningService planning, ObjectProvider<SocialService> social,
                   Clock clock) {
        this.identity = identity;
        this.planning = planning;
        this.social = social;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (identity.findByUsername("alex").isPresent()) {
            return;
        }
        LocalDate today = LocalDate.now(clock);

        User alex = identity.register("alex", "password123", "Alex");
        User sam = identity.register("sam", "password123", "Sam");
        User mia = identity.createChild(alex.id(), "Mia", "mia", "1234");

        SocialService socialService = social.getIfAvailable();
        if (socialService != null) {
            Circle family = socialService.circlesOf(alex.id()).get(0); // created when Mia's profile was added
            socialService.acceptInvitation(sam.id(),
                    socialService.invite(alex.id(), family.id(), "sam", CircleRole.FRIEND).id());
        }

        // Alex: on track and at risk
        Category learning = planning.createCategory(alex.id(), "Learning");
        Category health = planning.createCategory(alex.id(), "Health");
        goal(alex, learning, "Learn Python", today.minusDays(20), today.plusDays(10), 3,
                "Set up tools", "Learn the basics", "Practice exercises", "Build a small project", "Review");
        goal(alex, health, "Run a 5k", today.minusDays(14), today.plusDays(14), 1,
                "Pick a plan", "First easy run", "Three runs this week", "Longer run");

        // Mia: behind on one goal, ahead on another
        Category school = planning.createCategory(mia.id(), "Fun & school");
        goal(mia, school, "Read 5 books", today.minusDays(20), today.plusDays(10), 1,
                "Pick 5 books", "Finish book 1", "Finish book 2", "Finish book 3", "Finish book 4");
        goal(mia, school, "Piano recital piece", today.minusDays(10), today.plusDays(20), 2,
                "Learn the first page", "Learn the second page", "Play it from memory", "Practice for the recital");

        // Sam: one shared goal, one private goal (shows as "Private goal" to others)
        Category money = planning.createCategory(sam.id(), "Money");
        goal(sam, money, "Learn guitar", today.minusDays(12), today.plusDays(18), 2,
                "Buy a guitar", "Learn 3 chords", "Play a simple song", "Play for friends");
        Task secret = goal(sam, money, "Save for a surprise gift", today.minusDays(30), today.plusDays(5), 1,
                "Set a budget", "Save the first half", "Save the rest");
        if (socialService != null) {
            socialService.setPrivacy(sam.id(), secret.id(), ShareMode.PRIVATE, Set.of(),
                    PrivateAppearance.STATUS_ONLY);
        }
        log.info("Demo data loaded. Log in as alex / password123, sam / password123 or mia / 1234.");
    }

    private Task goal(User owner, Category category, String title, LocalDate start, LocalDate target,
                      int stepsDone, String... steps) {
        Task task = planning.createTask(owner.id(),
                new TaskDetails(category.id(), title, null, start, target, null));
        task = planning.addSteps(owner.id(), task.id(), java.util.Arrays.stream(steps)
                .map(s -> new StepInput(s, 20)).toList());
        List<String> ids = task.steps().stream().map(s -> s.id()).toList();
        for (int i = 0; i < stepsDone; i++) {
            task = planning.completeStep(owner.id(), task.id(), ids.get(i));
        }
        return task;
    }
}
