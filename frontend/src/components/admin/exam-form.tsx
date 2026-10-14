"use client";

import * as React from "react";
import { Button } from "@/components/ui/button";
import { Field, Input, Select, Textarea, Toggle } from "@/components/ui/input";
import { Alert } from "@/components/ui/alert";
import { toLocalInputValue, fromLocalInputValue } from "@/lib/format";
import type { ExamConfig, ExamResponse, ExamType, TimerMode } from "@/lib/types";

export interface ExamFormValues {
  name: string;
  examType: ExamType;
  instructions: string;
  config: ExamConfig;
  windowStart: string;
  windowEnd: string;
}

function defaults(): ExamFormValues {
  return {
    name: "",
    examType: "MOCK",
    instructions: "",
    config: {
      umbrellaDurationSecs: 3600,
      defaultQuestionSecs: 60,
      marksPerCorrect: 1,
      showScoreToCandidate: true,
      showCorrectAnswers: false,
      randomizeQuestions: true,
      randomizeOptions: true,
      allowRecovery: true,
      maxRecoveryAttempts: 1,
      graceWindowSecs: 300,
      disconnectTimeoutSecs: 120,
      sendReminder: true,
      timerMode: "QUESTION" as TimerMode,
    },
    windowStart: "",
    windowEnd: "",
  };
}

function fromExam(exam: ExamResponse): ExamFormValues {
  return {
    name: exam.name,
    examType: exam.examType,
    instructions: exam.instructions ?? "",
    config: { ...exam.config },
    windowStart: toLocalInputValue(exam.windowStartAt),
    windowEnd: toLocalInputValue(exam.windowEndAt),
  };
}

export function ExamForm({
  initial,
  submitting,
  submitLabel,
  onSubmit,
}: {
  initial?: ExamResponse;
  submitting: boolean;
  submitLabel: string;
  onSubmit: (values: ExamFormValues) => void;
}) {
  const [values, setValues] = React.useState<ExamFormValues>(initial ? fromExam(initial) : defaults());
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (initial) setValues(fromExam(initial));
  }, [initial]);

  function setConfig<K extends keyof ExamConfig>(key: K, value: ExamConfig[K]) {
    setValues((current) => ({ ...current, config: { ...current.config, [key]: value } }));
  }

  function submit(event: React.FormEvent) {
    event.preventDefault();
    const start = fromLocalInputValue(values.windowStart);
    const end = fromLocalInputValue(values.windowEnd);
    if (!start || !end) {
      setError("A start and end time are required to publish an exam.");
      return;
    }
    if (new Date(end) <= new Date(start)) {
      setError("The window end must be after the start.");
      return;
    }
    if (values.config.umbrellaDurationSecs < 300) {
      setError("Umbrella duration must be at least 5 minutes (300 seconds).");
      return;
    }
    if (values.config.graceWindowSecs < 60) {
      setError("Grace window must be at least 60 seconds.");
      return;
    }
    if (values.config.timerMode !== "EXAM" && values.config.defaultQuestionSecs <= 0) {
      setError("Default question time must be greater than zero.");
      return;
    }
    if (values.config.marksPerCorrect <= 0) {
      setError("Marks per correct answer must be greater than zero.");
      return;
    }
    setError(null);
    onSubmit({ ...values, windowStart: values.windowStart, windowEnd: values.windowEnd });
  }

  return (
    <form onSubmit={submit} className="space-y-8">
      {error ? <Alert tone="error">{error}</Alert> : null}

      <section className="space-y-4">
        <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">Basics</h2>
        <Field label="Exam name">
          <Input
            value={values.name}
            onChange={(event) => setValues((c) => ({ ...c, name: event.target.value }))}
            placeholder="Midterm — Data Structures"
            required
          />
        </Field>
        <Field label="Exam type">
          <Select
            value={values.examType}
            onChange={(event) => setValues((c) => ({ ...c, examType: event.target.value as ExamType }))}
          >
            <option value="MOCK">Mock</option>
            <option value="FINAL">Final</option>
          </Select>
        </Field>
        <Field label="Instructions" hint="Shown to candidates before and during the exam.">
          <Textarea
            value={values.instructions}
            onChange={(event) => setValues((c) => ({ ...c, instructions: event.target.value }))}
            placeholder="Read every question carefully. Do not refresh the page."
          />
        </Field>
      </section>

      <section className="space-y-4">
        <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">Window</h2>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Opens at" hint="Publishing requires a future start time.">
            <Input
              type="datetime-local"
              value={values.windowStart}
              onChange={(event) => setValues((c) => ({ ...c, windowStart: event.target.value }))}
              required
            />
          </Field>
          <Field label="Closes at">
            <Input
              type="datetime-local"
              value={values.windowEnd}
              onChange={(event) => setValues((c) => ({ ...c, windowEnd: event.target.value }))}
              required
            />
          </Field>
        </div>
      </section>

      <section className="space-y-4">
        <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">Timing & scoring</h2>
        <Field
          label="Timer mode"
          hint={
            values.config.timerMode === "EXAM"
              ? "Candidates see a single exam countdown and can navigate freely between questions."
              : "Each question has its own countdown. Candidates move forward only — no going back."
          }
        >
          <Select
            value={values.config.timerMode ?? "QUESTION"}
            onChange={(e) => setConfig("timerMode", e.target.value as TimerMode)}
          >
            <option value="QUESTION">Question timer (per-question, sequential)</option>
            <option value="EXAM">Exam timer (total exam clock, free navigation)</option>
          </Select>
        </Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Umbrella duration (seconds)" hint="Whole-exam countdown. Minimum 300.">
            <Input
              type="number"
              min={300}
              value={values.config.umbrellaDurationSecs}
              onChange={(event) => setConfig("umbrellaDurationSecs", Number(event.target.value))}
            />
          </Field>
          {values.config.timerMode !== "EXAM" ? (
            <Field label="Default question time (seconds)">
              <Input
                type="number"
                min={1}
                value={values.config.defaultQuestionSecs}
                onChange={(event) => setConfig("defaultQuestionSecs", Number(event.target.value))}
              />
            </Field>
          ) : null}
          <Field label="Marks per correct answer">
            <Input
              type="number"
              min={0.1}
              step={0.5}
              value={values.config.marksPerCorrect}
              onChange={(event) => setConfig("marksPerCorrect", Number(event.target.value))}
            />
          </Field>
          <Field label="Grace window (seconds)" hint="Reconnect grace. Minimum 60.">
            <Input
              type="number"
              min={60}
              value={values.config.graceWindowSecs}
              onChange={(event) => setConfig("graceWindowSecs", Number(event.target.value))}
            />
          </Field>
          <Field label="Max recovery attempts" hint="Between 1 and 3.">
            <Input
              type="number"
              min={1}
              max={3}
              value={values.config.maxRecoveryAttempts}
              onChange={(event) => setConfig("maxRecoveryAttempts", Number(event.target.value))}
            />
          </Field>
          <Field label="Disconnect timeout (seconds)">
            <Input
              type="number"
              min={0}
              value={values.config.disconnectTimeoutSecs}
              onChange={(event) => setConfig("disconnectTimeoutSecs", Number(event.target.value))}
            />
          </Field>
        </div>
      </section>

      <section className="space-y-4">
        <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">Delivery & behaviour</h2>
        <div className="grid gap-4 sm:grid-cols-2">
          <Toggle
            label="Randomize question order"
            checked={values.config.randomizeQuestions}
            onChange={(v) => setConfig("randomizeQuestions", v)}
          />
          <Toggle
            label="Randomize options"
            checked={values.config.randomizeOptions}
            onChange={(v) => setConfig("randomizeOptions", v)}
          />
          <Toggle
            label="Show score to candidate"
            checked={values.config.showScoreToCandidate}
            onChange={(v) => setConfig("showScoreToCandidate", v)}
          />
          <Toggle
            label="Show correct answers"
            checked={values.config.showCorrectAnswers}
            onChange={(v) => setConfig("showCorrectAnswers", v)}
          />
          <Toggle
            label="Allow recovery"
            checked={values.config.allowRecovery}
            onChange={(v) => setConfig("allowRecovery", v)}
          />
          <Toggle
            label="Send reminder email"
            checked={values.config.sendReminder}
            onChange={(v) => setConfig("sendReminder", v)}
          />
        </div>
      </section>

      <div className="flex justify-end gap-2 border-t border-slate-100 pt-5">
        <Button type="submit" disabled={submitting}>
          {submitting ? "Saving…" : submitLabel}
        </Button>
      </div>
    </form>
  );
}
