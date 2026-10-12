"use client";

import * as React from "react";
import { Download, FileSpreadsheet } from "lucide-react";
import { ApiError, api } from "@/lib/api";
import {
  useExamSummary,
  useQuestionAnalysis,
  useRankList,
  useRequestExport,
} from "@/lib/hooks/use-online-assessment";
import { formatDateTime, formatNumber } from "@/lib/format";
import { useToast } from "@/components/ui/toast";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Alert } from "@/components/ui/alert";
import { FullPageSpinner } from "@/components/ui/spinner";
import { EmptyRow, TBody, TD, TH, THead, Table, TR } from "@/components/ui/table";
import type { ReportType } from "@/lib/types";

export function ExamReportsTab({ examId }: { examId: string }) {
  const summary = useExamSummary(examId);
  const analysis = useQuestionAnalysis(examId);
  const [page, setPage] = React.useState(0);
  const ranklist = useRankList(examId, page);

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <CardTitle>Summary</CardTitle>
          <CardDescription>
            {summary.data?.computedAt
              ? `Computed ${formatDateTime(summary.data.computedAt)}`
              : "Results are computed once the exam completes."}
          </CardDescription>
        </CardHeader>
        <CardContent>
          {summary.isLoading ? (
            <FullPageSpinner label="Loading summary…" />
          ) : summary.isError ? (
            <Alert tone="error">
              {summary.error instanceof ApiError
                ? `${summary.error.code}: ${summary.error.message}`
                : "Could not load summary."}
            </Alert>
          ) : (
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
              <Stat label="Registered" value={summary.data?.totalRegistered ?? 0} />
              <Stat label="Started" value={summary.data?.totalStarted ?? 0} />
              <Stat label="Completed" value={summary.data?.totalCompleted ?? 0} />
              <Stat label="Not started" value={summary.data?.totalNotStarted ?? 0} />
              <Stat label="Average score" value={formatNumber(summary.data?.avgScore)} />
              <Stat label="Highest" value={formatNumber(summary.data?.highestScore)} />
              <Stat label="Lowest" value={formatNumber(summary.data?.lowestScore)} />
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="flex-row items-center justify-between">
          <div>
            <CardTitle>Rank list</CardTitle>
            <CardDescription>Ranked candidate scores.</CardDescription>
          </div>
          <ExportButton examId={examId} type="RANK_LIST" label="Export rank list" />
        </CardHeader>
        <CardContent className="p-0">
          {ranklist.isLoading ? (
            <FullPageSpinner label="Loading rank list…" />
          ) : (
            <>
              <Table>
                <THead>
                  <TR>
                    <TH className="w-16">Rank</TH>
                    <TH>Candidate</TH>
                    <TH>Roll</TH>
                    <TH>Score</TH>
                    <TH>Percentage</TH>
                    <TH>Percentile</TH>
                  </TR>
                </THead>
                <TBody>
                  {ranklist.data && ranklist.data.items.length > 0 ? (
                    ranklist.data.items.map((entry) => (
                      <TR key={entry.candidateId}>
                        <TD className="font-medium">{entry.rank ?? "—"}</TD>
                        <TD>{entry.candidateName}</TD>
                        <TD>{entry.rollNumber ?? "—"}</TD>
                        <TD>
                          {formatNumber(entry.totalScore)} / {formatNumber(entry.maxPossibleScore)}
                        </TD>
                        <TD>{entry.percentage == null ? "—" : `${formatNumber(entry.percentage)}%`}</TD>
                        <TD>{entry.percentile == null ? "—" : formatNumber(entry.percentile)}</TD>
                      </TR>
                    ))
                  ) : (
                    <EmptyRow colSpan={6} message="No results yet." />
                  )}
                </TBody>
              </Table>
              {ranklist.data && ranklist.data.total > ranklist.data.size ? (
                <div className="flex items-center justify-between border-t border-slate-100 px-4 py-3 text-sm">
                  <span className="text-slate-500">
                    Page {page + 1} of {Math.max(1, Math.ceil(ranklist.data.total / ranklist.data.size))}
                  </span>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={page === 0}
                      onClick={() => setPage((p) => Math.max(0, p - 1))}
                    >
                      Previous
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={(page + 1) * ranklist.data.size >= ranklist.data.total}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      Next
                    </Button>
                  </div>
                </div>
              ) : null}
            </>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="flex-row items-center justify-between">
          <div>
            <CardTitle>Question analysis</CardTitle>
            <CardDescription>Accuracy per question.</CardDescription>
          </div>
          <ExportButton examId={examId} type="QUESTION_ANALYSIS" label="Export analysis" />
        </CardHeader>
        <CardContent className="p-0">
          {analysis.isLoading ? (
            <FullPageSpinner label="Loading analysis…" />
          ) : (
            <Table>
              <THead>
                <TR>
                  <TH>Question</TH>
                  <TH>Correct</TH>
                  <TH>Incorrect</TH>
                  <TH>Unanswered</TH>
                  <TH>Accuracy</TH>
                </TR>
              </THead>
              <TBody>
                {analysis.data && analysis.data.length > 0 ? (
                  analysis.data.map((entry) => (
                    <TR key={entry.questionId}>
                      <TD className="font-mono text-xs">{entry.questionId}</TD>
                      <TD>{entry.correctCount}</TD>
                      <TD>{entry.incorrectCount}</TD>
                      <TD>{entry.unansweredCount}</TD>
                      <TD>{entry.accuracy == null ? "—" : `${formatNumber(entry.accuracy)}%`}</TD>
                    </TR>
                  ))
                ) : (
                  <EmptyRow colSpan={5} message="No analysis yet." />
                )}
              </TBody>
            </Table>
          )}
        </CardContent>
      </Card>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number | string }) {
  return (
    <div className="rounded-md border border-slate-100 bg-slate-50 p-3">
      <div className="text-xs uppercase tracking-wide text-slate-500">{label}</div>
      <div className="mt-1 text-xl font-semibold text-slate-900">{value}</div>
    </div>
  );
}

function ExportButton({ examId, type, label }: { examId: string; type: ReportType; label: string }) {
  const requestExport = useRequestExport(examId);
  const { toast } = useToast();
  const [jobId, setJobId] = React.useState<string | null>(null);
  const [status, setStatus] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!jobId) return;
    let cancelled = false;
    const timer = window.setInterval(async () => {
      try {
        const result = await api.exportStatus(examId, jobId);
        if (cancelled) return;
        setStatus(result.status);
        if (result.status === "READY" && result.url) {
          window.clearInterval(timer);
          window.open(result.url, "_blank", "noopener");
          setJobId(null);
          toast({ tone: "success", title: "Export ready", description: "Download started." });
        } else if (result.status === "FAILED") {
          window.clearInterval(timer);
          setJobId(null);
          toast({ tone: "error", title: "Export failed" });
        }
      } catch {
        if (cancelled) return;
      }
    }, 1500);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, [jobId, examId, toast]);

  function start() {
    requestExport.mutate(type, {
      onSuccess: (result) => {
        setStatus("PENDING");
        setJobId(result.jobId);
      },
      onError: (cause) =>
        toast({
          tone: "error",
          title: "Could not start export",
          description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
        }),
    });
  }

  const busy = requestExport.isPending || (jobId != null && status !== "READY");

  return (
    <Button variant="outline" size="sm" onClick={start} disabled={busy}>
      {busy ? <FileSpreadsheet className="h-4 w-4 animate-pulse" /> : <Download className="h-4 w-4" />}
      {busy ? (status ?? "Working…") : label}
    </Button>
  );
}
