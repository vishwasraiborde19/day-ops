import { beforeEach, describe, expect, it } from "vitest";
import { cacheGet, cachePut, clearOffline, flushOutbox, isCacheable, outboxAdd, outboxFor } from "./offline";

class MemoryStorage {
  private data = new Map<string, string>();
  get length() {
    return this.data.size;
  }
  key(i: number) {
    return [...this.data.keys()][i] ?? null;
  }
  getItem(k: string) {
    return this.data.get(k) ?? null;
  }
  setItem(k: string, v: string) {
    this.data.set(k, v);
  }
  removeItem(k: string) {
    this.data.delete(k);
  }
}

beforeEach(() => {
  (globalThis as unknown as { localStorage: unknown }).localStorage = new MemoryStorage();
});

describe("offline cache", () => {
  it("only keeps the views that make sense offline", () => {
    expect(isCacheable("/today")).toBe(true);
    expect(isCacheable("/today?minutes=30")).toBe(true);
    expect(isCacheable("/timeline")).toBe(true);
    expect(isCacheable("/circles")).toBe(false);
    expect(isCacheable("/tasks")).toBe(false);
  });

  it("returns the last answer only for the same signed-in person", () => {
    cachePut("/today", "token-a", [{ stepId: "s1" }], 1000);
    expect(cacheGet("/today", "token-a")).toEqual({ at: 1000, data: [{ stepId: "s1" }] });
    expect(cacheGet("/today", "token-b")).toBeNull();
    expect(cacheGet("/timeline", "token-a")).toBeNull();
  });

  it("is wiped on sign out", () => {
    cachePut("/today", "token-a", [], 1);
    outboxAdd({ taskId: "t", stepId: "s" }, "token-a");
    clearOffline();
    expect(cacheGet("/today", "token-a")).toBeNull();
    expect(outboxFor("token-a")).toEqual([]);
  });
});

describe("outbox", () => {
  it("queues a step once and keeps people apart", () => {
    outboxAdd({ taskId: "t1", stepId: "s1" }, "a");
    outboxAdd({ taskId: "t1", stepId: "s1" }, "a");
    outboxAdd({ taskId: "t2", stepId: "s2" }, "b");
    expect(outboxFor("a")).toEqual([{ taskId: "t1", stepId: "s1" }]);
    expect(outboxFor("b")).toEqual([{ taskId: "t2", stepId: "s2" }]);
  });

  it("sends in order, drops answered steps, and stops at the first offline answer", async () => {
    outboxAdd({ taskId: "t", stepId: "1" }, "a");
    outboxAdd({ taskId: "t", stepId: "2" }, "a");
    outboxAdd({ taskId: "t", stepId: "3" }, "a");
    const results = { "1": "sent", "2": "offline", "3": "sent" } as const;
    const tried: string[] = [];

    const sent = await flushOutbox("a", async (step) => {
      tried.push(step.stepId);
      return results[step.stepId as keyof typeof results];
    });

    expect(sent).toBe(1);
    expect(tried).toEqual(["1", "2"]);
    expect(outboxFor("a").map((s) => s.stepId)).toEqual(["2", "3"]);
  });

  it("drops a step the server refused, so it is not retried forever", async () => {
    outboxAdd({ taskId: "gone", stepId: "s" }, "a");
    const sent = await flushOutbox("a", async () => "rejected");
    expect(sent).toBe(0);
    expect(outboxFor("a")).toEqual([]);
  });
});
