/**
 * ExamGuard CBT Platform - Unified Frontend Controller
 * Guest-first PDF-to-CBT flow with optional JWT Login/Signup,
 * real-time tab-switch proctoring, Chart.js analytics, history, leaderboard, and PDF/Excel exports.
 */

/* =========================================================
   UI HELPERS — Toast, Spinner, Dark Mode, Hamburger
   ========================================================= */

function showToast(message, type = 'info') {
  const container = document.getElementById('toast-container');
  if (!container) return;
  const toast = document.createElement('div');
  toast.className = `toast toast-${type}`;
  const icons = { success: '✓', error: '✕', info: 'ℹ' };
  const iconSpan = document.createElement('span');
  iconSpan.style.fontSize = '16px';
  iconSpan.textContent = icons[type] || 'ℹ';
  const msgSpan = document.createElement('span');
  msgSpan.textContent = message;
  toast.appendChild(iconSpan);
  toast.appendChild(msgSpan);
  container.appendChild(toast);
  const timer = setTimeout(() => {
    toast.classList.add('hiding');
    toast.addEventListener('animationend', () => toast.remove());
  }, 3500);
  toast.addEventListener('click', () => { clearTimeout(timer); toast.remove(); });
}

function showSpinner() {
  const el = document.getElementById('global-spinner');
  if (el) el.classList.add('active');
}

function hideSpinner() {
  const el = document.getElementById('global-spinner');
  if (el) el.classList.remove('active');
}

function escapeHtml(str) {
  if (str === null || str === undefined) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

// --- Dark / Light Mode ---
(function initDarkMode() {
  const html = document.documentElement;
  const btn = document.getElementById('btn-dark-toggle');
  const saved = localStorage.getItem('examguard_theme');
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
  const btn = document.getElementById('btn-hamburger');
  if (drawer) {
    drawer.classList.remove('open');
    drawer.setAttribute('aria-hidden', 'true');
  }
  if (btn) {
    btn.setAttribute('aria-expanded', 'false');
    const open = btn.querySelector('.ham-open');
    const close = btn.querySelector('.ham-close');
    if (open) open.style.display = '';
    if (close) close.style.display = 'none';
  }
}

(function initHamburger() {
  const btn = document.getElementById('btn-hamburger');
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
      const open = btn.querySelector('.ham-open');
      const close = btn.querySelector('.ham-close');
      if (open) open.style.display = 'none';
      if (close) close.style.display = '';
    }
  });

  const map = {
    'mob-nav-home': 'nav-home',
    'mob-nav-history': 'nav-history',
    'mob-nav-leaderboard': 'nav-leaderboard'
  };
  Object.entries(map).forEach(([mobId, deskId]) => {
    const mob = document.getElementById(mobId);
    const desk = document.getElementById(deskId);
    if (mob && desk) {
      mob.addEventListener('click', () => {
        closeMobileNav();
        desk.click();
      });
    }
  });

  const mobOpenAuth = document.getElementById('mob-btn-open-auth');
  const deskOpenAuth = document.getElementById('btn-open-auth');
  if (mobOpenAuth && deskOpenAuth) {
    mobOpenAuth.addEventListener('click', () => {
      closeMobileNav();
      deskOpenAuth.click();
    });
  }

  const mobLogout = document.getElementById('mob-btn-logout');
  const deskLogout = document.getElementById('btn-logout');
  if (mobLogout && deskLogout) {
    mobLogout.addEventListener('click', () => {
      closeMobileNav();
      deskLogout.click();
    });
  }

  document.addEventListener('click', (e) => {
    const header = document.querySelector('.app-header');
    if (drawer.classList.contains('open') && header && !header.contains(e.target)) {
      closeMobileNav();
    }
  });
})();

function syncMobileNav(isLoggedIn) {
  const mobHistory = document.getElementById('mob-nav-history');
  const mobUser = document.getElementById('mob-user-controls');
  const mobAuth = document.getElementById('mob-auth-controls');
  if (mobHistory) mobHistory.style.display = isLoggedIn ? 'block' : 'none';
  if (mobUser) mobUser.style.display = isLoggedIn ? 'block' : 'none';
  if (mobAuth) mobAuth.style.display = isLoggedIn ? 'none' : 'block';
}

/* =========================================================
   MAIN APPLICATION
   ========================================================= */

document.addEventListener('DOMContentLoaded', () => {
  const MAX_PDF_BYTES = 10 * 1024 * 1024; // 10 MB backend limit

  const API_BASE_URL = (window.APP_CONFIG && typeof window.APP_CONFIG.API_BASE_URL === 'string')
    ? window.APP_CONFIG.API_BASE_URL.replace(/\/+$/, '')
    : '';

  function apiUrl(path) {
    if (!path) return API_BASE_URL;
    if (/^https?:\/\//i.test(path)) return path;
    return `${API_BASE_URL}${path.startsWith('/') ? path : '/' + path}`;
  }

  // App State
  let currentUser = null;
  let authToken = null;
  let currentViewName = 'home';
  let activeHomeTab = 'available';

  // Exam State
  let activeAttemptCode = null;
  let currentExamView = null;
  let examTimerInterval = null;
  let remainingSeconds = 600;
  let userAnswers = {};
  let questionStates = {};
  let currentQuestionIdx = 0;
  let lastViolationTime = 0;
  let isExamActive = false;
  let audioCtx = null;

  // Results State
  let currentResultAttemptCode = null;
  let currentResultTestId = null;
  let doughnutChart = null;
  let barTopicsChart = null;

  // Views
  const views = {
    home: document.getElementById('view-home'),
    history: document.getElementById('view-history'),
    exam: document.getElementById('view-exam'),
    results: document.getElementById('view-results'),
    leaderboard: document.getElementById('view-leaderboard')
  };

  // Nav Elements
  const navHome = document.getElementById('nav-home');
  const navHistory = document.getElementById('nav-history');
  const navLeaderboard = document.getElementById('nav-leaderboard');
  const authControls = document.getElementById('auth-controls');
  const userControls = document.getElementById('user-controls');
  const navUsername = document.getElementById('nav-username');
  const navAvatar = document.getElementById('nav-avatar');

  // Modals
  const modalAuth = document.getElementById('modal-auth');
  const modalViolation = document.getElementById('modal-violation');
  const modalConfirmSubmit = document.getElementById('modal-confirm-submit');

  /* =========================================================
     1. API CLIENT & ERROR PARSING (Always sends credentials for guest_id cookie)
     ========================================================= */
  async function apiFetch(url, options = {}) {
    const headers = Object.assign({}, options.headers || {});
    if (options.body instanceof FormData) {
      delete headers['Content-Type'];
      delete headers['content-type'];
    }
    if (authToken) {
      headers['Authorization'] = `Bearer ${authToken}`;
    }

    const fetchOpts = Object.assign({}, options, {
      headers,
      credentials: 'include'
    });

    const res = await fetch(apiUrl(url), fetchOpts);

    if (res.status === 401 && !options.ignoreAuthRedirect) {
      if (authToken) {
        clearStoredAuth();
        updateAuthUI();
      }
      modalAuth.classList.add('active');
      throw new Error('Session expired. Please sign in again.');
    }

    return res;
  }

  async function parseErrorMessage(res, fallback) {
    if (res.status === 403) {
      return 'Access denied: you do not own this resource or lack permission.';
    }
    if (res.status === 413) {
      return 'Uploaded file is too large. Maximum allowed size is 10MB.';
    }
    if (res.status === 404) {
      return fallback || 'Requested resource was not found.';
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

  async function downloadFile(path, fallbackFilename) {
    showSpinner();
    try {
      const res = await apiFetch(path, { method: 'GET' });
      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, `Download failed (${res.status})`));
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
      showToast(`Downloaded ${filename}`, 'success');
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      hideSpinner();
    }
  }

  /* =========================================================
     2. VIEW & NAVIGATION MANAGEMENT
     ========================================================= */
  function showView(viewName, hashValue = null) {
    currentViewName = viewName;
    Object.values(views).forEach(v => v.classList.remove('active'));
    if (views[viewName]) {
      views[viewName].classList.add('active');
    }

    document.querySelectorAll('.nav-link-btn').forEach(btn => btn.classList.remove('active'));
    if (viewName === 'home') navHome.classList.add('active');
    else if (viewName === 'history') navHistory.classList.add('active');
    else if (viewName === 'leaderboard') navLeaderboard.classList.add('active');

    const headerTab = document.getElementById('header-tab-counter');
    const btnFull = document.getElementById('btn-fullscreen-toggle');
    if (viewName === 'exam') {
      headerTab.style.display = 'inline-flex';
      btnFull.style.display = 'inline-flex';
    } else {
      headerTab.style.display = 'none';
      btnFull.style.display = 'none';
    }

    if (hashValue !== null) {
      if (window.location.hash !== hashValue) {
        history.replaceState(null, '', hashValue);
      }
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  function clearStoredAuth() {
    currentUser = null;
    authToken = null;
    localStorage.removeItem('examguard_jwt');
    localStorage.removeItem('examguard_user');
  }

  function saveAuthSession(authResponse) {
    authToken = authResponse.token;
    currentUser = {
      id: authResponse.id,
      username: authResponse.username,
      email: authResponse.email,
      fullName: authResponse.fullName
    };
    localStorage.setItem('examguard_jwt', authToken);
    localStorage.setItem('examguard_user', JSON.stringify(currentUser));
  }

  function updateAuthUI() {
    const isLoggedIn = !!(authToken && currentUser);
    authControls.style.display = isLoggedIn ? 'none' : 'flex';
    userControls.style.display = isLoggedIn ? 'flex' : 'none';
    navHistory.style.display = isLoggedIn ? 'inline-block' : 'none';

    if (isLoggedIn) {
      const displayName = currentUser.fullName || currentUser.username;
      navUsername.textContent = displayName;
      navAvatar.textContent = displayName.charAt(0).toUpperCase();
    }

    const guestSaveBanner = document.getElementById('guest-save-banner');
    if (guestSaveBanner) {
      guestSaveBanner.style.display = isLoggedIn ? 'none' : 'flex';
    }

    syncMobileNav(isLoggedIn);
  }

  async function initApp() {
    authToken = localStorage.getItem('examguard_jwt');
    const userStr = localStorage.getItem('examguard_user');

    if (authToken && userStr) {
      try {
        currentUser = JSON.parse(userStr);
        // Verify stored token silently so stale tokens don't break guest mode
        const res = await apiFetch('/api/auth/me', { ignoreAuthRedirect: true });
        if (res.ok) {
          const fresh = await res.json();
          currentUser = {
            id: fresh.id,
            username: fresh.username,
            email: fresh.email,
            fullName: fresh.fullName
          };
          localStorage.setItem('examguard_user', JSON.stringify(currentUser));
        } else {
          clearStoredAuth();
        }
      } catch {
        clearStoredAuth();
      }
    } else {
      clearStoredAuth();
    }

    updateAuthUI();

    // Restore route on refresh (critical for guest result refresh!)
    const hash = window.location.hash || '';
    const resultMatch = hash.match(/^#result=([a-zA-Z0-9-]+)$/);
    const savedResultCode = sessionStorage.getItem('examguard_last_result_code');

    if (resultMatch && resultMatch[1]) {
      await openResultScorecard(resultMatch[1], true);
    } else if (hash === '#history' && currentUser) {
      showView('history', '#history');
      await loadHistory();
    } else if (hash === '#leaderboard') {
      showView('leaderboard', '#leaderboard');
      await loadLeaderboard();
    } else if (hash === '#results' && savedResultCode) {
      await openResultScorecard(savedResultCode, true);
    } else {
      showView('home', '#home');
      await loadHomeTests();
    }
  }

  /* =========================================================
     3. OPTIONAL LOGIN / SIGNUP & LOGOUT
     ========================================================= */
  const tabAuthLogin = document.getElementById('tab-auth-login');
  const tabAuthSignup = document.getElementById('tab-auth-signup');
  const formLogin = document.getElementById('form-login');
  const formSignup = document.getElementById('form-signup');
  const authErrorMsg = document.getElementById('auth-error-msg');
  const authModalTitle = document.getElementById('auth-modal-title');

  function openAuthModal(mode = 'login') {
    authErrorMsg.style.display = 'none';
    if (mode === 'signup') {
      tabAuthSignup.click();
    } else {
      tabAuthLogin.click();
    }
    modalAuth.classList.add('active');
  }

  document.getElementById('btn-open-auth').addEventListener('click', () => openAuthModal('login'));
  document.getElementById('btn-close-auth').addEventListener('click', () => modalAuth.classList.remove('active'));

  const btnGuestSaveLogin = document.getElementById('btn-guest-save-login');
  if (btnGuestSaveLogin) {
    btnGuestSaveLogin.addEventListener('click', () => openAuthModal('login'));
  }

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
    authModalTitle.textContent = 'Create Account';
    authErrorMsg.style.display = 'none';
  });

  async function handlePostAuthSuccess(toastMessage) {
    modalAuth.classList.remove('active');
    updateAuthUI();
    showToast(toastMessage, 'success');

    // Keep guest result visible after login/signup and re-verify ownership migration
    if (currentViewName === 'results' && currentResultAttemptCode) {
      await openResultScorecard(currentResultAttemptCode, true);
      return;
    }

    if (currentViewName === 'home') {
      await loadHomeTests();
    } else if (currentViewName === 'history') {
      await loadHistory();
    } else if (currentViewName === 'leaderboard') {
      await loadLeaderboard();
    }
  }

  formLogin.addEventListener('submit', async (e) => {
    e.preventDefault();
    authErrorMsg.style.display = 'none';
    const username = document.getElementById('login-username').value.trim();
    const password = document.getElementById('login-password').value;

    const btn = document.getElementById('btn-login-submit');
    btn.disabled = true;
    btn.textContent = 'Signing in...';

    try {
      const res = await fetch(apiUrl('/api/auth/login'), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ username, password })
      });

      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Invalid username or password.'));
      }

      const data = await res.json();
      saveAuthSession(data);
      formLogin.reset();
      await handlePostAuthSuccess(`Welcome back, ${currentUser.fullName || currentUser.username}!`);
    } catch (err) {
      authErrorMsg.textContent = err.message || 'Login failed.';
      authErrorMsg.style.display = 'block';
    } finally {
      btn.disabled = false;
      btn.textContent = 'Sign In';
    }
  });

  formSignup.addEventListener('submit', async (e) => {
    e.preventDefault();
    authErrorMsg.style.display = 'none';
    const fullName = document.getElementById('signup-fullname').value.trim();
    const username = document.getElementById('signup-username').value.trim();
    const email = document.getElementById('signup-email').value.trim();
    const password = document.getElementById('signup-password').value;

    const btn = document.getElementById('btn-signup-submit');
    btn.disabled = true;
    btn.textContent = 'Creating account...';

    try {
      const res = await fetch(apiUrl('/api/auth/signup'), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ fullName, username, email, password })
      });

      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Signup failed.'));
      }

      const data = await res.json();
      saveAuthSession(data);
      formSignup.reset();
      await handlePostAuthSuccess('Account created! Any guest attempts have been saved.');
    } catch (err) {
      authErrorMsg.textContent = err.message || 'Signup failed.';
      authErrorMsg.style.display = 'block';
    } finally {
      btn.disabled = false;
      btn.textContent = 'Create Account';
    }
  });

  function logout() {
    clearStoredAuth();
    currentResultAttemptCode = null;
    currentResultTestId = null;
    sessionStorage.removeItem('examguard_last_result_code');
    updateAuthUI();
    showToast('Logged out successfully.', 'info');
    showView('home', '#home');
    loadHomeTests();
  }

  document.getElementById('btn-logout').addEventListener('click', logout);

  // Navigation Handlers
  document.getElementById('brand-home-link').addEventListener('click', (e) => {
    e.preventDefault();
    if (isExamActive) return;
    showView('home', '#home');
    loadHomeTests();
  });

  navHome.addEventListener('click', () => {
    if (isExamActive) {
      showToast('Please submit your active exam before leaving.', 'error');
      return;
    }
    showView('home', '#home');
    loadHomeTests();
  });

  navHistory.addEventListener('click', () => {
    if (isExamActive) {
      showToast('Please submit your active exam before leaving.', 'error');
      return;
    }
    if (!currentUser) {
      openAuthModal('login');
      return;
    }
    showView('history', '#history');
    loadHistory();
  });

  navLeaderboard.addEventListener('click', () => {
    if (isExamActive) {
      showToast('Please submit your active exam before leaving.', 'error');
      return;
    }
    showView('leaderboard', '#leaderboard');
    loadLeaderboard();
  });

  document.getElementById('btn-history-new-test').addEventListener('click', () => {
    showView('home', '#home');
    loadHomeTests();
  });

  /* =========================================================
     4. HOME PAGE: PDF UPLOAD + TEST SETTINGS + TESTS LIST
     ========================================================= */
  const pdfFileInput = document.getElementById('pdf-file-input');
  const uploadDropzone = document.getElementById('upload-dropzone');
  const selectedFileLabel = document.getElementById('selected-file-label');
  const uploadError = document.getElementById('upload-error');
  let selectedPdfFile = null;

  function showUploadError(msg) {
    uploadError.textContent = msg;
    uploadError.style.display = 'block';
  }

  function clearUploadError() {
    uploadError.style.display = 'none';
    uploadError.textContent = '';
  }

  function setSelectedPdf(file) {
    if (!file) return;
    clearUploadError();

    const isPdf = file.name.toLowerCase().endsWith('.pdf') || file.type === 'application/pdf';
    if (!isPdf) {
      selectedPdfFile = null;
      selectedFileLabel.textContent = '';
      showUploadError('Please select a valid .pdf file.');
      return;
    }

    if (file.size > MAX_PDF_BYTES) {
      selectedPdfFile = null;
      selectedFileLabel.textContent = '';
      showUploadError('File exceeds the 10 MB upload limit. Please choose a smaller PDF.');
      return;
    }

    selectedPdfFile = file;
    const kb = Math.max(1, Math.round(file.size / 1024));
    const sizeLabel = kb >= 1024 ? `${(file.size / (1024 * 1024)).toFixed(2)} MB` : `${kb} KB`;
    selectedFileLabel.textContent = `Selected: ${file.name} (${sizeLabel})`;
  }

  document.getElementById('btn-browse-pdf').addEventListener('click', (e) => {
    e.stopPropagation();
    pdfFileInput.click();
  });

  uploadDropzone.addEventListener('click', () => pdfFileInput.click());

  pdfFileInput.addEventListener('change', (e) => {
    if (e.target.files && e.target.files.length > 0) {
      setSelectedPdf(e.target.files[0]);
    }
  });

  ['dragenter', 'dragover'].forEach(evt => {
    uploadDropzone.addEventListener(evt, (e) => {
      e.preventDefault();
      e.stopPropagation();
      uploadDropzone.classList.add('dragover');
    });
  });

  ['dragleave', 'drop'].forEach(evt => {
    uploadDropzone.addEventListener(evt, (e) => {
      e.preventDefault();
      e.stopPropagation();
      uploadDropzone.classList.remove('dragover');
    });
  });

  uploadDropzone.addEventListener('drop', (e) => {
    if (e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files.length > 0) {
      setSelectedPdf(e.dataTransfer.files[0]);
    }
  });

  document.getElementById('pdf-upload-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    clearUploadError();

    const fileToUpload = selectedPdfFile || (pdfFileInput.files && pdfFileInput.files[0]) || null;
    if (!fileToUpload) {
      showUploadError('Please select or drop an MCQ PDF file first.');
      return;
    }
    if (fileToUpload.size > MAX_PDF_BYTES) {
      showUploadError('File exceeds the 10 MB upload limit. Please choose a smaller PDF.');
      return;
    }

    const durationVal = parseInt(document.getElementById('upload-duration').value, 10);
    const posMarksVal = parseFloat(document.getElementById('upload-pos-marks').value);
    const negMarksVal = parseFloat(document.getElementById('upload-neg-marks').value);

    if (isNaN(durationVal) || durationVal < 1 || durationVal > 180) {
      showUploadError('Duration must be between 1 and 180 minutes.');
      return;
    }
    if (isNaN(posMarksVal) || posMarksVal <= 0) {
      showUploadError('Marks per correct answer must be greater than 0.');
      return;
    }
    if (isNaN(negMarksVal) || negMarksVal < 0) {
      showUploadError('Negative penalty cannot be negative.');
      return;
    }

    const btn = document.getElementById('btn-submit-upload');
    btn.disabled = true;
    btn.textContent = 'Studying PDF & Preparing Exam...';
    showSpinner();

    const formData = new FormData();
    formData.append('file', fileToUpload);
    formData.append('title', document.getElementById('upload-title').value.trim());
    formData.append('category', document.getElementById('upload-category').value.trim() || 'General');
    formData.append('durationMinutes', String(durationVal));
    formData.append('positiveMarks', String(posMarksVal));
    formData.append('negativeMarks', String(negMarksVal));
    formData.append('proctorMode', document.getElementById('upload-proctor').value || 'strict');

    try {
      const uploadRes = await apiFetch('/api/tests/upload', {
        method: 'POST',
        body: formData
      });

      if (!uploadRes.ok) {
        throw new Error(await parseErrorMessage(uploadRes, 'Failed to parse PDF.'));
      }

      const createdTest = await uploadRes.json();
      showToast(`Extracted ${createdTest.questionCount} questions! Starting exam...`, 'success');

      document.getElementById('pdf-upload-form').reset();
      selectedPdfFile = null;
      selectedFileLabel.textContent = '';

      // Direct flow: upload -> take test
      await startExam(createdTest.id);
    } catch (err) {
      showUploadError(err.message || 'Upload failed.');
      showToast(err.message || 'Upload failed.', 'error');
    } finally {
      hideSpinner();
      btn.disabled = false;
      btn.textContent = 'Upload PDF & Start CBT Test →';
    }
  });

  // Home Tests Tabs (Available vs My Uploaded Tests)
  document.querySelectorAll('[data-home-tab]').forEach(tab => {
    tab.addEventListener('click', () => {
      document.querySelectorAll('[data-home-tab]').forEach(t => t.classList.remove('active'));
      tab.classList.add('active');
      activeHomeTab = tab.getAttribute('data-home-tab');
      loadHomeTests();
    });
  });

  async function loadHomeTests() {
    const loadingEl = document.getElementById('home-tests-loading');
    const grid = document.getElementById('home-tests-grid');
    if (loadingEl) loadingEl.style.display = 'block';

    try {
      const [availRes, mineRes] = await Promise.all([
        apiFetch('/api/tests'),
        apiFetch('/api/tests/mine')
      ]);

      const availableTests = availRes.ok ? await availRes.json() : [];
      const myTests = mineRes.ok ? await mineRes.json() : [];

      document.getElementById('home-available-count').textContent = availableTests.length;
      document.getElementById('home-mine-count').textContent = myTests.length;

      const list = activeHomeTab === 'mine' ? myTests : availableTests;
      renderHomeTestsGrid(grid, list, activeHomeTab === 'mine');
    } catch (err) {
      grid.innerHTML = `<div class="empty-state"><div class="empty-state-icon">⚠️</div><p class="empty-state-msg">${escapeHtml(err.message || 'Could not load tests.')}</p></div>`;
    } finally {
      if (loadingEl) loadingEl.style.display = 'none';
    }
  }

  function renderHomeTestsGrid(grid, tests, isMineTab) {
    if (!tests || tests.length === 0) {
      grid.innerHTML = `
        <div class="empty-state">
          <div class="empty-state-icon">📄</div>
          <p class="empty-state-msg">${isMineTab
            ? 'You have not uploaded any PDFs in this session yet.'
            : 'No tests available yet. Upload an MCQ PDF above to start!'}</p>
        </div>`;
      return;
    }

    grid.innerHTML = tests.map(t => `
      <div class="test-card">
        <div class="test-card-header">
          <span class="badge" style="background: var(--primary-light); color: var(--primary);">${escapeHtml(t.category)}</span>
          <span class="badge ${t.active ? 'badge-clean' : 'badge-warning'}">${t.active ? 'Active' : 'Disabled'}</span>
        </div>
        <h3 class="test-card-title">${escapeHtml(t.title)}</h3>
        <p class="test-card-desc">${escapeHtml(t.description || 'Proctored MCQ examination')}</p>
        <div class="test-card-chips">
          <span class="test-chip">⏱️ ${t.durationMinutes} mins</span>
          <span class="test-chip">❓ ${t.questionCount} Questions</span>
          <span class="test-chip">🎯 +${t.positiveMarks}, -${t.negativeMarks} Marks</span>
          <span class="test-chip">🛡️ ${escapeHtml((t.proctorMode || 'strict').toUpperCase())}</span>
        </div>
        <div style="display: flex; gap: 8px; margin-top: auto; flex-wrap: wrap;">
          ${t.active ? `
            <button type="button" class="btn btn-primary btn-start-test" data-id="${t.id}" style="flex: 1;">
              Start Test →
            </button>` : ''}
          ${isMineTab ? `
            <button type="button" class="btn btn-secondary btn-export-test-excel" data-id="${t.id}" style="font-size: 12px; padding: 8px 10px;">
              📥 Excel
            </button>
            <button type="button" class="btn btn-secondary btn-toggle-test" data-id="${t.id}" style="font-size: 12px; padding: 8px 10px;">
              ${t.active ? 'Disable' : 'Enable'}
            </button>
            <button type="button" class="btn btn-danger btn-delete-test" data-id="${t.id}" style="font-size: 12px; padding: 8px 10px;">
              Delete
            </button>` : ''}
        </div>
      </div>
    `).join('');

    grid.querySelectorAll('.btn-start-test').forEach(btn => {
      btn.addEventListener('click', () => startExam(btn.getAttribute('data-id')));
    });

    grid.querySelectorAll('.btn-export-test-excel').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        downloadFile(`/api/export/excel/test/${id}`, `Results-Test-${id}.xlsx`);
      });
    });

    grid.querySelectorAll('.btn-toggle-test').forEach(btn => {
      btn.addEventListener('click', async () => {
        const id = btn.getAttribute('data-id');
        try {
          const res = await apiFetch(`/api/tests/${id}/toggle`, { method: 'PUT' });
          if (!res.ok) throw new Error(await parseErrorMessage(res, 'Could not update test status.'));
          showToast('Test status updated.', 'success');
          loadHomeTests();
        } catch (err) {
          showToast(err.message, 'error');
        }
      });
    });

    grid.querySelectorAll('.btn-delete-test').forEach(btn => {
      btn.addEventListener('click', async () => {
        if (!confirm('Delete this test and its attempts?')) return;
        const id = btn.getAttribute('data-id');
        try {
          const res = await apiFetch(`/api/tests/${id}`, { method: 'DELETE' });
          if (!res.ok) throw new Error(await parseErrorMessage(res, 'Could not delete test.'));
          showToast('Test deleted.', 'success');
          loadHomeTests();
        } catch (err) {
          showToast(err.message, 'error');
        }
      });
    });
  }

  /* =========================================================
     5. MY HISTORY (LOGGED-IN USERS ONLY)
     ========================================================= */
  async function loadHistory() {
    const tbody = document.getElementById('history-tbody');
    const historyError = document.getElementById('history-error');
    historyError.style.display = 'none';
    showSpinner();

    try {
      const res = await apiFetch('/api/history/attempts');
      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Failed to load attempt history.'));
      }
      const attempts = await res.json();
      document.getElementById('history-count').textContent = attempts.length;

      if (!attempts || attempts.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: var(--text-muted); padding: 28px;">No past attempts yet. Upload a PDF or pick a test on Home to start!</td></tr>`;
        return;
      }

      tbody.innerHTML = attempts.map(a => `
        <tr>
          <td><strong>${escapeHtml(a.testTitle)}</strong></td>
          <td><strong style="color: var(--primary);">${a.totalScore}</strong> / ${a.maxMarks}</td>
          <td>${a.percentage}%</td>
          <td>${a.accuracy}%</td>
          <td>${escapeHtml(a.timeSpentFormatted)}</td>
          <td>
            <span class="badge ${a.tabSwitchCount === 0 ? 'badge-clean' : 'badge-proctor'}">
              ${a.tabSwitchCount} switches
            </span>
          </td>
          <td>
            <span class="badge ${a.integrityStatus === 'CLEAN' ? 'badge-clean' : (a.integrityStatus === 'FLAGGED' ? 'badge-warning' : 'badge-proctor')}">
              ${escapeHtml(a.integrityStatus)}
            </span>
          </td>
          <td>${a.submittedAt ? escapeHtml(a.submittedAt.replace('T', ' ').substring(0, 16)) : 'In Progress'}</td>
          <td style="white-space: nowrap;">
            <button type="button" class="btn btn-secondary btn-view-result" data-code="${escapeHtml(a.attemptCode)}" style="padding: 4px 10px; font-size: 12px;">
              Result
            </button>
            <button type="button" class="btn btn-primary btn-download-attempt-pdf" data-code="${escapeHtml(a.attemptCode)}" style="padding: 4px 10px; font-size: 12px;">
              PDF
            </button>
          </td>
        </tr>
      `).join('');

      tbody.querySelectorAll('.btn-view-result').forEach(btn => {
        btn.addEventListener('click', () => openResultScorecard(btn.getAttribute('data-code')));
      });

      tbody.querySelectorAll('.btn-download-attempt-pdf').forEach(btn => {
        btn.addEventListener('click', () => {
          const code = btn.getAttribute('data-code');
          downloadFile(`/api/export/pdf/${code}`, `Scorecard-${code.substring(0, 8)}.pdf`);
        });
      });
    } catch (err) {
      historyError.textContent = err.message;
      historyError.style.display = 'block';
    } finally {
      hideSpinner();
    }
  }

  /* =========================================================
     6. CBT EXAM RUNNER & TAB-SWITCH PROCTORING
     ========================================================= */
  async function startExam(testId) {
    showSpinner();
    try {
      const res = await apiFetch(`/api/tests/${testId}/start`, { method: 'POST' });
      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Could not start exam.'));
      }
      const testView = await res.json();

      currentExamView = testView;
      activeAttemptCode = testView.attemptCode;
      userAnswers = {};
      questionStates = {};
      currentQuestionIdx = 0;
      remainingSeconds = testView.durationMinutes * 60;
      isExamActive = true;

      const candidateName = currentUser ? (currentUser.fullName || currentUser.username) : 'Guest';
      document.getElementById('exam-title-display').textContent = testView.title;
      document.getElementById('exam-candidate-display').textContent = candidateName;
      document.getElementById('palette-candidate-name').textContent = candidateName;
      document.getElementById('avatar-initials').textContent = candidateName.charAt(0).toUpperCase();
      document.getElementById('palette-proctor-label').textContent = `Proctor: ${(testView.proctorMode || 'strict').toUpperCase()}`;
      document.getElementById('q-total-num').textContent = testView.questions.length;
      document.getElementById('q-marks-indicator').textContent = `+${testView.positiveMarks}, -${testView.negativeMarks} Marks`;

      document.getElementById('header-switch-count').textContent = '0';
      document.getElementById('exam-switch-count').textContent = '0';

      testView.questions.forEach((q, idx) => {
        questionStates[q.id] = idx === 0 ? 'not_answered' : 'not_visited';
      });

      showView('exam', '#exam');
      renderCurrentExamQuestion();
      updateExamPalette();
      startExamTimer();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      hideSpinner();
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
    } catch {}
  }

  function startExamTimer() {
    if (examTimerInterval) clearInterval(examTimerInterval);
    const timerText = document.getElementById('timer-text');
    const examTimerBox = document.getElementById('exam-timer');

    const updateDisplay = () => {
      const safeSec = Math.max(0, remainingSeconds);
      const m = Math.floor(safeSec / 60);
      const s = safeSec % 60;
      timerText.textContent = `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;

      if (safeSec <= 60) {
        examTimerBox.className = 'timer-box timer-danger';
      } else if (safeSec <= 180) {
        examTimerBox.className = 'timer-box timer-warning';
      } else {
        examTimerBox.className = 'timer-box';
      }
    };

    updateDisplay();
    examTimerInterval = setInterval(() => {
      remainingSeconds--;
      updateDisplay();
      if (remainingSeconds <= 0) {
        clearInterval(examTimerInterval);
        submitCurrentExam('TIMEOUT');
      }
    }, 1000);
  }

  // Register global proctor listeners once so retaking tests never stacks listeners
  async function reportProctorViolation(type, desc) {
    if (!isExamActive || !activeAttemptCode) return;
    const now = Date.now();
    if (now - lastViolationTime < 1200) return;
    lastViolationTime = now;

    playAlertSound();

    try {
      const res = await apiFetch(`/api/attempts/${activeAttemptCode}/violation`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ type, description: desc })
      });
      if (!res.ok) return;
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
          As per proctoring regulations, <strong>your examination has been automatically submitted</strong>.
        `;
        modalViolation.classList.add('active');
        await submitCurrentExam('TAB_SWITCH');
      } else {
        showToast(`Warning: Tab switch #${data.tabSwitchCount} recorded! Next violation will auto-submit.`, 'error');
      }
    } catch (e) {
      console.error('Failed to report violation:', e);
    }
  }

  document.addEventListener('visibilitychange', () => {
    if (document.hidden && isExamActive) {
      reportProctorViolation('TAB_SWITCH', 'Switched to another tab or minimized window');
    }
  });

  window.addEventListener('blur', () => {
    setTimeout(() => {
      if (!document.hasFocus() && isExamActive) {
        reportProctorViolation('WINDOW_BLUR', 'Test window lost focus (clicked outside or switched app)');
      }
    }, 150);
  });

  function renderCurrentExamQuestion() {
    const q = currentExamView.questions[currentQuestionIdx];
    if (!q) return;

    document.getElementById('q-current-num').textContent = currentQuestionIdx + 1;
    document.getElementById('q-topic-tag').textContent = q.topic || 'General';
    document.getElementById('q-text-display').textContent = q.question;

    const total = currentExamView.questions.length;
    const answered = Object.keys(userAnswers).length;
    const pct = total > 0 ? Math.round((answered / total) * 100) : 0;
    const bar = document.getElementById('exam-progress-bar');
    if (bar) bar.style.width = `${pct}%`;

    const container = document.getElementById('q-options-container');
    container.innerHTML = '';
    const selectedOpt = userAnswers[q.id];

    q.options.forEach((optText, optIdx) => {
      const letter = ['A', 'B', 'C', 'D', 'E'][optIdx] || 'A';
      const isSelected = selectedOpt === optIdx;

      const card = document.createElement('div');
      card.className = `opt-card ${isSelected ? 'selected' : ''}`;

      const letterDiv = document.createElement('div');
      letterDiv.className = 'opt-letter';
      letterDiv.textContent = letter;

      const textDiv = document.createElement('div');
      textDiv.className = 'opt-text';
      textDiv.textContent = optText;

      card.appendChild(letterDiv);
      card.appendChild(textDiv);

      card.addEventListener('click', () => {
        userAnswers[q.id] = optIdx;
        questionStates[q.id] = 'answered';
        renderCurrentExamQuestion();
        updateExamPalette();
      });

      container.appendChild(card);
    });

    document.getElementById('btn-prev-q').disabled = currentQuestionIdx === 0;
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
    questionStates[q.id] = userAnswers[q.id] !== undefined ? 'answered' : 'not_answered';
    if (currentQuestionIdx < currentExamView.questions.length - 1) currentQuestionIdx++;
    renderCurrentExamQuestion();
    updateExamPalette();
  });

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
    await submitCurrentExam('MANUAL');
  });

  document.getElementById('btn-modal-view-results').addEventListener('click', () => {
    modalViolation.classList.remove('active');
  });

  async function submitCurrentExam(reason) {
    isExamActive = false;
    if (examTimerInterval) clearInterval(examTimerInterval);

    const attemptCode = activeAttemptCode;
    const timeSpent = currentExamView ? (currentExamView.durationMinutes * 60) - remainingSeconds : 0;

    showSpinner();
    try {
      const res = await apiFetch(`/api/attempts/${attemptCode}/submit`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          answers: userAnswers,
          reason: reason,
          timeSpentSeconds: timeSpent > 0 ? timeSpent : 0
        })
      });

      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Failed to submit examination.'));
      }

      const fullResult = await res.json();
      displayResultScorecard(fullResult);
      if (reason === 'MANUAL') {
        showToast('Exam submitted successfully!', 'success');
      } else if (reason === 'TIMEOUT') {
        showToast('Time expired — exam auto-submitted.', 'info');
      }
    } catch (err) {
      showToast(err.message || 'Error submitting exam.', 'error');
    } finally {
      hideSpinner();
    }
  }

  /* =========================================================
     7. RESULTS & VISUAL ANALYTICS
     ========================================================= */
  async function openResultScorecard(attemptCode, fallbackToHomeOnError = false) {
    showSpinner();
    try {
      const res = await apiFetch(`/api/attempts/${attemptCode}`);
      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Failed to load scorecard.'));
      }
      const fullResult = await res.json();
      displayResultScorecard(fullResult);
    } catch (err) {
      showToast(err.message, 'error');
      if (fallbackToHomeOnError) {
        sessionStorage.removeItem('examguard_last_result_code');
        showView('home', '#home');
        loadHomeTests();
      }
    } finally {
      hideSpinner();
    }
  }

  function displayResultScorecard(res) {
    const a = res.attempt;
    currentResultAttemptCode = a.attemptCode;
    currentResultTestId = a.testId;
    sessionStorage.setItem('examguard_last_result_code', a.attemptCode);

    document.getElementById('res-test-title').textContent = a.testTitle || 'Official CBT Examination Result';
    document.getElementById('res-score-marks').textContent = a.totalScore;
    document.getElementById('res-max-marks').textContent = a.maxMarks;
    document.getElementById('res-percentage').textContent = `${a.percentage}%`;
    document.getElementById('res-accuracy').textContent = `${a.accuracy}%`;

    const statusBadge = document.getElementById('res-status-badge');
    if (a.autoSubmitted) {
      statusBadge.textContent = a.submitReason || 'Auto-Submitted';
      statusBadge.style.color = '#f87171';
    } else {
      statusBadge.textContent = 'Completed Normally';
      statusBadge.style.color = '#34d399';
    }

    document.getElementById('res-tab-switches-num').textContent = a.tabSwitchCount;
    const integBox = document.getElementById('res-integrity-count');
    const integDesc = document.getElementById('res-integrity-desc');
    if (a.tabSwitchCount > 0) {
      integBox.className = 'integrity-count alert';
      integDesc.innerHTML = `<strong style="color: #fca5a5;">Flagged:</strong> ${a.tabSwitchCount} tab switch(es) / focus changes recorded during this exam.`;
    } else {
      integBox.className = 'integrity-count clean';
      integDesc.textContent = 'Clean exam attempt. Zero tab switches recorded by the proctor.';
    }

    const totalCorrect = res.questionReviews.filter(r => r.correct).length;
    const totalIncorrect = res.questionReviews.filter(r => r.attempted && !r.correct).length;
    const totalUnattempted = res.questionReviews.filter(r => !r.attempted).length;

    document.getElementById('res-stat-correct').textContent = totalCorrect;
    document.getElementById('res-stat-incorrect').textContent = totalIncorrect;
    document.getElementById('res-stat-unattempted').textContent = totalUnattempted;
    document.getElementById('res-stat-time').textContent = a.timeSpentFormatted;

    renderResultCharts(totalCorrect, totalIncorrect, totalUnattempted, res.topicAnalysis || []);

    const topicTbody = document.getElementById('res-topic-tbody');
    if (res.topicAnalysis && res.topicAnalysis.length > 0) {
      document.getElementById('res-topic-table-section').style.display = 'block';
      topicTbody.innerHTML = res.topicAnalysis.map(t => `
        <tr>
          <td><strong>${escapeHtml(t.topic)}</strong></td>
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

    const auditSection = document.getElementById('res-audit-section');
    const auditTbody = document.getElementById('res-audit-tbody');
    if (res.violations && res.violations.length > 0) {
      auditSection.style.display = 'block';
      auditTbody.innerHTML = res.violations.map(v => `
        <tr>
          <td><strong>#${v.violationNumber}</strong></td>
          <td><span class="badge badge-proctor">${escapeHtml(v.type)}</span></td>
          <td>${escapeHtml(v.timestamp)}</td>
          <td>${escapeHtml(v.description)}</td>
        </tr>
      `).join('');
    } else {
      auditSection.style.display = 'none';
    }

    document.getElementById('count-rev-all').textContent = res.questionReviews.length;
    document.getElementById('count-rev-correct').textContent = totalCorrect;
    document.getElementById('count-rev-incorrect').textContent = totalIncorrect;
    document.getElementById('count-rev-unattempted').textContent = totalUnattempted;

    window.currentReviewItems = res.questionReviews;
    document.querySelectorAll('.filter-tab[data-filter]').forEach(t => t.classList.remove('active'));
    const allTab = document.querySelector('.filter-tab[data-filter="all"]');
    if (allTab) allTab.classList.add('active');
    renderDetailedQuestionReviews('all');

    const guestSaveBanner = document.getElementById('guest-save-banner');
    if (guestSaveBanner) {
      guestSaveBanner.style.display = currentUser ? 'none' : 'flex';
    }

    showView('results', `#result=${a.attemptCode}`);
  }

  function renderResultCharts(correct, incorrect, unattempted, topicAnalysis) {
    if (typeof Chart === 'undefined') return;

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
        plugins: { legend: { position: 'bottom' } }
      }
    });

    const ctxBar = document.getElementById('chart-bar-topics').getContext('2d');
    if (barTopicsChart) barTopicsChart.destroy();

    barTopicsChart = new Chart(ctxBar, {
      type: 'bar',
      data: {
        labels: topicAnalysis.map(t => t.topic),
        datasets: [{
          label: 'Accuracy (%)',
          data: topicAnalysis.map(t => t.accuracyPercentage),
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
            ticks: { callback: v => `${v}%` }
          }
        },
        plugins: { legend: { display: false } }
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
    if (filtered.length === 0) {
      list.innerHTML = `<p style="color: var(--text-muted); text-align: center; padding: 20px;">No questions match this filter.</p>`;
      return;
    }

    list.innerHTML = filtered.map(r => {
      const statusClass = r.correct ? 'is-correct' : (r.attempted ? 'is-incorrect' : 'is-unattempted');
      const statusBadge = r.correct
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
            <span><strong>${letter}.</strong> ${escapeHtml(opt)}</span>
            ${badge}
          </div>
        `;
      }).join('');

      return `
        <div class="review-item ${statusClass}">
          <div class="review-item-header">
            <div>
              <span class="q-num-badge">Question ${r.questionNumber}</span>
              <span class="badge" style="background: var(--purple-bg); color: var(--purple); margin-left: 6px;">${escapeHtml(r.topic || 'General')}</span>
            </div>
            ${statusBadge}
          </div>
          <div class="review-question-text">${escapeHtml(r.question)}</div>
          <div class="review-options-list">${optsHtml}</div>
          ${r.explanation ? `<div class="explanation-box"><strong>Explanation:</strong> ${escapeHtml(r.explanation)}</div>` : ''}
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

  document.getElementById('btn-download-pdf-scorecard').addEventListener('click', () => {
    if (!currentResultAttemptCode) return;
    downloadFile(`/api/export/pdf/${currentResultAttemptCode}`, `Scorecard-${currentResultAttemptCode.substring(0, 8)}.pdf`);
  });

  document.getElementById('btn-print-scorecard').addEventListener('click', () => window.print());

  document.getElementById('btn-retake-test').addEventListener('click', () => {
    if (currentResultTestId) {
      startExam(currentResultTestId);
    }
  });

  document.getElementById('btn-back-to-home').addEventListener('click', () => {
    showView('home', '#home');
    loadHomeTests();
  });

  /* =========================================================
     8. LEADERBOARD VIEW
     ========================================================= */
  async function loadLeaderboard(testId = null) {
    const lbError = document.getElementById('leaderboard-error');
    lbError.style.display = 'none';
    showSpinner();

    try {
      const select = document.getElementById('leaderboard-test-select');
      const testsRes = await apiFetch('/api/tests');
      const tests = testsRes.ok ? await testsRes.json() : [];

      select.innerHTML = '<option value="global">🏆 Global Leaderboard (All Tests)</option>' +
        tests.map(t => `<option value="${t.id}" ${String(testId) === String(t.id) ? 'selected' : ''}>${escapeHtml(t.title)}</option>`).join('');

      const url = testId && testId !== 'global'
        ? `/api/leaderboard/test/${testId}`
        : '/api/leaderboard/global';

      const res = await apiFetch(url);
      if (!res.ok) {
        throw new Error(await parseErrorMessage(res, 'Failed to load leaderboard.'));
      }
      const entries = await res.json();
      renderLeaderboard(entries);
    } catch (err) {
      lbError.textContent = err.message;
      lbError.style.display = 'block';
    } finally {
      hideSpinner();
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
          <td><strong>${escapeHtml(e.studentName)}</strong> <br><small style="color: var(--text-muted);">${escapeHtml(e.studentUsername)}</small></td>
          <td>${escapeHtml(e.testTitle)}</td>
          <td><strong style="color: var(--primary); font-size: 14px;">${e.score}</strong> / ${e.maxMarks}</td>
          <td><strong>${e.accuracy}%</strong></td>
          <td>${escapeHtml(e.timeSpentFormatted)}</td>
          <td>
            <span class="badge ${e.tabSwitchCount === 0 ? 'badge-clean' : 'badge-proctor'}">
              ${e.tabSwitchCount} switches
            </span>
          </td>
          <td>
            <span class="badge ${e.integrityStatus === 'CLEAN' ? 'badge-clean' : (e.integrityStatus === 'FLAGGED' ? 'badge-warning' : 'badge-proctor')}">
              ${escapeHtml(e.integrityStatus)}
            </span>
          </td>
          <td>${e.submittedAt ? escapeHtml(e.submittedAt.substring(0, 10)) : ''}</td>
        </tr>
      `;
    }).join('');
  }

  document.getElementById('leaderboard-test-select').addEventListener('change', (e) => {
    loadLeaderboard(e.target.value);
  });

  document.getElementById('btn-export-all-excel').addEventListener('click', () => {
    downloadFile('/api/export/excel/all', 'All-Exam-Results.xlsx');
  });

  // Keyboard shortcuts during exam (1-4 or A-D)
  document.addEventListener('keydown', (e) => {
    if (!isExamActive || !currentExamView) return;
    if (e.target && (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA' || e.target.tagName === 'SELECT')) return;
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

  // Boot app
  initApp();
});
