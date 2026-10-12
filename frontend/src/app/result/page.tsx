"use client";

import * as React from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { Award, Hourglass, RotateCw } from "lucide-react";
import { ApiError, api } from "@/lib/api";
import { clearCandidateSession, loadCandidateSession } from "@/lib/candidate-session";
import { formatNumber } from "@/lib/format";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import type { CandidateResultResponse } from "@/lib/types";

function ResultInner() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const inviteToken = searchParams.get("token") ?? "";
  const session = React.useMemo(
    () => (inviteToken ? loadCandidateSession(inviteToken) : null),
    [inviteToken],
  );

  const [result, setResult] = React.useState<CandidateResultResponse | null>(null);
  const [pending, setPending] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!session) {
      setError("We could not find your exam session on this device.");
      return;
    }
    let cancelled = false;
    let timer: number | undefined;

    const load = async () => {
      try {
        const data = await api.candidateResult(session.sessionId, session.token);
        if (cancelled) return;
        setResult(data);
        setPending(false);
      } catch (cause) {
        if (cancelled) return;
        if (cause instanceof ApiError && cause.code === "RESULT_NOT_YET_COMPUTED") {
          setPending(true);
          timer = window.setTimeout(load, 5000);
        } else {
          setError(
            cause instanceof ApiError ? `${cause.code}: ${cause.message}` : "Could not load result.",
          );
        }
      }
    };

    void load();
    return () => {
      cancelled = true;
      if (timer) window.clearTimeout(timer);
    };
  }, [session]);

  function finish() {
    if (inviteToken) clearCandidateSession(inviteToken);
    router.replace("/");
  }

  if (error) {
    return (
      <Shell>
        <Alert tone="error" title="Result unavailable">{error}</Alert>
        <Button className="mt-4 w-full" onClick={finish}>
          Close
        </Button>
      </Shell>
    );
  }

  if (pending && !result) {
    return (
      <Shell>
        <div className="flex flex-col items-center gap-3 py-6 text-center">
          <Hourglass className="h-8 w-8 text-slate-400" />
          <p className="text-sm font-medium text-slate-700">Your result is being computed</p>
          <p className="text-sm text-slate-500">
            Results appear once the exam is complete and evaluated. This page refreshes automatically.
          </p>
          <Spinner className="mt-2" />
        </div>
      </Shell>
    );
  }

  if (!result) {
    return (
      <Shell>
        <Spinner />
      </Shell>
    );
  }

  return (
    <Shell>
      <div className="flex flex-col items-center gap-1 pb-4 text-center">
        <Award className="h-10 w-10 text-slate-800" />
        <div className="text-3xl font-semibold text-slate-900">
          {formatNumber(result.totalScore)} <span className="text-lg text-slate-400">/ {formatNumber(result.maxPossibleScore)}</span>
        </div>
        <div className="text-sm text-slate-500">
          {result.percentage == null ? "—" : `${formatNumber(result.percentage)}%`}
        </div>
      </div>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
        <Stat label="Correct" value={result.correctCount} />
        <Stat label="Incorrect" value={result.incorrectCount} />
        <Stat label="Unanswered" value={result.unansweredCount} />
        <Stat label="Rank" value={result.rank ?? "—"} />
        <Stat label="Percentile" value={result.percentile == null ? "—" : formatNumber(result.percentile)} />
        <Stat label="Time taken" value={result.timeTakenSecs == null ? "—" : `${Math.round(result.timeTakenSecs / 60)}m`} />
      </div>

      {!result.showCorrectAnswers ? (
        <Alert tone="info" className="mt-4">
          The answer key is not being shared for this exam.
        </Alert>
      ) : null}

      <Button className="mt-5 w-full" onClick={finish}>
        Done
      </Button>
    </Shell>
  );
}

function Stat({ label, value }: { label: string; value: number | string }) {
  return (
    <div className="rounded-md border border-slate-100 bg-slate-50 p-3 text-center">
      <div className="text-xs uppercase tracking-wide text-slate-500">{label}</div>
      <div className="mt-1 text-lg font-semibold text-slate-900">{value}</div>
    </div>
  );
}

function Shell({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-lg flex-col justify-center px-6 py-16">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <RotateCw className="h-4 w-4" /> Exam result
          </CardTitle>
          <CardDescription>Your attempt has been submitted.</CardDescription>
        </CardHeader>
        <CardContent>{children}</CardContent>
      </Card>
    </main>
  );
}

export default function ResultPage() {
  return (
    <React.Suspense fallback={null}>
      <ResultInner />
    </React.Suspense>
  );
}
