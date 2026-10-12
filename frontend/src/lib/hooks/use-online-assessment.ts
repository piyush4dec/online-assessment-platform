"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api";
import { useAuth } from "../auth";
import type {
  CandidateRequest,
  CreateExamRequest,
  ExamStatus,
  QuestionRequest,
  ReportType,
  UpdateExamRequest,
} from "../types";

const keys = {
  exams: (status?: ExamStatus) => ["exams", status ?? "all"] as const,
  exam: (examId: string) => ["exam", examId] as const,
  questions: (examId: string) => ["questions", examId] as const,
  candidates: (examId: string) => ["candidates", examId] as const,
  summary: (examId: string) => ["summary", examId] as const,
  ranklist: (examId: string, page: number) => ["ranklist", examId, page] as const,
  questionAnalysis: (examId: string) => ["questionAnalysis", examId] as const,
  candidateResult: (sessionId: string) => ["candidateResult", sessionId] as const,
};

export function useExams(status?: ExamStatus) {
  const { status: authStatus } = useAuth();
  return useQuery({
    queryKey: keys.exams(status),
    queryFn: () => api.listExams(status),
    enabled: authStatus === "authenticated",
  });
}

export function useExam(examId: string) {
  const { status: authStatus } = useAuth();
  return useQuery({
    queryKey: keys.exam(examId),
    queryFn: () => api.getExam(examId),
    enabled: authStatus === "authenticated" && Boolean(examId),
  });
}

export function useCreateExam() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateExamRequest) => api.createExam(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["exams"] }),
  });
}

export function useUpdateExam(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: UpdateExamRequest) => api.updateExam(examId, body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.exam(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useExamAction(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (action: "publish" | "pause" | "resume" | "force-close" | "archive") =>
      api.examAction(examId, action),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.exam(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useQuestions(examId: string) {
  const { status: authStatus } = useAuth();
  return useQuery({
    queryKey: keys.questions(examId),
    queryFn: () => api.listQuestions(examId),
    enabled: authStatus === "authenticated" && Boolean(examId),
  });
}

export function useAddQuestion(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: QuestionRequest) => api.addQuestion(examId, body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.questions(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useUpdateQuestion(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ questionId, body }: { questionId: string; body: QuestionRequest }) =>
      api.updateQuestion(examId, questionId, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: keys.questions(examId) }),
  });
}

export function useDeleteQuestion(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (questionId: string) => api.deleteQuestion(examId, questionId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.questions(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useImportQuestions(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => api.importQuestions(examId, file),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.questions(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useCandidates(examId: string) {
  const { status: authStatus } = useAuth();
  return useQuery({
    queryKey: keys.candidates(examId),
    queryFn: () => api.listCandidates(examId),
    enabled: authStatus === "authenticated" && Boolean(examId),
  });
}

export function useAddCandidate(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CandidateRequest) => api.addCandidate(examId, body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.candidates(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useDeleteCandidate(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (candidateId: string) => api.deleteCandidate(examId, candidateId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.candidates(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useUploadCandidates(examId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => api.uploadCandidates(examId, file),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: keys.candidates(examId) });
      queryClient.invalidateQueries({ queryKey: ["exams"] });
    },
  });
}

export function useExamSummary(examId: string) {
  const { status: authStatus } = useAuth();
  return useQuery({
    queryKey: keys.summary(examId),
    queryFn: () => api.examSummary(examId),
    enabled: authStatus === "authenticated" && Boolean(examId),
  });
}

export function useRankList(examId: string, page: number, size = 20) {
  const { status: authStatus } = useAuth();
  return useQuery({
    queryKey: keys.ranklist(examId, page),
    queryFn: () => api.rankList(examId, page, size),
    enabled: authStatus === "authenticated" && Boolean(examId),
    placeholderData: (previous) => previous,
  });
}

export function useQuestionAnalysis(examId: string) {
  const { status: authStatus } = useAuth();
  return useQuery({
    queryKey: keys.questionAnalysis(examId),
    queryFn: () => api.questionAnalysis(examId),
    enabled: authStatus === "authenticated" && Boolean(examId),
  });
}

export function useRequestExport(examId: string) {
  return useMutation({
    mutationFn: (type: ReportType) => api.requestExport(examId, type),
  });
}

export function useCandidateResult(sessionId: string, token: string, enabled: boolean) {
  return useQuery({
    queryKey: keys.candidateResult(sessionId),
    queryFn: () => api.candidateResult(sessionId, token),
    enabled: enabled && Boolean(sessionId) && Boolean(token),
    retry: false,
  });
}
