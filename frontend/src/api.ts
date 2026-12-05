export type UserRole = "TEACHER" | "STUDENT";
export type QuestionType = "DIAGRAM" | "WRITTEN" | "CODE" | "MIXED";

export interface User {
  id: string;
  email: string;
  fullName: string;
  role: UserRole;
}

export interface AuthResponse {
  accessToken: string;
  user: User;
}

export interface ClassItem {
  id: string;
  name: string;
  courseCode: string;
  joinCode: string;
  teacherName: string;
  createdAt: string;
}

export interface AssignmentItem {
  id: string;
  classId: string;
  title: string;
  description: string | null;
  dueAt: string | null;
  published: boolean;
  createdAt: string;
}

export interface QuestionItem {
  id: string;
  assignmentId: string;
  orderIndex: number;
  title: string;
  promptText: string;
  questionType: QuestionType;
  maxMarks: number;
  createdAt: string;
}

export interface RubricCriterion {
  id?: string;
  orderIndex?: number;
  criterionCode: string;
  title: string;
  description: string;
  maxMarks: number;
  gradingGuidance?: string;
}

export interface RubricVersion {
  id: string;
  questionId: string;
  versionNumber: number;
  active: boolean;
  notes: string | null;
  createdAt: string;
  criteria: RubricCriterion[];
}

export type SubmissionStatus =
  | "SUBMITTED"
  | "EVALUATING"
  | "EVALUATED"
  | "NEEDS_MANUAL_REVIEW"
  | "FINALIZED"
  | "FAILED";

export interface SubmissionFileItem {
  id: string;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  uploadedAt: string;
}

export interface EvaluationCriterionItem {
  id: string;
  orderIndex: number;
  criterionCode: string;
  title: string;
  maxMarks: number;
  aiAwardedMarks: number;
  finalAwardedMarks: number;
  confidence: number;
  feedback: string;
  evidence: string[];
}

export interface EvaluationItem {
  id: string;
  provider: string;
  model: string;
  promptVersion: string;
  aiTotalMarks: number;
  finalTotalMarks: number;
  maxMarks: number;
  overallConfidence: number;
  needsManualReview: boolean;
  manualReviewReason: string | null;
  visualSummary: string | null;
  teacherOverrideNotes: string | null;
  reviewedAt: string | null;
  criteria: EvaluationCriterionItem[];
}

export interface SubmissionItem {
  id: string;
  assignmentId: string;
  questionId: string;
  questionTitle: string;
  studentId: string;
  studentName: string;
  rubricVersionNumber: number;
  status: SubmissionStatus;
  notes: string | null;
  submittedAt: string;
  evaluatedAt: string | null;
  jobStatus: string | null;
  jobError: string | null;
  files: SubmissionFileItem[];
  evaluation: EvaluationItem | null;
}

export interface DefenseMessageItem {
  id: string;
  senderName: string;
  senderRole: string;
  criterionCode: string | null;
  body: string;
  createdAt: string;
}

export interface DefenseThreadItem {
  id: string;
  submissionId: string;
  status: string;
  studentMessageCount: number;
  maxStudentMessages: number;
  expiresAt: string;
  resolutionNotes: string | null;
  resolvedAt: string | null;
  createdAt: string;
  messages: DefenseMessageItem[];
}

export interface AuditLogItem {
  id: string;
  actorName: string;
  actorRole: string;
  action: string;
  previousTotalMarks: number | null;
  newTotalMarks: number | null;
  notes: string | null;
  createdAt: string;
}

export interface PracticeAttemptItem {
  id: string;
  attemptNumber: number;
  studentAnswerText: string;
  socraticHint: string;
  misconceptions: string[];
  readinessLevel: string;
  createdAt: string;
}

export interface PracticeSessionItem {
  id: string;
  questionId: string;
  questionTitle: string;
  status: string;
  attemptCount: number;
  attempts: PracticeAttemptItem[];
}

export interface ClassAnalyticsItem {
  classId: string;
  enrolledStudents: number;
  totalAssignments: number;
  totalSubmissions: number;
  finalizedSubmissions: number;
  pendingManualReview: number;
  openDefenses: number;
  averageScorePct: number;
}

const API_BASE = "/api/v1";

async function request<T>(path: string, options: RequestInit = {}, token?: string | null): Promise<T> {
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
    ...(options.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  if (!res.ok) {
    const err = await res.json().catch(() => ({ message: res.statusText }));
    throw new Error(err.message || `Request failed (${res.status})`);
  }
  return res.json() as Promise<T>;
}

export const api = {
  register: (payload: { email: string; password: string; fullName: string; role: UserRole }) =>
    request<AuthResponse>("/auth/register", { method: "POST", body: JSON.stringify(payload) }),

  login: (payload: { email: string; password: string }) =>
    request<AuthResponse>("/auth/login", { method: "POST", body: JSON.stringify(payload) }),

  me: (token: string) => request<User>("/auth/me", {}, token),

  listClasses: (token: string) => request<ClassItem[]>("/classes", {}, token),

  createClass: (token: string, payload: { name: string; courseCode: string }) =>
    request<ClassItem>("/classes", { method: "POST", body: JSON.stringify(payload) }, token),

  joinClass: (token: string, joinCode: string) =>
    request<ClassItem>("/classes/join", { method: "POST", body: JSON.stringify({ joinCode }) }, token),

  listAssignments: (token: string, classId: string) =>
    request<AssignmentItem[]>(`/classes/${classId}/assignments`, {}, token),

  createAssignment: (token: string, classId: string, payload: { title: string; description?: string; published: boolean }) =>
    request<AssignmentItem>(`/classes/${classId}/assignments`, { method: "POST", body: JSON.stringify(payload) }, token),

  setAssignmentPublished: (token: string, assignmentId: string, published: boolean) =>
    request<AssignmentItem>(`/assignments/${assignmentId}/publish`, { method: "PATCH", body: JSON.stringify({ published }) }, token),

  listQuestions: (token: string, assignmentId: string) =>
    request<QuestionItem[]>(`/assignments/${assignmentId}/questions`, {}, token),

  createQuestion: (
    token: string,
    assignmentId: string,
    payload: { title: string; promptText: string; questionType: QuestionType; maxMarks: number }
  ) => request<QuestionItem>(`/assignments/${assignmentId}/questions`, { method: "POST", body: JSON.stringify(payload) }, token),

  extractQuestionsFromPaper: async (token: string, assignmentId: string, file: File) => {
    const form = new FormData();
    form.append("file", file);
    const res = await fetch(`${API_BASE}/assignments/${assignmentId}/extract-paper`, {
      method: "POST",
      headers: { Authorization: `Bearer ${token}` },
      body: form,
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({ message: res.statusText }));
      throw new Error(err.message || `Paper extraction failed (${res.status})`);
    }
    return res.json() as Promise<QuestionItem[]>;
  },

  fetchSubmissionFileBlobUrl: async (token: string, submissionId: string, fileId: string) => {
    const res = await fetch(`${API_BASE}/submissions/${submissionId}/files/${fileId}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (!res.ok) throw new Error("Failed to load submission file");
    const blob = await res.blob();
    return URL.createObjectURL(blob);
  },

  listRubrics: (token: string, questionId: string) =>
    request<RubricVersion[]>(`/questions/${questionId}/rubrics`, {}, token),

  createRubric: (token: string, questionId: string, payload: { notes?: string; criteria: RubricCriterion[] }) =>
    request<RubricVersion>(`/questions/${questionId}/rubrics`, { method: "POST", body: JSON.stringify(payload) }, token),

  activateRubric: (token: string, questionId: string, versionNumber: number) =>
    request<RubricVersion>(`/questions/${questionId}/rubrics/${versionNumber}/activate`, { method: "POST" }, token),

  uploadSubmission: async (token: string, questionId: string, files: FileList, notes: string) => {
    const form = new FormData();
    Array.from(files).forEach((f) => form.append("files", f));
    if (notes.trim()) form.append("notes", notes.trim());
    const res = await fetch(`${API_BASE}/questions/${questionId}/submissions`, {
      method: "POST",
      headers: { Authorization: `Bearer ${token}` },
      body: form,
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({ message: res.statusText }));
      throw new Error(err.message || `Upload failed (${res.status})`);
    }
    return res.json() as Promise<SubmissionItem>;
  },

  listAssignmentSubmissions: (token: string, assignmentId: string) =>
    request<SubmissionItem[]>(`/assignments/${assignmentId}/submissions`, {}, token),

  listReviewQueue: (token: string, classId: string) =>
    request<SubmissionItem[]>(`/classes/${classId}/review-queue`, {}, token),

  submitManualReview: (
    token: string,
    submissionId: string,
    payload: { teacherOverrideNotes: string; criteria: { criterionCode: string; finalAwardedMarks: number }[] }
  ) =>
    request<SubmissionItem>(`/submissions/${submissionId}/review`, { method: "POST", body: JSON.stringify(payload) }, token),

  getDefense: (token: string, submissionId: string) =>
    request<DefenseThreadItem>(`/submissions/${submissionId}/defense`, {}, token),

  openDefense: (token: string, submissionId: string, payload: { criterionCode?: string; argument: string }) =>
    request<DefenseThreadItem>(`/submissions/${submissionId}/defense`, { method: "POST", body: JSON.stringify(payload) }, token),

  postDefenseMessage: (token: string, submissionId: string, payload: { criterionCode?: string; body: string }) =>
    request<DefenseThreadItem>(`/submissions/${submissionId}/defense/messages`, { method: "POST", body: JSON.stringify(payload) }, token),

  resolveDefense: (
    token: string,
    submissionId: string,
    payload: { approved: boolean; resolutionNotes?: string; criteria?: { criterionCode: string; finalAwardedMarks: number }[] }
  ) =>
    request<DefenseThreadItem>(`/submissions/${submissionId}/defense/resolve`, { method: "POST", body: JSON.stringify(payload) }, token),

  getAuditHistory: (token: string, submissionId: string) =>
    request<AuditLogItem[]>(`/submissions/${submissionId}/audit`, {}, token),

  startPractice: (token: string, questionId: string) =>
    request<PracticeSessionItem>(`/questions/${questionId}/practice`, { method: "POST" }, token),

  submitPracticeAttempt: (token: string, sessionId: string, studentAnswerText: string) =>
    request<PracticeSessionItem>(`/practice/${sessionId}/attempts`, { method: "POST", body: JSON.stringify({ studentAnswerText }) }, token),

  getClassAnalytics: (token: string, classId: string) =>
    request<ClassAnalyticsItem>(`/classes/${classId}/analytics`, {}, token),

  downloadGradebookCsv: async (token: string, classId: string) => {
    const res = await fetch(`${API_BASE}/classes/${classId}/gradebook.csv`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (!res.ok) throw new Error("Failed to export gradebook");
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "omnigrade-gradebook.csv";
    a.click();
    URL.revokeObjectURL(url);
  },
};
