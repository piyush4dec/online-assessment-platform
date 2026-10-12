import { CANDIDATE_SESSION_PREFIX } from "./constants";

export interface CandidateSession {
  sessionId: string;
  token: string;
  examId: string;
  inviteToken: string;
  email: string;
  savedAt: number;
}

function key(inviteToken: string): string {
  return `${CANDIDATE_SESSION_PREFIX}${inviteToken}`;
}

export function saveCandidateSession(session: CandidateSession): void {
  if (typeof window === "undefined") return;
  window.localStorage.setItem(key(session.inviteToken), JSON.stringify(session));
}

export function loadCandidateSession(inviteToken: string): CandidateSession | null {
  if (typeof window === "undefined") return null;
  const raw = window.localStorage.getItem(key(inviteToken));
  if (!raw) return null;
  try {
    return JSON.parse(raw) as CandidateSession;
  } catch {
    return null;
  }
}

export function clearCandidateSession(inviteToken: string): void {
  if (typeof window === "undefined") return;
  window.localStorage.removeItem(key(inviteToken));
}
