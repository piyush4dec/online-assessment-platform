import { beforeEach, describe, expect, it } from "vitest";
import {
  clearCandidateSession,
  loadCandidateSession,
  saveCandidateSession,
  type CandidateSession,
} from "./candidate-session";

const session: CandidateSession = {
  sessionId: "session-1",
  token: "token-1",
  examId: "exam-1",
  inviteToken: "invite-1",
  email: "a@b.com",
  savedAt: 1_700_000_000_000,
};

describe("candidate session storage", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it("saves and reloads a session keyed by invite token", () => {
    saveCandidateSession(session);
    expect(loadCandidateSession("invite-1")).toEqual(session);
  });

  it("returns null for an unknown invite token", () => {
    expect(loadCandidateSession("missing")).toBeNull();
  });

  it("clears a stored session", () => {
    saveCandidateSession(session);
    clearCandidateSession("invite-1");
    expect(loadCandidateSession("invite-1")).toBeNull();
  });

  it("returns null when the stored value is corrupt", () => {
    window.localStorage.setItem("cb_candidate_session:invite-1", "{not json");
    expect(loadCandidateSession("invite-1")).toBeNull();
  });
});
