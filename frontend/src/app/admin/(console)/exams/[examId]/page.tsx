"use client";

import * as React from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { ArrowLeft, ListChecks, Settings, Users, BarChart3 } from "lucide-react";
import { ApiError } from "@/lib/api";
import { useExam, useExamAction } from "@/lib/hooks/use-online-assessment";
import { useToast } from "@/components/ui/toast";
import { Button } from "@/components/ui/button";
import { StatusBadge } from "@/components/ui/badge";
import { Alert } from "@/components/ui/alert";
import { Card, CardContent } from "@/components/ui/card";
import { FullPageSpinner } from "@/components/ui/spinner";
import { Tabs, type TabItem } from "@/components/ui/tabs";
import { titleCase } from "@/lib/format";
import { ExamSettingsTab } from "@/components/admin/exam-settings-tab";
import { ExamQuestionsTab } from "@/components/admin/exam-questions-tab";
import { ExamCandidatesTab } from "@/components/admin/exam-candidates-tab";
import { ExamReportsTab } from "@/components/admin/exam-reports-tab";
import type { ExamStatus } from "@/lib/types";

const TABS: TabItem[] = [
  { value: "settings", label: "Settings", icon: <Settings className="h-4 w-4" /> },
  { value: "questions", label: "Questions", icon: <ListChecks className="h-4 w-4" /> },
  { value: "candidates", label: "Candidates", icon: <Users className="h-4 w-4" /> },
  { value: "reports", label: "Reports", icon: <BarChart3 className="h-4 w-4" /> },
];

export default function ExamWorkspacePage() {
  const params = useParams<{ examId: string }>();
  const examId = params.examId;
  const [tab, setTab] = React.useState("settings");
  const examQuery = useExam(examId);
  const action = useExamAction(examId);
  const { toast } = useToast();

  if (examQuery.isLoading) {
    return <FullPageSpinner label="Loading exam…" />;
  }

  if (examQuery.isError || !examQuery.data) {
    const cause = examQuery.error;
    return (
      <Alert tone="error" title="Exam not found">
        {cause instanceof ApiError ? `${cause.code}: ${cause.message}` : "Unexpected error."}
      </Alert>
    );
  }

  const exam = examQuery.data;

  function run(next: "publish" | "pause" | "resume" | "force-close" | "archive", label: string) {
    action.mutate(next, {
      onSuccess: () => toast({ tone: "success", title: `Exam ${label}` }),
      onError: (cause) =>
        toast({
          tone: "error",
          title: `Could not ${label} exam`,
          description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
        }),
    });
  }

  return (
    <div className="space-y-6">
      <div>
        <Link href="/admin" className="inline-flex items-center gap-1 text-sm text-slate-500 hover:text-slate-800">
          <ArrowLeft className="h-4 w-4" /> Back to exams
        </Link>
        <div className="mt-2 flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-2xl font-semibold text-slate-900">{exam.name}</h1>
              <StatusBadge status={exam.status} />
            </div>
            <p className="mt-1 text-sm text-slate-500">
              {titleCase(exam.examType)} · {exam.id}
            </p>
          </div>
          <LifecycleActions status={exam.status} busy={action.isPending} run={run} />
        </div>
      </div>

      <Tabs items={TABS} value={tab} onValueChange={setTab} />

      {tab === "settings" ? <ExamSettingsTab exam={exam} /> : null}
      {tab === "questions" ? <ExamQuestionsTab examId={examId} /> : null}
      {tab === "candidates" ? <ExamCandidatesTab examId={examId} /> : null}
      {tab === "reports" ? <ExamReportsTab examId={examId} /> : null}
    </div>
  );
}

function LifecycleActions({
  status,
  busy,
  run,
}: {
  status: ExamStatus;
  busy: boolean;
  run: (action: "publish" | "pause" | "resume" | "force-close" | "archive", label: string) => void;
}) {
  return (
    <Card>
      <CardContent className="flex flex-wrap items-center gap-2 p-3">
        {status === "DRAFT" ? (
          <Button size="sm" disabled={busy} onClick={() => run("publish", "published")}>
            Publish
          </Button>
        ) : null}
        {status === "LIVE" ? (
          <Button size="sm" variant="outline" disabled={busy} onClick={() => run("pause", "paused")}>
            Pause
          </Button>
        ) : null}
        {status === "PAUSED" ? (
          <Button size="sm" disabled={busy} onClick={() => run("resume", "resumed")}>
            Resume
          </Button>
        ) : null}
        {status === "LIVE" || status === "PAUSED" ? (
          <Button size="sm" variant="danger" disabled={busy} onClick={() => run("force-close", "closed")}>
            Force close
          </Button>
        ) : null}
        {status === "COMPLETED" ? (
          <Button size="sm" variant="outline" disabled={busy} onClick={() => run("archive", "archived")}>
            Archive
          </Button>
        ) : null}
        {status === "PUBLISHED" || status === "SCHEDULED" || status === "ARCHIVED" ? (
          <span className="px-2 text-xs text-slate-400">No lifecycle actions available</span>
        ) : null}
      </CardContent>
    </Card>
  );
}
