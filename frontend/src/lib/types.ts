export interface ApiErrorBody {
  error: {
    code: string;
    message: string;
    timestamp?: string;
    traceId?: string;
  };
}

export type ExamType = "MOCK" | "FINAL";

export type ExamStatus =
  | "DRAFT"
  | "PUBLISHED"
  | "SCHEDULED"
  | "LIVE"
  | "PAUSED"
  | "COMPLETED"
  | "ARCHIVED";

export type QuestionType = "MCQ_SINGLE" | "MCQ_MULTI" | "TRUE_FALSE";

export type ReportType = "RANK_LIST" | "QUESTION_ANALYSIS";

export type TimerMode = "QUESTION" | "EXAM";

export type ReportStatus = "PENDING" | "RUNNING" | "READY" | "FAILED";

export interface ExamConfig {
  umbrellaDurationSecs: number;
  defaultQuestionSecs: number;
  marksPerCorrect: number;
  showScoreToCandidate: boolean;
  showCorrectAnswers: boolean;
  randomizeQuestions: boolean;
  randomizeOptions: boolean;
  allowRecovery: boolean;
  maxRecoveryAttempts: number;
  graceWindowSecs: number;
  disconnectTimeoutSecs: number;
  sendReminder: boolean;
  timerMode: TimerMode;
}

export interface ExamResponse {
  id: string;
  name: string;
  examType: ExamType;
  status: ExamStatus;
  instructions: string | null;
  windowStartAt: string | null;
  windowEndAt: string | null;
  config: ExamConfig;
  questionCount: number | null;
  candidateCount: number | null;
}

export interface ExamWindowRequest {
  startAt: string;
  endAt: string;
}

export interface CreateExamRequest {
  name: string;
  examType: ExamType;
  instructions: string | null;
  config: ExamConfig;
  window: ExamWindowRequest;
}

export interface UpdateExamRequest {
  name: string;
  instructions: string | null;
  config: ExamConfig;
  window: ExamWindowRequest;
}

export interface QuestionOption {
  id?: string;
  label: string;
  text: string;
  correct: boolean;
}

export interface QuestionResponse {
  id: string;
  text: string;
  type: QuestionType;
  displayOrder: number | null;
  timeLimitSecs: number | null;
  marksOverride: number | null;
  options: QuestionOption[];
}

export interface QuestionRequest {
  text: string;
  type: QuestionType;
  options: QuestionOption[];
  timeLimitSecs: number | null;
  marksOverride: number | null;
}

export interface CsvImportResult {
  imported: number;
  errors: string[];
}

export interface CandidateResponse {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  rollNumber: string | null;
  section: string | null;
  status: string;
  inviteSentAt: string | null;
  inviteToken: string | null;
}

export interface CandidateRequest {
  firstName: string;
  lastName: string;
  email: string;
  rollNumber: string | null;
  section: string | null;
}

export interface CsvUploadResult {
  registered: number;
  skipped: number;
  errors: string[];
}

export interface PageResult<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface ExamSummaryResponse {
  totalRegistered: number;
  totalStarted: number;
  totalCompleted: number;
  totalNotStarted: number;
  avgScore: number | null;
  highestScore: number | null;
  lowestScore: number | null;
  computedAt: string | null;
}

export interface RankListEntry {
  rank: number | null;
  candidateId: string;
  candidateName: string;
  rollNumber: string | null;
  totalScore: number;
  maxPossibleScore: number;
  percentage: number | null;
  percentile: number | null;
}

export interface QuestionAnalysisEntry {
  questionId: string;
  correctCount: number;
  incorrectCount: number;
  unansweredCount: number;
  accuracy: number | null;
}

export interface ReportExportResponse {
  jobId: string;
}

export interface ReportExportStatus {
  status: ReportStatus;
  url: string | null;
}

export interface AccessTokenResponse {
  accessToken: string;
}

export interface VerifySessionResponse {
  candidateId: string;
  examId: string;
}

export interface SessionQuestionOption {
  label: string;
  text: string;
}

export interface SessionQuestion {
  id: string;
  index: number;
  total: number;
  text: string;
  type: QuestionType;
  timeLimitSecs: number | null;
  options: SessionQuestionOption[];
}

export interface StartSessionResponse {
  sessionId: string;
  token: string;
  question: SessionQuestion | null;
  umbrellaRemainingMs: number;
  defaultQuestionSecs: number;
  timerMode: TimerMode;
  totalQuestions: number;
}

export interface SubmitAnswerResponse {
  question: SessionQuestion | null;
  remainingMs: number;
  submitted: boolean;
  /** Included only when exam has showAnswerFeedback=true (FEAT-003). */
  correct?: boolean | null;
  correctOptions?: string[] | null;
}

export interface SessionStatusResponse {
  sessionId: string;
  status: string;
  remainingMs: number;
  currentQuestionIdx: number;
  question: SessionQuestion | null;
  /** Server-authoritative answered/skipped question IDs for the navigator grid (FEAT-001). */
  answeredQuestionIds?: string[];
  skippedQuestionIds?: string[];
  timerMode: TimerMode;
  totalQuestions: number;
}

export interface NavigateQuestionResponse {
  question: SessionQuestion;
  questionIndex: number;
  umbrellaRemainingMs: number;
}

export interface CandidateResultResponse {
  sessionId: string;
  examId: string;
  candidateId: string;
  totalScore: number;
  maxPossibleScore: number;
  percentage: number | null;
  correctCount: number;
  incorrectCount: number;
  unansweredCount: number;
  timeTakenSecs: number | null;
  rank: number | null;
  percentile: number | null;
  computedAt: string | null;
  showCorrectAnswers: boolean;
}
