/**
 * ExamGuard CBT Platform (Spring Boot Edition) - Unified Frontend Controller
 * Manages JWT Auth, Admin Dashboard, Student Portal, CBT Exam Proctoring, Chart.js Analytics, and Exports.
 */

/* =========================================================
   UI HELPERS — Toast, Spinner, Dark Mode, Hamburger
   (Additive only — no existing IDs or API calls changed)
   ========================================================= */

// --- Toast ---
function showToast(message, type = 'info') {
  const container = document.getElementById('toast-container');
  if (!container) return;
  const toast = document.createElement('div');
  toast.className = `toast toast-${type}`;
  const icons = { success: '✓', error: '✕', info: 'ℹ' };
  toast.innerHTML = `<span style="font-size:16px;">${icons[type] || 'ℹ'}</span><span>${message}</span>`;
  container.appendChild(toast);
  const timer = setTimeout(() => {
    toast.classList.add('hiding');
    toast.addEventListener('animationend', () => toast.remove());
  }, 3200);
  toast.addEventListener('click', () => { clearTimeout(timer); toast.remove(); });
}

// --- Spinner ---
function showSpinner() {
  const el = document.getElementById('global-spinner');
  if (el) el.classList.add('active');
}
function hideSpinner() {
  const el = document.getElementById('global-spinner');
  if (el) el.classList.remove('active');
}

// --- Dark / Light Mode ---
(function initDarkMode() {
  const html   = document.documentElement;
  const btn    = document.getElementById('btn-dark-toggle');
  const saved  = localStorage.getItem('examguard_theme');
  const prefer = window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
  html.setAttribute('data-theme', saved || prefer);

  if (btn) {
    btn.addEventListener('click', () => {
      const next = html.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
      html.setAttribute('data-theme', next);
      localStorage.setItem('examguard_theme', next);
    });
  }
})();

// --- Hamburger / Mobile Nav ---
function closeMobileNav() {
  const drawer = document.getElementById('mobile-nav-drawer');
  const btn    = document.getElementById('btn-hamburger');
  if (drawer) { drawer.classList.remove('open'); drawer.setAttribute('aria-hidden', 'true'); }
  if (btn) {
    btn.setAttribute('aria-expanded', 'false');
    const open  = btn.querySelector('.ham-open');
    const close = btn.querySelector('.ham-close');
    if (open)  open.style.display  = '';
    if (close) close.style.display = 'none';
  }
}

(function initHamburger() {
  const btn    = document.getElementById('btn-hamburger');
  const drawer = document.getElementById('mobile-nav-drawer');
  if (!btn || !drawer) return;

  btn.addEventListener('click', () => {
    const isOpen = drawer.classList.contains('open');
    if (isOpen) {
      closeMobileNav();
    } else {
      drawer.classList.add('open');
      drawer.setAttribute('aria-hidden', 'false');
      btn.setAttribute('aria-expanded', 'true');
      const open  = btn.querySelector('.ham-open');
      const close = btn.querySelector('.ham-close');
      if (open)  open.style.display  = 'none';
      if (close) close.style.display = '';
    }
  });

  // Wire mobile nav links to desktop counterparts
  const map = {
    'mob-nav-admin-dash':      'nav-admin-dash',
    'mob-nav-student-exams':   'nav-student-exams',
    'mob-nav-student-history': 'nav-student-history',
    'mob-nav-leaderboard':     'nav-leaderboard',
  };
  Object.entries(map).forEach(([mobId, deskId]) => {
    const mob  = document.getElementById(mobId);
    const desk = document.getElementById(deskId);
    if (mob && desk) {
      mob.addEventListener('click', () => { closeMobileNav(); desk.click(); });
    }
  });

  // Mobile logout
  const mobLogout = document.getElementById('mob-btn-logout');
  const deskLogout = document.getElementById('btn-logout');
  if (mobLogout && deskLogout) {
    mobLogout.addEventListener('click', () => { closeMobileNav(); deskLogout.click(); });
  }

  // Close on outside click
  document.addEventListener('click', (e) => {
    const header = document.querySelector('.app-header');
    if (drawer.classList.contains('open') && header && !header.contains(e.target)) {
      closeMobileNav();
    }
  });
})();

// Sync mobile nav link visibility with desktop links
function syncMobileNav() {
  const map = {
    'mob-nav-admin-dash':      'nav-admin-dash',
    'mob-nav-student-exams':   'nav-student-exams',
    'mob-nav-student-history': 'nav-student-history',
  };
  Object.entries(map).forEach(([mobId, deskId]) => {
    const mob  = document.getElementById(mobId);
    const desk = document.getElementById(deskId);
    if (mob && desk) mob.style.display = desk.style.display;
  });
  // Sync logout visibility in mobile drawer
  const mobUser  = document.getElementById('mob-user-controls');
  const mobAuth  = document.getElementById('mob-auth-controls');
  const deskUser = document.getElementById('user-controls');
  if (mobUser && deskUser) mobUser.style.display = deskUser.style.display;
  if (mobAuth && deskUser) mobAuth.style.display = deskUser.style.display === 'flex' ? 'none' : 'block';
}

document.addEventListener('DOMContentLoaded', () => {
  // Configurable Backend API Base URL (from config.js)
  const API_BASE_URL = (window.APP_CONFIG && typeof window.APP_CONFIG.API_BASE_URL === 'string')
    ? window.APP_CONFIG.API_BASE_URL.replace(/\/+$/, '')
    : '';

  function apiUrl(path) {
    if (!path) return API_BASE_URL;
    if (/^https?:\/\//i.test(path)) return path;
    return `${API_BASE_URL}${path.startsWith('/') ? path : '/' + path}`;
  }

  // Global App State
  let currentUser = null;
  let authToken = null;
  let activeAttemptCode = null;
  let currentExamView = null; // Current test being taken
  let examTimerInterval = null;
  let remainingSeconds = 600;
  let userAnswers = {}; // { [qId]: selectedOption }
  let questionStates = {}; // { [qId]: 'answered'|'not_answered'|'marked'|'not_visited' }
  let currentQuestionIdx = 0;
  let lastViolationTime = 0;
  let isExamActive = false;
  let audioCtx = null;

  // Chart.js instances
  let doughnutChart = null;
  let barTopicsChart = null;

  // Views
  const views = {
    landing: document.getElementById('view-landing'),
    admin: document.getElementById('view-admin'),
    student: document.getElementById('view-student'),
    exam: document.getElementById('view-exam'),
    results: document.getElementById('view-results'),
    leaderboard: document.getElementById('view-leaderboard')
  };

  // Nav Links & Controls
  const mainNav = document.getElementById('main-nav');
  const navAdminDash = document.getElementById('nav-admin-dash');
  const navStudentExams = document.getElementById('nav-student-exams');
  const navStudentHistory = document.getElementById('nav-student-history');
  const navLeaderboard = document.getElementById('nav-leaderboard');
  const authControls = document.getElementById('auth-controls');
  const userControls = document.getElementById('user-controls');
  const navUsername = document.getElementById('nav-username');
  const navRole = document.getElementById('nav-role');
  const navAvatar = document.getElementById('nav-avatar');
  const roleBadge = document.getElementById('role-badge');

  // Modals
  const modalAuth = document.getElementById('modal-auth');
  const modalViolation = document.getElementById('modal-violation');
  const modalConfirmSubmit = document.getElementById('modal-confirm-submit');

  /* =========================================================
     1. AUTHENTICATION & SESSION MANAGEMENT
     ========================================================= */
  function initAuth() {
    authToken = localStorage.getItem('examguard_jwt');
    const userStr = localStorage.getItem('examguard_user');

    if (authToken && userStr) {
      try {
        currentUser = JSON.parse(userStr);
        applyAuthenticatedState();
      } catch (e) {
        logout();
      }
    } else {
      applyLoggedOutState();
    }
  }

  function applyAuthenticatedState() {
    authControls.style.display = 'none';
    userControls.style.display = 'flex';
    mainNav.style.display = 'flex';

    navUsername.textContent = currentUser.fullName || currentUser.username;
    navRole.textContent = currentUser.role.replace('ROLE_', '');
    navAvatar.textContent = (currentUser.fullName || currentUser.username).charAt(0).toUpperCase();

    if (currentUser.role === 'ROLE_ADMIN') {
      roleBadge.textContent = 'Admin Workspace';
      roleBadge.style.background = 'var(--danger-bg)';
      roleBadge.style.color = '#991b1b';
      navAdminDash.style.display = 'inline-block';
      navStudentExams.style.display = 'none';
      navStudentHistory.style.display = 'none';
      syncMobileNav();
      showView('admin');
      loadAdminDashboard();
    } else {
      roleBadge.textContent = 'Student Workspace';
      roleBadge.style.background = 'var(--success-bg)';
      roleBadge.style.color = '#166534';
      navAdminDash.style.display = 'none';
      navStudentExams.style.display = 'inline-block';
      navStudentHistory.style.display = 'inline-block';
      document.getElementById('student-portal-name').textContent = currentUser.fullName || currentUser.username;
      syncMobileNav();
      showView('student');
      loadStudentPortal();
    }
  }

  function applyLoggedOutState() {
    currentUser = null;
    authToken = null;
    localStorage.removeItem('examguard_jwt');
    localStorage.removeItem('examguard_user');

    authControls.style.display = 'flex';
    userControls.style.display = 'none';
    mainNav.style.display = 'none';
    roleBadge.textContent = 'Spring Security + JWT';
    roleBadge.style.background = 'var(--primary-light)';
    roleBadge.style.color = 'var(--primary)';

    syncMobileNav();
    showView('landing');
  }

  function logout() {
    applyLoggedOutState();
  }

  async function authFetch(url, options = {}) {
    const headers = Object.assign({}, options.headers || {});
    if (options.body instanceof FormData) {
      delete headers['Content-Type'];
      delete headers['content-type'];
    }
    if (authToken) {
      headers['Authorization'] = `Bearer ${authToken}`;
    }
    options.headers = headers;

    const res = await fetch(apiUrl(url), options);
    if (res.status === 401) {
      logout();
      modalAuth.classList.add('active');
      throw new Error('Session expired. Please sign in again.');
    }
    return res;
  }

  async function parseErrorMessage(res, fallback) {
    if (res.status === 403) {
      return 'Access denied: you do not have permission to perform this action.';
    }
    if (res.status === 413) {
      return 'File is too large. Maximum allowed upload size is 50MB.';
    }
    try {
      const text = await res.text();
      if (!text) return fallback || `Request failed (${res.status})`;
      try {
        const json = JSON.parse(text);
        return json.message || json.error || fallback || `Request failed (${res.status})`;
      } catch {
        return text;
      }
    } catch {
      return fallback || `Request failed (${res.status})`;
    }
  }

  async function downloadWithAuth(path, fallbackFilename) {
    try {
      const res = await authFetch(path, { method: 'GET' });
      if (!res.ok) {
        const errMsg = await parseErrorMessage(res, `Download failed (${res.status})`);
        throw new Error(errMsg);
      }
      const blob = await res.blob();
      let filename = fallbackFilename;
      const disp = res.headers.get('Content-Disposition');
      if (disp) {
        const match = disp.match(/filename\*?=(?:UTF-8'')?["']?([^"';]+)["']?/i);
        if (match && match[1]) filename = decodeURIComponent(match[1]);
      }
      const objectUrl = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = objectUrl;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(objectUrl);
    } catch (err) {
      alert(err.message);
    }
  }

  function showView(viewName) {
    Object.values(views).forEach(v => v.classList.remove('active'));
    if (views[viewName]) {
      views[viewName].classList.add('active');
    }

    // Toggle active link styles
    document.querySelectorAll('.nav-link-btn').forEach(btn => btn.classList.remove('active'));
    if (viewName === 'admin') navAdminDash.classList.add('active');
    else if (viewName === 'student') navStudentExams.classList.add('active');
    else if (viewName === 'leaderboard') navLeaderboard.classList.add('active');

    // Header elements
    const headerTab = document.getElementById('header-tab-counter');
    const btnFull = document.getElementById('btn-fullscreen-toggle');
    if (viewName === 'exam') {
      headerTab.style.display = 'inline-flex';
      btnFull.style.display = 'inline-flex';
    } else {
      headerTab.style.display = 'none';
      btnFull.style.display = 'none';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  // Auth Modal Controls
  document.getElementById('btn-open-auth').addEventListener('click', () => {
    modalAuth.classList.add('active');
  });

  document.getElementById('btn-logout').addEventListener('click', logout);

  const tabAuthLogin = document.getElementById('tab-auth-login');
  const tabAuthSignup = document.getElementById('tab-auth-signup');
  const formLogin = document.getElementById('form-login');
  const formSignup = document.getElementById('form-signup');
  const authErrorMsg = document.getElementById('auth-error-msg');
  const authModalTitle = document.getElementById('auth-modal-title');

  tabAuthLogin.addEventListener('click', () => {
    tabAuthLogin.classList.add('active');
    tabAuthSignup.classList.remove('active');
    formLogin.style.display = 'block';
    formSignup.style.display = 'none';
    authModalTitle.textContent = 'Sign In';
    authErrorMsg.style.display = 'none';
  });

  tabAuthSignup.addEventListener('click', () => {
    tabAuthSignup.classList.add('active');
    tabAuthLogin.classList.remove('active');
    formSignup.style.display = 'block';
    formLogin.style.display = 'none';
    authModalTitle.textContent = 'Create New Account';
    authErrorMsg.style.display = 'none';
  });

  formLogin.addEventListener('submit', async (e) => {
    e.preventDefault();
    authErrorMsg.style.display = 'none';
    const username = document.getElementById('login-username').value.trim();
    const password = document.getElementById('login-password').value;

    try {
      const res = await fetch(apiUrl('/api/auth/login'), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password })
      });

      const data = await res.json();
      if (!res.ok) throw new Error(data.message || 'Login failed');

      authToken = data.token;
      currentUser = data;
      localStorage.setItem('examguard_jwt', authToken);
      localStorage.setItem('examguard_user', JSON.stringify(currentUser));

      modalAuth.classList.remove('active');
      formLogin.reset();
      applyAuthenticatedState();
      showToast(`Welcome back, ${currentUser.fullName || currentUser.username}!`, 'success');
    } catch (err) {
      authErrorMsg.textContent = err.message;
      authErrorMsg.style.display = 'block';
    }
  });

  formSignup.addEventListener('submit', async (e) => {
    e.preventDefault();
    authErrorMsg.style.display = 'none';
    const fullName = document.getElementById('signup-fullname').value.trim();
    const username = document.getElementById('signup-username').value.trim();
    const email = document.getElementById('signup-email').value.trim();
    const password = document.getElementById('signup-password').value;
    const role = document.getElementById('signup-role').value;

    try {
      const res = await fetch(apiUrl('/api/auth/signup'), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ fullName, username, email, password, role })
      });

      const data = await res.json();
      if (!res.ok) throw new Error(data.message || 'Signup failed');

      authToken = data.token;
      currentUser = data;
      localStorage.setItem('examguard_jwt', authToken);
      localStorage.setItem('examguard_user', JSON.stringify(currentUser));

      modalAuth.classList.remove('active');
      formSignup.reset();
      applyAuthenticatedState();
      showToast('Account created! Welcome aboard.', 'success');
    } catch (err) {
      authErrorMsg.textContent = err.message;
      authErrorMsg.style.display = 'block';
    }
  });

  // 1-Click Quick Demo Sign-in buttons
  document.querySelectorAll('.btn-demo-login').forEach(btn => {
    btn.addEventListener('click', async () => {
      const u = btn.getAttribute('data-user');
      const p = btn.getAttribute('data-pass');
      try {
        const res = await fetch(apiUrl('/api/auth/login'), {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ username: u, password: p })
        });
        const data = await res.json();
        if (!res.ok) throw new Error(data.message || 'Demo login failed');

        authToken = data.token;
        currentUser = data;
        localStorage.setItem('examguard_jwt', authToken);
        localStorage.setItem('examguard_user', JSON.stringify(currentUser));
        applyAuthenticatedState();
      } catch (err) {
        alert(err.message);
      }
    });
  });

  // Navigation Links
  navAdminDash.addEventListener('click', () => { showView('admin'); loadAdminDashboard(); });
  navStudentExams.addEventListener('click', () => { showView('student'); loadStudentPortal(); switchStudentTab('available'); });
  navStudentHistory.addEventListener('click', () => { showView('student'); loadStudentPortal(); switchStudentTab('history'); });
  navLeaderboard.addEventListener('click', () => { showView('leaderboard'); loadLeaderboard(); });

  /* =========================================================
     2. ADMIN DASHBOARD LOGIC
     ========================================================= */
  async function loadAdminDashboard() {
    showSpinner();
    try {
      // 1. Stats
      const statsRes = await authFetch('/api/admin/stats');
      const stats = await statsRes.json();
      document.getElementById('admin-stat-tests').textContent = stats.totalTests || 0;
      document.getElementById('admin-stat-questions').textContent = stats.totalQuestions || 0;
      document.getElementById('admin-stat-attempts').textContent = stats.totalAttempts || 0;
      document.getElementById('admin-stat-violations').textContent = stats.totalViolations || 0;

      // 2. Tests
      const testsRes = await authFetch('/api/admin/tests');
      const tests = await testsRes.json();
      document.getElementById('admin-tab-tests-count').textContent = tests.length;
      renderAdminTests(tests);

      // 3. Submissions
      const attemptsRes = await authFetch('/api/admin/attempts');
      const attempts = await attemptsRes.json();
      document.getElementById('admin-tab-attempts-count').textContent = attempts.length;
      renderAdminAttempts(attempts);
    } catch (e) {
      console.error('Error loading admin dashboard:', e);
      showToast('Failed to load dashboard data.', 'error');
    } finally {
      hideSpinner();
    }
  }

  function renderAdminTests(tests) {
    const list = document.getElementById('admin-tests-list');
    if (!tests || tests.length === 0) {
      list.innerHTML = `
        <div class="empty-state">
          <div class="empty-state-icon">📋</div>
          <p class="empty-state-msg">No exams created yet.<br>Click <strong>"+ Upload PDF &amp; Create Exam"</strong> to get started!</p>
        </div>`;
      return;
    }

    list.innerHTML = tests.map(t => `
      <div class="test-card">
        <div class="test-card-header">
          <span class="badge" style="background: #e0e7ff; color: #4338ca;">${t.category}</span>
          <span class="badge ${t.active ? 'badge-clean' : 'badge-warning'}">${t.active ? 'Active' : 'Disabled'}</span>
        </div>
        <h3 class="test-card-title">${t.title}</h3>
        <p class="test-card-desc">${t.description || 'No description provided'}</p>
        <div class="test-card-chips">
          <span class="test-chip">⏱️ ${t.durationMinutes} mins</span>
          <span class="test-chip">❓ ${t.questionCount} Questions</span>
          <span class="test-chip">🛡️ ${t.proctorMode.toUpperCase()} Proctor</span>
          <span class="test-chip">👥 ${t.attemptCount} Attempts</span>
        </div>
        <div style="display: flex; gap: 8px; margin-top: auto;">
          <button type="button" class="btn btn-secondary btn-admin-export-excel" data-id="${t.id}" style="flex: 1; font-size: 12px; padding: 6px 10px;">
            📥 Excel
          </button>
          <button class="btn btn-secondary btn-admin-toggle-test" data-id="${t.id}" style="font-size: 12px; padding: 6px 10px;">
            ${t.active ? 'Disable' : 'Enable'}
          </button>
          <button class="btn btn-danger btn-admin-delete-test" data-id="${t.id}" style="font-size: 12px; padding: 6px 10px;">
            Delete
          </button>
        </div>
      </div>
    `).join('');

    list.querySelectorAll('.btn-admin-export-excel').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        downloadWithAuth(`/api/export/excel/test/${id}`, `Results-Test-${id}.xlsx`);
      });
    });

    list.querySelectorAll('.btn-admin-toggle-test').forEach(btn => {
      btn.addEventListener('click', async () => {
        const id = btn.getAttribute('data-id');
        await authFetch(`/api/admin/tests/${id}/toggle`, { method: 'PUT' });
        loadAdminDashboard();
      });
    });

    list.querySelectorAll('.btn-admin-delete-test').forEach(btn => {
      btn.addEventListener('click', async () => {
        if (!confirm('Are you sure you want to delete this test? All questions and student attempts for it will also be deleted.')) return;
        const id = btn.getAttribute('data-id');
        await authFetch(`/api/admin/tests/${id}`, { method: 'DELETE' });
        loadAdminDashboard();
      });
    });
  }

  function renderAdminAttempts(attempts) {
    const tbody = document.getElementById('admin-attempts-tbody');
    if (!attempts || attempts.length === 0) {
    tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: var(--text-muted); padding: 28px;">No student exam attempts recorded yet.</td></tr>`;
      return;
    }

    tbody.innerHTML = attempts.map((a, idx) => `
      <tr>
        <td><strong>#${idx + 1}</strong></td>
        <td><strong>${a.studentName}</strong> <br><small style="color: var(--text-muted);">${a.studentUsername}</small></td>
        <td>${a.testTitle}</td>
        <td><strong style="color: var(--primary);">${a.totalScore}</strong> / ${a.maxMarks}</td>
        <td>${a.accuracy}%</td>
        <td>${a.timeSpentFormatted}</td>
        <td>
          <span class="badge ${a.tabSwitchCount === 0 ? 'badge-clean' : 'badge-proctor'}">
            ${a.tabSwitchCount} switches
          </span>
        </td>
        <td>
          <span class="badge ${a.integrityStatus === 'CLEAN' ? 'badge-clean' : (a.integrityStatus === 'FLAGGED' ? 'badge-warning' : 'badge-proctor')}">
            ${a.integrityStatus}
          </span>
        </td>
        <td>
          <button class="btn btn-secondary btn-view-full-result" data-code="${a.attemptCode}" style="padding: 4px 8px; font-size: 11px;">
            View Details
          </button>
        </td>
      </tr>
    `).join('');

    tbody.querySelectorAll('.btn-view-full-result').forEach(btn => {
      btn.addEventListener('click', () => {
        const code = btn.getAttribute('data-code');
        openResultScorecard(code);
      });
    });
  }

  // Admin Tab Switcher
  document.querySelectorAll('[data-admin-tab]').forEach(tab => {
    tab.addEventListener('click', () => {
      document.querySelectorAll('[data-admin-tab]').forEach(t => t.classList.remove('active'));
      tab.classList.add('active');
      const target = tab.getAttribute('data-admin-tab');
      document.querySelectorAll('.admin-tab-content').forEach(c => c.style.display = 'none');
      document.getElementById(`admin-tab-content-${target}`).style.display = 'block';
    });
  });

  document.getElementById('btn-admin-create-test-trigger').addEventListener('click', () => {
    document.querySelector('[data-admin-tab="upload"]').click();
  });

  document.getElementById('btn-admin-export-all-excel').addEventListener('click', (e) => {
    e.preventDefault();
    downloadWithAuth('/api/export/excel/all', 'All-Exam-Results.xlsx');
  });

  // Admin Upload PDF Form
  const adminFileInput = document.getElementById('admin-file-input');
  const adminDropzone = document.getElementById('admin-dropzone');
  const adminSelectedFileLabel = document.getElementById('admin-selected-file-label');
  const adminUploadError = document.getElementById('admin-upload-error');
  let droppedPdfFile = null;

  function setSelectedPdf(file) {
    if (!file) return;
    droppedPdfFile = file;
    adminSelectedFileLabel.textContent = `Selected: ${file.name} (${Math.round(file.size / 1024)} KB)`;
    if (adminUploadError) adminUploadError.style.display = 'none';
  }

  adminFileInput.addEventListener('change', (e) => {
    if (e.target.files.length > 0) {
      setSelectedPdf(e.target.files[0]);
    }
  });

  if (adminDropzone) {
    ['dragenter', 'dragover'].forEach(evt => {
      adminDropzone.addEventListener(evt, (e) => {
        e.preventDefault();
        e.stopPropagation();
        adminDropzone.classList.add('dragover');
      });
    });
    ['dragleave', 'drop'].forEach(evt => {
      adminDropzone.addEventListener(evt, (e) => {
        e.preventDefault();
        e.stopPropagation();
        adminDropzone.classList.remove('dragover');
      });
    });
    adminDropzone.addEventListener('drop', (e) => {
      if (e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files.length > 0) {
        setSelectedPdf(e.dataTransfer.files[0]);
      }
    });
  }

  document.getElementById('admin-upload-pdf-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    if (adminUploadError) adminUploadError.style.display = 'none';

    const fileToUpload = (adminFileInput.files && adminFileInput.files.length > 0)
      ? adminFileInput.files[0]
      : droppedPdfFile;

    if (!fileToUpload) {
      const msg = 'Please choose an MCQ PDF file to upload.';
      if (adminUploadError) {
        adminUploadError.textContent = msg;
        adminUploadError.style.display = 'block';
      } else {
        alert(msg);
      }
      return;
    }

    const btn = document.getElementById('btn-admin-submit-upload');
    btn.disabled = true;
    btn.textContent = 'Studying PDF with Apache PDFBox...';

    const formData = new FormData();
    formData.append('file', fileToUpload);
    formData.append('title', document.getElementById('admin-upload-title').value);
    formData.append('category', document.getElementById('admin-upload-category').value || 'Computer Science');
    formData.append('durationMinutes', document.getElementById('admin-upload-duration').value || '15');
    formData.append('positiveMarks', document.getElementById('admin-upload-pos-marks').value || '1.0');
    formData.append('negativeMarks', document.getElementById('admin-upload-neg-marks').value || '0.0');
    formData.append('proctorMode', document.getElementById('admin-upload-proctor').value || 'strict');

    try {
      const res = await authFetch('/api/admin/tests/upload', {
        method: 'POST',
        body: formData
      });

      if (!res.ok) {
        const errMsg = await parseErrorMessage(res, 'Failed to create test from PDF');
        throw new Error(errMsg);
      }

      const data = await res.json();
      showToast(`Exam "${data.title}" created with ${data.questionCount} questions!`, 'success');
      document.getElementById('admin-upload-pdf-form').reset();
      adminSelectedFileLabel.textContent = '';
      droppedPdfFile = null;
      document.querySelector('[data-admin-tab="tests"]').click();
      loadAdminDashboard();
    } catch (err) {
      if (adminUploadError) {
        adminUploadError.textContent = err.message;
        adminUploadError.style.display = 'block';
      }
      alert(err.message);
    } finally {
      btn.disabled = false;
      btn.textContent = 'Study PDF & Publish CBT Exam →';
    }
  });

  /* =========================================================
     3. STUDENT PORTAL LOGIC
     ========================================================= */
  async function loadStudentPortal() {
    showSpinner();
    try {
      // 1. Available tests
      const testsRes = await authFetch('/api/student/tests');
      const tests = await testsRes.json();
      document.getElementById('student-available-count').textContent = tests.length;
      renderStudentAvailableTests(tests);

      // 2. Past attempts
      const historyRes = await authFetch('/api/student/attempts');
      const history = await historyRes.json();
      document.getElementById('student-history-count').textContent = history.length;
      renderStudentHistory(history);
    } catch (e) {
      console.error('Error loading student portal:', e);
      showToast('Failed to load portal data.', 'error');
    } finally {
      hideSpinner();
    }
  }

  function switchStudentTab(tabName) {
    document.querySelectorAll('[data-student-tab]').forEach(t => t.classList.remove('active'));
    document.querySelector(`[data-student-tab="${tabName}"]`).classList.add('active');
    document.querySelectorAll('.student-tab-content').forEach(c => c.style.display = 'none');
    document.getElementById(`student-tab-content-${tabName}`).style.display = 'block';
  }

  document.querySelectorAll('[data-student-tab]').forEach(tab => {
    tab.addEventListener('click', () => {
      switchStudentTab(tab.getAttribute('data-student-tab'));
    });
  });

  function renderStudentAvailableTests(tests) {
    const grid = document.getElementById('student-available-grid');
    if (!tests || tests.length === 0) {
      grid.innerHTML = `
        <div class="empty-state">
          <div class="empty-state-icon">🎓</div>
          <p class="empty-state-msg">No examinations are currently active.<br>Please check back later.</p>
        </div>`;
      return;
    }

    grid.innerHTML = tests.map(t => `
      <div class="test-card">
        <div class="test-card-header">
          <span class="badge" style="background: #e0e7ff; color: #4338ca;">${t.category}</span>
          <span class="badge badge-clean">Active</span>
        </div>
        <h3 class="test-card-title">${t.title}</h3>
        <p class="test-card-desc">${t.description || 'Proctored examination'}</p>
        <div class="test-card-chips">
          <span class="test-chip">⏱️ ${t.durationMinutes} mins</span>
          <span class="test-chip">❓ ${t.questionCount} Questions</span>
          <span class="test-chip">🎯 +${t.positiveMarks}, -${t.negativeMarks} Marks</span>
          <span class="test-chip">🛡️ ${t.proctorMode.toUpperCase()} PROCTOR</span>
        </div>
        <button class="btn btn-primary btn-student-start-exam" data-id="${t.id}" style="width: 100%; margin-top: auto;">
          Start Examination →
        </button>
      </div>
    `).join('');

    grid.querySelectorAll('.btn-student-start-exam').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        startStudentExam(id);
      });
    });
  }

  function renderStudentHistory(history) {
    const tbody = document.getElementById('student-history-tbody');
    if (!history || history.length === 0) {
      tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: var(--text-muted); padding: 28px;">You haven't attempted any exams yet. Start one from the Available Exams tab!</td></tr>`;
      return;
    }

    tbody.innerHTML = history.map(a => `
      <tr>
        <td><strong>${a.testTitle}</strong></td>
        <td><strong style="color: var(--primary);">${a.totalScore}</strong> / ${a.maxMarks}</td>
        <td>${a.percentage}%</td>
        <td>${a.accuracy}%</td>
        <td>${a.timeSpentFormatted}</td>
        <td>
          <span class="badge ${a.tabSwitchCount === 0 ? 'badge-clean' : 'badge-proctor'}">
            ${a.tabSwitchCount} switches
          </span>
        </td>
        <td>
          <span class="badge ${a.integrityStatus === 'CLEAN' ? 'badge-clean' : (a.integrityStatus === 'FLAGGED' ? 'badge-warning' : 'badge-proctor')}">
            ${a.integrityStatus}
          </span>
        </td>
        <td>${a.submittedAt ? a.submittedAt.replace('T', ' ').substring(0, 16) : 'N/A'}</td>
        <td style="white-space: nowrap;">
          <button class="btn btn-secondary btn-view-full-result" data-code="${a.attemptCode}" style="padding: 4px 8px; font-size: 11px;">
            Analytics
          </button>
          <button type="button" class="btn btn-primary btn-student-export-pdf" data-code="${a.attemptCode}" style="padding: 4px 8px; font-size: 11px;">
            PDF
          </button>
        </td>
      </tr>
    `).join('');

    tbody.querySelectorAll('.btn-student-export-pdf').forEach(btn => {
      btn.addEventListener('click', () => {
        const code = btn.getAttribute('data-code');
        downloadWithAuth(`/api/export/pdf/${code}`, `Scorecard-${code.substring(0, 8)}.pdf`);
      });
    });

    tbody.querySelectorAll('.btn-view-full-result').forEach(btn => {
      btn.addEventListener('click', () => {
        const code = btn.getAttribute('data-code');
        openResultScorecard(code);
      });
    });
  }

  /* =========================================================
     4. REAL CBT EXAM RUNNER & TAB SWITCH AUTO-SUBMIT PROCTOR
     ========================================================= */
  async function startStudentExam(testId) {
    try {
      const res = await authFetch(`/api/student/tests/${testId}/start`, { method: 'POST' });
      const testView = await res.json();
      if (!res.ok) throw new Error(testView.message || 'Cannot start exam');

      currentExamView = testView;
      activeAttemptCode = testView.attemptCode;
      userAnswers = {};
      questionStates = {};
      currentQuestionIdx = 0;
      remainingSeconds = testView.durationMinutes * 60;
      isExamActive = true;

      // Populate meta
      document.getElementById('exam-title-display').textContent = testView.title;
      document.getElementById('exam-candidate-display').textContent = currentUser.fullName || currentUser.username;
      document.getElementById('palette-candidate-name').textContent = currentUser.fullName || currentUser.username;
      document.getElementById('avatar-initials').textContent = (currentUser.fullName || currentUser.username).charAt(0).toUpperCase();
      document.getElementById('q-total-num').textContent = testView.questions.length;
      document.getElementById('q-marks-indicator').textContent = `+${testView.positiveMarks}, -${testView.negativeMarks} Marks`;

      document.getElementById('header-switch-count').textContent = '0';
      document.getElementById('exam-switch-count').textContent = '0';

      testView.questions.forEach((q, idx) => {
        questionStates[q.id] = (idx === 0) ? 'not_answered' : 'not_visited';
      });

      showView('exam');
      renderCurrentExamQuestion();
      updateExamPalette();
      startExamTimer();
      setupExamProctorListeners();
    } catch (e) {
      alert(e.message);
    }
  }

  function playAlertSound() {
    try {
      const AudioContext = window.AudioContext || window.webkitAudioContext;
      if (!audioCtx && AudioContext) audioCtx = new AudioContext();
      if (audioCtx) {
        if (audioCtx.state === 'suspended') audioCtx.resume();
        const osc = audioCtx.createOscillator();
        const gain = audioCtx.createGain();
        osc.connect(gain);
        gain.connect(audioCtx.destination);
        osc.type = 'sawtooth';
        osc.frequency.setValueAtTime(880, audioCtx.currentTime);
        osc.frequency.setValueAtTime(440, audioCtx.currentTime + 0.15);
        gain.gain.setValueAtTime(0.3, audioCtx.currentTime);
        gain.gain.exponentialRampToValueAtTime(0.01, audioCtx.currentTime + 0.4);
        osc.start();
        osc.stop(audioCtx.currentTime + 0.45);
      }
    } catch (e) {}
  }

  function startExamTimer() {
    if (examTimerInterval) clearInterval(examTimerInterval);
    const timerText = document.getElementById('timer-text');
    const examTimerBox = document.getElementById('exam-timer');

    examTimerInterval = setInterval(() => {
      remainingSeconds--;
      const m = Math.floor(remainingSeconds / 60);
      const s = remainingSeconds % 60;
      timerText.textContent = `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;

      if (remainingSeconds <= 60) {
        examTimerBox.className = 'timer-box timer-danger';
      } else if (remainingSeconds <= 180) {
        examTimerBox.className = 'timer-box timer-warning';
      } else {
        examTimerBox.className = 'timer-box';
      }

      if (remainingSeconds <= 0) {
        clearInterval(examTimerInterval);
        submitStudentExam('TIMEOUT');
      }
    }, 1000);
  }

  function setupExamProctorListeners() {
    const handleViolation = async (type, desc) => {
      if (!isExamActive || !activeAttemptCode) return;
      const now = Date.now();
      if (now - lastViolationTime < 1200) return;
      lastViolationTime = now;

      playAlertSound();

      try {
        const res = await authFetch(`/api/student/attempts/${activeAttemptCode}/violation`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ type, description: desc })
        });
        const data = await res.json();

        document.getElementById('header-switch-count').textContent = data.tabSwitchCount;
        document.getElementById('exam-switch-count').textContent = data.tabSwitchCount;

        if (data.autoSubmitted) {
          isExamActive = false;
          if (examTimerInterval) clearInterval(examTimerInterval);

          document.getElementById('modal-violation-text').innerHTML = `
            You switched tabs or lost window focus during the examination.
            <br><br>
            <strong>Total server-registered tab switches: ${data.tabSwitchCount}</strong>
            <br><br>
            As per strict anti-cheating regulations, <strong>your examination has been automatically submitted</strong>.
          `;
          modalViolation.classList.add('active');

          await submitStudentExam('TAB_SWITCH');
        }
      } catch (e) {
        console.error('Failed to report violation', e);
      }
    };

    document.addEventListener('visibilitychange', () => {
      if (document.hidden && isExamActive) {
        handleViolation('TAB_SWITCH', 'Switched to another tab or minimized window');
      }
    });

    window.addEventListener('blur', () => {
      setTimeout(() => {
        if (!document.hasFocus() && isExamActive) {
          handleViolation('WINDOW_BLUR', 'Test window lost focus (clicked outside or switched app)');
        }
      }, 150);
    });
  }

  function renderCurrentExamQuestion() {
    const q = currentExamView.questions[currentQuestionIdx];
    if (!q) return;

    document.getElementById('q-current-num').textContent = currentQuestionIdx + 1;
    document.getElementById('q-topic-tag').textContent = q.topic || 'General';
    document.getElementById('q-text-display').textContent = q.question;

    // Update progress bar
    const total = currentExamView.questions.length;
    const answered = Object.keys(userAnswers).length;
    const pct = total > 0 ? Math.round((answered / total) * 100) : 0;
    const bar = document.getElementById('exam-progress-bar');
    if (bar) bar.style.width = pct + '%';

    const container = document.getElementById('q-options-container');
    container.innerHTML = '';
    const selectedOpt = userAnswers[q.id];

    q.options.forEach((optText, optIdx) => {
      const letter = ['A', 'B', 'C', 'D', 'E'][optIdx] || 'A';
      const isSelected = (selectedOpt === optIdx);

      const card = document.createElement('div');
      card.className = `opt-card ${isSelected ? 'selected' : ''}`;
      card.innerHTML = `
        <div class="opt-letter">${letter}</div>
        <div class="opt-text">${optText}</div>
      `;

      card.addEventListener('click', () => {
        userAnswers[q.id] = optIdx;
        questionStates[q.id] = 'answered';
        renderCurrentExamQuestion();
        updateExamPalette();
      });

      container.appendChild(card);
    });

    document.getElementById('btn-prev-q').disabled = (currentQuestionIdx === 0);
  }

  function updateExamPalette() {
    let ans = 0, notans = 0, marked = 0, notvis = 0;
    currentExamView.questions.forEach(q => {
      const s = questionStates[q.id];
      if (s === 'answered') ans++;
      else if (s === 'not_answered') notans++;
      else if (s === 'marked') marked++;
      else notvis++;
    });

    document.getElementById('count-legend-ans').textContent = ans;
    document.getElementById('count-legend-notans').textContent = notans;
    document.getElementById('count-legend-marked').textContent = marked;
    document.getElementById('count-legend-notvisited').textContent = notvis;

    const grid = document.getElementById('palette-grid');
    grid.innerHTML = '';
    currentExamView.questions.forEach((q, idx) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      const state = questionStates[q.id] || 'not_visited';
      btn.className = `palette-btn status-${state} ${idx === currentQuestionIdx ? 'active' : ''}`;
      btn.textContent = idx + 1;

      btn.addEventListener('click', () => {
        currentQuestionIdx = idx;
        if (questionStates[q.id] === 'not_visited') questionStates[q.id] = 'not_answered';
        renderCurrentExamQuestion();
        updateExamPalette();
      });

      grid.appendChild(btn);
    });
  }

  // Question Actions
  document.getElementById('btn-prev-q').addEventListener('click', () => {
    if (currentQuestionIdx > 0) {
      currentQuestionIdx--;
      renderCurrentExamQuestion();
      updateExamPalette();
    }
  });

  document.getElementById('btn-clear-response').addEventListener('click', () => {
    const q = currentExamView.questions[currentQuestionIdx];
    delete userAnswers[q.id];
    questionStates[q.id] = 'not_answered';
    renderCurrentExamQuestion();
    updateExamPalette();
  });

  document.getElementById('btn-mark-review').addEventListener('click', () => {
    const q = currentExamView.questions[currentQuestionIdx];
    questionStates[q.id] = 'marked';
    if (currentQuestionIdx < currentExamView.questions.length - 1) currentQuestionIdx++;
    renderCurrentExamQuestion();
    updateExamPalette();
  });

  document.getElementById('btn-save-next').addEventListener('click', () => {
    const q = currentExamView.questions[currentQuestionIdx];
    if (userAnswers[q.id] !== undefined) {
      questionStates[q.id] = 'answered';
    } else {
      questionStates[q.id] = 'not_answered';
    }
    if (currentQuestionIdx < currentExamView.questions.length - 1) currentQuestionIdx++;
    renderCurrentExamQuestion();
    updateExamPalette();
  });

  // Manual Submission Confirmation
  document.getElementById('btn-manual-submit').addEventListener('click', () => {
    const answeredCount = Object.keys(userAnswers).length;
    document.getElementById('modal-submit-summary').textContent = 
      `Answered: ${answeredCount} / ${currentExamView.questions.length} questions.`;
    modalConfirmSubmit.classList.add('active');
  });

  document.getElementById('btn-cancel-submit').addEventListener('click', () => {
    modalConfirmSubmit.classList.remove('active');
  });

  document.getElementById('btn-confirm-submit').addEventListener('click', async () => {
    modalConfirmSubmit.classList.remove('active');
    isExamActive = false;
    if (examTimerInterval) clearInterval(examTimerInterval);
    await submitStudentExam('MANUAL');
  });

  document.getElementById('btn-modal-view-results').addEventListener('click', () => {
    modalViolation.classList.remove('active');
  });

  async function submitStudentExam(reason) {
    isExamActive = false;
    if (examTimerInterval) clearInterval(examTimerInterval);

    const timeSpent = (currentExamView.durationMinutes * 60) - remainingSeconds;

    try {
      const res = await authFetch(`/api/student/attempts/${activeAttemptCode}/submit`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          answers: userAnswers,
          reason: reason,
          timeSpentSeconds: timeSpent > 0 ? timeSpent : 0
        })
      });

      const fullResult = await res.json();
      displayResultScorecard(fullResult);
    } catch (e) {
      console.error('Error submitting exam:', e);
    }
  }

  /* =========================================================
     5. RESULTS & VISUAL ANALYTICS DASHBOARD
     ========================================================= */
  async function openResultScorecard(attemptCode) {
    try {
      const url = (currentUser && currentUser.role === 'ROLE_ADMIN')
        ? `/api/admin/attempts/${attemptCode}`
        : `/api/student/attempts/${attemptCode}`;
      const res = await authFetch(url);
      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Failed to load scorecard'));
      }
      const fullResult = await res.json();
      displayResultScorecard(fullResult);
    } catch (e) {
      alert('Failed to load scorecard: ' + e.message);
    }
  }

  function displayResultScorecard(res) {
    const a = res.attempt;

    document.getElementById('res-score-marks').textContent = a.totalScore;
    document.getElementById('res-max-marks').textContent = a.maxMarks;
    document.getElementById('res-percentage').textContent = `${a.percentage}%`;

    const statusBadge = document.getElementById('res-status-badge');
    if (a.autoSubmitted) {
      statusBadge.textContent = 'Auto-Submitted (Tab Violation)';
      statusBadge.style.color = '#f87171';
    } else {
      statusBadge.textContent = 'Completed Normally';
      statusBadge.style.color = '#34d399';
    }

    // Tab Switches
    document.getElementById('res-tab-switches-num').textContent = a.tabSwitchCount;
    const integBox = document.getElementById('res-integrity-count');
    const integDesc = document.getElementById('res-integrity-desc');
    if (a.tabSwitchCount > 0) {
      integBox.className = 'integrity-count alert';
      integDesc.innerHTML = `<strong style="color: #fca5a5;">Server Flagged for Cheating:</strong> ${a.tabSwitchCount} tab switch(es) / focus changes recorded during this exam.`;
    } else {
      integBox.className = 'integrity-count clean';
      integDesc.textContent = 'Clean exam attempt. Zero tab switches recorded by the proctor.';
    }

    // Quick Stats
    const totalCorrect = res.questionReviews.filter(r => r.correct).length;
    const totalIncorrect = res.questionReviews.filter(r => r.attempted && !r.correct).length;
    const totalUnattempted = res.questionReviews.filter(r => !r.attempted).length;

    document.getElementById('res-stat-correct').textContent = totalCorrect;
    document.getElementById('res-stat-incorrect').textContent = totalIncorrect;
    document.getElementById('res-stat-unattempted').textContent = totalUnattempted;
    document.getElementById('res-stat-time').textContent = a.timeSpentFormatted;

    // Visual Charts with Chart.js
    renderResultCharts(totalCorrect, totalIncorrect, totalUnattempted, res.topicAnalysis);

    // Topic Performance Table
    const topicTbody = document.getElementById('res-topic-tbody');
    if (res.topicAnalysis && res.topicAnalysis.length > 0) {
      document.getElementById('res-topic-table-section').style.display = 'block';
      topicTbody.innerHTML = res.topicAnalysis.map(t => `
        <tr>
          <td><strong>${t.topic}</strong></td>
          <td>${t.totalQuestions}</td>
          <td><span style="color: var(--success); font-weight: 700;">${t.correct}</span></td>
          <td><span style="color: var(--danger); font-weight: 700;">${t.incorrect}</span></td>
          <td><strong>${t.score}</strong> / ${t.maxScore}</td>
          <td>
            <div style="display: flex; align-items: center; gap: 8px;">
              <div style="flex: 1; height: 6px; background: #e2e8f0; border-radius: 9999px; overflow: hidden;">
                <div style="height: 100%; width: ${t.accuracyPercentage}%; background: ${t.accuracyPercentage >= 70 ? '#10b981' : (t.accuracyPercentage >= 40 ? '#f59e0b' : '#ef4444')};"></div>
              </div>
              <span style="font-weight: 700; font-size: 12px;">${t.accuracyPercentage}%</span>
            </div>
          </td>
        </tr>
      `).join('');
    } else {
      document.getElementById('res-topic-table-section').style.display = 'none';
    }

    // Violations Audit Log
    const auditSection = document.getElementById('res-audit-section');
    const auditTbody = document.getElementById('res-audit-tbody');
    if (res.violations && res.violations.length > 0) {
      auditSection.style.display = 'block';
      auditTbody.innerHTML = res.violations.map(v => `
        <tr>
          <td><strong>#${v.violationNumber}</strong></td>
          <td><span class="badge badge-proctor">${v.type}</span></td>
          <td>${v.timestamp}</td>
          <td>${v.description}</td>
        </tr>
      `).join('');
    } else {
      auditSection.style.display = 'none';
    }

    // Review counts
    document.getElementById('count-rev-all').textContent = res.questionReviews.length;
    document.getElementById('count-rev-correct').textContent = totalCorrect;
    document.getElementById('count-rev-incorrect').textContent = totalIncorrect;
    document.getElementById('count-rev-unattempted').textContent = totalUnattempted;

    window.currentReviewItems = res.questionReviews;
    renderDetailedQuestionReviews('all');

    // PDF Download Link
    const pdfBtn = document.getElementById('btn-download-pdf-scorecard');
    pdfBtn.href = '#';
    pdfBtn.onclick = (e) => {
      e.preventDefault();
      downloadWithAuth(`/api/export/pdf/${a.attemptCode}`, `Scorecard-${a.attemptCode.substring(0, 8)}.pdf`);
    };

    showView('results');
  }

  function renderResultCharts(correct, incorrect, unattempted, topicAnalysis) {
    // 1. Accuracy Doughnut Chart
    const ctxDoughnut = document.getElementById('chart-doughnut-breakdown').getContext('2d');
    if (doughnutChart) doughnutChart.destroy();

    doughnutChart = new Chart(ctxDoughnut, {
      type: 'doughnut',
      data: {
        labels: ['Correct', 'Incorrect', 'Unattempted'],
        datasets: [{
          data: [correct, incorrect, unattempted],
          backgroundColor: ['#10b981', '#ef4444', '#cbd5e1'],
          borderWidth: 2,
          hoverOffset: 4
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { position: 'bottom' }
        }
      }
    });

    // 2. Topic Performance Bar Chart
    const ctxBar = document.getElementById('chart-bar-topics').getContext('2d');
    if (barTopicsChart) barTopicsChart.destroy();

    const topicLabels = topicAnalysis.map(t => t.topic);
    const topicAccuracies = topicAnalysis.map(t => t.accuracyPercentage);

    barTopicsChart = new Chart(ctxBar, {
      type: 'bar',
      data: {
        labels: topicLabels,
        datasets: [{
          label: 'Accuracy (%)',
          data: topicAccuracies,
          backgroundColor: '#6366f1',
          borderRadius: 6
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        scales: {
          y: {
            beginAtZero: true,
            max: 100,
            ticks: { callback: v => v + '%' }
          }
        },
        plugins: {
          legend: { display: false }
        }
      }
    });
  }

  function renderDetailedQuestionReviews(filter = 'all') {
    const items = window.currentReviewItems || [];
    let filtered = items;
    if (filter === 'correct') filtered = items.filter(r => r.correct);
    else if (filter === 'incorrect') filtered = items.filter(r => r.attempted && !r.correct);
    else if (filter === 'unattempted') filtered = items.filter(r => !r.attempted);

    const list = document.getElementById('review-questions-list');
    list.innerHTML = filtered.map(r => {
      let statusClass = r.correct ? 'is-correct' : (r.attempted ? 'is-incorrect' : 'is-unattempted');
      let statusBadge = r.correct
        ? `<span class="badge badge-clean">✓ Correct (+${r.marksEarned})</span>`
        : (r.attempted
          ? `<span class="badge badge-proctor">✗ Incorrect (${r.marksEarned})</span>`
          : `<span class="badge" style="background: #e2e8f0; color: #475569;">Unattempted</span>`);

      const optsHtml = r.options.map((opt, idx) => {
        const letter = ['A', 'B', 'C', 'D', 'E'][idx] || 'A';
        let cls = '';
        let badge = '';
        if (idx === r.correctOption) {
          cls = 'system-correct';
          badge = '<span style="color: #166534; font-weight: 700;">✓ Correct Key</span>';
        }
        if (idx === r.selectedOption) {
          if (r.correct) {
            cls = 'user-correct';
            badge = '<span style="color: #065f46; font-weight: 700;">✓ Your Choice</span>';
          } else {
            cls = 'user-wrong';
            badge = '<span style="color: #991b1b; font-weight: 700;">✗ Your Choice</span>';
          }
        }
        return `
          <div class="review-option ${cls}">
            <span><strong>${letter}.</strong> ${opt}</span>
            ${badge}
          </div>
        `;
      }).join('');

      return `
        <div class="review-item ${statusClass}">
          <div class="review-item-header">
            <div>
              <span class="q-num-badge">Question ${r.questionNumber}</span>
              <span class="badge" style="background: #ede9fe; color: #6d28d9; margin-left: 6px;">${r.topic}</span>
            </div>
            ${statusBadge}
          </div>
          <div class="review-question-text">${r.question}</div>
          <div class="review-options-list">${optsHtml}</div>
          ${r.explanation ? `<div class="explanation-box"><strong>Explanation:</strong> ${r.explanation}</div>` : ''}
        </div>
      `;
    }).join('');
  }

  document.querySelectorAll('.filter-tab[data-filter]').forEach(tab => {
    tab.addEventListener('click', () => {
      document.querySelectorAll('.filter-tab[data-filter]').forEach(t => t.classList.remove('active'));
      tab.classList.add('active');
      renderDetailedQuestionReviews(tab.getAttribute('data-filter'));
    });
  });

  document.getElementById('btn-print-scorecard').addEventListener('click', () => window.print());

  document.getElementById('btn-back-to-portal').addEventListener('click', () => {
    if (currentUser && currentUser.role === 'ROLE_ADMIN') {
      showView('admin');
      loadAdminDashboard();
    } else {
      showView('student');
      loadStudentPortal();
    }
  });

  /* =========================================================
     6. LEADERBOARD VIEW
     ========================================================= */
  async function loadLeaderboard(testId = null) {
    try {
      // 1. Populate test selector
      const select = document.getElementById('leaderboard-test-select');
      const testsRes = await authFetch(currentUser && currentUser.role === 'ROLE_ADMIN' ? '/api/admin/tests' : '/api/student/tests');
      const tests = await testsRes.json();

      select.innerHTML = '<option value="global">🏆 Global Leaderboard (All Tests)</option>' +
        tests.map(t => `<option value="${t.id}" ${testId == t.id ? 'selected' : ''}>${t.title}</option>`).join('');

      // 2. Fetch leaderboard data
      const url = testId && testId !== 'global'
        ? `/api/leaderboard/test/${testId}`
        : `/api/leaderboard/global`;

      const res = await authFetch(url);
      const entries = await res.json();
      renderLeaderboard(entries);
    } catch (e) {
      console.error('Error loading leaderboard:', e);
    }
  }

  function renderLeaderboard(entries) {
    const tbody = document.getElementById('leaderboard-tbody');
    if (!entries || entries.length === 0) {
      tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: var(--text-muted); padding: 30px;">No ranked candidates yet.</td></tr>`;
      return;
    }

    tbody.innerHTML = entries.map(e => {
      let rankBadge = `<strong>#${e.rank}</strong>`;
      if (e.rank === 1) rankBadge = `<span style="font-size: 18px;">🥇</span> #1`;
      else if (e.rank === 2) rankBadge = `<span style="font-size: 18px;">🥈</span> #2`;
      else if (e.rank === 3) rankBadge = `<span style="font-size: 18px;">🥉</span> #3`;

      return `
        <tr>
          <td>${rankBadge}</td>
          <td><strong>${e.studentName}</strong> <br><small style="color: var(--text-muted);">${e.studentUsername}</small></td>
          <td>${e.testTitle}</td>
          <td><strong style="color: var(--primary); font-size: 14px;">${e.score}</strong> / ${e.maxMarks}</td>
          <td><strong>${e.accuracy}%</strong></td>
          <td>${e.timeSpentFormatted}</td>
          <td>
            <span class="badge ${e.tabSwitchCount === 0 ? 'badge-clean' : 'badge-proctor'}">
              ${e.tabSwitchCount} switches
            </span>
          </td>
          <td>
            <span class="badge ${e.integrityStatus === 'CLEAN' ? 'badge-clean' : (e.integrityStatus === 'FLAGGED' ? 'badge-warning' : 'badge-proctor')}">
              ${e.integrityStatus}
            </span>
          </td>
          <td>${e.submittedAt ? e.submittedAt.substring(0, 10) : ''}</td>
        </tr>
      `;
    }).join('');
  }

  document.getElementById('leaderboard-test-select').addEventListener('change', (e) => {
    loadLeaderboard(e.target.value);
  });

  // Keyboard navigation during exam (1-4 or A-D)
  document.addEventListener('keydown', (e) => {
    if (!isExamActive || !currentExamView) return;
    const key = e.key.toUpperCase();
    let optIdx = -1;
    if (key === '1' || key === 'A') optIdx = 0;
    else if (key === '2' || key === 'B') optIdx = 1;
    else if (key === '3' || key === 'C') optIdx = 2;
    else if (key === '4' || key === 'D') optIdx = 3;

    const q = currentExamView.questions[currentQuestionIdx];
    if (optIdx >= 0 && q && optIdx < q.options.length) {
      userAnswers[q.id] = optIdx;
      questionStates[q.id] = 'answered';
      renderCurrentExamQuestion();
      updateExamPalette();
    }
  });

  // Fullscreen Toggle
  document.getElementById('btn-fullscreen-toggle').addEventListener('click', () => {
    if (!document.fullscreenElement) {
      document.documentElement.requestFullscreen().catch(() => {});
    } else {
      document.exitFullscreen().catch(() => {});
    }
  });

  // Initialize Auth state on startup
  initAuth();
});
