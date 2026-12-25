// ---- Auth ----
export interface AuthUser {
  token: string;
  id: number;
  username: string;
  email: string;
  fullName: string;
}

// ---- Tests ----
export interface TestSummary {
  id: number;
  title: string;
  description?: string;
  category: string;
  durationMinutes: number;
  positiveMarks: number;
  negativeMarks: number;
  proctorMode: "strict" | "warning" | "record_only" | string;
  questionCount: number;
  unansweredKeyCount: number;
  attemptCount: number;
  createdByName?: string;
  pdfFilename?: string;
  createdAt?: string;
  active: boolean;
}

export interface DashboardStats {
  totalTests: number;
  totalQuestions: number;
  totalAttempts: number;
  totalViolations: number;
}

// ---- Question Editor ----
export interface QuestionEditorItem {
  id?: number;
  questionNumber: number;
  question: string;
  topic: string;
  options: string[];
  correctAnswer: number; // -1 = not set
  explanation: string;
}

// ---- Exam (what a taker sees — no correct answers) ----
export interface StudentQuestionItem {
  id: number;
  questionNumber: number;
  question: string;
  topic: string;
  options: string[];
}

export interface StudentTestView {
  attemptCode: string;
  testId: number;
  title: string;
  category: string;
  durationMinutes: number;
  positiveMarks: number;
  negativeMarks: number;
  proctorMode: string;
  remainingSeconds?: number;
  questions: StudentQuestionItem[];
}

// ---- Attempts / History ----
export interface AttemptSummary {
  id: number;
  attemptCode: string;
  testId: number;
  testTitle: string;
  category: string;
  studentName: string;
  studentUsername: string;
  totalScore: number;
  maxMarks: number;
  percentage: number;
  accuracy: number;
  timeSpentSeconds: number;
  timeSpentFormatted: string;
  tabSwitchCount: number;
  integrityStatus: string;
  status: string;
  autoSubmitted: boolean;
  submitReason?: string;
  startedAt?: string;
  submittedAt?: string;
}

// ---- Results ----
export interface TopicAnalysis {
  topic: string;
  totalQuestions: number;
  correct: number;
  incorrect: number;
  unattempted: number;
  score: number;
  maxScore: number;
  accuracyPercentage: number;
}

export interface QuestionReviewItem {
  questionNumber: number;
  questionId: number;
  question: string;
  topic: string;
  options: string[];
  selectedOption: number | null;
  correctOption: number;
  attempted: boolean;
  correct: boolean;
  marksEarned: number;
  explanation?: string;
}

export interface FullResultResponse {
  attempt: AttemptSummary;
  topicAnalysis: TopicAnalysis[];
  questionReviews: QuestionReviewItem[];
  violations: ViolationRecord[];
}

export interface ViolationRecord {
  violationNumber: number;
  type: string;
  timestamp: string;
  description?: string;
}

// ---- Leaderboard ----
export interface LeaderboardEntry {
  rank: number;
  attemptCode: string;
  studentName: string;
  studentUsername: string;
  testTitle: string;
  category: string;
  score: number;
  maxMarks: number;
  percentage: number;
  accuracy: number;
  timeSpentFormatted: string;
  tabSwitchCount: number;
  integrityStatus: string;
  submittedAt?: string;
}

// ---- Palette state (5-state per spec) ----
export type PaletteState =
  | "not_visited"    // never navigated to
  | "not_answered"   // visited but no selection
  | "answered"       // has selection, not marked
  | "marked"         // marked for review, no selection
  | "answered_marked"; // has selection AND marked
