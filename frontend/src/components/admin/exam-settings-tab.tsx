"use client";

import * as React from "react";
import { ApiError } from "@/lib/api";
import { useUpdateExam } from "@/lib/hooks/use-online-assessment";
import { fromLocalInputValue } from "@/lib/format";
import { useToast } from "@/components/ui/toast";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Alert } from "@/components/ui/alert";
import { ExamForm, type ExamFormValues } from "@/components/admin/exam-form";
import type { ExamResponse } from "@/lib/types";

export function ExamSettingsTab({ exam }: { exam: ExamResponse }) {
  const updateExam = useUpdateExam(exam.id);
  const { toast } = useToast();

  const locked = exam.status === "LIVE" || exam.status === "PAUSED" || exam.status === "COMPLETED";
  const [override, setOverride] = React.useState(false);

  function onSubmit(values: ExamFormValues) {
    updateExam.mutate(
      {
        name: values.name,
        instructions: values.instructions || null,
        config: values.config,
        window: {
          startAt: fromLocalInputValue(values.windowStart)!,
          endAt: fromLocalInputValue(values.windowEnd)!,
        },
      },
      {
        onSuccess: () => toast({ tone: "success", title: "Exam updated" }),
        onError: (cause) =>
          toast({
            tone: "error",
            title: "Could not update exam",
            description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
          }),
      },
    );
  }

  if (locked && !override) {
    return (
      <Card>
        <CardHeader>
          <CardTitle>Settings locked</CardTitle>
          <CardDescription>
            This exam is {exam.status.toLowerCase()}. Editing is disabled while it is live or completed.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <button
            type="button"
            className="text-sm text-slate-500 underline underline-offset-4 hover:text-slate-800"
            onClick={() => setOverride(true)}
          >
            Edit anyway (server may reject)
          </button>
        </CardContent>
      </Card>
    );
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>Exam settings</CardTitle>
        <CardDescription>Timing, scoring and delivery configuration.</CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        {locked ? (
          <Alert tone="warning">Editing a live exam may be rejected by the server.</Alert>
        ) : null}
        <ExamForm
          initial={exam}
          submitting={updateExam.isPending}
          submitLabel="Save changes"
          onSubmit={onSubmit}
        />
      </CardContent>
    </Card>
  );
}
