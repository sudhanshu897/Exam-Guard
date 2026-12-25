"use client";

import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type CSSProperties,
  type FormEvent,
  type DragEvent,
} from "react";
import {
  ArrowDownToLine,
  ArrowRight,
  Bell,
  Check,
  ChevronRight,
  Clock3,
  Download,
  FileUp,
  Filter,
  KeyRound,
  LayoutDashboard,
  ListChecks,
  LogIn,
  LogOut,
  Moon,
  Pencil,
  Play,
  Plus,
  RotateCcw,
  Search,
  ShieldAlert,
  ShieldCheck,
  Sun,
  Trash2,
  Trophy,
  Upload,
  User,
  X,
} from "lucide-react";
import { dashboardStyles } from "@/components/ui/glassy-dashboard";
import { cbtApi, getStoredToken, setStoredToken } from "@/lib/api";
import type {
  AttemptSummary,
  AuthUser,
  DashboardStats,
  FullResultResponse,
  LeaderboardEntry,
  PaletteState,
  QuestionEditorItem,
  StudentTestView,
  TestSummary,
} from "@/types/cbt";

// --------------- types -----------------------------------------------

type AppView =
  | "command"
  | "editor"
  | "leaderboard"
  | "history"
  | "exam"
  | "results";

// --------------- helpers -----------------------------------------------

function formatTimer(seconds: number): string {
  const m = Math.floor(Math.max(0, seconds) / 60);
  const s = Math.max(0, seconds) % 60;
  return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
}

function saveCsv(filename: string, rows: (string | number)[][]) {
  const csv = rows
    .map((r) => r.map((c) => `"${String(c).replaceAll('"', '""')}"`).join(","))
    .join("\r\n");
  const a = Object.assign(document.createElement("a"), {
    href: URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" })),
    download: filename,
  });
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 0);
}

const LETTER = ["A", "B", "C", "D", "E"];

function paletteStyle(state: PaletteState): CSSProperties {
  switch (state) {
    case "answered":        return { background: "var(--gd-teal)",   color: "#fff", borderColor: "transparent" };
    case "marked":          return { background: "var(--gd-ochre)",  color: "#fff", borderColor: "transparent" };
    case "answered_marked": return { background: "var(--gd-primary)", color: "#fff", borderColor: "transparent" };
    case "not_answered":    return { background: "var(--gd-coral)",  color: "#fff", borderColor: "transparent" };
    default:                return {};
  }
}

function getPaletteState(
  qId: number,
  answers: Record<string, number>,
  marked: Record<string, boolean>,
  visited: Record<string, boolean>
): PaletteState {
  const key = String(qId);
  const hasAnswer = answers[key] !== undefined;
  const isMarked = !!marked[key];
  if (hasAnswer && isMarked)  return "answered_marked";
  if (hasAnswer)              return "answered";
  if (isMarked)               return "marked";
  if (visited[key])           return "not_answered";
  return "not_visited";
}

// --------------- component -------------------------------------------

export default function App() {
  const [theme, setTheme] = useState<"light" | "dark">(() => {
    const s = localStorage.getItem("examguard_theme");
    if (s === "dark" || s === "light") return s;
    return window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
  });

  const [view, setView] = useState<AppView>("command");
  const [user, setUser] = useState<AuthUser | null>(null);
  const [toast, setToast] = useState<{ msg: string; key: number } | null>(null);
  const toastTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  // Dashboard
  const [stats, setStats] = useState<DashboardStats>({
    totalTests: 0, totalQuestions: 0, totalAttempts: 0, totalViolations: 0,
  });
  const [activeTests, setActiveTests] = useState<TestSummary[]>([]);
  const [myTests, setMyTests] = useState<TestSummary[]>([]);
  const [testsTab, setTestsTab] = useState<"available" | "mine">("available");
  const [testSearch, setTestSearch] = useState("");
  const [leaderboard, setLeaderboard] = useState<LeaderboardEntry[]>([]);
  const [lbFilter, setLbFilter] = useState("global");
  const [history, setHistory] = useState<AttemptSummary[]>([]);
  const [dashLoading, setDashLoading] = useState(false);
  const [lbLoading, setLbLoading] = useState(false);
  const [histLoading, setHistLoading] = useState(false);

  // Modals
  const [authOpen, setAuthOpen] = useState(false);
  const [authMode, setAuthMode] = useState<"login" | "signup">("login");
  const [authError, setAuthError] = useState<string | null>(null);
  const [authLoading, setAuthLoading] = useState(false);
  const [noticesOpen, setNoticesOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState("");

  // PDF Upload
  const [pdfFile, setPdfFile] = useState<File | null>(null);
  const [pdfDragOver, setPdfDragOver] = useState(false);
  const [title, setTitle] = useState("");
  const [category, setCategory] = useState("General");
  const [durationMinutes, setDurationMinutes] = useState(15);
  const [positiveMarks, setPositiveMarks] = useState(1);
  const [negativeMarks, setNegativeMarks] = useState(0);
  const [proctorMode, setProctorMode] = useState("strict");
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);

  // Question Editor
  const [editingTest, setEditingTest] = useState<TestSummary | null>(null);
  const [editorItems, setEditorItems] = useState<QuestionEditorItem[]>([]);
  const [editorLoading, setEditorLoading] = useState(false);
  const [editorSaving, setEditorSaving] = useState(false);
  const [editorError, setEditorError] = useState<string | null>(null);
  const [answerKeyText, setAnswerKeyText] = useState("");
  const [answerKeyTab, setAnswerKeyTab] = useState<"manual" | "paste" | "file">("manual");
  const [answerKeyFile, setAnswerKeyFile] = useState<File | null>(null);
  const [keyApplying, setKeyApplying] = useState(false);

  // Exam
  const [activeExam, setActiveExam] = useState<StudentTestView | null>(null);
  const [currentIdx, setCurrentIdx] = useState(0);
  const [answers, setAnswers] = useState<Record<string, number>>({});
  const [marked, setMarked] = useState<Record<string, boolean>>({});
  const [visited, setVisited] = useState<Record<string, boolean>>({});
  const [remainingSeconds, setRemainingSeconds] = useState(0);
  const [tabSwitches, setTabSwitches] = useState(0);
  const [examStartedAt, setExamStartedAt] = useState(0);
  const [submitDialogOpen, setSubmitDialogOpen] = useState(false);
  const lastViolationRef = useRef(0);
  const awayStartRef = useRef<number | null>(null);
  const answersRef = useRef<Record<string, number>>({});
  const submittingRef = useRef(false);

  useEffect(() => { answersRef.current = answers; }, [answers]);

  // Results
  const [result, setResult] = useState<FullResultResponse | null>(null);
  const [reviewFilter, setReviewFilter] = useState<"all" | "correct" | "incorrect" | "unattempted">("all");

  // ---- notifications ----
  const notify = useCallback((msg: string) => {
    if (toastTimerRef.current) clearTimeout(toastTimerRef.current);
    setToast({ msg, key: Date.now() });
    toastTimerRef.current = setTimeout(() => setToast(null), 3500);
  }, []);

  // ---- theme ----
  useEffect(() => {
    localStorage.setItem("examguard_theme", theme);
    document.documentElement.classList.toggle("dark", theme === "dark");
    document.documentElement.dataset.theme = theme;
  }, [theme]);

  // ---- data loading ----
  const loadDashboardData = useCallback(async () => {
    setDashLoading(true);
    try {
      const [s, active, mine] = await Promise.all([
        cbtApi.getStats(),
        cbtApi.getActiveTests(),
        cbtApi.getMyTests(),
      ]);
      setStats(s);
      setActiveTests(active);
      setMyTests(mine);
    } catch { /* backend may be offline */ }
    finally { setDashLoading(false); }
  }, []);

  const loadLeaderboard = useCallback(async (filter: string) => {
    setLbLoading(true);
    try {
      const data = filter === "global"
        ? await cbtApi.getGlobalLeaderboard(50)
        : await cbtApi.getTestLeaderboard(Number(filter));
      setLeaderboard(data);
    } catch { setLeaderboard([]); }
    finally { setLbLoading(false); }
  }, []);

  const loadHistory = useCallback(async () => {
    setHistLoading(true);
    try { setHistory(await cbtApi.getMyHistory()); }
    catch { setHistory([]); }
    finally { setHistLoading(false); }
  }, []);

  useEffect(() => {
    loadDashboardData();
    const token = getStoredToken();
    if (token) {
      cbtApi.me()
        .then((u) => setUser({ ...u, token }))
        .catch(() => setStoredToken(null));
    }
  }, [loadDashboardData]);

  useEffect(() => {
    if (view === "leaderboard") loadLeaderboard(lbFilter);
  }, [view, lbFilter, loadLeaderboard]);

  useEffect(() => {
    if (view === "history") loadHistory();
  }, [view, loadHistory]);

  // ---- submit exam (single-call guard via ref) ----
  const submitExam = useCallback(async (reason: string) => {
    if (!activeExam || submittingRef.current) return;
    submittingRef.current = true;
    setSubmitDialogOpen(false);
    const elapsed = Math.max(1, Math.round((Date.now() - examStartedAt) / 1000));
    try {
      const res = await cbtApi.submitAttempt(activeExam.attemptCode, {
        answers: answersRef.current,
        reason,
        timeSpentSeconds: elapsed,
      });
      setResult(res);
      setActiveExam(null);
      setView("results");
      loadDashboardData();
      notify(reason === "manual" ? "Exam submitted." : `Auto-submitted (${reason}).`);
    } catch (err) {
      notify(err instanceof Error ? err.message : "Failed to submit exam.");
      submittingRef.current = false; // allow retry on error
    }
  }, [activeExam, examStartedAt, loadDashboardData, notify]);

  // ---- exam timer ----
  useEffect(() => {
    if (view !== "exam" || !activeExam) return;
    const id = window.setInterval(() => {
      setRemainingSeconds((sec) => {
        if (sec <= 1) { window.clearInterval(id); submitExam("time_expired"); return 0; }
        return sec - 1;
      });
    }, 1000);
    return () => window.clearInterval(id);
  }, [view, activeExam, submitExam]);

  // ---- proctoring (record only — never auto-submit here) ----
  useEffect(() => {
    if (view !== "exam" || !activeExam) return;
    const handleViolation = async (kind: string) => {
      const now = Date.now();
      if (now - lastViolationRef.current < 1500) return;
      lastViolationRef.current = now;
      if (awayStartRef.current === null) awayStartRef.current = now;
      setTabSwitches((prev) => {
        const next = prev + 1;
        cbtApi.reportViolation(activeExam.attemptCode, kind,
          `Focus lost (count: ${next})`).catch(() => {});
        notify(`⚠ Tab switch #${next} recorded.`);
        return next;
      });
    };
    const flushAway = () => {
      if (awayStartRef.current !== null) {
        const ms = Date.now() - awayStartRef.current;
        awayStartRef.current = null;
        if (ms > 0) cbtApi.reportAwayTime(activeExam.attemptCode, ms).catch(() => {});
      }
    };
    const onVis = () => { if (document.hidden) handleViolation("visibility_hidden"); else flushAway(); };
    const onBlur = () => handleViolation("window_blur");
    const onFocus = () => flushAway();
    document.addEventListener("visibilitychange", onVis);
    window.addEventListener("blur", onBlur);
    window.addEventListener("focus", onFocus);
    return () => {
      document.removeEventListener("visibilitychange", onVis);
      window.removeEventListener("blur", onBlur);
      window.removeEventListener("focus", onFocus);
    };
  }, [view, activeExam, notify]);

  // ---- mark question as visited when navigating ----
  useEffect(() => {
    if (view !== "exam" || !activeExam) return;
    const q = activeExam.questions[currentIdx];
    if (!q) return;
    setVisited((v) => ({ ...v, [String(q.id)]: true }));
  }, [view, activeExam, currentIdx]);

  // ---- PDF drop zone ----
  function validatePdfFile(f: File): string | null {
    if (!f.type.includes("pdf") && !f.name.toLowerCase().endsWith(".pdf"))
      return "Only PDF files are accepted.";
    if (f.size > 10 * 1024 * 1024)
      return `File is too large (${(f.size / 1024 / 1024).toFixed(1)} MB). Maximum is 10 MB.`;
    return null;
  }

  function handleDrop(e: DragEvent<HTMLLabelElement>) {
    e.preventDefault();
    setPdfDragOver(false);
    const f = e.dataTransfer.files?.[0];
    if (!f) return;
    const err = validatePdfFile(f);
    if (err) { setUploadError(err); return; }
    setUploadError(null);
    setPdfFile(f);
  }

  function handleFileChange(e: React.ChangeEvent<HTMLInputElement>) {
    const f = e.target.files?.[0];
    if (!f) return;
    const err = validatePdfFile(f);
    if (err) { setUploadError(err); return; }
    setUploadError(null);
    setPdfFile(f);
  }

  // ---- upload & go to editor ----
  async function handleUpload(e: FormEvent) {
    e.preventDefault();
    setUploadError(null);
    if (!pdfFile) { setUploadError("Please select an MCQ PDF file first."); return; }
    setUploading(true);
    try {
      const fd = new FormData();
      fd.append("file", pdfFile);
      if (title.trim()) fd.append("title", title.trim());
      fd.append("category", category || "General");
      fd.append("durationMinutes", String(durationMinutes));
      fd.append("positiveMarks", String(positiveMarks));
      fd.append("negativeMarks", String(negativeMarks));
      fd.append("proctorMode", proctorMode);
      const created = await cbtApi.uploadTestPdf(fd);
      notify(`Uploaded "${created.title}" — ${created.questionCount} questions parsed.`);
      setPdfFile(null);
      setTitle("");
      await loadDashboardData();
      // Go to editor so user can review / set answer keys
      await openEditor(created);
    } catch (err) {
      setUploadError(err instanceof Error ? err.message : "Upload failed.");
    } finally {
      setUploading(false);
    }
  }

  // ---- question editor ----
  async function openEditor(test: TestSummary) {
    setEditingTest(test);
    setEditorError(null);
    setEditorLoading(true);
    setView("editor");
    try {
      const items = await cbtApi.getQuestionsForEditor(test.id);
      setEditorItems(items);
    } catch (err) {
      setEditorError(err instanceof Error ? err.message : "Could not load questions.");
    } finally {
      setEditorLoading(false);
    }
  }

  async function saveEditorQuestions() {
    if (!editingTest) return;
    setEditorSaving(true);
    setEditorError(null);
    try {
      const updated = await cbtApi.saveQuestionsFromEditor(editingTest.id, editorItems);
      setEditingTest(updated);
      await loadDashboardData();
      notify("Questions saved.");
    } catch (err) {
      setEditorError(err instanceof Error ? err.message : "Save failed.");
    } finally {
      setEditorSaving(false);
    }
  }

  async function applyAnswerKey() {
    if (!editingTest) return;
    setKeyApplying(true);
    setEditorError(null);
    try {
      let updated: TestSummary;
      if (answerKeyTab === "paste") {
        updated = await cbtApi.applyAnswerKeyText(editingTest.id, answerKeyText);
      } else if (answerKeyTab === "file" && answerKeyFile) {
        updated = await cbtApi.applyAnswerKeyFile(editingTest.id, answerKeyFile);
      } else {
        // "manual" mode — the user has set correctAnswer on each item already; save them
        await saveEditorQuestions();
        notify("Answer keys saved from manual selection.");
        return;
      }
      setEditingTest(updated);
      // Reload questions to reflect applied key
      const items = await cbtApi.getQuestionsForEditor(editingTest.id);
      setEditorItems(items);
      await loadDashboardData();
      notify(`Answer key applied. ${updated.unansweredKeyCount} question(s) still pending.`);
    } catch (err) {
      setEditorError(err instanceof Error ? err.message : "Failed to apply answer key.");
    } finally {
      setKeyApplying(false);
    }
  }

  function addQuestion() {
    setEditorItems((prev) => [
      ...prev,
      {
        questionNumber: prev.length + 1,
        question: "",
        topic: "General",
        options: ["", "", "", ""],
        correctAnswer: -1,
        explanation: "",
      },
    ]);
  }

  function removeQuestion(idx: number) {
    setEditorItems((prev) =>
      prev.filter((_, i) => i !== idx).map((q, i) => ({ ...q, questionNumber: i + 1 }))
    );
  }

  function updateQuestion(idx: number, field: keyof QuestionEditorItem, value: unknown) {
    setEditorItems((prev) =>
      prev.map((q, i) => (i === idx ? { ...q, [field]: value } : q))
    );
  }

  function updateOption(qIdx: number, optIdx: number, value: string) {
    setEditorItems((prev) =>
      prev.map((q, i) => {
        if (i !== qIdx) return q;
        const opts = [...q.options];
        opts[optIdx] = value;
        return { ...q, options: opts };
      })
    );
  }

  // ---- start exam ----
  async function handleStartTest(testId: number) {
    try {
      const started = await cbtApi.startTest(testId);
      submittingRef.current = false;
      awayStartRef.current = null;
      answersRef.current = {};
      setActiveExam(started);
      setCurrentIdx(0);
      setAnswers({});
      setMarked({});
      setVisited({ [String(started.questions[0]?.id)]: true });
      setTabSwitches(0);
      setExamStartedAt(Date.now());
      setRemainingSeconds(started.remainingSeconds ?? started.durationMinutes * 60);
      setSubmitDialogOpen(false);
      setView("exam");
    } catch (err) {
      notify(err instanceof Error ? err.message : "Could not start test.");
    }
  }

  // ---- auth ----
  async function handleAuthSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setAuthError(null);
    setAuthLoading(true);
    const form = new FormData(e.currentTarget);
    const username = String(form.get("username") ?? "").trim();
    const password = String(form.get("password") ?? "");
    try {
      const res = authMode === "login"
        ? await cbtApi.login(username, password)
        : await cbtApi.signup({
            fullName: String(form.get("fullName") ?? "").trim(),
            username,
            email: String(form.get("email") ?? "").trim(),
            password,
          });
      setStoredToken(res.token);
      setUser(res);
      setAuthOpen(false);
      notify(`Welcome, ${res.fullName || res.username}.`);
      loadDashboardData();
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : "Authentication failed.");
    } finally {
      setAuthLoading(false);
    }
  }

  // ---- computed ----
  const displayedTests = (testsTab === "available" ? activeTests : myTests).filter((t) =>
    `${t.title} ${t.category}`.toLowerCase().includes(testSearch.trim().toLowerCase())
  );

  const currentQ = activeExam?.questions[currentIdx];

  const examCounts = activeExam
    ? (() => {
        const answered = activeExam.questions.filter(
          (q) => answers[String(q.id)] !== undefined
        ).length;
        const markedCount = activeExam.questions.filter((q) => !!marked[String(q.id)]).length;
        const unanswered = activeExam.questions.length - answered;
        return { answered, markedCount, unanswered, total: activeExam.questions.length };
      })()
    : null;

  const NAV_VIEWS = [
    { id: "command" as const, label: "Command Center", short: "Home", icon: LayoutDashboard },
    { id: "leaderboard" as const, label: "Leaderboard", short: "Ranks", icon: Trophy },
    { id: "history" as const, label: "My History", short: "History", icon: ListChecks },
  ];

  // ============================================================
  // RENDER
  // ============================================================
  return (
    <div
      className="gd-app"
      data-theme={theme}
      style={{ "--gd-panel-frost": "14px" } as CSSProperties}
    >
      <style>{dashboardStyles}</style>
      <style>{EXTRA_STYLES}</style>

      <div className="gd-surround">
        {/* Top Bar */}
        <header className="gd-top">
          <div className="gd-brand">
            <span className="gd-logo" aria-hidden="true"><ShieldCheck size={18} /></span>
            <div><strong>EXAMGUARD</strong><small>CBT Workspace</small></div>
          </div>

          <button className="gd-ask" onClick={() => setSearchOpen(true)} aria-label="Quick jump">
            <span className="gd-orb" aria-hidden="true" />
            <span className="gd-prompt">
              {view === "exam" ? "Focus on your examination." : "Upload an MCQ PDF or start a test."}
            </span>
            <Search aria-hidden="true" className="gd-ask-search" />
          </button>

          <div className="gd-top-actions">
            {user ? (
              <button className="gd-secondary" onClick={() => {
                setStoredToken(null); setUser(null); setHistory([]);
                if (view === "history") setView("command");
                notify("Signed out.");
              }}>
                <User size={14} /> {user.username} <LogOut size={13} />
              </button>
            ) : (
              <button className="gd-secondary" onClick={() => { setAuthError(null); setAuthOpen(true); }}>
                <LogIn size={14} /> Sign in
              </button>
            )}
            <button className="gd-icon-button" aria-label="Toggle theme"
              onClick={() => setTheme(t => t === "light" ? "dark" : "light")}>
              {theme === "light" ? <Moon aria-hidden="true" /> : <Sun aria-hidden="true" />}
            </button>
            <button className="gd-icon-button gd-notices" aria-label="Proctoring alerts"
              onClick={() => setNoticesOpen(true)}>
              <Bell aria-hidden="true" />
              {stats.totalViolations > 0 && <i aria-hidden="true" />}
            </button>
          </div>
        </header>

        <div className="gd-stage-wrap">
          {/* Side dock */}
          <nav className="gd-dock gd-dock-side" aria-label="Workspace shortcuts">
            {NAV_VIEWS.map(({ id, label, icon: Icon }) => (
              <button key={id} className="gd-dock-btn" aria-label={label}
                aria-current={view === id ? "page" : undefined}
                onClick={() => setView(id)}
                style={view === id ? { background: "var(--gd-pick)", color: "var(--gd-pick-ink)" } : undefined}>
                <Icon aria-hidden="true" />
                <span className="gd-dock-tip" aria-hidden="true">{label}</span>
              </button>
            ))}
          </nav>

          <main className="gd-stage">
            <div className="gd-stage-scroll">

              {/* ======================================================
                  COMMAND CENTER
                  ====================================================== */}
              {view === "command" && (
                <>
                  <header className="gd-view-head">
                    <div>
                      <h1>Command Center</h1>
                      <p>Upload MCQ PDFs, configure proctoring rules, and launch CBT exams.</p>
                    </div>
                    <div className="gd-view-actions">
                      <button className="gd-secondary" onClick={() => setNoticesOpen(true)}>
                        <Bell size={14} /> {stats.totalViolations} violations
                      </button>
                    </div>
                  </header>

                  <div className="eg-command-grid">
                    {/* Upload panel */}
                    <section className="gd-panel">
                      <header className="gd-panel-head">
                        <div><h2>Upload MCQ PDF</h2><p>Max 10 MB · PDF only</p></div>
                        <span className="gd-unit">PDF</span>
                      </header>
                      <form onSubmit={handleUpload} style={{ display: "grid", gap: 10 }}>
                        <label
                          className={`eg-dropzone${pdfDragOver ? " eg-dropzone--over" : ""}`}
                          onDragOver={(e) => { e.preventDefault(); setPdfDragOver(true); }}
                          onDragLeave={() => setPdfDragOver(false)}
                          onDrop={handleDrop}
                        >
                          <FileUp size={22} />
                          <strong style={{ fontSize: 12 }}>
                            {pdfFile ? pdfFile.name : "Drop PDF here or click to browse"}
                          </strong>
                          <span style={{ fontSize: 10, color: "var(--gd-muted)" }}>
                            Numbered MCQs (A–D) · 10 MB max
                          </span>
                          <input type="file" accept=".pdf,application/pdf"
                            style={{ display: "none" }} onChange={handleFileChange} />
                        </label>

                        <div className="eg-grid-2">
                          <div className="eg-field">
                            <label htmlFor="eg-title">Exam Title</label>
                            <input id="eg-title" className="eg-input" placeholder="e.g. OS Midterm"
                              value={title} onChange={(e) => setTitle(e.target.value)} />
                          </div>
                          <div className="eg-field">
                            <label htmlFor="eg-cat">Category</label>
                            <input id="eg-cat" className="eg-input" value={category}
                              onChange={(e) => setCategory(e.target.value)} />
                          </div>
                        </div>

                        <div className="eg-grid-3">
                          <div className="eg-field">
                            <label htmlFor="eg-dur">Minutes</label>
                            <input id="eg-dur" type="number" min={1} max={180} className="eg-input"
                              value={durationMinutes} onChange={(e) => setDurationMinutes(Number(e.target.value))} />
                          </div>
                          <div className="eg-field">
                            <label htmlFor="eg-pos">+Marks</label>
                            <input id="eg-pos" type="number" min={0.5} step={0.5} className="eg-input"
                              value={positiveMarks} onChange={(e) => setPositiveMarks(Number(e.target.value))} />
                          </div>
                          <div className="eg-field">
                            <label htmlFor="eg-neg">−Penalty</label>
                            <input id="eg-neg" type="number" min={0} step={0.25} className="eg-input"
                              value={negativeMarks} onChange={(e) => setNegativeMarks(Number(e.target.value))} />
                          </div>
                        </div>

                        <div className="eg-field">
                          <label htmlFor="eg-proctor">Proctoring Mode</label>
                          <select id="eg-proctor" className="eg-input" value={proctorMode}
                            onChange={(e) => setProctorMode(e.target.value)}>
                            <option value="strict">Strict (record on 1st tab switch)</option>
                            <option value="warning">Warning (1 grace)</option>
                            <option value="record_only">Record Only</option>
                          </select>
                        </div>

                        {uploadError && <p className="eg-error">{uploadError}</p>}
                        <button type="submit" className="gd-primary" disabled={uploading}>
                          <Upload size={14} /> {uploading ? "Parsing PDF…" : "Upload & Edit Questions"}
                        </button>
                      </form>
                    </section>

                    {/* Stats bento */}
                    <div className="gd-summary">
                      <article className="gd-metric" data-tone="teal">
                        <div className="gd-metric-head"><span>Total Attempts</span><span className="gd-metric-icon"><ListChecks /></span></div>
                        <strong className="gd-metric-value">{stats.totalAttempts}</strong>
                        <div className="gd-metric-caption"><span>Proctored &amp; scored</span></div>
                      </article>
                      <article className="gd-metric">
                        <div className="gd-metric-head"><span>Active Exams</span><span className="gd-metric-icon"><LayoutDashboard /></span></div>
                        <strong className="gd-metric-value">{stats.totalTests}</strong>
                        <div className="gd-metric-caption"><span>Ready to launch</span></div>
                      </article>
                      <article className="gd-metric">
                        <div className="gd-metric-head"><span>Question Bank</span><span className="gd-metric-icon"><Search /></span></div>
                        <strong className="gd-metric-value">{stats.totalQuestions}</strong>
                        <div className="gd-metric-caption"><span>Parsed from PDFs</span></div>
                      </article>
                      <article className="gd-metric" data-tone={stats.totalViolations > 0 ? "coral" : undefined}>
                        <div className="gd-metric-head"><span>Tab Violations</span><span className="gd-metric-icon"><ShieldAlert /></span></div>
                        <strong className="gd-metric-value">{stats.totalViolations}</strong>
                        <div className="gd-metric-caption"><span>Server-logged</span></div>
                      </article>
                    </div>

                    {/* Exam library table */}
                    <section className="gd-panel" style={{ gridColumn: "1 / -1" }}>
                      <header className="gd-panel-head">
                        <div>
                          <h2>Exam Library</h2>
                          <p>Start any active test or manage your uploaded exams.</p>
                        </div>
                        <div className="gd-table-tools">
                          <div className="gd-period">
                            <button aria-pressed={testsTab === "available"} onClick={() => setTestsTab("available")}>
                              Available ({activeTests.length})
                            </button>
                            <button aria-pressed={testsTab === "mine"} onClick={() => setTestsTab("mine")}>
                              Mine ({myTests.length})
                            </button>
                          </div>
                          <label className="gd-search">
                            <Search aria-hidden="true" />
                            <input type="search" placeholder="Search" value={testSearch}
                              onChange={(e) => setTestSearch(e.target.value)} />
                          </label>
                        </div>
                      </header>

                      {dashLoading && <p className="gd-empty">Loading…</p>}
                      {!dashLoading && displayedTests.length === 0 && (
                        <p className="gd-empty">
                          {testSearch ? "No tests match your search." : "No exams yet. Upload a PDF above."}
                        </p>
                      )}
                      {!dashLoading && displayedTests.length > 0 && (
                        <div className="gd-table-scroll">
                          <table>
                            <thead>
                              <tr>
                                <th>Title</th>
                                <th>Category</th>
                                <th>Qs</th>
                                <th>Pending key</th>
                                <th>Duration</th>
                                <th>Proctor</th>
                                <th>Actions</th>
                              </tr>
                            </thead>
                            <tbody>
                              {displayedTests.map((t) => (
                                <tr key={t.id}>
                                  <td>{t.title}</td>
                                  <td>{t.category}</td>
                                  <td>{t.questionCount}</td>
                                  <td>
                                    {t.unansweredKeyCount > 0
                                      ? <span className="gd-status" data-state="coral"><i />
                                          {t.unansweredKeyCount} pending
                                        </span>
                                      : <span className="gd-status" data-state="teal"><i />All set</span>
                                    }
                                  </td>
                                  <td>{t.durationMinutes} min</td>
                                  <td>
                                    <span className="gd-status" data-state={t.proctorMode === "strict" ? "coral" : "teal"}>
                                      <i />{t.proctorMode}
                                    </span>
                                  </td>
                                  <td style={{ display: "flex", gap: 6 }}>
                                    <button className="gd-primary" style={{ minBlockSize: 32, padding: "4px 10px" }}
                                      onClick={() => handleStartTest(t.id)}>
                                      <Play size={12} /> Start
                                    </button>
                                    {testsTab === "mine" && (
                                      <>
                                        <button className="gd-secondary" style={{ minBlockSize: 32, padding: "4px 10px" }}
                                          onClick={() => openEditor(t)}>
                                          <Pencil size={12} /> Edit
                                        </button>
                                        <button className="gd-secondary" style={{ minBlockSize: 32, padding: "4px 10px" }}
                                          onClick={async () => { await cbtApi.deleteTest(t.id); loadDashboardData(); }}>
                                          <Trash2 size={12} />
                                        </button>
                                      </>
                                    )}
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      )}
                    </section>
                  </div>
                </>
              )}

              {/* ======================================================
                  QUESTION EDITOR
                  ====================================================== */}
              {view === "editor" && editingTest && (
                <>
                  <header className="gd-view-head">
                    <div>
                      <h1>Question Editor — {editingTest.title}</h1>
                      <p>{editorItems.length} questions · {editingTest.unansweredKeyCount} without answer key</p>
                    </div>
                    <div className="gd-view-actions">
                      <button className="gd-secondary" onClick={() => setView("command")}>
                        ← Back
                      </button>
                      <button className="gd-primary" disabled={editorSaving} onClick={saveEditorQuestions}>
                        <Check size={14} /> {editorSaving ? "Saving…" : "Save Questions"}
                      </button>
                      {editingTest.unansweredKeyCount === 0 && (
                        <button className="gd-primary" onClick={() => handleStartTest(editingTest.id)}>
                          <Play size={14} /> Start Exam
                        </button>
                      )}
                    </div>
                  </header>

                  {editorError && <p className="eg-error" style={{ marginBottom: 12 }}>{editorError}</p>}

                  {/* Answer key panel */}
                  <section className="gd-panel" style={{ marginBottom: 16 }}>
                    <header className="gd-panel-head">
                      <div><h2>Answer Key</h2><p>Set correct answers — required before starting the exam.</p></div>
                      <span className="gd-unit"><KeyRound size={16} /></span>
                    </header>
                    <div className="gd-period" style={{ marginBottom: 10 }}>
                      <button aria-pressed={answerKeyTab === "manual"} onClick={() => setAnswerKeyTab("manual")}>Manual</button>
                      <button aria-pressed={answerKeyTab === "paste"} onClick={() => setAnswerKeyTab("paste")}>Paste text</button>
                      <button aria-pressed={answerKeyTab === "file"} onClick={() => setAnswerKeyTab("file")}>Upload TXT</button>
                    </div>

                    {answerKeyTab === "manual" && (
                      <p style={{ fontSize: 12, color: "var(--gd-muted)" }}>
                        Select the correct option per question in the editor below, then click <strong>Save Questions</strong>.
                      </p>
                    )}

                    {answerKeyTab === "paste" && (
                      <div style={{ display: "grid", gap: 8 }}>
                        <div className="eg-field">
                          <label>Paste key (e.g. <code>1-B, 2-A, 3-C</code>)</label>
                          <textarea className="eg-input" rows={3} style={{ resize: "vertical" }}
                            value={answerKeyText}
                            onChange={(e) => setAnswerKeyText(e.target.value)}
                            placeholder={"1-B, 2-A, 3-C\nor one per line: 1-B"} />
                        </div>
                        <button className="gd-primary" disabled={keyApplying} onClick={applyAnswerKey}
                          style={{ justifySelf: "start" }}>
                          <Check size={14} /> {keyApplying ? "Applying…" : "Apply Key"}
                        </button>
                      </div>
                    )}

                    {answerKeyTab === "file" && (
                      <div style={{ display: "grid", gap: 8 }}>
                        <div className="eg-field">
                          <label>Upload a plain-text (.txt) answer key file</label>
                          <input type="file" accept=".txt,text/plain" className="eg-input"
                            style={{ padding: "6px 10px" }}
                            onChange={(e) => setAnswerKeyFile(e.target.files?.[0] ?? null)} />
                        </div>
                        <button className="gd-primary" disabled={keyApplying || !answerKeyFile}
                          onClick={applyAnswerKey} style={{ justifySelf: "start" }}>
                          <Upload size={14} /> {keyApplying ? "Applying…" : "Apply Key from File"}
                        </button>
                      </div>
                    )}
                  </section>

                  {editorLoading && <p className="gd-empty">Loading questions…</p>}
                  {!editorLoading && editorItems.length === 0 && (
                    <p className="gd-empty">No questions yet. Add one below.</p>
                  )}

                  {/* Questions list */}
                  <div style={{ display: "grid", gap: 12 }}>
                    {editorItems.map((q, qi) => (
                      <section key={qi} className="gd-panel eg-q-editor">
                        <div className="eg-q-editor-header">
                          <span className="gd-unit">Q{qi + 1}</span>
                          <div className="eg-field" style={{ flex: 1 }}>
                            <label>Topic</label>
                            <input className="eg-input" value={q.topic}
                              onChange={(e) => updateQuestion(qi, "topic", e.target.value)} />
                          </div>
                          <button className="gd-secondary eg-q-del" onClick={() => removeQuestion(qi)}
                            aria-label="Delete question">
                            <Trash2 size={13} />
                          </button>
                        </div>

                        <div className="eg-field">
                          <label>Question text</label>
                          <textarea className="eg-input" rows={2} style={{ resize: "vertical" }}
                            value={q.question}
                            onChange={(e) => updateQuestion(qi, "question", e.target.value)} />
                        </div>

                        <div style={{ display: "grid", gap: 6 }}>
                          {q.options.map((opt, oi) => (
                            <div key={oi} className="eg-opt-row">
                              <button
                                type="button"
                                className={`eg-opt-selector${q.correctAnswer === oi ? " eg-opt-selector--correct" : ""}`}
                                onClick={() => updateQuestion(qi, "correctAnswer", oi)}
                                title={`Mark ${LETTER[oi]} as correct`}
                              >
                                {LETTER[oi]}
                              </button>
                              <input className="eg-input" placeholder={`Option ${LETTER[oi]}`}
                                value={opt}
                                onChange={(e) => updateOption(qi, oi, e.target.value)} />
                            </div>
                          ))}
                        </div>

                        {q.correctAnswer < 0 && (
                          <p className="eg-no-key">⚠ No correct answer selected</p>
                        )}

                        <div className="eg-field">
                          <label>Explanation (optional)</label>
                          <input className="eg-input" value={q.explanation}
                            onChange={(e) => updateQuestion(qi, "explanation", e.target.value)} />
                        </div>
                      </section>
                    ))}
                  </div>

                  <button className="gd-secondary" style={{ marginTop: 12 }} onClick={addQuestion}>
                    <Plus size={14} /> Add Question
                  </button>
                </>
              )}

              {/* ======================================================
                  LEADERBOARD
                  ====================================================== */}
              {view === "leaderboard" && (
                <>
                  <header className="gd-view-head">
                    <div><h1>Leaderboard</h1><p>Ordered by score, accuracy, and speed.</p></div>
                    <div className="gd-view-actions">
                      <button className="gd-secondary" onClick={() =>
                        saveCsv("examguard-leaderboard.csv", [
                          ["Rank","Candidate","Test","Score","Max","Accuracy%","Time","Switches","Integrity"],
                          ...leaderboard.map(e => [e.rank, e.studentName, e.testTitle, e.score,
                            e.maxMarks, e.accuracy, e.timeSpentFormatted, e.tabSwitchCount, e.integrityStatus]),
                        ])}>
                        <ArrowDownToLine size={14} /> CSV
                      </button>
                      <a className="gd-primary" href={cbtApi.excelExportUrl()}>
                        <Download size={14} /> Excel
                      </a>
                    </div>
                  </header>
                  <section className="gd-panel">
                    <header className="gd-panel-head">
                      <h2>Live Rankings</h2>
                      <label className="gd-filter">
                        <Filter aria-hidden="true" />
                        <select value={lbFilter} onChange={(e) => setLbFilter(e.target.value)}>
                          <option value="global">Global (All Tests)</option>
                          {activeTests.map((t) => (
                            <option key={t.id} value={String(t.id)}>{t.title}</option>
                          ))}
                        </select>
                      </label>
                    </header>
                    {lbLoading && <p className="gd-empty">Loading…</p>}
                    {!lbLoading && leaderboard.length === 0 && <p className="gd-empty">No attempts yet.</p>}
                    {!lbLoading && leaderboard.length > 0 && (
                      <div className="gd-table-scroll">
                        <table>
                          <thead><tr><th>Rank</th><th>Candidate</th><th>Exam</th><th>Score</th><th>Accuracy</th><th>Time</th><th>Integrity</th></tr></thead>
                          <tbody>
                            {leaderboard.map((row) => (
                              <tr key={row.rank}>
                                <td>#{row.rank}</td>
                                <td>{row.studentName}</td>
                                <td>{row.testTitle}</td>
                                <td>{row.score} / {row.maxMarks}</td>
                                <td>{row.accuracy.toFixed(1)}%</td>
                                <td>{row.timeSpentFormatted}</td>
                                <td>
                                  <span className="gd-status" data-state={row.tabSwitchCount === 0 ? "teal" : "coral"}>
                                    <i />{row.integrityStatus}
                                  </span>
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    )}
                  </section>
                </>
              )}

              {/* ======================================================
                  HISTORY
                  ====================================================== */}
              {view === "history" && (
                <>
                  <header className="gd-view-head">
                    <div><h1>My History</h1><p>Past exam attempts linked to your account.</p></div>
                  </header>
                  {!user && (
                    <div className="gd-panel" style={{ textAlign: "center", padding: 32 }}>
                      <p style={{ marginBottom: 12, color: "var(--gd-muted)" }}>Sign in to see your saved history.</p>
                      <button className="gd-primary" onClick={() => { setAuthError(null); setAuthOpen(true); }}>
                        <LogIn size={14} /> Sign In
                      </button>
                    </div>
                  )}
                  {user && (
                    <section className="gd-panel">
                      {histLoading && <p className="gd-empty">Loading…</p>}
                      {!histLoading && history.length === 0 && (
                        <p className="gd-empty">No saved attempts yet. Take an exam to begin.</p>
                      )}
                      {!histLoading && history.length > 0 && (
                        <div className="gd-table-scroll">
                          <table>
                            <thead><tr><th>Exam</th><th>Score</th><th>%</th><th>Accuracy</th><th>Time</th><th>Integrity</th><th>Actions</th></tr></thead>
                            <tbody>
                              {history.map((a) => (
                                <tr key={a.attemptCode}>
                                  <td>{a.testTitle}</td>
                                  <td>{a.totalScore} / {a.maxMarks}</td>
                                  <td>{a.percentage.toFixed(1)}%</td>
                                  <td>{a.accuracy.toFixed(1)}%</td>
                                  <td>{a.timeSpentFormatted}</td>
                                  <td>
                                    <span className="gd-status" data-state={a.tabSwitchCount === 0 ? "teal" : "coral"}>
                                      <i />{a.integrityStatus}
                                    </span>
                                  </td>
                                  <td style={{ display: "flex", gap: 6 }}>
                                    <button className="gd-secondary" style={{ minBlockSize: 32, padding: "4px 10px" }}
                                      onClick={async () => {
                                        const full = await cbtApi.getAttemptResult(a.attemptCode);
                                        setResult(full); setReviewFilter("all"); setView("results");
                                      }}>Review</button>
                                    <a className="gd-primary" style={{ minBlockSize: 32, padding: "4px 10px" }}
                                      href={cbtApi.pdfExportUrl(a.attemptCode)}>PDF</a>
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      )}
                    </section>
                  )}
                </>
              )}

              {/* ======================================================
                  EXAM SCREEN
                  ====================================================== */}
              {view === "exam" && activeExam && currentQ && (
                <>
                  <header className="gd-view-head">
                    <div>
                      <h1>{activeExam.title}</h1>
                      <p>+{activeExam.positiveMarks} / −{activeExam.negativeMarks} · {activeExam.proctorMode}</p>
                    </div>
                    <div className="gd-view-actions">
                      <span className="gd-status" data-state={remainingSeconds < 60 ? "coral" : "teal"}>
                        <Clock3 size={13} /> {formatTimer(remainingSeconds)}
                      </span>
                      <span className="gd-status" data-state={tabSwitches > 0 ? "coral" : "ink"}>
                        <ShieldAlert size={13} /> {tabSwitches} switch{tabSwitches !== 1 ? "es" : ""}
                      </span>
                      <button className="gd-primary" onClick={() => setSubmitDialogOpen(true)}>
                        Submit Exam
                      </button>
                    </div>
                  </header>

                  <div className="eg-exam-grid">
                    {/* Question pane */}
                    <section className="gd-panel eg-question-pane">
                      <div className="eg-q-meta">
                        <span>Question {currentIdx + 1} of {activeExam.questions.length}</span>
                        <span style={{ color: "var(--gd-muted)", fontSize: 12 }}>{currentQ.topic}</span>
                        <span className="gd-unit" style={{ marginLeft: "auto" }}>
                          +{activeExam.positiveMarks} / −{activeExam.negativeMarks}
                        </span>
                      </div>

                      <p className="eg-q-text">{currentQ.question}</p>

                      <div style={{ display: "grid", gap: 8 }}>
                        {currentQ.options.map((opt, oi) => {
                          const key = String(currentQ.id);
                          const selected = answers[key] === oi;
                          return (
                            <button key={oi} type="button" className="eg-option" data-selected={selected}
                              onClick={() => {
                                setAnswers((a) => ({ ...a, [key]: oi }));
                                setVisited((v) => ({ ...v, [key]: true }));
                              }}>
                              <strong>{LETTER[oi]}.</strong>
                              <span>{opt}</span>
                            </button>
                          );
                        })}
                      </div>

                      <div className="eg-toolbar">
                        <div style={{ display: "flex", gap: 6 }}>
                          <button className="gd-secondary" disabled={currentIdx === 0}
                            onClick={() => setCurrentIdx((i) => i - 1)}>
                            ← Previous
                          </button>
                          <button className="gd-secondary" onClick={() => {
                            const key = String(currentQ.id);
                            setAnswers((a) => { const n = { ...a }; delete n[key]; return n; });
                            setVisited((v) => ({ ...v, [key]: true }));
                          }}>
                            Clear
                          </button>
                        </div>
                        <div style={{ display: "flex", gap: 6 }}>
                          <button className="gd-secondary" onClick={() => {
                            const key = String(currentQ.id);
                            setMarked((m) => ({ ...m, [key]: !m[key] }));
                            if (currentIdx < activeExam.questions.length - 1)
                              setCurrentIdx((i) => i + 1);
                          }}>
                            {marked[String(currentQ.id)] ? "Unmark & Next" : "Mark & Next"}
                          </button>
                          <button className="gd-primary" onClick={() => {
                            setVisited((v) => ({ ...v, [String(currentQ.id)]: true }));
                            if (currentIdx < activeExam.questions.length - 1)
                              setCurrentIdx((i) => i + 1);
                            else
                              setSubmitDialogOpen(true);
                          }}>
                            {currentIdx < activeExam.questions.length - 1 ? "Save & Next →" : "Finish →"}
                          </button>
                        </div>
                      </div>
                    </section>

                    {/* Palette pane */}
                    <section className="gd-panel eg-palette-pane">
                      <header className="gd-panel-head" style={{ marginBottom: 10 }}>
                        <div>
                          <h2>Question Palette</h2>
                          <p>{examCounts?.answered} answered · {examCounts?.unanswered} remaining</p>
                        </div>
                      </header>

                      {/* Legend */}
                      <div className="eg-legend">
                        {(["not_visited","not_answered","answered","marked","answered_marked"] as PaletteState[]).map((s) => (
                          <div key={s} className="eg-legend-item">
                            <span className="eg-legend-dot" style={paletteStyle(s)} />
                            <span>{s.replace(/_/g, " ")}</span>
                          </div>
                        ))}
                      </div>

                      <div className="eg-palette-grid">
                        {activeExam.questions.map((q, qi) => {
                          const state = getPaletteState(q.id, answers, marked, visited);
                          return (
                            <button key={q.id} className="eg-qbtn"
                              style={paletteStyle(state)}
                              data-current={qi === currentIdx}
                              onClick={() => {
                                setCurrentIdx(qi);
                                setVisited((v) => ({ ...v, [String(q.id)]: true }));
                              }}>
                              {qi + 1}
                            </button>
                          );
                        })}
                      </div>

                      <button className="gd-primary" style={{ width: "100%", marginTop: "auto" }}
                        onClick={() => setSubmitDialogOpen(true)}>
                        Submit Exam
                      </button>
                    </section>
                  </div>
                </>
              )}

              {/* ======================================================
                  RESULTS
                  ====================================================== */}
              {view === "results" && result && (
                <>
                  <header className="gd-view-head">
                    <div>
                      <h1>Result — {result.attempt.testTitle}</h1>
                      <p>{result.attempt.status} · {result.attempt.submitReason}</p>
                    </div>
                    <div className="gd-view-actions">
                      <a className="gd-primary" href={cbtApi.pdfExportUrl(result.attempt.attemptCode)}>
                        <Download size={14} /> Scorecard PDF
                      </a>
                      <button className="gd-secondary" onClick={() => { setView("command"); }}>
                        <RotateCcw size={14} /> Back Home
                      </button>
                    </div>
                  </header>

                  <div className="gd-metric-grid" style={{ marginBottom: 16 }}>
                    <article className="gd-metric" data-tone="teal">
                      <div className="gd-metric-head"><span>Score</span></div>
                      <strong className="gd-metric-value">{result.attempt.totalScore} / {result.attempt.maxMarks}</strong>
                      <div className="gd-metric-caption"><span>{result.attempt.percentage.toFixed(1)}%</span></div>
                    </article>
                    <article className="gd-metric">
                      <div className="gd-metric-head"><span>Accuracy</span></div>
                      <strong className="gd-metric-value">{result.attempt.accuracy.toFixed(1)}%</strong>
                      <div className="gd-metric-caption"><span>correct / attempted</span></div>
                    </article>
                    <article className="gd-metric">
                      <div className="gd-metric-head"><span>Correct</span></div>
                      <strong className="gd-metric-value" style={{ color: "var(--gd-teal)" }}>
                        {result.questionReviews.filter(q => q.correct).length}
                      </strong>
                      <div className="gd-metric-caption">
                        <span>{result.questionReviews.filter(q => q.attempted && !q.correct).length} incorrect · {result.questionReviews.filter(q => !q.attempted).length} skipped</span>
                      </div>
                    </article>
                    <article className="gd-metric" data-tone={result.attempt.tabSwitchCount > 0 ? "coral" : undefined}>
                      <div className="gd-metric-head"><span>Tab Switches</span></div>
                      <strong className="gd-metric-value">{result.attempt.tabSwitchCount}</strong>
                      <div className="gd-metric-caption"><span>{result.attempt.integrityStatus}</span></div>
                    </article>
                  </div>

                  {result.topicAnalysis.length > 0 && (
                    <section className="gd-panel" style={{ marginBottom: 16 }}>
                      <header className="gd-panel-head"><h2>Topic-Wise Performance</h2></header>
                      <div className="gd-table-scroll">
                        <table>
                          <thead><tr><th>Topic</th><th>Qs</th><th>Correct</th><th>Incorrect</th><th>Score</th><th>Accuracy</th></tr></thead>
                          <tbody>
                            {result.topicAnalysis.map((t) => (
                              <tr key={t.topic}>
                                <td>{t.topic}</td>
                                <td>{t.totalQuestions}</td>
                                <td>{t.correct}</td>
                                <td>{t.incorrect}</td>
                                <td>{t.score} / {t.maxScore}</td>
                                <td>{t.accuracyPercentage.toFixed(1)}%</td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    </section>
                  )}

                  <section className="gd-panel">
                    <header className="gd-panel-head">
                      <h2>Question Review</h2>
                      <div className="gd-period">
                        {(["all","correct","incorrect","unattempted"] as const).map((f) => (
                          <button key={f} aria-pressed={reviewFilter === f} onClick={() => setReviewFilter(f)}>{f}</button>
                        ))}
                      </div>
                    </header>
                    <div style={{ display: "grid", gap: 8 }}>
                      {result.questionReviews
                        .filter((q) => {
                          if (reviewFilter === "correct")     return q.correct;
                          if (reviewFilter === "incorrect")   return q.attempted && !q.correct;
                          if (reviewFilter === "unattempted") return !q.attempted;
                          return true;
                        })
                        .map((q) => (
                          <div key={q.questionId} className="eg-review-item"
                            data-state={q.correct ? "correct" : q.attempted ? "incorrect" : "skipped"}>
                            <div className="eg-review-header">
                              <strong>Q{q.questionNumber}. {q.question}</strong>
                              <span className="gd-status" data-state={q.correct ? "teal" : q.attempted ? "coral" : "ink"}>
                                <i />{q.correct ? `Correct (+${q.marksEarned})` : q.attempted ? `Wrong (${q.marksEarned})` : "Skipped"}
                              </span>
                            </div>
                            <p style={{ fontSize: 12, color: "var(--gd-muted)", marginTop: 6 }}>
                              Correct: <strong>{q.options[q.correctOption] ?? "—"}</strong>
                              {q.attempted && q.selectedOption !== null && !q.correct && (
                                <> · Your answer: <strong>{q.options[q.selectedOption!]}</strong></>
                              )}
                            </p>
                            {q.explanation && (
                              <p style={{ fontSize: 11, color: "var(--gd-muted)", marginTop: 4, fontStyle: "italic" }}>
                                {q.explanation}
                              </p>
                            )}
                          </div>
                        ))}
                    </div>
                  </section>
                </>
              )}

            </div>
          </main>

          {/* Mobile bottom dock */}
          <nav className="gd-dock gd-dock-bottom" aria-label="Workspace views">
            {NAV_VIEWS.map(({ id, short, icon: Icon }) => (
              <button key={id} className="gd-dock-btn"
                aria-current={view === id ? "page" : undefined}
                onClick={() => setView(id)}
                style={view === id ? { background: "var(--gd-pick)", color: "var(--gd-pick-ink)" } : undefined}>
                <Icon aria-hidden="true" />
                <span className="gd-dock-short">{short}</span>
              </button>
            ))}
          </nav>
        </div>
      </div>

      {/* ======================================================
          MODALS
          ====================================================== */}

      {/* Quick Search */}
      {searchOpen && (
        <div className="eg-backdrop" onClick={() => setSearchOpen(false)}>
          <div className="eg-modal" onClick={(e) => e.stopPropagation()}>
            <div className="eg-modal-head">
              <h2>Quick Jump</h2>
              <button className="gd-icon-button" onClick={() => setSearchOpen(false)}><X /></button>
            </div>
            <label className="gd-search" style={{ marginBottom: 10 }}>
              <Search /><input type="search" autoFocus placeholder="Jump to a view…"
                value={searchQuery} onChange={(e) => setSearchQuery(e.target.value)} />
            </label>
            <div className="gd-quick-list">
              {NAV_VIEWS.filter((v) => v.label.toLowerCase().includes(searchQuery.toLowerCase()))
                .map(({ id, label, icon: Icon }) => (
                  <button key={id} onClick={() => { setSearchOpen(false); setView(id); }}>
                    <Icon /><div><strong>{label}</strong></div><ChevronRight />
                  </button>
                ))}
            </div>
          </div>
        </div>
      )}

      {/* Auth */}
      {authOpen && (
        <div className="eg-backdrop" onClick={() => setAuthOpen(false)}>
          <div className="eg-modal" onClick={(e) => e.stopPropagation()}>
            <div className="eg-modal-head">
              <h2>{authMode === "login" ? "Sign In" : "Create Account"}</h2>
              <button className="gd-icon-button" onClick={() => setAuthOpen(false)}><X /></button>
            </div>
            <div className="gd-period" style={{ marginBottom: 12 }}>
              <button aria-pressed={authMode === "login"} onClick={() => setAuthMode("login")}>Login</button>
              <button aria-pressed={authMode === "signup"} onClick={() => setAuthMode("signup")}>Sign Up</button>
            </div>
            <form onSubmit={handleAuthSubmit} style={{ display: "grid", gap: 10 }}>
              {authMode === "signup" && (
                <>
                  <div className="eg-field"><label>Full Name</label><input name="fullName" required className="eg-input" /></div>
                  <div className="eg-field"><label>Email</label><input name="email" type="email" required className="eg-input" /></div>
                </>
              )}
              <div className="eg-field"><label>Username</label><input name="username" required className="eg-input" /></div>
              <div className="eg-field"><label>Password</label><input name="password" type="password" required minLength={4} className="eg-input" /></div>
              {authError && <p className="eg-error">{authError}</p>}
              <button type="submit" className="gd-primary" disabled={authLoading}>
                {authLoading ? "Please wait…" : authMode === "login" ? "Sign In & Sync History" : "Create Account"}
              </button>
            </form>
          </div>
        </div>
      )}

      {/* Submit Confirmation */}
      {submitDialogOpen && activeExam && examCounts && (
        <div className="eg-backdrop">
          <div className="eg-modal">
            <div className="eg-modal-head">
              <h2>Submit Exam?</h2>
              <button className="gd-icon-button" onClick={() => setSubmitDialogOpen(false)}><X /></button>
            </div>
            <div style={{ display: "grid", gap: 8, margin: "12px 0" }}>
              <div className="eg-submit-row eg-submit-answered">
                <Check size={16} /> <span>Answered: <strong>{examCounts.answered}</strong></span>
              </div>
              <div className="eg-submit-row eg-submit-unanswered">
                <X size={16} /> <span>Not answered: <strong>{examCounts.unanswered}</strong></span>
              </div>
              <div className="eg-submit-row eg-submit-marked">
                <ShieldAlert size={16} /> <span>Marked for review: <strong>{examCounts.markedCount}</strong></span>
              </div>
              <div className="eg-submit-row" style={{ color: "var(--gd-muted)" }}>
                Total: {examCounts.total} questions · Time left: {formatTimer(remainingSeconds)}
              </div>
            </div>
            <p style={{ fontSize: 12, color: "var(--gd-muted)", marginBottom: 14 }}>
              Once submitted you cannot change your answers.
            </p>
            <div style={{ display: "flex", gap: 8, justifyContent: "flex-end" }}>
              <button className="gd-secondary" onClick={() => setSubmitDialogOpen(false)}>Continue</button>
              <button className="gd-primary" onClick={() => submitExam("manual")}>Submit Now</button>
            </div>
          </div>
        </div>
      )}

      {/* Proctoring notices */}
      {noticesOpen && (
        <div className="eg-backdrop" onClick={() => setNoticesOpen(false)}>
          <div className="eg-modal" onClick={(e) => e.stopPropagation()}>
            <div className="eg-modal-head">
              <h2>Proctoring Summary</h2>
              <button className="gd-icon-button" onClick={() => setNoticesOpen(false)}><X /></button>
            </div>
            <p style={{ fontSize: 13, color: "var(--gd-muted)" }}>
              Total tab-switch violations across all attempts: <strong>{stats.totalViolations}</strong>
            </p>
          </div>
        </div>
      )}

      {/* Toast */}
      {toast && <div key={toast.key} className="eg-toast">{toast.msg}</div>}
    </div>
  );
}

// ---- extra scoped styles -------------------------------------------
const EXTRA_STYLES = `
  .eg-command-grid {
    display: grid;
    grid-template-columns: 320px 1fr;
    gap: 16px;
  }
  @media (max-width: 860px) {
    .eg-command-grid { grid-template-columns: 1fr; }
  }

  .eg-grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
  .eg-grid-3 { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 8px; }
  @media (max-width: 540px) {
    .eg-grid-2, .eg-grid-3 { grid-template-columns: 1fr; }
  }

  .eg-field label { display: block; font-size: 10px; font-weight: 750; color: var(--gd-muted); margin-bottom: 4px; }
  .eg-input {
    width: 100%; min-block-size: 36px; border-radius: 10px; border: 1px solid var(--gd-line);
    background: var(--gd-inner); padding: 0 10px; font-size: 12px; color: var(--gd-ink);
    font-family: inherit;
  }
  .eg-input:focus { outline: none; border-color: var(--gd-primary); }
  textarea.eg-input { padding: 8px 10px; }
  .eg-error { color: var(--gd-coral); font-size: 11px; }

  .eg-dropzone {
    border: 1.5px dashed var(--gd-rim); border-radius: 14px; padding: 14px;
    text-align: center; background: var(--gd-inner); cursor: pointer;
    display: grid; gap: 4px; justify-items: center; transition: background .15s;
  }
  .eg-dropzone:hover, .eg-dropzone--over {
    background: var(--gd-raised); border-color: var(--gd-primary);
  }

  .eg-option {
    width: 100%; text-align: left; border-radius: 12px; border: 1px solid var(--gd-line);
    background: var(--gd-inner); padding: 11px 14px; display: flex; align-items: center;
    gap: 10px; font-size: 13px; transition: background .12s, border-color .12s;
  }
  .eg-option:hover { background: var(--gd-raised); }
  .eg-option[data-selected="true"] {
    background: var(--gd-primary); color: var(--gd-primary-ink); border-color: var(--gd-primary);
  }

  .eg-exam-grid {
    display: grid; grid-template-columns: 1fr 240px; gap: 16px; align-items: start;
  }
  @media (max-width: 760px) {
    .eg-exam-grid { grid-template-columns: 1fr; }
    .eg-palette-pane { order: -1; }
  }

  .eg-question-pane { display: grid; gap: 14px; }
  .eg-q-meta {
    display: flex; align-items: center; gap: 10px; font-size: 12px;
    padding-bottom: 10px; border-bottom: 1px solid var(--gd-line);
  }
  .eg-q-text { font-size: 15px; font-weight: 700; line-height: 1.55; }
  .eg-toolbar {
    display: flex; justify-content: space-between; gap: 8px; flex-wrap: wrap;
    padding-top: 10px; border-top: 1px solid var(--gd-line);
  }

  .eg-palette-pane { display: flex; flex-direction: column; gap: 10px; }
  .eg-palette-grid {
    display: grid; grid-template-columns: repeat(5, 1fr); gap: 6px;
    max-height: 200px; overflow-y: auto; padding: 2px;
  }
  .eg-qbtn {
    min-block-size: 34px; border-radius: 8px; border: 1px solid var(--gd-line);
    background: var(--gd-inner); font-size: 11px; font-weight: 800;
    transition: transform .1s;
  }
  .eg-qbtn:hover { transform: scale(1.08); }
  .eg-qbtn[data-current="true"] { outline: 2.5px solid var(--gd-focus); outline-offset: 1px; }

  .eg-legend {
    display: grid; grid-template-columns: 1fr 1fr; gap: 5px; font-size: 10px;
  }
  .eg-legend-item { display: flex; align-items: center; gap: 5px; color: var(--gd-muted); }
  .eg-legend-dot {
    width: 14px; height: 14px; border-radius: 4px; flex-shrink: 0;
    background: var(--gd-inner); border: 1px solid var(--gd-line);
  }

  .eg-q-editor { gap: 10px !important; }
  .eg-q-editor-header { display: flex; align-items: center; gap: 8px; }
  .eg-q-del { padding: 4px 8px !important; }
  .eg-opt-row { display: flex; align-items: center; gap: 6px; }
  .eg-opt-selector {
    width: 30px; height: 30px; border-radius: 50%; border: 1.5px solid var(--gd-line);
    background: var(--gd-inner); font-size: 12px; font-weight: 800; flex-shrink: 0;
    display: grid; place-items: center; cursor: pointer; transition: all .12s;
    color: var(--gd-muted);
  }
  .eg-opt-selector:hover { border-color: var(--gd-primary); color: var(--gd-primary); }
  .eg-opt-selector--correct {
    background: var(--gd-teal); color: #fff; border-color: var(--gd-teal);
  }
  .eg-no-key { font-size: 11px; color: var(--gd-coral); }

  .eg-review-item {
    border: 1px solid var(--gd-line); border-radius: 12px;
    padding: 12px; background: var(--gd-inner);
  }
  .eg-review-item[data-state="correct"] { border-left: 3px solid var(--gd-teal); }
  .eg-review-item[data-state="incorrect"] { border-left: 3px solid var(--gd-coral); }
  .eg-review-item[data-state="skipped"] { border-left: 3px solid var(--gd-line); }
  .eg-review-header {
    display: flex; justify-content: space-between; align-items: flex-start; gap: 8px;
  }

  .eg-backdrop {
    position: fixed; inset: 0; z-index: 50;
    background: rgb(25 18 14 / 50%); backdrop-filter: blur(5px);
    display: grid; place-items: center; padding: 16px;
  }
  .eg-modal {
    width: min(100%, 480px); border-radius: 20px; border: 1px solid var(--gd-rim);
    background: var(--gd-surface); padding: 20px;
    box-shadow: 0 24px 80px rgb(var(--gd-dark-shadow, 0 0 0) / 40%);
  }
  .eg-modal-head {
    display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px;
  }
  .eg-modal-head h2 { font-size: 18px; font-weight: 820; }

  .eg-submit-row {
    display: flex; align-items: center; gap: 8px; padding: 8px 12px;
    border-radius: 10px; font-size: 13px; background: var(--gd-inner);
  }
  .eg-submit-answered { color: var(--gd-teal); }
  .eg-submit-unanswered { color: var(--gd-coral); }
  .eg-submit-marked { color: var(--gd-ochre, #d97706); }

  .eg-toast {
    position: fixed; right: 20px; bottom: 20px; z-index: 60;
    padding: 10px 16px; border-radius: 999px; background: var(--gd-primary);
    color: var(--gd-primary-ink); font-size: 12px; font-weight: 750;
    box-shadow: 0 10px 30px rgb(0 0 0 / 25%);
    animation: toastIn .2s ease both;
  }
  @keyframes toastIn {
    from { opacity: 0; transform: translateY(10px); }
    to { opacity: 1; transform: translateY(0); }
  }

  .gd-metric-grid {
    display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px;
  }
  @media (max-width: 700px) {
    .gd-metric-grid { grid-template-columns: 1fr 1fr; }
    .eg-exam-grid { grid-template-columns: 1fr; }
  }
`;
