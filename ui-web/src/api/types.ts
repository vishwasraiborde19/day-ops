import type { components } from "./schema";

// Friendly names for the generated contract types. The contract (api-contract/openapi.yaml) is the single
// source of truth; run `npm run gen:api` after changing it.
type S = components["schemas"];

export type User = S["User"];
export type Category = S["Category"];
export type Task = S["Task"];
export type Step = S["Step"];
export type TaskStatus = S["TaskStatus"];
export type TaskRequest = S["TaskRequest"];
export type Drafts = S["Drafts"];
export type DraftStep = S["DraftStep"];
export type TodayItem = S["TodayItem"];
export type Circle = S["Circle"];
export type Member = S["Member"];
export type CircleRole = S["CircleRole"];
export type Privacy = S["Privacy"];
export type PrivacyRequest = S["PrivacyRequest"];
export type ShareMode = S["ShareMode"];
export type PrivateAppearance = S["PrivateAppearance"];
export type Timeline = S["Timeline"];
export type TimelineLane = S["TimelineLane"];
export type TimelineGoal = S["TimelineGoal"];
export type GoalStatus = S["GoalStatus"];
export type Features = S["Features"];
export type AuthResponse = S["AuthResponse"];
export type Invitation = S["Invitation"];
