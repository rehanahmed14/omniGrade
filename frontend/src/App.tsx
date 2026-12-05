import { FormEvent, useEffect, useState } from "react";
import { supabase } from "./supabase";
import {
  api,
  AssignmentItem,
  AuditLogItem,
  ClassAnalyticsItem,
  ClassItem,
  DefenseThreadItem,
  PracticeSessionItem,
  QuestionItem,
  QuestionType,
  RubricCriterion,
  RubricVersion,
  SubmissionItem,
  User,
  UserRole,
} from "./api";

type NavTab = "classes" | "grading" | "practice" | "analytics";
const TOKEN_KEY = "omnigrade_token";

export default function App() {
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(TOKEN_KEY));
  const [user, setUser] = useState<User | null>(null);
  const [authModalOpen, setAuthModalOpen] = useState(false);
  const [authMode, setAuthMode] = useState<"login" | "register">("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [fullName, setFullName] = useState("");
  const [role, setRole] = useState<UserRole>("TEACHER");
  const [error, setError] = useState<string | null>(null);
  const [nav, setNav] = useState<NavTab>("classes");

  const [classes, setClasses] = useState<ClassItem[]>([]);
  const [selectedClass, setSelectedClass] = useState<ClassItem | null>(null);
  const [assignments, setAssignments] = useState<AssignmentItem[]>([]);
  const [selectedAssignment, setSelectedAssignment] = useState<AssignmentItem | null>(null);
  const [questions, setQuestions] = useState<QuestionItem[]>([]);
  const [selectedQuestion, setSelectedQuestion] = useState<QuestionItem | null>(null);
  const [rubrics, setRubrics] = useState<RubricVersion[]>([]);

  // Forms
  const [className, setClassName] = useState("");
  const [courseCode, setCourseCode] = useState("");
  const [joinCode, setJoinCode] = useState("");
  const [assignTitle, setAssignTitle] = useState("");
  const [assignDesc, setAssignDesc] = useState("");
  const [qTitle, setQTitle] = useState("");
  const [qPrompt, setQPrompt] = useState("");
  const [qType, setQType] = useState<QuestionType>("DIAGRAM");
  const [qMaxMarks, setQMaxMarks] = useState("10");
  const [paperFile, setPaperFile] = useState<File | null>(null);
  const [extractingPaper, setExtractingPaper] = useState(false);

  const [rubricNotes, setRubricNotes] = useState("");
  const [showNewClass, setShowNewClass] = useState(false);
  const [showNewAssign, setShowNewAssign] = useState(false);
  const [showNewQuestion, setShowNewQuestion] = useState(false);
  const [showNewRubric, setShowNewRubric] = useState(false);
  const [criteriaDraft, setCriteriaDraft] = useState<RubricCriterion[]>([
    { criterionCode: "c1", title: "Core Structure", description: "Correct diagram/solution structure", maxMarks: 5 },
    { criterionCode: "c2", title: "Details & Labels", description: "Accurate labels and edge cases", maxMarks: 5 },
  ]);

  // Grading, Submissions, Preview, Defense, Audit, Practice, Analytics
  const [submissions, setSubmissions] = useState<SubmissionItem[]>([]);
  const [selectedSub, setSelectedSub] = useState<SubmissionItem | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [selectedFiles, setSelectedFiles] = useState<FileList | null>(null);
  const [submissionNotes, setSubmissionNotes] = useState("");
  const [reviewOverrides, setReviewOverrides] = useState<Record<string, Record<string, number>>>({});
  const [reviewNotes, setReviewNotes] = useState<Record<string, string>>({});

  const [defenses, setDefenses] = useState<Record<string, DefenseThreadItem>>({});
  const [defenseDraft, setDefenseDraft] = useState<Record<string, string>>({});
  const [audits, setAudits] = useState<Record<string, AuditLogItem[]>>({});
  const [authSubmitting, setAuthSubmitting] = useState(false);

  useEffect(() => {
    function onKeyDown(e: KeyboardEvent) {
      if (e.key === "Escape") setAuthModalOpen(false);
    }
    if (authModalOpen) {
      window.addEventListener("keydown", onKeyDown);
      return () => window.removeEventListener("keydown", onKeyDown);
    }
  }, [authModalOpen]);

  useEffect(() => {
    if (!supabase) return;
    supabase.auth.getSession().then(({ data }) => {
      if (data.session?.access_token) {
        localStorage.setItem(TOKEN_KEY, data.session.access_token);
        setToken(data.session.access_token);
      }
    });
    const { data: sub } = supabase.auth.onAuthStateChange((_event, session) => {
      if (session?.access_token) {
        localStorage.setItem(TOKEN_KEY, session.access_token);
        setToken(session.access_token);
      } else {
        localStorage.removeItem(TOKEN_KEY);
        setToken(null);
      }
    });
    return () => sub.subscription.unsubscribe();
  }, []);
  const [practiceSession, setPracticeSession] = useState<PracticeSessionItem | null>(null);
  const [practiceAnswer, setPracticeAnswer] = useState("");
  const [analytics, setAnalytics] = useState<ClassAnalyticsItem | null>(null);

  useEffect(() => {
    if (!token) {
      setUser(null);
      return;
    }
    api
      .me(token)
      .then((u) => {
        setUser(u);
        return api.listClasses(token);
      })
      .then((cls) => {
        setClasses(cls);
        if (cls.length > 0 && !selectedClass) setSelectedClass(cls[0]);
      })
      .catch(() => {
        localStorage.removeItem(TOKEN_KEY);
        setToken(null);
      });
  }, [token]);

  useEffect(() => {
    if (!token || !selectedClass) {
      setAssignments([]);
      setSelectedAssignment(null);
      setAnalytics(null);
      return;
    }
    api.listAssignments(token, selectedClass.id).then((list) => {
      setAssignments(list);
      if (list.length > 0) setSelectedAssignment(list[0]);
      else setSelectedAssignment(null);
    }).catch((e) => setError(e.message));
    if (user?.role === "TEACHER") {
      api.getClassAnalytics(token, selectedClass.id).then(setAnalytics).catch(() => setAnalytics(null));
    }
  }, [token, selectedClass, user?.role]);

  useEffect(() => {
    if (!token || !selectedAssignment) {
      setQuestions([]);
      setSelectedQuestion(null);
      setSubmissions([]);
      return;
    }
    api.listQuestions(token, selectedAssignment.id).then((qs) => {
      setQuestions(qs);
      setSelectedQuestion(qs.length > 0 ? qs[0] : null);
    }).catch((e) => setError(e.message));
    api.listAssignmentSubmissions(token, selectedAssignment.id).then((subs) => {
      setSubmissions(subs);
      setSelectedSub(subs.length > 0 ? subs[0] : null);
    }).catch((e) => setError(e.message));
  }, [token, selectedAssignment]);

  useEffect(() => {
    if (!token || !selectedQuestion) {
      setRubrics([]);
      setPracticeSession(null);
      return;
    }
    api.listRubrics(token, selectedQuestion.id).then(setRubrics).catch((e) => setError(e.message));
    setPracticeSession(null);
  }, [token, selectedQuestion]);

  useEffect(() => {
    if (!token || !selectedSub) {
      setPreviewUrl(null);
      return;
    }
    loadDefenseAndAudit(selectedSub.id);
    const firstFile = selectedSub.files[0];
    if (firstFile && firstFile.contentType.startsWith("image/")) {
      let active = true;
      api.fetchSubmissionFileBlobUrl(token, selectedSub.id, firstFile.id)
        .then((url) => { if (active) setPreviewUrl(url); })
        .catch(() => { if (active) setPreviewUrl(null); });
      return () => { active = false; };
    }
    setPreviewUrl(null);
  }, [token, selectedSub?.id]);

  async function handleAuth(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setAuthSubmitting(true);
    try {
      if (supabase) {
        if (authMode === "login") {
          const { data, error: sbErr } = await supabase.auth.signInWithPassword({ email, password });
          if (sbErr) throw sbErr;
          if (data.session?.access_token) {
            localStorage.setItem(TOKEN_KEY, data.session.access_token);
            setToken(data.session.access_token);
            setAuthModalOpen(false);
          }
        } else {
          const { data, error: sbErr } = await supabase.auth.signUp({
            email,
            password,
            options: { data: { full_name: fullName, role } },
          });
          if (sbErr) throw sbErr;
          if (data.session?.access_token) {
            localStorage.setItem(TOKEN_KEY, data.session.access_token);
            setToken(data.session.access_token);
            setAuthModalOpen(false);
          } else {
            setError("Check your email to confirm your account, then sign in.");
          }
        }
        return;
      }

      const res = authMode === "login"
        ? await api.login({ email, password })
        : await api.register({ email, password, fullName, role });
      localStorage.setItem(TOKEN_KEY, res.accessToken);
      setToken(res.accessToken);
      setUser(res.user);
      setAuthModalOpen(false);
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setAuthSubmitting(false);
    }
  }

  async function handleGoogleAuth() {
    if (!supabase) return;
    setError(null);
    const { error: sbErr } = await supabase.auth.signInWithOAuth({ provider: "google" });
    if (sbErr) setError(sbErr.message);
  }

  function logout() {
    if (supabase) {
      supabase.auth.signOut().catch(() => {});
    }
    localStorage.removeItem(TOKEN_KEY);
    setToken(null);
    setUser(null);
    setClasses([]);
    setSelectedClass(null);
    setSelectedAssignment(null);
    setSelectedQuestion(null);
    setSelectedSub(null);
  }

  async function handleCreateClass(e: FormEvent) {
    e.preventDefault();
    if (!token) return;
    setError(null);
    try {
      const created = await api.createClass(token, { name: className, courseCode });
      setClasses((p) => [created, ...p]);
      setSelectedClass(created);
      setClassName("");
      setCourseCode("");
    } catch (err) { setError((err as Error).message); }
  }

  async function handleJoinClass(e: FormEvent) {
    e.preventDefault();
    if (!token) return;
    setError(null);
    try {
      const joined = await api.joinClass(token, joinCode);
      setClasses((p) => (p.some((c) => c.id === joined.id) ? p : [joined, ...p]));
      setSelectedClass(joined);
      setJoinCode("");
    } catch (err) { setError((err as Error).message); }
  }

  async function handleCreateAssignment(e: FormEvent) {
    e.preventDefault();
    if (!token || !selectedClass) return;
    setError(null);
    try {
      const created = await api.createAssignment(token, selectedClass.id, { title: assignTitle, description: assignDesc, published: true });
      setAssignments((p) => [created, ...p]);
      setSelectedAssignment(created);
      setAssignTitle("");
      setAssignDesc("");
    } catch (err) { setError((err as Error).message); }
  }

  async function togglePublish(a: AssignmentItem) {
    if (!token) return;
    setError(null);
    try {
      const updated = await api.setAssignmentPublished(token, a.id, !a.published);
      setAssignments((p) => p.map((x) => (x.id === updated.id ? updated : x)));
      if (selectedAssignment?.id === updated.id) setSelectedAssignment(updated);
    } catch (err) { setError((err as Error).message); }
  }

  async function handleExtractPaper(e: FormEvent) {
    e.preventDefault();
    if (!token || !selectedAssignment || !paperFile) return;
    setError(null);
    setExtractingPaper(true);
    try {
      const created = await api.extractQuestionsFromPaper(token, selectedAssignment.id, paperFile);
      setQuestions((p) => [...p, ...created]);
      if (created.length > 0) setSelectedQuestion(created[0]);
      setPaperFile(null);
    } catch (err) { setError((err as Error).message); }
    finally { setExtractingPaper(false); }
  }

  async function handleCreateQuestion(e: FormEvent) {
    e.preventDefault();
    if (!token || !selectedAssignment) return;
    setError(null);
    try {
      const created = await api.createQuestion(token, selectedAssignment.id, {
        title: qTitle, promptText: qPrompt, questionType: qType, maxMarks: Number(qMaxMarks),
      });
      setQuestions((p) => [...p, created]);
      setSelectedQuestion(created);
      setQTitle("");
      setQPrompt("");
    } catch (err) { setError((err as Error).message); }
  }

  async function handleCreateRubric(e: FormEvent) {
    e.preventDefault();
    if (!token || !selectedQuestion) return;
    setError(null);
    try {
      const created = await api.createRubric(token, selectedQuestion.id, { notes: rubricNotes, criteria: criteriaDraft });
      setRubrics((p) => [created, ...p.map((r) => ({ ...r, active: false }))]);
      setRubricNotes("");
    } catch (err) { setError((err as Error).message); }
  }

  async function handleActivateRubric(versionNumber: number) {
    if (!token || !selectedQuestion) return;
    setError(null);
    try {
      const act = await api.activateRubric(token, selectedQuestion.id, versionNumber);
      setRubrics((p) => p.map((r) => ({ ...r, active: r.versionNumber === act.versionNumber })));
    } catch (err) { setError((err as Error).message); }
  }

  async function handleUploadSubmission(e: FormEvent) {
    e.preventDefault();
    if (!token || !selectedQuestion || !selectedFiles || selectedFiles.length === 0) return;
    setError(null);
    try {
      const created = await api.uploadSubmission(token, selectedQuestion.id, selectedFiles, submissionNotes);
      setSubmissions((p) => [created, ...p]);
      setSelectedSub(created);
      setSubmissionNotes("");
      setNav("grading");
    } catch (err) { setError((err as Error).message); }
  }

  async function refreshSubmissions() {
    if (!token || !selectedAssignment) return;
    try {
      const list = await api.listAssignmentSubmissions(token, selectedAssignment.id);
      setSubmissions(list);
      if (selectedSub) {
        const updated = list.find((s) => s.id === selectedSub.id);
        if (updated) setSelectedSub(updated);
      }
    } catch (err) { setError((err as Error).message); }
  }

  async function handleSubmitReview(sub: SubmissionItem) {
    if (!token || !sub.evaluation) return;
    setError(null);
    const overrides = reviewOverrides[sub.id] ?? {};
    const criteria = sub.evaluation.criteria.map((c) => ({
      criterionCode: c.criterionCode,
      finalAwardedMarks: overrides[c.criterionCode] ?? c.finalAwardedMarks,
    }));
    try {
      const updated = await api.submitManualReview(token, sub.id, {
        teacherOverrideNotes: reviewNotes[sub.id] ?? "",
        criteria,
      });
      setSubmissions((p) => p.map((x) => (x.id === updated.id ? updated : x)));
      setSelectedSub(updated);
      loadDefenseAndAudit(updated.id);
    } catch (err) { setError((err as Error).message); }
  }

  async function loadDefenseAndAudit(submissionId: string) {
    if (!token) return;
    api.getDefense(token, submissionId).then((d) => setDefenses((p) => ({ ...p, [submissionId]: d }))).catch(() => {});
    api.getAuditHistory(token, submissionId).then((a) => setAudits((p) => ({ ...p, [submissionId]: a }))).catch(() => {});
  }

  async function handleDefenseAction(sub: SubmissionItem) {
    if (!token) return;
    const text = (defenseDraft[sub.id] ?? "").trim();
    if (!text) return;
    setError(null);
    try {
      const thread = defenses[sub.id]
        ? await api.postDefenseMessage(token, sub.id, { body: text })
        : await api.openDefense(token, sub.id, { argument: text });
      setDefenses((p) => ({ ...p, [sub.id]: thread }));
      setDefenseDraft((p) => ({ ...p, [sub.id]: "" }));
      loadDefenseAndAudit(sub.id);
    } catch (err) { setError((err as Error).message); }
  }

  async function handleResolveDefense(sub: SubmissionItem, approved: boolean) {
    if (!token) return;
    setError(null);
    const overrides = reviewOverrides[sub.id] ?? {};
    const criteria = sub.evaluation?.criteria.map((c) => ({
      criterionCode: c.criterionCode,
      finalAwardedMarks: overrides[c.criterionCode] ?? c.finalAwardedMarks,
    }));
    try {
      const thread = await api.resolveDefense(token, sub.id, {
        approved,
        resolutionNotes: reviewNotes[sub.id] ?? (approved ? "Approved after defense" : "Original grade upheld"),
        criteria: approved ? criteria : undefined,
      });
      setDefenses((p) => ({ ...p, [sub.id]: thread }));
      refreshSubmissions();
      loadDefenseAndAudit(sub.id);
    } catch (err) { setError((err as Error).message); }
  }

  async function handleStartPractice() {
    if (!token || !selectedQuestion) return;
    setError(null);
    try {
      setPracticeSession(await api.startPractice(token, selectedQuestion.id));
    } catch (err) { setError((err as Error).message); }
  }

  async function handlePracticeAttempt(e: FormEvent) {
    e.preventDefault();
    if (!token || !practiceSession || !practiceAnswer.trim()) return;
    setError(null);
    try {
      setPracticeSession(await api.submitPracticeAttempt(token, practiceSession.id, practiceAnswer));
      setPracticeAnswer("");
    } catch (err) { setError((err as Error).message); }
  }

  if (!user) {
    return (
      <div className="paper-canvas" style={{ minHeight: "100vh", display: "flex", flexDirection: "column" }}>
        <header className="nav">
          <div className="nav-inner">
            <div className="brand-row">
              <div className="brand-icon" aria-hidden="true">oG</div>
              <div className="brand">omniGrade</div>
            </div>
            <nav className="nav-links" aria-label="Primary">
              <a href="#capabilities">Capabilities</a>
            </nav>
            <div className="row">
              <button type="button" onClick={() => { setAuthMode("login"); setAuthModalOpen(true); }}>Sign In</button>
              <button type="button" className="primary" onClick={() => { setAuthMode("register"); setAuthModalOpen(true); }}>Get Started</button>
            </div>
          </div>
        </header>

        <main style={{ flex: 1 }}>
          <div className="container">
            <section className="hero">
              <div>
                <h1>Beyond Marks. Towards Understanding.</h1>
                <p className="hero-sub">
                  Grade handwritten answers, technical diagrams, and question papers against versioned rubrics. Students practice with Socratic hints and defend alternative reasoning while teachers keep final grading authority.
                </p>
                <div className="row">
                  <button type="button" className="primary" onClick={() => { setAuthMode("register"); setAuthModalOpen(true); }}>Create Account</button>
                  <button type="button" onClick={() => { setAuthMode("login"); setAuthModalOpen(true); }}>Sign In</button>
                </div>
              </div>

              <div className="card hero-preview" aria-label="Sample rubric evaluation">
                <div className="item-row" style={{ marginBottom: 14, paddingBottom: 12, borderBottom: "1px solid var(--border)" }}>
                  <div>
                    <strong>CS201 · AVL Tree Insertion</strong>
                    <div className="item-meta">Handwritten diagram · Rubric v2</div>
                  </div>
                  <span className="pill pub">9.0 / 10.0</span>
                </div>
                <div className="crit-row"><span>c1 · Rotation Identification</span><strong>4.0 / 4.0</strong></div>
                <div className="crit-row"><span>c2 · Balance Factors</span><strong>3.0 / 4.0</strong></div>
                <div className="crit-row"><span>c3 · Final Tree Structure</span><strong>2.0 / 2.0</strong></div>
                <div className="item-meta" style={{ marginTop: 10 }}>
                  Deduction note: Balance factor missing on node 30 in the right subtree.
                </div>
              </div>
            </section>
          </div>

          <section id="capabilities" className="band-dark">
            <div className="container">
              <h2 className="sec-title">Built for STEM &amp; Visual Assessment</h2>
              <p className="sec-sub">One unified workflow for teachers and students across diagrams, schemas, code, and written explanations.</p>
              <div className="workflow-grid">
                <div className="workflow-card">
                  <h3>Multimodal Script &amp; Paper Evaluation</h3>
                  <p>Upload exam papers to auto-extract questions and rubrics, then evaluate handwritten answers, ER diagrams, and trees asynchronously.</p>
                </div>
                <div className="workflow-card">
                  <h3>Socratic Practice Lab</h3>
                  <p>Students test draft reasoning before submission and receive progressive guiding hints without revealing the solution.</p>
                </div>
                <div className="workflow-card">
                  <h3>Defend Your Answer &amp; Audit Trail</h3>
                  <p>Students challenge deductions in structured threads; teachers review evidence and approve or reject final grade updates.</p>
                </div>
                <div className="workflow-card">
                  <h3>Class Analytics &amp; CSV Gradebook</h3>
                  <p>Track submission status, pending reviews, open defenses, and export finalized marks in one click.</p>
                </div>
              </div>
            </div>
          </section>
        </main>

        <footer className="site-footer">
          omniGrade · Multimodal &amp; Interactive Formative Evaluation
        </footer>

        {authModalOpen && (
          <div className="modal-backdrop" role="presentation" onClick={() => setAuthModalOpen(false)}>
            <div className="modal-card" role="dialog" aria-modal="true" aria-labelledby="auth-dialog-title" onClick={(e) => e.stopPropagation()}>
              <div className="item-row" style={{ marginBottom: 14 }}>
                <strong id="auth-dialog-title" style={{ fontSize: "1.08rem" }}>omniGrade Account</strong>
                <button type="button" className="mini" aria-label="Close modal" onClick={() => setAuthModalOpen(false)}>✕</button>
              </div>
              <div className="tabs">
                <button type="button" className={authMode === "login" ? "active" : ""} onClick={() => setAuthMode("login")}>Sign In</button>
                <button type="button" className={authMode === "register" ? "active" : ""} onClick={() => setAuthMode("register")}>Register</button>
              </div>
              {error && <div className="alert" style={{ marginBottom: 12 }}>{error}</div>}
              <form onSubmit={handleAuth} className="stack">
                {authMode === "register" && (
                  <>
                    <input placeholder="Full Name" value={fullName} onChange={(e) => setFullName(e.target.value)} required />
                    <select aria-label="Role" value={role} onChange={(e) => setRole(e.target.value as UserRole)}>
                      <option value="TEACHER">Teacher</option>
                      <option value="STUDENT">Student</option>
                    </select>
                  </>
                )}
                <input type="email" placeholder="Email" value={email} onChange={(e) => setEmail(e.target.value)} required />
                <input type="password" placeholder="Password (min 8 chars)" value={password} onChange={(e) => setPassword(e.target.value)} required />
                <button type="submit" className="primary" disabled={authSubmitting}>
                  {authSubmitting ? "Please wait..." : authMode === "login" ? "Sign In" : "Create Account"}
                </button>
                {supabase && (
                  <button type="button" onClick={handleGoogleAuth}>
                    Continue with Google
                  </button>
                )}
              </form>
            </div>
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="saas-shell">
      <aside className="sidebar">
        <div className="brand-row">
          <div className="brand-icon">oG</div>
          <div className="brand">omniGrade</div>
        </div>
        <div className="sidebar-sub">AI Script Evaluation</div>

        <nav className="nav-list">
          <button className={`nav-btn ${nav === "classes" ? "active" : ""}`} onClick={() => setNav("classes")}>
            Classes &amp; Papers
          </button>
          <button className={`nav-btn ${nav === "grading" ? "active" : ""}`} onClick={() => setNav("grading")}>
            Answer Script Grading ({submissions.length})
          </button>
          {user.role === "STUDENT" && (
            <button className={`nav-btn ${nav === "practice" ? "active" : ""}`} onClick={() => setNav("practice")}>
              Practice Lab (Socratic)
            </button>
          )}
          {user.role === "TEACHER" && (
            <button className={`nav-btn ${nav === "analytics" ? "active" : ""}`} onClick={() => setNav("analytics")}>
              Analytics &amp; Gradebook
            </button>
          )}
        </nav>

        <div className="sidebar-footer">
          <div className="user-chip">{user.fullName}</div>
          <span className="role-pill">{user.role}</span>
          <button className="ghost" onClick={logout}>Sign Out</button>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <h1>
            {nav === "classes" && "Classes, Assignments & Question Papers"}
            {nav === "grading" && "AI Answer Script Evaluation & Review"}
            {nav === "practice" && "Practice Lab — Socratic Pre-Grading"}
            {nav === "analytics" && "Class Analytics & Gradebook"}
          </h1>
          <div className="item-meta">
            {selectedClass ? `${selectedClass.courseCode} · ${selectedClass.name}` : "No class selected"}
            {selectedAssignment ? ` / ${selectedAssignment.title}` : ""}
          </div>
        </header>

        <div className="content">
          {error && <div className="alert">{error}</div>}

          {nav === "classes" && (
            <div className="stack">
              <div className="selector-bar">
                <div className="selector-group">
                  <label htmlFor="class-select">Class</label>
                  <select
                    id="class-select"
                    value={selectedClass?.id ?? ""}
                    onChange={(e) => setSelectedClass(classes.find((c) => c.id === e.target.value) ?? null)}
                  >
                    {classes.length === 0 && <option value="">No classes yet</option>}
                    {classes.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.courseCode} — {c.name} (Code: {c.joinCode})
                      </option>
                    ))}
                  </select>
                  <button type="button" className="mini" onClick={() => setShowNewClass((v) => !v)}>
                    {user.role === "TEACHER" ? "+ New Class" : "+ Join"}
                  </button>
                </div>

                <div className="selector-group">
                  <label htmlFor="assign-select">Assignment</label>
                  <select
                    id="assign-select"
                    value={selectedAssignment?.id ?? ""}
                    onChange={(e) => setSelectedAssignment(assignments.find((a) => a.id === e.target.value) ?? null)}
                  >
                    {assignments.length === 0 && <option value="">No assignments</option>}
                    {assignments.map((a) => (
                      <option key={a.id} value={a.id}>
                        {a.title} ({a.published ? "Published" : "Draft"})
                      </option>
                    ))}
                  </select>
                  {user.role === "TEACHER" && selectedClass && (
                    <button type="button" className="mini" onClick={() => setShowNewAssign((v) => !v)}>
                      + New Assignment
                    </button>
                  )}
                  {user.role === "TEACHER" && selectedAssignment && (
                    <button type="button" className="mini" onClick={() => togglePublish(selectedAssignment)}>
                      {selectedAssignment.published ? "Unpublish" : "Publish"}
                    </button>
                  )}
                </div>
              </div>

              {showNewClass && (
                <div className="panel">
                  {user.role === "TEACHER" ? (
                    <form onSubmit={(e) => { handleCreateClass(e); setShowNewClass(false); }} className="row">
                      <input placeholder="Class Name (e.g. Data Structures)" value={className} onChange={(e) => setClassName(e.target.value)} required style={{ flex: 1 }} />
                      <input placeholder="Course Code (e.g. CS201)" value={courseCode} onChange={(e) => setCourseCode(e.target.value)} required />
                      <button type="submit" className="primary">Create Class</button>
                    </form>
                  ) : (
                    <form onSubmit={(e) => { handleJoinClass(e); setShowNewClass(false); }} className="row">
                      <input placeholder="Enter Class Join Code (e.g. CS201A)" value={joinCode} onChange={(e) => setJoinCode(e.target.value)} required style={{ flex: 1 }} />
                      <button type="submit" className="primary">Join Class</button>
                    </form>
                  )}
                </div>
              )}

              {showNewAssign && user.role === "TEACHER" && selectedClass && (
                <div className="panel">
                  <form onSubmit={(e) => { handleCreateAssignment(e); setShowNewAssign(false); }} className="row">
                    <input placeholder="Assignment Title" value={assignTitle} onChange={(e) => setAssignTitle(e.target.value)} required style={{ flex: 1 }} />
                    <input placeholder="Description (optional)" value={assignDesc} onChange={(e) => setAssignDesc(e.target.value)} style={{ flex: 1 }} />
                    <button type="submit" className="primary">Create Assignment</button>
                  </form>
                </div>
              )}

              {selectedAssignment ? (
                <div className="split-2">
                  <section className="panel">
                    <div className="item-row" style={{ marginBottom: 12 }}>
                      <h2 style={{ margin: 0 }}>Questions ({questions.length})</h2>
                      {user.role === "TEACHER" && (
                        <button type="button" className="mini" onClick={() => setShowNewQuestion((v) => !v)}>
                          {showNewQuestion ? "Close" : "+ Add Question"}
                        </button>
                      )}
                    </div>

                    {user.role === "TEACHER" && (
                      <form onSubmit={handleExtractPaper} className="ai-dropzone">
                        <div className="ai-dropzone-title">Auto-Extract from Question Paper (Image/PDF)</div>
                        <div className="row">
                          <input type="file" accept="image/png,image/jpeg,image/webp,application/pdf" onChange={(e) => setPaperFile(e.target.files?.[0] ?? null)} style={{ flex: 1, minWidth: 0 }} />
                          <button type="submit" className="primary" disabled={!paperFile || extractingPaper}>
                            {extractingPaper ? "Extracting..." : "Auto-Extract"}
                          </button>
                        </div>
                      </form>
                    )}

                    {showNewQuestion && user.role === "TEACHER" && (
                      <form onSubmit={(e) => { handleCreateQuestion(e); setShowNewQuestion(false); }} className="stack">
                        <input placeholder="Question Title" value={qTitle} onChange={(e) => setQTitle(e.target.value)} required />
                        <textarea placeholder="Prompt Text" value={qPrompt} onChange={(e) => setQPrompt(e.target.value)} required />
                        <div className="row">
                          <select value={qType} onChange={(e) => setQType(e.target.value as QuestionType)}>
                            <option value="DIAGRAM">DIAGRAM</option>
                            <option value="WRITTEN">WRITTEN</option>
                            <option value="CODE">CODE</option>
                            <option value="MIXED">MIXED</option>
                          </select>
                          <input type="number" step="0.5" min="0.5" value={qMaxMarks} onChange={(e) => setQMaxMarks(e.target.value)} required />
                          <button type="submit" className="primary">Save Question</button>
                        </div>
                      </form>
                    )}

                    <ul className="list">
                      {questions.map((q) => (
                        <li key={q.id} className={selectedQuestion?.id === q.id ? "selected" : ""} onClick={() => setSelectedQuestion(q)}>
                          <div className="item-title">Q{q.orderIndex}. {q.title} ({q.maxMarks} pts)</div>
                          <div className="item-meta">{q.questionType} · {q.promptText}</div>
                        </li>
                      ))}
                    </ul>
                  </section>

                  <section className="panel">
                    {!selectedQuestion ? <p className="muted">Select a question to view its rubric or submit an answer.</p> : (
                      <>
                        {user.role === "STUDENT" && (
                          <form onSubmit={handleUploadSubmission} className="ai-dropzone">
                            <div className="ai-dropzone-title">Submit Answer Script for Q{selectedQuestion.orderIndex}</div>
                            <div className="stack" style={{ marginBottom: 0 }}>
                              <input type="file" accept="image/png,image/jpeg,image/webp,application/pdf" multiple onChange={(e) => setSelectedFiles(e.target.files)} required />
                              <input placeholder="Optional notes" value={submissionNotes} onChange={(e) => setSubmissionNotes(e.target.value)} />
                              <button type="submit" className="primary">Upload &amp; Grade</button>
                            </div>
                          </form>
                        )}

                        <div className="item-row" style={{ marginBottom: 12 }}>
                          <h2 style={{ margin: 0 }}>Versioned Rubrics (Max: {selectedQuestion.maxMarks} pts)</h2>
                          {user.role === "TEACHER" && (
                            <button type="button" className="mini" onClick={() => setShowNewRubric((v) => !v)}>
                              {showNewRubric ? "Close" : "+ New Version"}
                            </button>
                          )}
                        </div>

                        {showNewRubric && user.role === "TEACHER" && (
                          <form onSubmit={(e) => { handleCreateRubric(e); setShowNewRubric(false); }} className="stack">
                            <input placeholder="Version notes" value={rubricNotes} onChange={(e) => setRubricNotes(e.target.value)} />
                            {criteriaDraft.map((c, idx) => (
                              <div key={idx} className="criterion-box">
                                <div className="row">
                                  <input style={{ width: 64 }} value={c.criterionCode} onChange={(e) => setCriteriaDraft((p) => p.map((x, i) => i === idx ? { ...x, criterionCode: e.target.value } : x))} />
                                  <input style={{ flex: 1, minWidth: 0 }} placeholder="Title" value={c.title} onChange={(e) => setCriteriaDraft((p) => p.map((x, i) => i === idx ? { ...x, title: e.target.value } : x))} />
                                  <input style={{ width: 70 }} type="number" step="0.5" min="0.5" value={c.maxMarks} onChange={(e) => setCriteriaDraft((p) => p.map((x, i) => i === idx ? { ...x, maxMarks: Number(e.target.value) } : x))} />
                                </div>
                                <input placeholder="Description" value={c.description} onChange={(e) => setCriteriaDraft((p) => p.map((x, i) => i === idx ? { ...x, description: e.target.value } : x))} />
                              </div>
                            ))}
                            <div className="row">
                              <button type="button" onClick={() => setCriteriaDraft((p) => [...p, { criterionCode: `c${p.length + 1}`, title: "", description: "", maxMarks: 1 }])}>+ Criterion</button>
                              <button type="submit" className="primary">Publish Rubric</button>
                            </div>
                          </form>
                        )}

                        <ul className="list">
                          {rubrics.map((r) => (
                            <li key={r.id}>
                              <div className="item-row">
                                <strong>v{r.versionNumber}</strong>
                                {r.active ? <span className="pill pub">Active</span> : (user.role === "TEACHER" && <button type="button" className="mini" onClick={() => handleActivateRubric(r.versionNumber)}>Activate</button>)}
                              </div>
                              <ul className="criteria-list">
                                {r.criteria.map((c) => <li key={c.criterionCode}><code>{c.criterionCode}</code> {c.title} ({c.maxMarks} pts): {c.description}</li>)}
                              </ul>
                            </li>
                          ))}
                        </ul>
                      </>
                    )}
                  </section>
                </div>
              ) : (
                <div className="panel"><p className="muted">Select or create an assignment above to manage questions and rubrics.</p></div>
              )}
            </div>
          )}

          {nav === "grading" && (
            <div className="grading-grid">
              <section className="glass panel">
                <div className="item-row" style={{ marginBottom: 10 }}>
                  <h2 style={{ margin: 0 }}>Submissions</h2>
                  <button type="button" className="mini" onClick={refreshSubmissions}>Refresh</button>
                </div>
                <ul className="list">
                  {submissions.map((s) => (
                    <li key={s.id} className={selectedSub?.id === s.id ? "selected" : ""} onClick={() => setSelectedSub(s)}>
                      <div className="item-row">
                        <span className="item-title">{s.studentName}</span>
                        <span className={`pill ${s.status === "FINALIZED" || s.status === "EVALUATED" ? "pub" : s.status === "FAILED" ? "err" : "draft"}`}>{s.status}</span>
                      </div>
                      <div className="item-meta">
                        {s.questionTitle} · {s.evaluation ? `${s.evaluation.finalTotalMarks}/${s.evaluation.maxMarks}` : "Pending"}
                      </div>
                    </li>
                  ))}
                  {submissions.length === 0 && <p className="muted">No submissions yet for this assignment.</p>}
                </ul>
              </section>

              <section className="glass panel">
                {!selectedSub ? <p className="muted">Select a submission to inspect the answer script and AI evaluation.</p> : (
                  <div className="split-2">
                    <div>
                      <h3>Answer Script Preview</h3>
                      <div className="script-preview">
                        {previewUrl ? <img src={previewUrl} alt="Student answer script" /> : <span className="muted">{selectedSub.files[0]?.originalFilename ?? "No preview"}</span>}
                      </div>
                      {selectedSub.evaluation?.visualSummary && (
                        <p className="item-meta" style={{ marginTop: 8 }}><strong>AI Visual Summary:</strong> {selectedSub.evaluation.visualSummary}</p>
                      )}
                    </div>

                    <div>
                      <h3>Rubric Breakdown</h3>
                      {selectedSub.jobError && <div className="alert">{selectedSub.jobError}</div>}
                      {selectedSub.evaluation && (
                        <>
                          <div className="item-meta" style={{ marginBottom: 10 }}>
                            AI: <strong>{selectedSub.evaluation.aiTotalMarks}/{selectedSub.evaluation.maxMarks}</strong> ·
                            Final: <strong>{selectedSub.evaluation.finalTotalMarks}/{selectedSub.evaluation.maxMarks}</strong> ·
                            Confidence: <strong>{Math.round(selectedSub.evaluation.overallConfidence * 100)}%</strong>
                          </div>
                          <ul className="criteria-list">
                            {selectedSub.evaluation.criteria.map((c) => (
                              <li key={c.id} style={{ marginBottom: 8 }}>
                                <div>
                                  <code>{c.criterionCode}</code> <strong>{c.title}</strong>:{" "}
                                  {user.role === "TEACHER" ? (
                                    <input
                                      type="number" step="0.5" min="0" max={c.maxMarks}
                                      style={{ width: 68, padding: "2px 6px" }}
                                      value={reviewOverrides[selectedSub.id]?.[c.criterionCode] ?? c.finalAwardedMarks}
                                      onChange={(e) => setReviewOverrides((p) => ({ ...p, [selectedSub.id]: { ...(p[selectedSub.id] ?? {}), [c.criterionCode]: Number(e.target.value) } }))}
                                    />
                                  ) : <strong>{c.finalAwardedMarks}</strong>}
                                  /{c.maxMarks}
                                </div>
                                <div className="item-meta">{c.feedback}</div>
                              </li>
                            ))}
                          </ul>

                          {user.role === "TEACHER" && (
                            <div className="row" style={{ marginTop: 10 }}>
                              <input
                                style={{ flex: 1 }} placeholder="Teacher review notes"
                                value={reviewNotes[selectedSub.id] ?? selectedSub.evaluation.teacherOverrideNotes ?? ""}
                                onChange={(e) => setReviewNotes((p) => ({ ...p, [selectedSub.id]: e.target.value }))}
                              />
                              <button type="button" className="primary" onClick={() => handleSubmitReview(selectedSub)}>Finalize</button>
                            </div>
                          )}

                          <div style={{ marginTop: 14, borderTop: "1px solid var(--border)", paddingTop: 10 }}>
                            <h3>Defend Your Answer &amp; Audit Trail</h3>
                            {defenses[selectedSub.id] && (
                              <div className="criterion-box" style={{ marginBottom: 8 }}>
                                <div className="item-meta">Status: <strong>{defenses[selectedSub.id].status}</strong></div>
                                <ul className="criteria-list">
                                  {defenses[selectedSub.id].messages.map((m) => (
                                    <li key={m.id}><strong>{m.senderName}</strong>: {m.body}</li>
                                  ))}
                                </ul>
                                {user.role === "TEACHER" && (defenses[selectedSub.id].status === "OPEN" || defenses[selectedSub.id].status === "UNDER_REVIEW") && (
                                  <div className="row">
                                    <button type="button" className="mini" onClick={() => handleResolveDefense(selectedSub, true)}>Approve Defense</button>
                                    <button type="button" className="mini" onClick={() => handleResolveDefense(selectedSub, false)}>Reject Defense</button>
                                  </div>
                                )}
                              </div>
                            )}
                            <div className="row">
                              <input
                                style={{ flex: 1 }}
                                placeholder={defenses[selectedSub.id] ? "Reply in defense thread..." : "Challenge a deduction..."}
                                value={defenseDraft[selectedSub.id] ?? ""}
                                onChange={(e) => setDefenseDraft((p) => ({ ...p, [selectedSub.id]: e.target.value }))}
                              />
                              <button type="button" className="mini" onClick={() => handleDefenseAction(selectedSub)}>Send</button>
                            </div>
                            {audits[selectedSub.id] && audits[selectedSub.id].length > 0 && (
                              <ul className="criteria-list">
                                {audits[selectedSub.id].map((a) => (
                                  <li key={a.id}><code>{a.action}</code> · {a.actorName} ({a.previousTotalMarks ?? "—"} → {a.newTotalMarks ?? "—"})</li>
                                ))}
                              </ul>
                            )}
                          </div>
                        </>
                      )}
                    </div>
                  </div>
                )}
              </section>
            </div>
          )}

          {nav === "practice" && (
            <section className="glass panel">
              <h2>Practice Lab — {selectedQuestion ? selectedQuestion.title : "Select a question in Classes & Papers"}</h2>
              {selectedQuestion && (
                <>
                  <p className="muted">{selectedQuestion.promptText}</p>
                  {!practiceSession ? (
                    <button type="button" className="primary" onClick={handleStartPractice}>Start Socratic Practice Session</button>
                  ) : (
                    <div className="stack">
                      <form onSubmit={handlePracticeAttempt} className="row">
                        <input style={{ flex: 1 }} placeholder="Write your draft reasoning or diagram steps..." value={practiceAnswer} onChange={(e) => setPracticeAnswer(e.target.value)} required />
                        <button type="submit" className="primary">Get Socratic Hint</button>
                      </form>
                      <ul className="list">
                        {practiceSession.attempts.map((att) => (
                          <li key={att.id} style={{ cursor: "default" }}>
                            <div className="item-row">
                              <strong>Attempt #{att.attemptNumber}</strong>
                              <span className={`pill ${att.readinessLevel === "READY" ? "pub" : "draft"}`}>{att.readinessLevel}</span>
                            </div>
                            <div className="item-meta"><strong>Your draft:</strong> {att.studentAnswerText}</div>
                            <div style={{ marginTop: 6, fontSize: "0.88rem" }}><strong>Hint:</strong> {att.socraticHint}</div>
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                </>
              )}
            </section>
          )}

          {nav === "analytics" && (
            <div className="stack">
              {analytics && (
                <div className="kpi-grid">
                  <div className="glass kpi-card"><div className="kpi-label">Enrolled Students</div><div className="kpi-value">{analytics.enrolledStudents}</div></div>
                  <div className="glass kpi-card"><div className="kpi-label">Assignments</div><div className="kpi-value">{analytics.totalAssignments}</div></div>
                  <div className="glass kpi-card"><div className="kpi-label">Submissions</div><div className="kpi-value">{analytics.totalSubmissions}</div></div>
                  <div className="glass kpi-card"><div className="kpi-label">Pending Review</div><div className="kpi-value">{analytics.pendingManualReview}</div></div>
                  <div className="glass kpi-card"><div className="kpi-label">Open Defenses</div><div className="kpi-value">{analytics.openDefenses}</div></div>
                  <div className="glass kpi-card"><div className="kpi-label">Average Score</div><div className="kpi-value">{analytics.averageScorePct}%</div></div>
                </div>
              )}
              {selectedClass && (
                <div className="glass panel">
                  <div className="item-row">
                    <div>
                      <h2 style={{ margin: 0 }}>Gradebook Export</h2>
                      <p className="muted" style={{ margin: "4px 0 0" }}>Download all AI and teacher-finalized marks for {selectedClass.courseCode}.</p>
                    </div>
                    <button type="button" className="primary" onClick={() => token && api.downloadGradebookCsv(token, selectedClass.id)}>
                      Export Gradebook CSV
                    </button>
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
