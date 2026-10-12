import * as React from "react";
import { cn } from "@/lib/utils";
import type { ExamStatus } from "@/lib/types";

type Tone = "neutral" | "info" | "success" | "warning" | "danger";

const toneClasses: Record<Tone, string> = {
  neutral: "bg-slate-100 text-slate-700 border-slate-200",
  info: "bg-blue-50 text-blue-700 border-blue-200",
  success: "bg-emerald-50 text-emerald-700 border-emerald-200",
  warning: "bg-amber-50 text-amber-700 border-amber-200",
  danger: "bg-red-50 text-red-700 border-red-200",
};

const statusTones: Record<string, string> = {
  DRAFT: "bg-slate-100 text-slate-700 border-slate-200",
  PUBLISHED: "bg-blue-50 text-blue-700 border-blue-200",
  SCHEDULED: "bg-indigo-50 text-indigo-700 border-indigo-200",
  LIVE: "bg-emerald-50 text-emerald-700 border-emerald-200",
  PAUSED: "bg-amber-50 text-amber-700 border-amber-200",
  COMPLETED: "bg-slate-800 text-white border-slate-800",
  ARCHIVED: "bg-zinc-100 text-zinc-500 border-zinc-200",
};

export function Badge({
  className,
  children,
  tone,
  ...props
}: React.HTMLAttributes<HTMLSpanElement> & { tone?: Tone }) {
  return (
    <span
      className={cn(
        "inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium",
        tone ? toneClasses[tone] : undefined,
        className,
      )}
      {...props}
    >
      {children}
    </span>
  );
}

export function StatusBadge({ status }: { status: ExamStatus | string }) {
  return (
    <Badge className={cn(statusTones[status] ?? toneClasses.neutral)}>{status}</Badge>
  );
}
