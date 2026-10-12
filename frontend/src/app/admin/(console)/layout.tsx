"use client";

import * as React from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { GraduationCap, LogOut } from "lucide-react";
import { useAuth } from "@/lib/auth";
import { getTenantSubdomain } from "@/lib/api";
import { Button } from "@/components/ui/button";
import { FullPageSpinner } from "@/components/ui/spinner";

export default function AdminConsoleLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const { status, logout } = useAuth();
  const [tenant, setTenant] = React.useState("");

  React.useEffect(() => {
    setTenant(getTenantSubdomain());
  }, []);

  React.useEffect(() => {
    if (status === "anonymous") {
      router.replace("/admin/login");
    }
  }, [status, router]);

  if (status !== "authenticated") {
    return <FullPageSpinner label="Checking your session…" />;
  }

  async function onLogout() {
    await logout();
    router.replace("/admin/login");
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="sticky top-0 z-40 border-b border-slate-200 bg-white">
        <div className="mx-auto flex h-14 max-w-6xl items-center justify-between px-6">
          <Link href="/admin" className="flex items-center gap-2 font-semibold text-slate-900">
            <GraduationCap className="h-5 w-5" />
            ChalkNBoard
            <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-normal text-slate-500">
              {tenant || "—"}
            </span>
          </Link>
          <Button variant="ghost" size="sm" onClick={onLogout}>
            <LogOut className="h-4 w-4" /> Sign out
          </Button>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-6 py-8">{children}</main>
    </div>
  );
}
