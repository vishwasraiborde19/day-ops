package com.dayops.plancuration.internal;

import com.dayops.aiagent.AiAgent;
import com.dayops.aiagent.AiUnavailableException;
import com.dayops.model.DraftStep;
import com.dayops.kernel.BadRequestException;
import com.dayops.model.DraftSource;
import com.dayops.plancuration.PlanCurationService;
import com.dayops.model.StepDrafts;
import com.dayops.model.Category;
import com.dayops.planning.PlanningService;
import com.dayops.model.StepInput;
import com.dayops.model.Task;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

@Service
class DefaultPlanCurationService implements PlanCurationService {

    private static final Logger log = LoggerFactory.getLogger(DefaultPlanCurationService.class);

    private final PlanningService planning;
    private final ObjectProvider<AiAgent> aiAgent;
    /** Plans the AI produced earlier, reused when it is down and to save repeat calls. */
    private final Cache<String, List<DraftStep>> planCache = Caffeine.newBuilder()
            .maximumSize(500)
            .expireAfterWrite(Duration.ofDays(7))
            .build();

    DefaultPlanCurationService(PlanningService planning, ObjectProvider<AiAgent> aiAgent) {
        this.planning = planning;
        this.aiAgent = aiAgent;
    }

    @Override
    public StepDrafts draftSteps(String ownerId, String taskId) {
        Task task = planning.getTask(ownerId, taskId);
        String categoryName = planning.categoriesOf(ownerId).stream()
                .filter(category -> category.id().equals(task.categoryId()))
                .map(Category::name).findFirst().orElse("");
        String key = (categoryName + "|" + task.title()).toLowerCase(Locale.ROOT).trim();

        AiAgent agent = aiAgent.getIfAvailable();
        if (agent == null) {
            return new StepDrafts(DraftSource.TEMPLATE, StepTemplates.forGoal(task.title()),
                    "AI suggestions are turned off, so here is a simple starting template.");
        }
        try {
            List<DraftStep> drafts = agent.draftSteps(task.title(), categoryName);
            planCache.put(key, drafts);
            return new StepDrafts(DraftSource.AI, drafts, null);
        } catch (AiUnavailableException e) {
            log.warn("AI agent unavailable for task {}, falling back: {}", taskId, e.getMessage());
            List<DraftStep> cached = planCache.getIfPresent(key);
            if (cached != null) {
                return new StepDrafts(DraftSource.CACHE, cached,
                        "The AI helper is resting right now. Here is a plan it made earlier for this goal.");
            }
            return new StepDrafts(DraftSource.TEMPLATE, StepTemplates.forGoal(task.title()),
                    "The AI helper is resting right now. Start from this template or add your own steps.");
        }
    }

    @Override
    public Task acceptDrafts(String ownerId, String taskId, List<DraftStep> accepted) {
        if (accepted == null || accepted.isEmpty()) {
            throw new BadRequestException("Choose at least one step to add");
        }
        List<StepInput> inputs = accepted.stream()
                .map(draft -> new StepInput(draft.title(), draft.estimateMinutes())).toList();
        return planning.addSteps(ownerId, taskId, inputs);
    }
}
