package com.dayops.plancuration.internal;

import com.dayops.aiagent.AiAgent;
import com.dayops.aiagent.AiUnavailableException;
import com.dayops.model.DraftStep;
import com.dayops.model.DraftSource;
import com.dayops.model.StepDrafts;
import com.dayops.model.Category;
import com.dayops.planning.PlanningService;
import com.dayops.model.StepInput;
import com.dayops.model.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DefaultPlanCurationServiceTest {

    private PlanningService planning;
    private AiAgent agent;
    private ObjectProvider<AiAgent> provider;
    private DefaultPlanCurationService service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        planning = mock(PlanningService.class);
        agent = mock(AiAgent.class);
        provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(agent);
        Task task = new Task("t1", "u1", "c1", "Learn Python", null, null, null, LocalDate.now(), Instant.now());
        when(planning.getTask("u1", "t1")).thenReturn(task);
        when(planning.categoriesOf("u1")).thenReturn(List.of(new Category("c1", "u1", "Learning", Instant.now())));
        service = new DefaultPlanCurationService(planning, provider);
    }

    @Test
    void usesTheAiWhenItIsUp() {
        when(agent.draftSteps("Learn Python", "Learning")).thenReturn(List.of(new DraftStep("Step A", 10)));

        StepDrafts drafts = service.draftSteps("u1", "t1");

        assertThat(drafts.source()).isEqualTo(DraftSource.AI);
        assertThat(drafts.drafts()).extracting(DraftStep::title).containsExactly("Step A");
        assertThat(drafts.notice()).isNull();
    }

    @Test
    void servesAnEarlierAiPlanWhenTheAiGoesDown() {
        when(agent.draftSteps("Learn Python", "Learning"))
                .thenReturn(List.of(new DraftStep("Step A", 10)))
                .thenThrow(new AiUnavailableException("down", null));

        service.draftSteps("u1", "t1");
        StepDrafts second = service.draftSteps("u1", "t1");

        assertThat(second.source()).isEqualTo(DraftSource.CACHE);
        assertThat(second.drafts()).extracting(DraftStep::title).containsExactly("Step A");
        assertThat(second.notice()).isNotBlank();
    }

    @Test
    void fallsBackToATemplateWhenAiIsDownAndNothingIsCached() {
        when(agent.draftSteps(anyString(), anyString())).thenThrow(new AiUnavailableException("down", null));

        StepDrafts drafts = service.draftSteps("u1", "t1");

        assertThat(drafts.source()).isEqualTo(DraftSource.TEMPLATE);
        assertThat(drafts.drafts()).isNotEmpty();
        assertThat(drafts.notice()).isNotBlank();
    }

    @Test
    void usesTemplatesWhenAiIsSwitchedOff() {
        when(provider.getIfAvailable()).thenReturn(null);

        StepDrafts drafts = service.draftSteps("u1", "t1");

        assertThat(drafts.source()).isEqualTo(DraftSource.TEMPLATE);
    }

    @Test
    void draftingNeverSavesAnything() {
        when(agent.draftSteps(anyString(), anyString())).thenReturn(List.of(new DraftStep("Step A", 10)));

        service.draftSteps("u1", "t1");

        org.mockito.Mockito.verify(planning, org.mockito.Mockito.never()).addSteps(anyString(), anyString(), any());
    }

    @Test
    void acceptingSavesOnlyTheChosenSteps() {
        service.acceptDrafts("u1", "t1", List.of(new DraftStep("Edited step", 25)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StepInput>> captor = ArgumentCaptor.forClass(List.class);
        verify(planning).addSteps(anyString(), anyString(), captor.capture());
        assertThat(captor.getValue()).containsExactly(new StepInput("Edited step", 25));
    }

    @Test
    void acceptingNothingIsRejected() {
        assertThatThrownBy(() -> service.acceptDrafts("u1", "t1", List.of()))
                .hasMessageContaining("at least one");
    }
}
