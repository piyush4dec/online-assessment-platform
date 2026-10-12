"use client";

import * as React from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { KeyRound } from "lucide-react";
import { ApiError, api, getTenantSubdomain, setTenantSubdomain } from "@/lib/api";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/input";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Alert } from "@/components/ui/alert";

function ForgotPasswordInner() {
  const searchParams = useSearchParams();
  const [email, setEmail] = React.useState("");
  const [tenant, setTenant] = React.useState("stxaviers");
  const [resetToken, setResetToken] = React.useState(searchParams.get("token") ?? "");
  const [newPassword, setNewPassword] = React.useState("");
  const [message, setMessage] = React.useState<{ tone: "success" | "error"; text: string } | null>(null);
  const [busy, setBusy] = React.useState(false);

  React.useEffect(() => {
    setTenant(getTenantSubdomain());
  }, []);

  async function requestReset(event: React.FormEvent) {
    event.preventDefault();
    setBusy(true);
    setMessage(null);
    try {
      setTenantSubdomain(tenant.trim());
      await api.requestPasswordReset(email.trim());
      setMessage({
        tone: "success",
        text: "If that address exists, a reset link has been sent. Check the backend logs when SMTP is not configured.",
      });
    } catch (cause) {
      setMessage({ tone: "error", text: describe(cause) });
    } finally {
      setBusy(false);
    }
  }

  async function confirmReset(event: React.FormEvent) {
    event.preventDefault();
    setBusy(true);
    setMessage(null);
    try {
      setTenantSubdomain(tenant.trim());
      await api.confirmPasswordReset(resetToken.trim(), newPassword);
      setMessage({ tone: "success", text: "Password updated. You can now sign in." });
    } catch (cause) {
      setMessage({ tone: "error", text: describe(cause) });
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-md flex-col justify-center px-6 py-16">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <KeyRound className="h-5 w-5" /> Reset password
          </CardTitle>
          <CardDescription>Request a reset link, or set a new password with a reset token.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-8">
          {message ? <Alert tone={message.tone}>{message.text}</Alert> : null}

          <form onSubmit={requestReset} className="space-y-4">
            <Field label="Institution subdomain">
              <Input value={tenant} onChange={(event) => setTenant(event.target.value)} placeholder="stxaviers" />
            </Field>
            <Field label="Email">
              <Input
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="admin@example.com"
                required
              />
            </Field>
            <Button type="submit" variant="outline" className="w-full" disabled={busy}>
              Send reset link
            </Button>
          </form>

          <form onSubmit={confirmReset} className="space-y-4 border-t border-slate-100 pt-6">
            <Field label="Reset token" hint="From the reset email / backend log.">
              <Input value={resetToken} onChange={(event) => setResetToken(event.target.value)} required />
            </Field>
            <Field label="New password" hint="At least 8 characters.">
              <Input
                type="password"
                value={newPassword}
                onChange={(event) => setNewPassword(event.target.value)}
                minLength={8}
                required
              />
            </Field>
            <Button type="submit" className="w-full" disabled={busy}>
              Set new password
            </Button>
          </form>

          <div className="text-center text-sm">
            <Link href="/admin/login" className="text-slate-500 underline-offset-4 hover:underline">
              Back to sign in
            </Link>
          </div>
        </CardContent>
      </Card>
    </main>
  );
}

function describe(cause: unknown): string {
  if (cause instanceof ApiError) {
    return `${cause.code}: ${cause.message}`;
  }
  return "Something went wrong. Please try again.";
}

export default function ForgotPasswordPage() {
  return (
    <React.Suspense fallback={null}>
      <ForgotPasswordInner />
    </React.Suspense>
  );
}
