"use client";

import * as React from "react";
import { Plus, Trash2 } from "lucide-react";
import { ApiError } from "@/lib/api";
import { useAddQuestion, useUpdateQuestion } from "@/lib/hooks/use-online-assessment";
import { useToast } from "@/components/ui/toast";
import { Button } from "@/components/ui/button";
import { Field, Input, Select, Textarea } from "@/components/ui/input";
import { Dialog } from "@/components/ui/dialog";
import { Alert } from "@/components/ui/alert";
import type { QuestionOption, QuestionResponse, QuestionType } from "@/lib/types";

const LABELS = ["A", "B", "C", "D", "E", "F"];

function str(value: number | null): string {
  return value == null ? "" : String(value);
}

export function QuestionEditor({
  open,
  onClose,
  examId,
  question,
}: {
  open: boolean;
  onClose: () => void;
  examId: string;
  question?: QuestionResponse | null;
}) {
  const addQuestion = useAddQuestion(examId);
  const updateQuestion = useUpdateQuestion(examId);
  const { toast } = useToast();

  const [text, setText] = React.useState("");
  const [type, setType] = React.useState<QuestionType>("MCQ_SINGLE");
  const [options, setOptions] = React.useState<QuestionOption[]>([]);
  const [timeLimit, setTimeLimit] = React.useState("");
  const [marks, setMarks] = React.useState("");
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!open) return;
    if (question) {
      setText(question.text);
      setType(question.type);
      setOptions(question.options.map((o) => ({ label: o.label, text: o.text, correct: o.correct })));
      setTimeLimit(str(question.timeLimitSecs));
      setMarks(str(question.marksOverride));
    } else {
      setText("");
      setType("MCQ_SINGLE");
      setOptions([
        { label: "A", text: "", correct: false },
        { label: "B", text: "", correct: false },
      ]);
      setTimeLimit("");
      setMarks("");
    }
    setError(null);
  }, [open, question]);

  function setOption(index: number, patch: Partial<QuestionOption>) {
    setOptions((current) => current.map((o, i) => (i === index ? { ...o, ...patch } : o)));
  }

  function toggleCorrect(index: number) {
    setOptions((current) => {
      if (type === "MCQ_SINGLE") {
        return current.map((o, i) => ({ ...o, correct: i === index }));
      }
      return current.map((o, i) => (i === index ? { ...o, correct: !o.correct } : o));
    });
  }

  function changeType(next: QuestionType) {
    setType(next);
    if (next === "TRUE_FALSE") {
      setOptions([
        { label: "A", text: "True", correct: true },
        { label: "B", text: "False", correct: false },
      ]);
    } else if (options.length < 2) {
      setOptions([
        { label: "A", text: "", correct: false },
        { label: "B", text: "", correct: false },
      ]);
    }
  }

  function submit(event: React.FormEvent) {
    event.preventDefault();
    const cleaned = options.map((o, i) => ({ ...o, label: o.label || LABELS[i] }));
    if (!text.trim()) return setError("Question text is required.");
    if (cleaned.length < 2) return setError("At least two options are required.");
    if (cleaned.some((o) => !o.text.trim())) return setError("Every option needs text.");
    const correctCount = cleaned.filter((o) => o.correct).length;
    if (correctCount === 0) return setError("Mark at least one option as correct.");
    if (type === "MCQ_SINGLE" && correctCount > 1) {
      return setError("Single-choice questions may have only one correct option.");
    }
    setError(null);

    const payload = {
      text: text.trim(),
      type,
      options: cleaned,
      timeLimitSecs: timeLimit ? Number(timeLimit) : null,
      marksOverride: marks ? Number(marks) : null,
    };

    const onError = (cause: unknown) =>
      toast({
        tone: "error",
        title: "Could not save question",
        description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
      });

    if (question) {
      updateQuestion.mutate(
        { questionId: question.id, body: payload },
        {
          onSuccess: () => {
            toast({ tone: "success", title: "Question updated" });
            onClose();
          },
          onError,
        },
      );
    } else {
      addQuestion.mutate(payload, {
        onSuccess: () => {
          toast({ tone: "success", title: "Question added" });
          onClose();
        },
        onError,
      });
    }
  }

  const busy = addQuestion.isPending || updateQuestion.isPending;

  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={question ? "Edit question" : "Add question"}
      description="Options are stored in bank order. Candidates never see the answer key."
      className="max-w-2xl"
      footer={
        <>
          <Button variant="outline" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button onClick={submit} disabled={busy}>
            {busy ? "Saving…" : question ? "Save question" : "Add question"}
          </Button>
        </>
      }
    >
      <form onSubmit={submit} className="space-y-4">
        {error ? <Alert tone="error">{error}</Alert> : null}
        <Field label="Question text">
          <Textarea value={text} onChange={(event) => setText(event.target.value)} required />
        </Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Type">
            <Select value={type} onChange={(event) => changeType(event.target.value as QuestionType)}>
              <option value="MCQ_SINGLE">Single choice</option>
              <option value="MCQ_MULTI">Multiple choice</option>
              <option value="TRUE_FALSE">True / False</option>
            </Select>
          </Field>
          <div className="grid grid-cols-2 gap-4">
            <Field label="Time limit (s)">
              <Input
                type="number"
                min={1}
                value={timeLimit}
                onChange={(event) => setTimeLimit(event.target.value)}
                placeholder="Default"
              />
            </Field>
            <Field label="Marks override">
              <Input
                type="number"
                min={0.1}
                step={0.5}
                value={marks}
                onChange={(event) => setMarks(event.target.value)}
                placeholder="Default"
              />
            </Field>
          </div>
        </div>

        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-sm font-medium text-slate-700">Options</span>
            <Button
              type="button"
              size="sm"
              variant="outline"
              disabled={options.length >= 6 || type === "TRUE_FALSE"}
              onClick={() =>
                setOptions((current) => [
                  ...current,
                  { label: LABELS[current.length] ?? "", text: "", correct: false },
                ])
              }
            >
              <Plus className="h-4 w-4" /> Add option
            </Button>
          </div>
          {options.map((option, index) => (
            <div key={index} className="flex items-center gap-2">
              <input
                type="checkbox"
                className="h-4 w-4 rounded border-slate-300"
                checked={option.correct}
                onChange={() => toggleCorrect(index)}
                title="Correct answer"
              />
              <Input
                className="w-14 text-center"
                value={option.label}
                onChange={(event) => setOption(index, { label: event.target.value })}
              />
              <Input
                value={option.text}
                onChange={(event) => setOption(index, { text: event.target.value })}
                placeholder={`Option ${LABELS[index] ?? index + 1}`}
              />
              <Button
                type="button"
                variant="ghost"
                size="sm"
                disabled={options.length <= 2 || type === "TRUE_FALSE"}
                onClick={() => setOptions((current) => current.filter((_, i) => i !== index))}
              >
                <Trash2 className="h-4 w-4" />
              </Button>
            </div>
          ))}
          <p className="text-xs text-slate-500">Tick the checkbox to mark a correct option.</p>
        </div>
      </form>
    </Dialog>
  );
}
