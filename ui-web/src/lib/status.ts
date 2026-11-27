import type { GoalStatus } from "../api/types";
import type { IconName } from "../icons";

// Status is always shown with an icon AND a label, never colour alone.
export const STATUS_ICON: Record<GoalStatus, IconName> = {
  ON_TRACK: "on-track",
  AT_RISK: "at-risk",
  BEHIND: "behind",
  DONE: "done",
};

export const STATUS_CLASS: Record<GoalStatus, string> = {
  ON_TRACK: "status-on-track",
  AT_RISK: "status-at-risk",
  BEHIND: "status-behind",
  DONE: "status-done",
};

export function percent(value: number): string {
  return `${Math.round(value * 100)}%`;
}
