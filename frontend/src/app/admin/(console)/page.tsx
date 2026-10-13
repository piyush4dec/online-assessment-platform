"use client";

import * as React from "react";
import Link from "next/link";
import { Plus, RefreshCw } from "lucide-react";
import { ApiError } from "@/lib/api";
import { useExams, useExamAction } from "@/lib/hooks/use-online-assessment";
import { formatDateTime, titleCase } from "@/lib/format";
import { useToast } from "@/components/ui/toast";
import { Button } from "@/components/ui/button";
import { Select } from "@/components/ui/input";
import { Card, CardContent } from "@/components/ui/card";
import { StatusBadge } from "@/components/ui/badge";
import { Alert } from "@/components/ui/alert";
import { FullPageSpinner } from "@/components/ui/spinner";
import { EmptyRow, TBody, TD, TH, THead, Table, TR } from "@/components/ui/table";
import type { ExamResponse, ExamStatus } from "@/lib/types";

const STATUS_OPTIONS: Array<ExamStatus | "ALL"> = [
  "ALL",
  "DRAFT",
  "PUBLISHED",
  "SCHEDULED",
  "LIVE",
  "PAUSED",
  "COMPLETED",
  "ARCHIVED",
];

export default function ExamsPage() {
  const [status, setStatus] = React.useState<ExamStatus | "ALL">("ALL");
  const { data, isLoading, isError, error, refetch, isFetching } = useExams(
    status === "ALL" ? undefined : status,
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold text-slate-900">Exams</h1>
          <p className="text-sm text-slate-500">Create, schedule and monitor assessments.</p>
        </div>
        <div className="flex items-center gap-2">
          <Select
            aria-label="Filter by status"
            value={status}
            onChange={(event) => setStatus(event.target.value as ExamStatus | "ALL")}
            className="w-40"
          >
            {STATUS_OPTIONS.map((option) => (
              <option key={option} value={option}>
                {option === "ALL" ? "All statuses" : titleCase(option)}
              </option>
            ))}
          </Select>
          <Button variant="outline" onClick={() => refetch()} disabled={isFetching} className="h-10 w-10 px-0">
            <RefreshCw className={isFetching ? "h-4 w-4 animate-spin" : "h-4 w-4"} />
          </Button>
          <Link
            href="/admin/exams/new"
            className="inline-flex h-10 items-center justify-center gap-2 rounded-md bg-slate-900 px-4 text-sm font-medium text-white hover:bg-slate-800"
          >
            <Plus className="h-4 w-4" /> New exam
          </Link>
        </div>
      </div>

      {isError ? (
        <Alert tone="error" title="Could not load exams">
          {error instanceof ApiError ? `${error.code}: ${error.message}` : "Unexpected error."}
        </Alert>
      ) : null}

      <Card>
        <CardContent className="p-0">
          {isLoading ? (
            <FullPageSpinner label="Loading exams…" />
          ) : (
            <Table>
              <THead>
                <TR>
                  <TH>Exam</TH>
                  <TH>Type</TH>
                  <TH>Status</TH>
                  <TH>Window</TH>
                  <TH className="text-right">Actions</TH>
                </TR>
              </THead>
              <TBody>
                {data && data.length > 0 ? (
                  data.map((exam) => <ExamRow key={exam.id} exam={exam} />)
                ) : (
                  <EmptyRow colSpan={5} message="No exams yet. Create your first assessment." />
                )}
              </TBody>
            </Table>
          )}
        </CardContent>
      </Card>
    </div>
  );
}

function ExamRow({ exam }: { exam: ExamResponse }) {
  const action = useExamAction(exam.id);
  const { toast } = useToast();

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

  const busy = action.isPending;

  return (
    <TR>
      <TD>
        <Link href={`/admin/exams/${exam.id}`} className="font-medium text-slate-900 hover:underline">
          {exam.name}
        </Link>
        <div className="text-xs text-slate-400">{exam.id}</div>
      </TD>
      <TD>{titleCase(exam.examType)}</TD>
      <TD>
        <StatusBadge status={exam.status} />
      </TD>
      <TD className="whitespace-nowrap text-xs text-slate-500">
        {exam.windowStartAt ? (
          <>
            {formatDateTime(exam.windowStartAt)}
            <br />
            <span className="text-slate-400">to {formatDateTime(exam.windowEndAt)}</span>
          </>
        ) : (
          "Not scheduled"
        )}
      </TD>
      <TD>
        <div className="flex flex-wrap items-center justify-end gap-2">
          <Link
            href={`/admin/exams/${exam.id}`}
            className="inline-flex h-8 items-center rounded-md border border-slate-300 px-3 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            Open
          </Link>
          {exam.status === "DRAFT" ? (
            <Button size="sm" disabled={busy} onClick={() => run("publish", "published")}>
              Publish
            </Button>
          ) : null}
          {exam.status === "LIVE" ? (
            <Button size="sm" variant="outline" disabled={busy} onClick={() => run("pause", "paused")}>
              Pause
            </Button>
          ) : null}
          {exam.status === "PAUSED" ? (
            <Button size="sm" disabled={busy} onClick={() => run("resume", "resumed")}>
              Resume
            </Button>
          ) : null}
          {exam.status === "LIVE" || exam.status === "PAUSED" ? (
            <Button size="sm" variant="danger" disabled={busy} onClick={() => run("force-close", "closed")}>
              Force close
            </Button>
          ) : null}
          {exam.status === "COMPLETED" ? (
            <Button size="sm" variant="outline" disabled={busy} onClick={() => run("archive", "archived")}>
              Archive
            </Button>
          ) : null}
        </div>
      </TD>
    </TR>
  );
}
