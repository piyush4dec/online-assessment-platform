import * as React from "react";
import { cn } from "@/lib/utils";

type BeadState = "unanswered" | "answered" | "skipped" | "current";

interface QuestionBeadsProps {
  total: number;
  currentIndex: number;
  /** question ID → "answered" | "skipped" */
  questionStateById: Map<string, "answered" | "skipped">;
  /** question index (0-based) → question ID */
  questionIdByIndex: Map<number, string>;
}

const beadStyles: Record<BeadState, string> = {
  current:    "bg-slate-900 text-white border-slate-900 ring-2 ring-offset-1 ring-slate-400 scale-110",
  answered:   "bg-emerald-500 text-white border-emerald-500",
  skipped:    "bg-amber-400 text-white border-amber-400",
  unanswered: "bg-white text-slate-400 border-slate-300",
};

function stateOf(
  index: number,
  currentIndex: number,
  questionIdByIndex: Map<number, string>,
  questionStateById: Map<string, "answered" | "skipped">,
): BeadState {
  if (index === currentIndex) return "current";
  const id = questionIdByIndex.get(index);
  if (id) {
    const s = questionStateById.get(id);
    if (s) return s;
  }
  return "unanswered";
}

export function QuestionBeads({
  total,
  currentIndex,
  questionStateById,
  questionIdByIndex,
}: QuestionBeadsProps) {
  return (
    <div className="mb-5 flex items-center gap-1.5 overflow-x-auto pb-1" aria-label="Question progress">
      {Array.from({ length: total }, (_, i) => {
        const state = stateOf(i, currentIndex, questionIdByIndex, questionStateById);
        return (
          <div
            key={i}
            title={`Q${i + 1}: ${state}`}
            className={cn(
              "flex h-7 w-7 shrink-0 items-center justify-center rounded-full border text-[11px] font-semibold transition-all",
              beadStyles[state],
            )}
          >
            {i + 1}
          </div>
        );
      })}
      {/* Legend */}
      <div className="ml-3 flex shrink-0 items-center gap-3 text-[10px] text-slate-400">
        <span className="flex items-center gap-1"><span className="inline-block h-2.5 w-2.5 rounded-full bg-emerald-500" /> Answered</span>
        <span className="flex items-center gap-1"><span className="inline-block h-2.5 w-2.5 rounded-full bg-amber-400" /> Skipped</span>
        <span className="flex items-center gap-1"><span className="inline-block h-2.5 w-2.5 rounded-full border border-slate-300 bg-white" /> Pending</span>
      </div>
    </div>
  );
}
