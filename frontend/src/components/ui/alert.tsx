import * as React from "react";
import { AlertTriangle, CheckCircle2, Info, XCircle } from "lucide-react";
import { cn } from "@/lib/utils";

type Tone = "info" | "success" | "warning" | "error";

const tones: Record<Tone, { className: string; Icon: typeof Info }> = {
  info: { className: "border-blue-200 bg-blue-50 text-blue-800", Icon: Info },
  success: { className: "border-emerald-200 bg-emerald-50 text-emerald-800", Icon: CheckCircle2 },
  warning: { className: "border-amber-200 bg-amber-50 text-amber-800", Icon: AlertTriangle },
  error: { className: "border-red-200 bg-red-50 text-red-800", Icon: XCircle },
};

export function Alert({
  tone = "info",
  title,
  children,
  className,
}: {
  tone?: Tone;
  title?: string;
  children?: React.ReactNode;
  className?: string;
}) {
  const { className: toneClass, Icon } = tones[tone];
  return (
    <div className={cn("flex gap-3 rounded-md border p-3 text-sm", toneClass, className)} role="alert">
      <Icon className="mt-0.5 h-4 w-4 shrink-0" />
      <div className="space-y-1">
        {title ? <p className="font-medium">{title}</p> : null}
        {children ? <div className="text-sm/relaxed">{children}</div> : null}
      </div>
    </div>
  );
}
