"use client";

import * as React from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { GraduationCap, PlayCircle } from "lucide-react";
import { ApiError, api } from "@/lib/api";
import { saveCandidateSession, loadCandidateSession } from "@/lib/candidate-session";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/input";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";

function describe(cause: unknown): string {
  if (cause instanceof ApiError) {
    switch (cause.code) {
      case "INVALID_INVITE_TOKEN":
        return "This invite link is not recognised. Please check the link in your invitation email.";
      case "EMAIL_MISMATCH":
        return "The email does not match the one this invite was issued to.";
      case "CANDIDATE_REMOVED":
        return "You have been removed from this exam. Contact your administrator.";
      case "EXAM_NOT_LIVE":
        return "The exam is not open yet. Please try again once the window opens.";
      case "TENANT_NOT_FOUND":
        return "This institution could not be found. Check the invite link.";
      default:
        return `${cause.code}: ${cause.message}`;
    }
  }
  return "Something went wrong. Please try again.";
}

function InviteInner() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const token = searchParams.get("token") ?? "";
  const examId = searchParams.get("examId") ?? "";

  const [email, setEmail] = React.useState("");
  const [verified, setVerified] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);
  const [busy, setBusy] = React.useState(false);

  const existing = React.useMemo(() => (token ? loadCandidateSession(token) : null), [token]);
  const [resumeEmail, setResumeEmail] = React.useState<string | null>(null);

  React.useEffect(() => {
    setResumeEmail(existing?.email ?? null);
  }, [existing]);

  const [manualToken, setManualToken] = React.useState("");
  const [manualExamId, setManualExamId] = React.useState("");

  if (!token || !examId) {
    function openInvite(event: React.FormEvent) {
      event.preventDefault();
      if (!manualToken.trim() || !manualExamId.trim()) return;
      const params = new URLSearchParams({ token: manualToken.trim(), examId: manualExamId.trim() });
      router.push(`/invite?${params.toString()}`);
    }

    return (
      <Shell>
        <p className="text-sm text-slate-500">
          Enter the invite token and exam ID from your invitation email to access your exam.
        </p>
        <form onSubmit={openInvite} className="space-y-4">
          <Field label="Invite token">
            <Input
              value={manualToken}
              onChange={(e) => setManualToken(e.target.value)}
              placeholder="Paste your invite token"
              required
            />
          </Field>
          <Field label="Exam ID">
            <Input
              value={manualExamId}
              onChange={(e) => setManualExamId(e.target.value)}
              placeholder="Paste your exam ID"
              required
            />
          </Field>
          <Button type="submit" className="w-full">
            Continue to exam
          </Button>
        </form>
      </Shell>
    );
  }

  async function verify(event: React.FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await api.verifySession(token, email.trim(), examId);
      setVerified(true);
    } catch (cause) {
      setError(describe(cause));
    } finally {
      setBusy(false);
    }
  }

  async function start() {
    setBusy(true);
    setError(null);
    try {
      const started = await api.startSession(token, email.trim(), examId);
      saveCandidateSession({
        sessionId: started.sessionId,
        token: started.token,
        examId,
        inviteToken: token,
        email: email.trim(),
        savedAt: Date.now(),
      });
      router.push(`/runner?token=${encodeURIComponent(token)}`);
    } catch (cause) {
      setError(describe(cause));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Shell>
      {resumeEmail ? (
        <Alert tone="warning" title="You have an exam in progress">
          <div className="space-y-2">
            <p>You started this exam earlier. Continue where you left off.</p>
            <Button size="sm" onClick={() => router.push(`/runner?token=${encodeURIComponent(token)}`)}>
              Resume exam
            </Button>
          </div>
        </Alert>
      ) : null}

      {error ? <Alert tone="error">{error}</Alert> : null}

      {!verified ? (
        <form onSubmit={verify} className="space-y-4">
          <Field label="Confirm your email" hint="Use the address your invite was sent to.">
            <Input
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              placeholder="you@example.com"
              required
            />
          </Field>
          <Button type="submit" className="w-full" disabled={busy}>
            {busy ? <Spinner /> : null} Verify & continue
          </Button>
        </form>
      ) : (
        <div className="space-y-4">
          <Alert tone="success" title="You&apos;re verified">
            Read the instructions carefully. The timer starts as soon as you begin and cannot be paused.
          </Alert>
          <Button className="w-full" onClick={start} disabled={busy}>
            <PlayCircle className="h-4 w-4" /> {busy ? "Starting…" : "Start exam"}
          </Button>
        </div>
      )}
    </Shell>
  );
}

function Shell({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-lg flex-col justify-center px-6 py-16">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <GraduationCap className="h-5 w-5" /> ChalkNBoard exam
          </CardTitle>
          <CardDescription>Candidate access.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-5">{children}</CardContent>
      </Card>
    </main>
  );
}

export default function InvitePage() {
  return (
    <React.Suspense fallback={null}>
      <InviteInner />
    </React.Suspense>
  );
}
