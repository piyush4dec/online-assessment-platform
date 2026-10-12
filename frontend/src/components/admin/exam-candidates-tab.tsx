"use client";

import * as React from "react";
import { Copy, Download, Plus, Trash2, Upload } from "lucide-react";
import { ApiError, api } from "@/lib/api";
import { useAddCandidate, useCandidates, useDeleteCandidate, useUploadCandidates } from "@/lib/hooks/use-online-assessment";
import { EXAM_BASE_URL } from "@/lib/constants";
import { formatDateTime } from "@/lib/format";
import { useToast } from "@/components/ui/toast";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/input";
import { Dialog } from "@/components/ui/dialog";
import { Card, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Alert } from "@/components/ui/alert";
import { FullPageSpinner } from "@/components/ui/spinner";
import { EmptyRow, TBody, TD, TH, THead, Table, TR } from "@/components/ui/table";
import type { CandidateResponse } from "@/lib/types";

function inviteLink(inviteToken: string, examId: string): string {
  const params = new URLSearchParams({ token: inviteToken, examId });
  return `${EXAM_BASE_URL}/invite?${params.toString()}`;
}

export function ExamCandidatesTab({ examId }: { examId: string }) {
  const candidates = useCandidates(examId);
  const deleteCandidate = useDeleteCandidate(examId);
  const uploadCandidates = useUploadCandidates(examId);
  const { toast } = useToast();

  const [dialogOpen, setDialogOpen] = React.useState(false);
  const fileRef = React.useRef<HTMLInputElement>(null);

  const anyMissingToken = candidates.data?.some((c) => !c.inviteToken) ?? false;

  function onDelete(candidate: CandidateResponse) {
    if (!window.confirm(`Remove ${candidate.firstName} ${candidate.lastName} from this exam?`)) return;
    deleteCandidate.mutate(candidate.id, {
      onSuccess: () => toast({ tone: "success", title: "Candidate removed" }),
      onError: (cause) =>
        toast({
          tone: "error",
          title: "Could not remove candidate",
          description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
        }),
    });
  }

  function onUpload(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;
    uploadCandidates.mutate(file, {
      onSuccess: (result) =>
        toast({
          tone: result.errors.length ? "warning" : "success",
          title: `Registered ${result.registered}, skipped ${result.skipped}`,
          description: result.errors.slice(0, 3).join("; ") || undefined,
        }),
      onError: (cause) =>
        toast({
          tone: "error",
          title: "Upload failed",
          description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
        }),
    });
    event.target.value = "";
  }

  async function downloadTemplate() {
    try {
      await api.download(`/api/v1/exams/${examId}/candidates/template`, "candidate-template.csv");
    } catch {
      toast({ tone: "error", title: "Could not download template" });
    }
  }

  function copyLink(candidate: CandidateResponse) {
    if (!candidate.inviteToken) return;
    navigator.clipboard
      .writeText(inviteLink(candidate.inviteToken, examId))
      .then(() => toast({ tone: "success", title: "Invite link copied" }))
      .catch(() => toast({ tone: "error", title: "Could not copy link" }));
  }

  return (
    <Card>
      <CardContent className="space-y-4 p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-semibold text-slate-900">Candidates</h2>
            <p className="text-sm text-slate-500">
              Invite tokens are assigned when the exam is published and the invitation batch runs.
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
              disabled={uploadCandidates.isPending}
            >
              <Upload className="h-4 w-4" /> {uploadCandidates.isPending ? "Uploading…" : "Import CSV"}
            </Button>
            <input ref={fileRef} type="file" accept=".csv,text/csv" hidden onChange={onUpload} />
            <Button size="sm" onClick={() => setDialogOpen(true)}>
              <Plus className="h-4 w-4" /> Add candidate
            </Button>
          </div>
        </div>

        {anyMissingToken ? (
          <Alert tone="info">
            Some candidates do not have invite tokens yet. Publish the exam to assign and send invitations.
          </Alert>
        ) : null}

        {candidates.isError ? (
          <Alert tone="error">
            {candidates.error instanceof ApiError
              ? `${candidates.error.code}: ${candidates.error.message}`
              : "Could not load candidates."}
          </Alert>
        ) : null}

        {candidates.isLoading ? (
          <FullPageSpinner label="Loading candidates…" />
        ) : (
          <Table>
            <THead>
              <TR>
                <TH>Name</TH>
                <TH>Email</TH>
                <TH>Roll</TH>
                <TH>Section</TH>
                <TH>Status</TH>
                <TH>Invite sent</TH>
                <TH className="text-right">Actions</TH>
              </TR>
            </THead>
            <TBody>
              {candidates.data && candidates.data.length > 0 ? (
                candidates.data.map((candidate) => (
                  <TR key={candidate.id}>
                    <TD className="font-medium text-slate-900">
                      {candidate.firstName} {candidate.lastName}
                    </TD>
                    <TD>{candidate.email}</TD>
                    <TD>{candidate.rollNumber ?? "—"}</TD>
                    <TD>{candidate.section ?? "—"}</TD>
                    <TD>
                      <Badge>{candidate.status}</Badge>
                    </TD>
                    <TD className="text-xs text-slate-500">
                      {candidate.inviteSentAt ? formatDateTime(candidate.inviteSentAt) : "Not sent"}
                    </TD>
                    <TD>
                      <div className="flex justify-end gap-1">
                        <Button
                          variant="ghost"
                          size="sm"
                          disabled={!candidate.inviteToken}
                          onClick={() => copyLink(candidate)}
                          title={candidate.inviteToken ? "Copy invite link" : "Token not assigned yet"}
                        >
                          <Copy className="h-4 w-4" />
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() => onDelete(candidate)}
                          disabled={deleteCandidate.isPending}
                        >
                          <Trash2 className="h-4 w-4" />
                        </Button>
                      </div>
                    </TD>
                  </TR>
                ))
              ) : (
                <EmptyRow colSpan={7} message="No candidates yet. Add one or import a CSV." />
              )}
            </TBody>
          </Table>
        )}
      </CardContent>

      <AddCandidateDialog open={dialogOpen} onClose={() => setDialogOpen(false)} examId={examId} />
    </Card>
  );
}

function AddCandidateDialog({
  open,
  onClose,
  examId,
}: {
  open: boolean;
  onClose: () => void;
  examId: string;
}) {
  const addCandidate = useAddCandidate(examId);
  const { toast } = useToast();
  const [firstName, setFirstName] = React.useState("");
  const [lastName, setLastName] = React.useState("");
  const [email, setEmail] = React.useState("");
  const [rollNumber, setRollNumber] = React.useState("");
  const [section, setSection] = React.useState("");

  React.useEffect(() => {
    if (!open) {
      setFirstName("");
      setLastName("");
      setEmail("");
      setRollNumber("");
      setSection("");
    }
  }, [open]);

  function submit() {
    addCandidate.mutate(
      {
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        email: email.trim(),
        rollNumber: rollNumber.trim() || null,
        section: section.trim() || null,
      },
      {
        onSuccess: () => {
          toast({ tone: "success", title: "Candidate added" });
          onClose();
        },
        onError: (cause) =>
          toast({
            tone: "error",
            title: "Could not add candidate",
            description: cause instanceof ApiError ? `${cause.code}: ${cause.message}` : undefined,
          }),
      },
    );
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      title="Add candidate"
      description="Register a single candidate for this exam."
      footer={
        <>
          <Button variant="outline" onClick={onClose} disabled={addCandidate.isPending}>
            Cancel
          </Button>
          <Button onClick={submit} disabled={addCandidate.isPending}>
            {addCandidate.isPending ? "Adding…" : "Add candidate"}
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="First name">
            <Input value={firstName} onChange={(event) => setFirstName(event.target.value)} required />
          </Field>
          <Field label="Last name">
            <Input value={lastName} onChange={(event) => setLastName(event.target.value)} required />
          </Field>
        </div>
        <Field label="Email">
          <Input type="email" value={email} onChange={(event) => setEmail(event.target.value)} required />
        </Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Roll number">
            <Input value={rollNumber} onChange={(event) => setRollNumber(event.target.value)} />
          </Field>
          <Field label="Section">
            <Input value={section} onChange={(event) => setSection(event.target.value)} />
          </Field>
        </div>
      </div>
    </Dialog>
  );
}
