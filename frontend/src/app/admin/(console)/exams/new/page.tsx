"use client";

import * as React from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";
import { ApiError } from "@/lib/api";
import { useCreateExam } from "@/lib/hooks/use-online-assessment";
import { fromLocalInputValue } from "@/lib/format";
import { useToast } from "@/components/ui/toast";
import { ExamForm, type ExamFormValues } from "@/components/admin/exam-form";
import { Card, CardContent } from "@/components/ui/card";

export default function NewExamPage() {
  const router = useRouter();
  const createExam = useCreateExam();
  const { toast } = useToast();

  function onSubmit(values: ExamFormValues) {
    createExam.mutate(
      {
        name: values.name,
        examType: values.examType,
        instructions: values.instructions || null,
        config: values.config,
        window: {
          startAt: fromLocalInputValue(values.windowStart)!,
          endAt: fromLocalInputValue(values.windowEnd)!,
        },
      },
      {
        onSuccess: (exam) => {
          toast({ tone: "success", title: "Exam created" });
          router.push(`/admin/exams/${exam.id}`);
        },
        onError: (cause) =>
          toast({
            tone: "error",
            title: "Could not create exam",
            description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
          }),
      },
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <Link href="/admin" className="inline-flex items-center gap-1 text-sm text-slate-500 hover:text-slate-800">
          <ArrowLeft className="h-4 w-4" /> Back to exams
        </Link>
        <h1 className="mt-2 text-2xl font-semibold text-slate-900">New exam</h1>
        <p className="text-sm text-slate-500">
          Configure timing, scoring and delivery. Add questions and candidates after saving.
        </p>
      </div>
      <Card>
        <CardContent>
          <ExamForm submitting={createExam.isPending} submitLabel="Create exam" onSubmit={onSubmit} />
        </CardContent>
      </Card>
    </div>
  );
}
