import {
  ADMIN_TOKEN_KEY,
  API_BASE_URL,
  TENANT_STORAGE_KEY,
  TENANT_SUBDOMAIN,
} from "./constants";
import type {
  AccessTokenResponse,
  ApiErrorBody,
  CandidateRequest,
  CandidateResponse,
  CandidateResultResponse,
  CreateExamRequest,
  CsvImportResult,
  CsvUploadResult,
  ExamResponse,
  ExamStatus,
  ExamSummaryResponse,
  PageResult,
  QuestionAnalysisEntry,
  QuestionRequest,
  QuestionResponse,
  RankListEntry,
  ReportExportResponse,
  ReportExportStatus,
  ReportType,
  NavigateQuestionResponse,
  SessionStatusResponse,
  StartSessionResponse,
  SubmitAnswerResponse,
  UpdateExamRequest,
  VerifySessionResponse,
} from "./types";

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly traceId?: string;

  constructor(status: number, code: string, message: string, traceId?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.traceId = traceId;
  }
}

let accessToken: string | null = null;
// Deduplicates concurrent refresh calls — only one in-flight at a time.
let _refreshPromise: Promise<string> | null = null;

export function setAccessToken(token: string | null): void {
  accessToken = token;
}

export function getAccessToken(): string | null {
  return accessToken;
}

export function getTenantSubdomain(): string {
  if (typeof window === "undefined") {
    return TENANT_SUBDOMAIN;
  }
  return window.localStorage.getItem(TENANT_STORAGE_KEY) ?? TENANT_SUBDOMAIN;
}

export function setTenantSubdomain(subdomain: string): void {
  if (typeof window !== "undefined") {
    window.localStorage.setItem(TENANT_STORAGE_KEY, subdomain);
  }
}

interface RequestOptions {
  method?: string;
  body?: unknown;
  formData?: FormData;
  token?: string | null;
  credentials?: RequestCredentials;
  anonymous?: boolean;
  /** Internal flag — prevents infinite refresh-retry loops. */
  _retry?: boolean;
}

async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers: Record<string, string> = {
    "X-Tenant-Subdomain": getTenantSubdomain(),
  };
  if (!options.formData && options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  const token = options.token === undefined ? accessToken : options.token;
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: options.method ?? "GET",
    headers,
    credentials: options.credentials ?? "omit",
    body: options.formData
      ? options.formData
      : options.body !== undefined
        ? JSON.stringify(options.body)
        : undefined,
  });

  if (response.status === 204 || response.headers.get("content-length") === "0") {
    return undefined as T;
  }

  const text = await response.text();
  const payload = text ? (JSON.parse(text) as unknown) : undefined;

  if (!response.ok) {
    const envelope = payload as ApiErrorBody | undefined;
    const code = envelope?.error?.code ?? `HTTP_${response.status}`;
    const message = envelope?.error?.message ?? response.statusText;
    const err = new ApiError(response.status, code, message, envelope?.error?.traceId);

    // Silently refresh the access token on TOKEN_EXPIRED and retry once.
    // anonymous endpoints (login, refresh itself) are never retried to avoid loops.
    if (
      response.status === 401 &&
      code === "TOKEN_EXPIRED" &&
      !options.anonymous &&
      !options._retry
    ) {
      try {
        if (!_refreshPromise) {
          _refreshPromise = request<AccessTokenResponse>("/api/v1/auth/refresh", {
            method: "POST",
            credentials: "include",
            anonymous: true,
          }).then((r) => {
            accessToken = r.accessToken;
            if (typeof window !== "undefined") {
              window.sessionStorage.setItem(ADMIN_TOKEN_KEY, r.accessToken);
            }
            return r.accessToken;
          }).finally(() => {
            _refreshPromise = null;
          });
        }
        const newToken = await _refreshPromise;
        return request<T>(path, { ...options, token: newToken, _retry: true });
      } catch {
        // Refresh failed — fall through and throw the original 401 error.
      }
    }

    throw err;
  }

  return payload as T;
}

export const api = {
  base: API_BASE_URL,
  request,

  // ── Auth ────────────────────────────────────────────────────
  login(email: string, password: string) {
    return request<AccessTokenResponse>("/api/v1/auth/login", {
      method: "POST",
      body: { email, password },
      credentials: "include",
      anonymous: true,
    });
  },

  refresh() {
    return request<AccessTokenResponse>("/api/v1/auth/refresh", {
      method: "POST",
      credentials: "include",
      anonymous: true,
    });
  },

  logout() {
    return request<void>("/api/v1/auth/logout", {
      method: "POST",
      credentials: "include",
    });
  },

  requestPasswordReset(email: string) {
    return request<void>("/api/v1/auth/request-password-reset", {
      method: "POST",
      body: { email },
      anonymous: true,
    });
  },

  confirmPasswordReset(token: string, newPassword: string) {
    return request<void>("/api/v1/auth/reset-password", {
      method: "POST",
      body: { token, newPassword },
      anonymous: true,
    });
  },

  // ── Exams ───────────────────────────────────────────────────
  listExams(status?: ExamStatus) {
    const query = status ? `?status=${status}` : "";
    return request<ExamResponse[]>(`/api/v1/exams${query}`);
  },

  getExam(examId: string) {
    return request<ExamResponse>(`/api/v1/exams/${examId}`);
  },

  createExam(body: CreateExamRequest) {
    return request<ExamResponse>("/api/v1/exams", { method: "POST", body });
  },

  updateExam(examId: string, body: UpdateExamRequest) {
    return request<ExamResponse>(`/api/v1/exams/${examId}`, { method: "PUT", body });
  },

  examAction(examId: string, action: "publish" | "pause" | "resume" | "force-close" | "archive") {
    return request<void>(`/api/v1/exams/${examId}/${action}`, { method: "POST" });
  },

  // ── Questions ───────────────────────────────────────────────
  listQuestions(examId: string) {
    return request<QuestionResponse[]>(`/api/v1/exams/${examId}/questions`);
  },

  addQuestion(examId: string, body: QuestionRequest) {
    return request<QuestionResponse>(`/api/v1/exams/${examId}/questions`, {
      method: "POST",
      body,
    });
  },

  updateQuestion(examId: string, questionId: string, body: QuestionRequest) {
    return request<QuestionResponse>(`/api/v1/exams/${examId}/questions/${questionId}`, {
      method: "PUT",
      body,
    });
  },

  deleteQuestion(examId: string, questionId: string) {
    return request<void>(`/api/v1/exams/${examId}/questions/${questionId}`, {
      method: "DELETE",
    });
  },

  importQuestions(examId: string, file: File) {
    const form = new FormData();
    form.append("file", file);
    return request<CsvImportResult>(`/api/v1/exams/${examId}/questions/import`, {
      method: "POST",
      formData: form,
    });
  },

  questionTemplateUrl(examId: string) {
    return `${API_BASE_URL}/api/v1/exams/${examId}/questions/template`;
  },

  // ── Candidates ──────────────────────────────────────────────
  listCandidates(examId: string) {
    return request<CandidateResponse[]>(`/api/v1/exams/${examId}/candidates`);
  },

  addCandidate(examId: string, body: CandidateRequest) {
    return request<CandidateResponse>(`/api/v1/exams/${examId}/candidates`, {
      method: "POST",
      body,
    });
  },

  deleteCandidate(examId: string, candidateId: string) {
    return request<void>(`/api/v1/exams/${examId}/candidates/${candidateId}`, {
      method: "DELETE",
    });
  },

  uploadCandidates(examId: string, file: File) {
    const form = new FormData();
    form.append("file", file);
    return request<CsvUploadResult>(`/api/v1/exams/${examId}/candidates/upload`, {
      method: "POST",
      formData: form,
    });
  },

  candidateTemplateUrl(examId: string) {
    return `${API_BASE_URL}/api/v1/exams/${examId}/candidates/template`;
  },

  async download(path: string, filename: string): Promise<void> {
    const headers: Record<string, string> = { "X-Tenant-Subdomain": getTenantSubdomain() };
    if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
    const response = await fetch(`${API_BASE_URL}${path}`, { headers });
    if (!response.ok) {
      throw new ApiError(response.status, `HTTP_${response.status}`, "Download failed");
    }
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement("a");
    anchor.href = url;
    anchor.download = filename;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
    URL.revokeObjectURL(url);
  },

  // ── Reports ─────────────────────────────────────────────────
  examSummary(examId: string) {
    return request<ExamSummaryResponse>(`/api/v1/exams/${examId}/reports/summary`);
  },

  rankList(examId: string, page = 0, size = 20) {
    return request<PageResult<RankListEntry>>(
      `/api/v1/exams/${examId}/reports/ranklist?page=${page}&size=${size}`,
    );
  },

  questionAnalysis(examId: string) {
    return request<QuestionAnalysisEntry[]>(`/api/v1/exams/${examId}/reports/questions`);
  },

  requestExport(examId: string, type: ReportType) {
    return request<ReportExportResponse>(`/api/v1/exams/${examId}/reports/export?type=${type}`, {
      method: "POST",
    });
  },

  exportStatus(examId: string, jobId: string) {
    return request<ReportExportStatus>(`/api/v1/exams/${examId}/reports/export/${jobId}`);
  },

  // ── Candidate runner ────────────────────────────────────────
  verifySession(inviteToken: string, email: string, examId: string) {
    return request<VerifySessionResponse>("/api/v1/sessions/verify", {
      method: "POST",
      body: { inviteToken, email, examId },
      anonymous: true,
    });
  },

  startSession(inviteToken: string, email: string, examId: string) {
    return request<StartSessionResponse>("/api/v1/sessions/start", {
      method: "POST",
      body: { inviteToken, email, examId },
      anonymous: true,
    });
  },

  submitAnswer(
    sessionId: string,
    token: string,
    body: { questionId: string; selectedOptions: string[]; timeTakenMs: number },
  ) {
    return request<SubmitAnswerResponse>(`/api/v1/sessions/${sessionId}/answers`, {
      method: "POST",
      body,
      token,
    });
  },

  autoSubmit(sessionId: string, token: string) {
    return request<void>(`/api/v1/sessions/${sessionId}/auto-submit`, {
      method: "POST",
      token,
    });
  },

  sessionStatus(sessionId: string, token: string) {
    return request<SessionStatusResponse>(`/api/v1/sessions/${sessionId}/status`, {
      method: "GET",
      token,
    });
  },

  reconnect(sessionId: string, token: string) {
    return request<StartSessionResponse>(`/api/v1/sessions/${sessionId}/reconnect`, {
      method: "POST",
      token,
    });
  },

  navigateQuestion(sessionId: string, token: string, index: number) {
    return request<NavigateQuestionResponse>(`/api/v1/sessions/${sessionId}/question/${index}`, {
      method: "GET",
      token,
    });
  },

  logEvent(sessionId: string, token: string, eventType: string, eventData?: Record<string, unknown>) {
    return request<void>(`/api/v1/sessions/${sessionId}/events`, {
      method: "POST",
      token,
      body: { eventType, eventData: eventData ?? {} },
    });
  },

  candidateResult(sessionId: string, token: string) {
    return request<CandidateResultResponse>(`/api/v1/sessions/${sessionId}/result`, {
      method: "GET",
      token,
    });
  },
};
