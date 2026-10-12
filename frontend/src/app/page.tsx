"use client";

import * as React from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { GraduationCap, ShieldCheck } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";

export default function HomePage() {
  const router = useRouter();
  const [token, setToken] = React.useState("");
  const [examId, setExamId] = React.useState("");

  function openInvite(event: React.FormEvent) {
    event.preventDefault();
    if (!token.trim()) return;
    const params = new URLSearchParams({ token: token.trim() });
    if (examId.trim()) params.set("examId", examId.trim());
    router.push(`/invite?${params.toString()}`);
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-4xl flex-col items-center justify-center gap-8 px-6 py-16">
      <header className="text-center">
        <h1 className="text-3xl font-bold tracking-tight text-slate-900">ChalkNBoard Assessment</h1>
        <p className="mt-2 text-sm text-slate-500">
          Online assessment platform — admin console and candidate exam runner.
        </p>
      </header>

      <div className="grid w-full gap-6 md:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <ShieldCheck className="h-5 w-5" /> Admin console
            </CardTitle>
            <CardDescription>Create exams, manage questions and candidates, review results.</CardDescription>
          </CardHeader>
          <CardContent>
            <Link
              href="/admin"
              className="inline-flex h-10 items-center justify-center rounded-md bg-slate-900 px-4 text-sm font-medium text-white transition-colors hover:bg-slate-800"
            >
              Open admin console
            </Link>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <GraduationCap className="h-5 w-5" /> Candidate access
            </CardTitle>
            <CardDescription>
              Candidates normally arrive from their invite email. You can also open an invite link manually.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={openInvite} className="space-y-3">
              <div className="space-y-1.5">
                <Label htmlFor="token">Invite token</Label>
                <Input
                  id="token"
                  value={token}
                  onChange={(event) => setToken(event.target.value)}
                  placeholder="Paste the invite token"
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="examId">Exam ID</Label>
                <Input
                  id="examId"
                  value={examId}
                  onChange={(event) => setExamId(event.target.value)}
                  placeholder="Exam UUID"
                />
              </div>
              <Button type="submit" variant="outline" className="w-full">
                Continue to exam
              </Button>
            </form>
          </CardContent>
        </Card>
      </div>
    </main>
  );
}
