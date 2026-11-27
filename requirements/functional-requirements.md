# Functional Requirements: User Stories

## How to read this
- Format: **As a** `<role>` **I want** `<capability>` **so that** `<benefit>`.
- Each story has an ID, acceptance criteria (Given / When / Then), a **priority** and the **module** (project) that owns it.
- Priority: **MVP** = needed for the first release, **Next** = soon after, **Later** = nice to have. Priorities are my proposal; change them freely.
- Roles: **User** (any signed-in person), **Parent**, **Child**, **Friend**, **Family member** (a parent, child or friend inside a shared plan).
- Stories marked `[Assumption]` depend on an open question at the bottom.

---

## Epic 1: Authentication and profiles (`identity`)

### US-1.1 Log in
**As a** user **I want** to log into the system **so that** my goals and plans are private to me.
- Given I have an account, when I log in with valid credentials, then I see my home (Today) view.
- Given I enter invalid credentials, when I try to log in, then I see a clear error and no account details are leaked.
- Given I am not logged in, when I open any page, then I am sent to the login page.
- Priority: MVP. `[Assumption]` login method is undecided (Open Question 1).

### US-1.2 Create child profiles
**As a** parent **I want** to create child profiles under my account **so that** my kids can use the app without needing their own email.
- Given I am logged in as a parent, when I add a child with a name and an avatar, then the child profile exists under my account.
- Given a child profile exists, when the child opens the app, then they can sign in in a child-friendly way (method per Open Question 1).
- Given a child profile, then only minimal personal data is stored.
- Priority: MVP (if kids are in the MVP, see Open Question 3).

### US-1.3 Log out
**As a** user **I want** to log out **so that** nobody else can use my account on a shared device.
- Given I am logged in, when I log out, then my session ends and protected pages require login again.
- Priority: MVP.

---

## Epic 2: Goals (tasks) (`planning`)

### US-2.1 Create a task
**As a** user **I want** to create a major task **so that** I can plan something I want to achieve.
- Given I am logged in, when I enter a title and pick a category, then the task is created with status "Not started".
- Given I optionally enter a target date and a time estimate, then they are saved with the task.
- Given the title is empty, when I save, then I see a validation message and nothing is created.
- Priority: MVP.

### US-2.2 Update a task
**As a** user **I want** to edit a task **so that** I can fix details or change plans.
- Given I own a task, when I change its title, category, target date or estimate, then the changes are saved.
- Given I do not own the task, when I try to edit it, then I am refused.
- Priority: MVP.

### US-2.3 Complete a task
**As a** user **I want** to mark a task as complete **so that** I can see my achievement.
- Given a task is in progress, when I complete it, then its status is "Done" and progress is 100%.
- Given a task is completed, then a "task completed" event is published (used by the timeline).
- Priority: MVP.

### US-2.4 Delete a task
**As a** user **I want** to delete a task **so that** I can remove goals I no longer want.
- Given I own a task, when I delete it and confirm, then the task and its steps are removed.
- Given I have not confirmed, then nothing is deleted.
- Priority: MVP.

### US-2.5 View my tasks
**As a** user **I want** to see my tasks with their status and progress **so that** I know where I stand.
- Given I have tasks, when I open my task list, then each task shows title, category, status and progress.
- Given I filter by category or status, then only matching tasks are shown.
- Priority: MVP.

---

## Epic 3: Categories (`planning`)

### US-3.1 Create categories
**As a** user **I want** to create categories (e.g. learning, health, finance) **so that** I can organise my goals by area of life.
- Given I am logged in, when I create a category with a name, then it appears in my category list.
- Given a category with the same name already exists for me, when I create it again, then I am told it already exists.
- Priority: MVP.

### US-3.2 Add a task to a category
**As a** learner **I want** to create a category "learning" and add a "Python" task to it **so that** my learning goals are grouped together.
- Given the category "learning" exists, when I create the task "Python" in it, then the task is listed under "learning".
- Priority: MVP.

### US-3.3 Edit and delete categories
**As a** user **I want** to rename or delete a category **so that** my organisation can change over time.
- Given a category has tasks, when I try to delete it, then I must either move the tasks or confirm deleting them.
- Priority: MVP.

### US-3.4 Category templates
**As a** user **I want** a category to use a template **so that** its steps fit the kind of goal (a workout has sets, a savings goal has an amount, a course has lessons).
- Given a category has a template, when I add a step, then the fields match the template.
- Priority: Later.

---

## Epic 4: Steps / milestones and AI curation (`planning`, `plan-curation`, `ai-agent`)

### US-4.1 Add steps manually
**As a** user **I want** to add, edit, reorder and remove steps on a task **so that** I can break a goal into milestones myself.
- Given a task, when I add a step with a title, then it appears in order in the task's step list.
- Given steps exist, when I reorder them, then the new order is saved.
- Priority: MVP.

### US-4.2 Complete a step
**As a** user **I want** to mark a step as done **so that** my progress updates.
- Given a task has 4 steps, when I complete 1, then task progress is 25%.
- Given I complete a step, then a "step completed" event is published.
- Priority: MVP.

### US-4.3 Get AI-drafted steps
**As a** user **I want** the AI to suggest steps for my task **so that** I do not have to plan from scratch.
- Given a task, when I ask for suggested steps, then I get a list of draft steps with optional time estimates.
- Given drafts are shown, then they are clearly labelled as drafts and nothing is saved until I accept.
- Given I accept, edit or reject steps, then only the accepted ones are added to the task.
- Priority: MVP. `[Assumption]` the user approves drafts (Open Question 4).

### US-4.4 Use a template when AI is unavailable
**As a** user **I want** the app to keep working when AI is down **so that** I can still plan my goal.
- Given the AI agent is slow or failing, when I ask for suggestions, then I see a clear message and can add steps manually or start from a cached template.
- Given the AI call fails, then it is retried according to configuration before the fallback is shown.
- Priority: MVP.

### US-4.5 See helpful information per step
**As a** user **I want** each step to show relevant information (articles, videos, exercises) **so that** I know what to do and where to learn.
- Given a step, when I open it, then I see curated resources related to the step.
- Given resources cannot be fetched, then the step still opens and the rest of the app is unaffected.
- Priority: Next.

### US-4.6 Add a time estimate to a step
**As a** user **I want** to give a step a time estimate **so that** the planner can fit it into my day.
- Given a step, when I enter an estimate, then it is saved and used by the runtime planner.
- Priority: Next.

---

## Epic 5: Runtime planner (`runtime-planner`)

### US-5.1 See my Today view
**As a** user **I want** to see a small set of steps for today across all my categories **so that** I know exactly what to do now.
- Given I have open steps, when I open the app, then Today shows about 3 steps drawn from different categories.
- Given I have no open steps, then Today suggests adding a goal.
- Priority: MVP.

### US-5.2 Fit today to my available time
**As a** user **I want** Today to respect the time I have **so that** the plan is realistic.
- Given I tell the app I have 60 minutes, when it builds Today, then the total estimates of the chosen steps do not exceed 60 minutes.
- Priority: Next.

### US-5.3 Adapt when I fall behind
**As a** user **I want** the planner to adjust when I miss days **so that** I am not buried under overdue items.
- Given I missed several days, when Today is built, then steps are shrunk or re-spaced and overdue items are not stacked.
- Given the plan was adjusted, then I am told what changed.
- Priority: Next.

---

## Epic 6: Family and friends (`social`, `identity`)

### US-6.1 Invite family and friends
**As a** user **I want** to add family members and friends to my plan **so that** we can pursue goals together.
- Given I am logged in, when I invite someone and choose a role (parent, child, friend), then they are added once they accept (children are added by a parent).
- Given I invite someone, then I can remove them later.
- Priority: MVP.

### US-6.2 Members keep their own goals
**As a** family member **I want** to add my own goals and categories **so that** the plan is mine too.
- Given I am a member of a plan, when I create a goal or category, then it is mine and visible only as my privacy settings allow.
- Priority: MVP.

### US-6.3 Control who sees my goals
**As a** user **I want** to set a goal or category as private, shared with everyone in the plan, or shared with selected people **so that** I control my privacy.
- Given a goal is private, when another member views my goals or the timeline, then the goal is not revealed (beyond the timeline rule in US-7.5).
- Given a goal is shared with selected people, then only those people can see it.
- Given privacy changes, then the change applies immediately on every view.
- Priority: MVP.

### US-6.4 Parents see their children's goals
**As a** parent **I want** to see my children's goals **so that** I can guide and support them.
- Given a child profile under my account, when I open the family view, then I see all of that child's goals.
- Given I am a friend, then I see only what is shared with me.
- Priority: MVP.

### US-6.6 Shared goals
**As a** family member **I want** to share a goal with others (e.g. "family walks 100 km this month") **so that** we work toward it together.
- Given a shared goal, when any owner records progress, then all owners see the combined progress.
- Priority: Later.

---

## Epic 7: Family timeline (`timeline`)

### US-7.1 See everyone's goals on one timeline
**As a** family member **I want** a combined timeline of all members' goals **so that** I can see at a glance who is on track.
- Given I belong to a plan with other members, when I open the timeline, then I see one lane per member with their visible goals as bars over time and a marker for today.
- Priority: MVP.

### US-7.2 See on-track status per goal
**As a** family member **I want** each goal to show planned versus actual progress and a status (On track, At risk, Behind, Done) **so that** I know who needs support.
- Given a goal with a schedule, when I view it on the timeline, then planned progress, actual progress and status are shown.
- Given 2 of 4 steps should be done by today and 2 are done, then the status is "On track" (default rule).
- Given a goal is fully complete, then the status is "Done".
- Given the thresholds are changed in configuration, then statuses are recalculated with the new thresholds, without code changes.
- Status uses an icon and label as well as colour.
- Priority: MVP.

### US-7.3 Filter the timeline
**As a** family member **I want** to filter by member, category and status **so that** I can focus on what matters.
- Given the timeline is shown, when I filter by "At risk", then only at-risk goals remain.
- Priority: Next.

### US-7.4 Zoom the timeline
**As a** family member **I want** to switch between week, month and quarter views **so that** I can see short and long horizons.
- Given the timeline is shown, when I change the zoom level, then the time range and bars update.
- Priority: Next.

### US-7.5 Private goals on the timeline
**As a** user **I want** to choose how my private goals appear on the timeline **so that** I keep privacy while still being part of the group.
- Given a private goal, when others view the timeline, then it shows as "private goal" with status only, or is hidden, according to my choice.
- Priority: MVP. `[Assumption]` see Open Question 5.

### US-7.6 Encouraging wording
**As a** child or any user **I want** status wording to be encouraging **so that** the timeline motivates instead of shaming.
- Given a goal is Behind, then the label reads something like "needs a boost", not "failed".
- Priority: MVP.

### US-7.7 Open goal details from the timeline
**As a** family member **I want** to tap a goal to see its details **so that** I can understand and support it.
- Given a visible goal, when I tap it, then I see its steps and progress.
- Priority: Next.

---

## Epic 8: Resilience and operations (cross-cutting)

### US-8.1 App keeps working when something fails
**As a** user **I want** the app to keep working when AI or another part fails **so that** I can continue using it.
- Given the AI agent is down, then planning, Today and the timeline still work.
- Priority: MVP.

### US-8.2 Safe retries
**As a** user **I want** a retried action not to create duplicates **so that** a flaky connection does not corrupt my data.
- Given a create request is retried, then only one task or step is created.
- Priority: MVP.

### US-8.3 Feature toggles
**As an** operator **I want** to switch features on and off by configuration **so that** I can change behaviour without deploying new code.
- Given a toggle (`ai.enabled`, `social.enabled`, `timeline.enabled`) is off, then the feature is unavailable and the rest of the app works.
- Priority: MVP.

---

## Open Questions
1. Login method (email, Google, family PIN)? Affects US-1.1 and US-1.2.
2. Is the primary user an individual, a family, or both for the MVP? Affects Epics 6 and 7.
3. Target age range for kids? Affects US-1.2, Epic 8 and the UI.
4. Should AI-generated plans require user approval or be auto-accepted? (Current assumption in US-4.3: user approval.)
5. How should private goals appear on the family timeline (status only vs. hidden)? (US-7.5 lets each member choose.)
6. Success metrics for the MVP (e.g. daily active use, steps completed per week).

## Removed from scope
Gamification (XP, levels, streaks, streak freeze, companion, family rewards), notifications (reminders, social alerts, preferences) and cheers / nudges were cut. Reintroducing any of them starts from the user stories in the project history.
