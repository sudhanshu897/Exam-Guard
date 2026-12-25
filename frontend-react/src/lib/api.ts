import type {
  AttemptSummary,
  AuthUser,
  DashboardStats,
  FullResultResponse,
  LeaderboardEntry,
  QuestionEditorItem,
  StudentTestView,
  TestSummary,
} from "@/types/cbt";

const TOKEN_KEY = "examguard_jwt";
export const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? "";

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}
export function setStoredToken(token: string | null) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getStoredToken();
  const headers = new Headers(init.headers);
  if (token && !headers.has("Authorization")) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  if (
    init.body &&
    !(init.body instanceof FormData) &&
    !headers.has("Content-Type")
  ) {
    headers.set("Content-Type", "application/json");
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers,
    credentials: "include",
  });

  if (!res.ok) {
    let msg = `Request failed (${res.status})`;
    try {
      const data = await res.json();
      msg = (data as { message?: string; error?: string }).message ?? msg;
    } catch {/* non-JSON body */}
    throw new Error(msg);
  }
  return res.json() as Promise<T>;
}

export const cbtApi = {
  // ---- Dashboard ----
  getStats: () => request<DashboardStats>("/api/tests/stats"),
  getActiveTests: () => request<TestSummary[]>("/api/tests"),
  getMyTests: () => request<TestSummary[]>("/api/tests/mine"),
  getAllAttempts: (testId?: number) =>
    request<AttemptSummary[]>(testId ? `/api/attempts?testId=${testId}` : "/api/attempts"),
  getMyHistory: () => request<AttemptSummary[]>("/api/history/attempts"),
  getGlobalLeaderboard: (limit = 50) =>
    request<LeaderboardEntry[]>(`/api/leaderboard/global?limit=${limit}`),
  getTestLeaderboard: (testId: number) =>
    request<LeaderboardEntry[]>(`/api/leaderboard/test/${testId}`),

  // ---- Test management ----
  uploadTestPdf: (formData: FormData) =>
    request<TestSummary>("/api/tests/upload", { method: "POST", body: formData }),
  toggleTest: (testId: number) =>
    request<TestSummary>(`/api/tests/${testId}/toggle`, { method: "PUT" }),
  deleteTest: (testId: number) =>
    request<{ message: string }>(`/api/tests/${testId}`, { method: "DELETE" }),

  // ---- Question editor (owner only) ----
  getQuestionsForEditor: (testId: number) =>
    request<QuestionEditorItem[]>(`/api/tests/${testId}/questions`),
  saveQuestionsFromEditor: (testId: number, questions: QuestionEditorItem[]) =>
    request<TestSummary>(`/api/tests/${testId}/questions`, {
      method: "PUT",
      body: JSON.stringify(questions),
    }),
  applyAnswerKeyText: (testId: number, text: string) =>
    request<TestSummary>(`/api/tests/${testId}/answer-key`, {
      method: "POST",
      body: JSON.stringify({ text }),
    }),
  applyAnswerKeyFile: (testId: number, file: File) => {
    const fd = new FormData();
    fd.append("file", file);
    return request<TestSummary>(`/api/tests/${testId}/answer-key`, {
      method: "POST",
      body: fd,
    });
  },
  applyAnswerKeyMap: (testId: number, key: Record<number, number>) =>
    request<TestSummary>(`/api/tests/${testId}/answer-key`, {
      method: "POST",
      body: JSON.stringify({ key: Object.fromEntries(Object.entries(key)) }),
    }),

  // ---- Exam taking ----
  startTest: (
    testId: number,
    candidate?: { candidateName?: string; candidateEmail?: string }
  ) =>
    request<StudentTestView>(`/api/tests/${testId}/start`, {
      method: "POST",
      body: candidate ? JSON.stringify(candidate) : undefined,
    }),
  reportViolation: (
    attemptCode: string,
    type: string,
    description: string,
    awayDurationMillis?: number
  ) =>
    request<Record<string, unknown>>(`/api/attempts/${attemptCode}/violation`, {
      method: "POST",
      body: JSON.stringify({ type, description, awayDurationMillis }),
    }),
  reportAwayTime: (attemptCode: string, awayDurationMillis: number) =>
    request<{ totalAwayMillis: number; tabSwitchCount: number }>(
      `/api/attempts/${attemptCode}/away`,
      { method: "POST", body: JSON.stringify({ awayDurationMillis }) }
    ),
  submitAttempt: (
    attemptCode: string,
    payload: { answers: Record<string, number>; reason: string; timeSpentSeconds: number }
  ) =>
    request<FullResultResponse>(`/api/attempts/${attemptCode}/submit`, {
      method: "POST",
      body: JSON.stringify(payload),
    }),
  getAttemptResult: (attemptCode: string) =>
    request<FullResultResponse>(`/api/attempts/${attemptCode}`),

  // ---- Auth ----
  login: (username: string, password: string) =>
    request<AuthUser>("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ username, password }),
    }),
  signup: (payload: { fullName: string; username: string; email: string; password: string }) =>
    request<AuthUser>("/api/auth/signup", {
      method: "POST",
      body: JSON.stringify(payload),
    }),
  me: () => request<AuthUser>("/api/auth/me"),

  // ---- Export URLs ----
  pdfExportUrl: (attemptCode: string) => `${API_BASE}/api/export/pdf/${attemptCode}`,
  excelExportUrl: () => `${API_BASE}/api/export/excel/all`,
};
