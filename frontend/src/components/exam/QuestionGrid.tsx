"use client";

import * as React from "react";
import { cn } from "@/lib/utils";

type QuestionState = "unanswered" | "answered" | "skipped" | "current";

interface Props {
  total: number;
  currentIndex: number;
  /** Map<questionId, state> — server-seeded */
  questionStateById: Map<string, "answered" | "skipped">;
  /** Map<index, questionId> — built as questions are loaded */
  questionIdByIndex: Map<number, string>;
  onNavigate: (index: number) => void;
  disabled?: boolean;
}

function stateOf(
  index: number,
  currentIndex: number,
  questionStateById: Map<string, "answered" | "skipped">,
  questionIdByIndex: Map<number, string>,
): QuestionState {
  if (index === currentIndex) return "current";
  const id = questionIdByIndex.get(index);
  if (!id) return "unanswered";
  return questionStateById.get(id) ?? "unanswered";
}

export function QuestionGrid({
  total,
  currentIndex,
  questionStateById,
  questionIdByIndex,
  onNavigate,
  disabled,
}: Props) {
  return (
    <div className="mb-5">
      <p className="mb-2 text-xs font-medium uppercase tracking-wide text-slate-500">
        Questions
      </p>
      <div className="flex flex-wrap gap-2">
        {Array.from({ length: total }, (_, i) => {
          const state = stateOf(i, currentIndex, questionStateById, questionIdByIndex);
          return (
            <button
              key={i}
              type="button"
              disabled={disabled}
              onClick={() => onNavigate(i)}
              title={`Question ${i + 1}`}
              className={cn(
                "flex h-9 w-9 shrink-0 items-center justify-center rounded-md border text-xs font-semibold transition",
                state === "current" &&
                  "border-slate-900 bg-slate-900 text-white shadow-sm",
                state === "answered" &&
                  "border-emerald-500 bg-emerald-50 text-emerald-700 hover:bg-emerald-100",
                state === "skipped" &&
                  "border-amber-400 bg-amber-50 text-amber-700 hover:bg-amber-100",
                state === "unanswered" &&
                  "border-slate-300 bg-white text-slate-600 hover:border-slate-400 hover:bg-slate-50",
                disabled && "opacity-50 cursor-not-allowed",
              )}
            >
              {i + 1}
            </button>
          );
        })}
      </div>
      <div className="mt-2 flex items-center gap-4 text-xs text-slate-500">
        <span className="flex items-center gap-1">
          <span className="inline-block h-3 w-3 rounded-sm border border-emerald-500 bg-emerald-50" />
          Answered
        </span>
        <span className="flex items-center gap-1">
          <span className="inline-block h-3 w-3 rounded-sm border border-amber-400 bg-amber-50" />
          Skipped
        </span>
        <span className="flex items-center gap-1">
          <span className="inline-block h-3 w-3 rounded-sm border border-slate-300 bg-white" />
          Not visited
        </span>
      </div>
    </div>
  );
}
