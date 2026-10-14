"use client";

import * as React from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { AlertTriangle, CheckCircle2, Clock, Send } from "lucide-react";
import { ApiError, api } from "@/lib/api";
import {
  loadCandidateSession,
  saveCandidateSession,
  type CandidateSession,
} from "@/lib/candidate-session";
import { formatClock } from "@/lib/format";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { QuestionBeads } from "@/components/exam/QuestionBeads";
import type { SessionQuestion } from "@/lib/types";

type Phase = "connecting" | "active" | "paused" | "submitting" | "error";

function describe(cause: unknown): string {
  if (cause instanceof ApiError) {
    switch (cause.code) {
      case "SESSION_NOT_FOUND":
      case "GRACE_WINDOW_EXPIRED":
        return "Your exam session is no longer available. Please re-open your invite link.";
      case "SESSION_NOT_ACTIVE":
        return "This session has already been submitted.";
      case "TOKEN_EXPIRED":
        return "Your session expired. Please re-open your invite link.";
      case "EXAM_NOT_LIVE":
        return "The exam is not currently live.";
      default:
        return `${cause.code}: ${cause.message}`;
    }
  }
  return "Something went wrong. Please try again.";
}

function RunnerInner() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const inviteToken = searchParams.get("token") ?? "";
  const session = React.useMemo<CandidateSession | null>(
    () => (inviteToken ? loadCandidateSession(inviteToken) : null),
    [inviteToken],
  );

  const [phase, setPhase] = React.useState<Phase>("connecting");
  const [question, setQuestion] = React.useState<SessionQuestion | null>(null);
  const [selected, setSelected] = React.useState<string[]>([]);
  const [error, setError] = React.useState<string | null>(null);
  const [now, setNow] = React.useState(() => Date.now());
  const [umbrellaDeadline, setUmbrellaDeadline] = React.useState<number | null>(null);
  const [questionDeadline, setQuestionDeadline] = React.useState<number | null>(null);

  // Navigator grid state (FEAT-001) — server-seeded, updated on each submit
  const [questionStateById, setQuestionStateById] = React.useState<Map<string, "answered" | "skipped">>(new Map());
  const questionIdByIndexRef = React.useRef<Map<number, string>>(new Map());

  const defaultSecsRef = React.useRef(60);
  const questionStartRef = React.useRef(Date.now());
  const busyRef = React.useRef(false);

  const goResult = React.useCallback(() => {
    router.replace(`/result?token=${encodeURIComponent(inviteToken)}`);
  }, [router, inviteToken]);

  const applyQuestion = React.useCallback((next: SessionQuestion | null) => {
    setQuestion(next);
    setSelected([]);
    questionStartRef.current = Date.now();
    const secs = next?.timeLimitSecs ?? defaultSecsRef.current;
    setQuestionDeadline(secs && secs > 0 ? Date.now() + secs * 1000 : null);
    // Build index→id map as questions are seen
    if (next) questionIdByIndexRef.current.set(next.index, next.id);
  }, []);

  React.useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 250);
    return () => window.clearInterval(timer);
  }, []);

  React.useEffect(() => {
    if (!inviteToken) {
      setError("Missing invite token in the URL.");
      setPhase("error");
      return;
    }
    if (!session) {
      router.replace(`/invite?token=${encodeURIComponent(inviteToken)}`);
      return;
    }

    let cancelled = false;
    (async () => {
      try {
        const status = await api.sessionStatus(session.sessionId, session.token);
        if (cancelled) return;
        if (status.status === "COMPLETED") {
          goResult();
          return;
        }
        defaultSecsRef.current = 60;
        applyQuestion(status.question);
        setUmbrellaDeadline(status.remainingMs > 0 ? Date.now() + status.remainingMs : null);
        // Seed navigator from server-authoritative answered/skipped IDs
        const stateMap = new Map<string, "answered" | "skipped">();
        (status.answeredQuestionIds ?? []).forEach(id => stateMap.set(id, "answered"));
        (status.skippedQuestionIds ?? []).forEach(id => stateMap.set(id, "skipped"));
        setQuestionStateById(stateMap);
        setPhase("active");
      } catch {
        try {
          const started = await api.startSession(session.inviteToken, session.email, session.examId);
          if (cancelled) return;
          const resumed: CandidateSession = {
            ...session,
            sessionId: started.sessionId,
            token: started.token,
            savedAt: Date.now(),
          };
          saveCandidateSession(resumed);
          defaultSecsRef.current = started.defaultQuestionSecs;
          applyQuestion(started.question);
          setUmbrellaDeadline(
            started.umbrellaRemainingMs > 0 ? Date.now() + started.umbrellaRemainingMs : null,
          );
          setPhase("active");
        } catch (cause) {
          if (cancelled) return;
          setError(describe(cause));
          setPhase("error");
        }
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [inviteToken, session, router, goResult, applyQuestion]);

  const submitCurrent = React.useCallback(
    async (auto: boolean) => {
      if (!session || !question || busyRef.current) return;
      busyRef.current = true;
      setPhase("submitting");
      try {
        const result = await api.submitAnswer(session.sessionId, session.token, {
          questionId: question.id,
          selectedOptions: selected,
          timeTakenMs: Date.now() - questionStartRef.current,
        });
        if (result.submitted || !result.question) {
          goResult();
          return;
        }
        // Update navigator: mark submitted question as answered or skipped
        setQuestionStateById(prev => {
          const next = new Map(prev);
          next.set(question.id, selected.length > 0 ? "answered" : "skipped");
          return next;
        });
        applyQuestion(result.question);
        setUmbrellaDeadline(result.remainingMs > 0 ? Date.now() + result.remainingMs : null);
        setPhase("active");
      } catch (cause) {
        const code = cause instanceof ApiError ? cause.code : "";
        if (code === "EXAM_PAUSED") {
          setPhase("paused");
        } else if (code === "UMBRELLA_TIMER_EXPIRED" || code === "SESSION_NOT_ACTIVE") {
          goResult();
        } else if (auto) {
          goResult();
        } else {
          setError(describe(cause));
          setPhase("error");
        }
      } finally {
        busyRef.current = false;
      }
    },
    [session, question, selected, goResult, applyQuestion],
  );

  const finalize = React.useCallback(async () => {
    if (!session || busyRef.current) return;
    busyRef.current = true;
    setPhase("submitting");
    try {
      await api.autoSubmit(session.sessionId, session.token);
    } catch {
      // Session may already be completed server-side; proceed to the result view regardless.
    } finally {
      busyRef.current = false;
      goResult();
    }
  }, [session, goResult]);

  const umbrellaExpired = umbrellaDeadline != null && now >= umbrellaDeadline;
  const questionExpired = questionDeadline != null && now >= questionDeadline;

  React.useEffect(() => {
    if (phase === "active" && umbrellaExpired) void finalize();
  }, [phase, umbrellaExpired, finalize]);

  React.useEffect(() => {
    if (phase === "active" && !umbrellaExpired && questionExpired) void submitCurrent(true);
  }, [phase, umbrellaExpired, questionExpired, submitCurrent]);

  React.useEffect(() => {
    if (phase !== "paused" || !session) return;
    const poll = window.setInterval(async () => {
      try {
        const status = await api.sessionStatus(session.sessionId, session.token);
        if (status.status === "COMPLETED") {
          goResult();
          return;
        }
        if (status.status === "IN_PROGRESS") {
          applyQuestion(status.question);
          setUmbrellaDeadline(status.remainingMs > 0 ? Date.now() + status.remainingMs : null);
          const stateMap = new Map<string, "answered" | "skipped">();
          (status.answeredQuestionIds ?? []).forEach(id => stateMap.set(id, "answered"));
          (status.skippedQuestionIds ?? []).forEach(id => stateMap.set(id, "skipped"));
          setQuestionStateById(stateMap);
          setPhase("active");
        }
      } catch {
        // keep polling
      }
    }, 4000);
    return () => window.clearInterval(poll);
  }, [phase, session, goResult, applyQuestion]);

  React.useEffect(() => {
    if (!session) return;
    const onHidden = () => {
      if (document.hidden) void api.logEvent(session.sessionId, session.token, "TAB_SWITCH");
    };
    const onBlur = () => void api.logEvent(session.sessionId, session.token, "WINDOW_BLUR");
    document.addEventListener("visibilitychange", onHidden);
    window.addEventListener("blur", onBlur);
    return () => {
      document.removeEventListener("visibilitychange", onHidden);
      window.removeEventListener("blur", onBlur);
    };
  }, [session]);

  React.useEffect(() => {
    if (phase !== "active") return;
    const warn = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      event.returnValue = "";
    };
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [phase]);

  function toggle(label: string) {
    if (!question) return;
    if (question.type === "MCQ_MULTI") {
      setSelected((current) =>
        current.includes(label) ? current.filter((item) => item !== label) : [...current, label],
      );
    } else {
      setSelected([label]);
    }
  }

  if (phase === "connecting") {
    return <Centered><Spinner /> <p className="mt-3 text-sm text-slate-500">Restoring your exam…</p></Centered>;
  }

  if (phase === "error") {
    return (
      <Centered>
        <Alert tone="error" title="We could not resume your exam">{error}</Alert>
        <Button className="mt-4" onClick={() => router.push(`/invite?token=${encodeURIComponent(inviteToken)}`)}>
          Back to invite
        </Button>
      </Centered>
    );
  }

  const umbrellaMs = umbrellaDeadline == null ? null : Math.max(0, umbrellaDeadline - now);
  const questionMs = questionDeadline == null ? null : Math.max(0, questionDeadline - now);
  const busy = phase === "submitting";
  const lowUmbrella = umbrellaMs != null && umbrellaMs <= 60_000;

  return (
    <main className="mx-auto flex min-h-screen max-w-3xl flex-col px-6 py-8">
      <header className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="text-xs uppercase tracking-wide text-slate-500">ChalkNBoard exam</div>
          {question ? (
            <div className="text-lg font-semibold text-slate-900">
              Question {question.index + 1} of {question.total}
            </div>
          ) : (
            <div className="text-lg font-semibold text-slate-900">Exam</div>
          )}
        </div>
        <div className="flex items-center gap-3">
          {questionMs != null ? (
            <Badge tone={questionMs <= 10_000 ? "warning" : "neutral"}>
              <Clock className="mr-1 h-3.5 w-3.5" /> {formatClock(questionMs)}
            </Badge>
          ) : null}
          {umbrellaMs != null ? (
            <Badge tone={lowUmbrella ? "danger" : "info"}>
              Total {formatClock(umbrellaMs)}
            </Badge>
          ) : null}
        </div>
      </header>

      {phase === "paused" ? (
        <Alert tone="warning" className="mb-4" title="Exam paused">
          The administrator has paused the exam. Your timer is frozen; this page will resume automatically.
        </Alert>
      ) : null}

      {question ? (
        <QuestionBeads
          total={question.total}
          currentIndex={question.index}
          questionStateById={questionStateById}
          questionIdByIndex={questionIdByIndexRef.current}
        />
      ) : null}

      {question ? (
        <Card className="flex-1">
          <CardHeader>
            <CardTitle className="text-lg">{question.text}</CardTitle>
            <CardDescription>
              {question.type === "MCQ_MULTI"
                ? "Select all that apply."
                : question.type === "TRUE_FALSE"
                  ? "Choose true or false."
                  : "Choose one option."}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            {question.options.map((option) => {
              const active = selected.includes(option.label);
              return (
                <button
                  key={option.label}
                  type="button"
                  disabled={busy || phase === "paused"}
                  onClick={() => toggle(option.label)}
                  className={cn(
                    "flex w-full items-center gap-3 rounded-md border p-4 text-left transition",
                    active
                      ? "border-slate-900 bg-slate-50 ring-1 ring-slate-900"
                      : "border-slate-200 hover:border-slate-300 hover:bg-slate-50",
                    (busy || phase === "paused") && "opacity-60",
                  )}
                >
                  <span
                    className={cn(
                      "flex h-7 w-7 shrink-0 items-center justify-center rounded-full border text-xs font-medium",
                      active ? "border-slate-900 bg-slate-900 text-white" : "border-slate-300 text-slate-600",
                    )}
                  >
                    {option.label}
                  </span>
                  <span className="text-sm text-slate-800">{option.text}</span>
                  {active ? <CheckCircle2 className="ml-auto h-5 w-5 text-slate-900" /> : null}
                </button>
              );
            })}
          </CardContent>
          <div className="flex items-center justify-between border-t border-slate-100 px-6 py-4">
            <span className="text-xs text-slate-500">
              {selected.length === 0 ? "No option selected" : `${selected.length} selected`}
            </span>
            <Button onClick={() => void submitCurrent(false)} disabled={busy || phase === "paused"}>
              {busy ? <Spinner /> : <Send className="h-4 w-4" />}
              {question.index + 1 >= question.total ? "Submit exam" : "Next"}
            </Button>
          </div>
        </Card>
      ) : (
        <Card>
          <CardContent className="flex flex-col items-center gap-3 py-12">
            <AlertTriangle className="h-8 w-8 text-slate-400" />
            <p className="text-sm text-slate-500">No question to display.</p>
            <Button onClick={() => void finalize()} disabled={busy}>
              Finish and view result
            </Button>
          </CardContent>
        </Card>
      )}
    </main>
  );
}

function Centered({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-lg flex-col items-center justify-center px-6 py-16 text-center">
      {children}
    </main>
  );
}

export default function RunnerPage() {
  return (
    <React.Suspense fallback={null}>
      <RunnerInner />
    </React.Suspense>
  );
}
