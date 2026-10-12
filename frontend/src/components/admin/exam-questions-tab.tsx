"use client";

import * as React from "react";
import { Download, Plus, Trash2, Upload } from "lucide-react";
import { ApiError, api } from "@/lib/api";
import {
  useDeleteQuestion,
  useImportQuestions,
  useQuestions,
} from "@/lib/hooks/use-online-assessment";
import { titleCase } from "@/lib/format";
import { useToast } from "@/components/ui/toast";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Alert } from "@/components/ui/alert";
import { FullPageSpinner } from "@/components/ui/spinner";
import { EmptyRow, TBody, TD, TH, THead, Table, TR } from "@/components/ui/table";
import { QuestionEditor } from "@/components/admin/question-editor";
import type { QuestionResponse } from "@/lib/types";

export function ExamQuestionsTab({ examId }: { examId: string }) {
  const questions = useQuestions(examId);
  const deleteQuestion = useDeleteQuestion(examId);
  const importQuestions = useImportQuestions(examId);
  const { toast } = useToast();

  const [editorOpen, setEditorOpen] = React.useState(false);
  const [editing, setEditing] = React.useState<QuestionResponse | null>(null);
  const fileRef = React.useRef<HTMLInputElement>(null);

  function onDelete(question: QuestionResponse) {
    if (!window.confirm("Delete this question?")) return;
    deleteQuestion.mutate(question.id, {
      onSuccess: () => toast({ tone: "success", title: "Question deleted" }),
      onError: (cause) =>
        toast({
          tone: "error",
          title: "Could not delete question",
          description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
        }),
    });
  }

  function onImport(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;
    importQuestions.mutate(file, {
      onSuccess: (result) => {
        if (result.errors.length > 0) {
          toast({
            tone: "error",
            title: "Import rejected",
            description: result.errors.slice(0, 3).join("; "),
          });
        } else {
          toast({ tone: "success", title: `Imported ${result.imported} questions` });
        }
      },
      onError: (cause) =>
        toast({
          tone: "error",
          title: "Import failed",
          description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
        }),
    });
    event.target.value = "";
  }

  async function downloadTemplate() {
    try {
      await api.download(`/api/v1/exams/${examId}/questions/template`, "question-template.csv");
    } catch {
      toast({ tone: "error", title: "Could not download template" });
    }
  }

  return (
    <Card>
      <CardContent className="space-y-4 p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-semibold text-slate-900">Question bank</h2>
            <p className="text-sm text-slate-500">
              Import is all-or-nothing: fix every error before any question is saved.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" size="sm" onClick={downloadTemplate}>
              <Download className="h-4 w-4" /> Template
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() => fileRef.current?.click()}
              disabled={importQuestions.isPending}
            >
              <Upload className="h-4 w-4" /> {importQuestions.isPending ? "Importing…" : "Import CSV"}
            </Button>
            <input ref={fileRef} type="file" accept=".csv,text/csv" hidden onChange={onImport} />
            <Button
              size="sm"
              onClick={() => {
                setEditing(null);
                setEditorOpen(true);
              }}
            >
              <Plus className="h-4 w-4" /> Add question
            </Button>
          </div>
        </div>

        {questions.isError ? (
          <Alert tone="error">
            {questions.error instanceof ApiError
              ? `${questions.error.code}: ${questions.error.message}`
              : "Could not load questions."}
          </Alert>
        ) : null}

        {questions.isLoading ? (
          <FullPageSpinner label="Loading questions…" />
        ) : (
          <Table>
            <THead>
              <TR>
                <TH className="w-12">#</TH>
                <TH>Question</TH>
                <TH>Type</TH>
                <TH>Options</TH>
                <TH>Time</TH>
                <TH>Marks</TH>
                <TH className="text-right">Actions</TH>
              </TR>
            </THead>
            <TBody>
              {questions.data && questions.data.length > 0 ? (
                questions.data.map((question, index) => (
                  <TR key={question.id}>
                    <TD className="text-slate-400">{question.displayOrder ?? index + 1}</TD>
                    <TD className="max-w-md">
                      <span className="line-clamp-2">{question.text}</span>
                    </TD>
                    <TD className="whitespace-nowrap">{titleCase(question.type)}</TD>
                    <TD>
                      <span className="text-xs text-slate-500">
                        {question.options
                          .map((o) => `${o.label}${o.correct ? "✓" : ""}`)
                          .join(" ")}
                      </span>
                    </TD>
                    <TD>{question.timeLimitSecs ? `${question.timeLimitSecs}s` : "Default"}</TD>
                    <TD>{question.marksOverride ?? "Default"}</TD>
                    <TD>
                      <div className="flex justify-end gap-1">
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() => {
                            setEditing(question);
                            setEditorOpen(true);
                          }}
                        >
                          Edit
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() => onDelete(question)}
                          disabled={deleteQuestion.isPending}
                        >
                          <Trash2 className="h-4 w-4" />
                        </Button>
                      </div>
                    </TD>
                  </TR>
                ))
              ) : (
                <EmptyRow colSpan={7} message="No questions yet. Add one or import a CSV." />
              )}
            </TBody>
          </Table>
        )}
      </CardContent>

      <QuestionEditor
        open={editorOpen}
        onClose={() => setEditorOpen(false)}
        examId={examId}
        question={editing}
      />
    </Card>
  );
}
