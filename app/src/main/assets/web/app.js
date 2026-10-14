/**
 * Fossquiz Web Application
 * Complete local offline study, history, and import client
 */

(function () {
  'use strict';

  // --- STATE ---
  const state = {
    sets: [],
    activeSet: null,
    activeCards: [],
    currentView: 'library',
    currentStudyMode: 'flashcards',
    
    // Flashcard State
    fcIndex: 0,
    fcReversed: false,
    fcCards: [],
    fcFlipped: false,
    fcCorrectIds: new Set(),
    fcIncorrectIds: new Set(),

    // Quiz State
    quizQuestions: [],
    quizIndex: 0,
    quizScore: 0,
    quizHistory: [],
    quizWaitingNext: false,
    quizSettings: { type: 'mixed', scope: 'all' },
    quizCurrentSessionId: null,

    // Match State
    matchTiles: [],
    matchSelected: null,
    matchMatchedCount: 0,
    matchTimerInterval: null,
    matchStartTime: null,
    matchBestMillis: 0,

    // Learn State
    learnQueue: [],
    learnMasteredCount: 0,
    learnCurrentCard: null,
    learnRound: 1,

    // History State
    historySessions: [],
    historyFilterSet: '',
    historyFilterMode: '',

    // Import State
    importParsedSets: null,
  };

  const ACCENTS = ['#c24e26', '#1f6b4a', '#3e5875', '#8a5a2a'];

  // --- DOM ELEMENTS ---
  const el = {
    views: {
      library: document.getElementById('view-library'),
      study: document.getElementById('view-study'),
      import: document.getElementById('view-import'),
      prompt: document.getElementById('view-prompt'),
      history: document.getElementById('view-history'),
    },
    navBtns: {
      library: document.getElementById('nav-btn-library'),
      import: document.getElementById('nav-btn-import'),
      prompt: document.getElementById('nav-btn-prompt'),
      history: document.getElementById('nav-btn-history'),
    },
    themeToggle: document.getElementById('theme-toggle-btn'),
    setsContainer: document.getElementById('sets-container'),
    setsEmpty: document.getElementById('sets-empty'),
    librarySearch: document.getElementById('library-search'),
    searchClear: document.getElementById('search-clear'),
    
    // Study Topbar
    studyBackBtn: document.getElementById('study-back-btn'),
    studySetTitle: document.getElementById('study-set-title'),
    studySetMeta: document.getElementById('study-set-meta'),
    modeTabs: document.querySelectorAll('.mode-tab'),
    modePanels: {
      flashcards: document.getElementById('mode-panel-flashcards'),
      quiz: document.getElementById('mode-panel-quiz'),
      match: document.getElementById('mode-panel-match'),
      learn: document.getElementById('mode-panel-learn'),
      list: document.getElementById('mode-panel-list'),
    },

    // Flashcard Elements
    flashcardContainer: document.getElementById('flashcard-container'),
    flashcard: document.getElementById('flashcard'),
    fcFrontLang: document.getElementById('fc-front-lang'),
    fcFrontText: document.getElementById('fc-front-text'),
    fcBackLang: document.getElementById('fc-back-lang'),
    fcBackText: document.getElementById('fc-back-text'),
    fcBackNotes: document.getElementById('fc-back-notes'),
    fcCounter: document.getElementById('flashcard-counter'),
    fcProgressFill: document.getElementById('flashcard-progress-fill'),
    btnFcPrev: document.getElementById('btn-fc-prev'),
    btnFcNext: document.getElementById('btn-fc-next'),
    btnFcFlip: document.getElementById('btn-fc-flip'),
    btnFcReverse: document.getElementById('btn-fc-reverse'),
    btnFcShuffle: document.getElementById('btn-fc-shuffle'),
    btnFcStar: document.getElementById('btn-fc-star'),
    fcStarIcon: document.getElementById('fc-star-icon'),
    fcReverseLabel: document.getElementById('fc-reverse-label'),
    btnFcWrong: document.getElementById('btn-fc-wrong'),
    btnFcRight: document.getElementById('btn-fc-right'),
    flashcardResults: document.getElementById('flashcard-results'),
    fcScorePct: document.getElementById('fc-score-pct'),
    fcScoreMsg: document.getElementById('fc-score-msg'),
    fcScoreSummary: document.getElementById('fc-score-summary'),
    btnFcRetryMissed: document.getElementById('btn-fc-retry-missed'),
    btnFcRetryAll: document.getElementById('btn-fc-retry-all'),
    fcBreakdownList: document.getElementById('fc-breakdown-list'),

    // Quiz Elements
    quizSetup: document.getElementById('quiz-setup'),
    quizActive: document.getElementById('quiz-active'),
    quizResults: document.getElementById('quiz-results'),
    btnStartQuiz: document.getElementById('btn-start-quiz'),
    quizProgressLabel: document.getElementById('quiz-progress-label'),
    quizScoreLabel: document.getElementById('quiz-score-label'),
    quizProgressFill: document.getElementById('quiz-progress-fill'),
    quizPromptLabel: document.getElementById('quiz-prompt-label'),
    quizPromptText: document.getElementById('quiz-prompt-text'),
    quizOptionsContainer: document.getElementById('quiz-options-container'),
    quizWrittenContainer: document.getElementById('quiz-written-container'),
    quizWrittenInput: document.getElementById('quiz-written-input'),
    btnQuizCheckWritten: document.getElementById('btn-quiz-check-written'),
    quizFeedback: document.getElementById('quiz-feedback'),
    quizFeedbackTitle: document.getElementById('quiz-feedback-title'),
    quizFeedbackDetail: document.getElementById('quiz-feedback-detail'),
    quizFeedbackNotes: document.getElementById('quiz-feedback-notes'),
    btnQuizNext: document.getElementById('btn-quiz-next'),
    quizScorePct: document.getElementById('quiz-score-pct'),
    quizScoreMsg: document.getElementById('quiz-score-msg'),
    quizScoreSummary: document.getElementById('quiz-score-summary'),
    btnQuizRetryMissed: document.getElementById('btn-quiz-retry-missed'),
    btnQuizRetryAll: document.getElementById('btn-quiz-retry-all'),
    quizBreakdownList: document.getElementById('quiz-breakdown-list'),

    // Match Elements
    matchGrid: document.getElementById('match-grid'),
    matchTimer: document.getElementById('match-timer'),
    matchBestTime: document.getElementById('match-best-time'),
    matchWinModal: document.getElementById('match-win-modal'),
    matchWinTime: document.getElementById('match-win-time'),
    matchWinRecord: document.getElementById('match-win-record'),
    btnMatchRestart: document.getElementById('btn-match-restart'),
    btnMatchPlayAgain: document.getElementById('btn-match-play-again'),

    // Learn Elements
    learnContainer: document.getElementById('learn-container'),
    learnRoundLabel: document.getElementById('learn-round-label'),
    learnMasteryLabel: document.getElementById('learn-mastery-label'),
    learnProgressFill: document.getElementById('learn-progress-fill'),
    learnPromptLabel: document.getElementById('learn-prompt-label'),
    learnPromptText: document.getElementById('learn-prompt-text'),
    learnOptionsContainer: document.getElementById('learn-options-container'),
    learnFeedback: document.getElementById('learn-feedback'),
    learnFeedbackTitle: document.getElementById('learn-feedback-title'),
    learnFeedbackDetail: document.getElementById('learn-feedback-detail'),
    learnFeedbackNotes: document.getElementById('learn-feedback-notes'),
    btnLearnNext: document.getElementById('btn-learn-next'),
    learnComplete: document.getElementById('learn-complete'),
    btnLearnRestart: document.getElementById('btn-learn-restart'),

    // Vocab List Elements
    vocabSearch: document.getElementById('vocab-search'),
    vocabTableBody: document.getElementById('vocab-table-body'),
    thLangA: document.getElementById('th-lang-a'),
    thLangB: document.getElementById('th-lang-b'),
    btnAddCardInline: document.getElementById('btn-add-card-inline'),
    btnExportSetInline: document.getElementById('btn-export-set-inline'),

    // History Elements
    historyFilterSet: document.getElementById('history-filter-set'),
    historyFilterMode: document.getElementById('history-filter-mode'),
    historyAccuracyVal: document.getElementById('history-accuracy-val'),
    historyAccuracySub: document.getElementById('history-accuracy-sub'),
    historySessionsVal: document.getElementById('history-sessions-val'),
    historySessionsSub: document.getElementById('history-sessions-sub'),
    historyStreakVal: document.getElementById('history-streak-val'),
    chartTrendContainer: document.getElementById('chart-trend-container'),
    chartDonutContainer: document.getElementById('chart-donut-container'),
    chartBarContainer: document.getElementById('chart-bar-container'),
    historyTableContainer: document.getElementById('history-table-container'),
    btnClearHistory: document.getElementById('btn-clear-history'),

    // Import Elements
    fileDropzone: document.getElementById('file-dropzone'),
    fileInput: document.getElementById('file-input'),
    importJsonPaste: document.getElementById('import-json-paste'),
    importFallbackTitle: document.getElementById('import-fallback-title'),
    btnImportPreview: document.getElementById('btn-import-preview'),
    importPreviewBox: document.getElementById('import-preview-box'),
    previewSummaryBadge: document.getElementById('preview-summary-badge'),
    previewSetsList: document.getElementById('preview-sets-list'),
    btnImportCommit: document.getElementById('btn-import-commit'),
    importSuccessBanner: document.getElementById('import-success-banner'),
    importSuccessTitle: document.getElementById('import-success-title'),
    importSuccessDesc: document.getElementById('import-success-desc'),
    btnSuccessOpenSet: document.getElementById('btn-success-open-set'),
    btnCopyPromptQuick: document.getElementById('btn-copy-prompt-quick'),

    // LLM Prompt
    llmPromptCode: document.getElementById('llm-prompt-code'),
    btnCopyPromptMain: document.getElementById('btn-copy-prompt-main'),

    // Modal
    modalSet: document.getElementById('modal-set'),
    modalSetTitle: document.getElementById('modal-set-title'),
    modalSetInputTitle: document.getElementById('modal-set-input-title'),
    modalSetInputDesc: document.getElementById('modal-set-input-desc'),
    modalSetInputLangA: document.getElementById('modal-set-input-lang-a'),
    modalSetInputLangB: document.getElementById('modal-set-input-lang-b'),
    modalCardsCount: document.getElementById('modal-cards-count'),
    modalCardsList: document.getElementById('modal-cards-list'),
    btnModalAddRow: document.getElementById('btn-modal-add-row'),
    btnModalSetClose: document.getElementById('btn-modal-set-close'),
    btnModalSetCancel: document.getElementById('btn-modal-set-cancel'),
    btnModalSetSave: document.getElementById('btn-modal-set-save'),
    btnCreateSet: document.getElementById('btn-create-set'),
    btnGoImport: document.getElementById('btn-go-import'),
    btnEmptyImport: document.getElementById('btn-empty-import'),
    btnEmptyCreate: document.getElementById('btn-empty-create'),
  };

  let modalEditingSetId = null;
  let lastImportedSetId = null;

  // --- INITIALIZATION ---
  async function init() {
    setupTheme();
    setupNavigation();
    setupEventListeners();
    await loadPrompt();
    await loadSets();
  }

  // --- THEME ---
  function setupTheme() {
    const saved = localStorage.getItem('fossquiz_theme') || 'light';
    if (saved === 'dark') {
      document.body.classList.remove('theme-light');
      document.body.classList.add('theme-dark');
    }
    el.themeToggle.addEventListener('click', () => {
      const isDark = document.body.classList.toggle('theme-dark');
      document.body.classList.toggle('theme-light', !isDark);
      localStorage.setItem('fossquiz_theme', isDark ? 'dark' : 'light');
      if (state.currentView === 'history') renderHistoryView();
    });
  }

  // --- NAVIGATION ---
  function setupNavigation() {
    document.querySelectorAll('.nav-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        const view = btn.dataset.view;
        showView(view);
      });
    });

    document.getElementById('brand-home').addEventListener('click', () => {
      showView('library');
    });

    el.studyBackBtn.addEventListener('click', () => {
      showView('library');
      loadSets();
    });

    el.modeTabs.forEach(tab => {
      tab.addEventListener('click', () => {
        const mode = tab.dataset.mode;
        setStudyMode(mode);
      });
    });
  }

  function showView(viewName) {
    state.currentView = viewName;
    Object.keys(el.views).forEach(key => {
      if (el.views[key]) el.views[key].classList.toggle('active', key === viewName);
    });
    Object.keys(el.navBtns).forEach(key => {
      if (el.navBtns[key]) el.navBtns[key].classList.toggle('active', key === viewName);
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });

    if (viewName === 'history') {
      loadHistory();
    }
  }

  // --- API CALLS ---
  async function api(path, options = {}) {
    try {
      const headers = { 'Accept': 'application/json', ...options.headers };
      if (headers['Content-Type'] === 'application/json') {
        headers['Content-Type'] = 'application/json; charset=UTF-8';
      }
      const res = await fetch(path, {
        ...options,
        headers,
      });
      if (!res.ok) {
        const err = await res.json().catch(() => ({ error: res.statusText }));
        throw new Error(err.error || `HTTP error ${res.status}`);
      }
      return await res.json();
    } catch (e) {
      console.error(`API Error on ${path}:`, e);
      throw e;
    }
  }

  async function loadSets() {
    try {
      const sets = await api('/api/sets');
      state.sets = sets;
      renderLibrary(sets);
      updateHistorySetDropdown(sets);
    } catch (e) {
      showToast('Failed to load sets from phone.');
    }
  }

  async function loadPrompt() {
    try {
      const data = await api('/api/prompt');
      el.llmPromptCode.textContent = data.prompt;
    } catch (e) {
      el.llmPromptCode.textContent = 'Failed to load prompt from server.';
    }
  }

  // --- LIBRARY VIEW ---
  function renderLibrary(sets) {
    const query = el.librarySearch.value.trim().toLowerCase();
    const filtered = sets.filter(s => {
      if (!query) return true;
      return (s.title && s.title.toLowerCase().includes(query)) ||
             (s.description && s.description.toLowerCase().includes(query)) ||
             (s.languageAName && s.languageAName.toLowerCase().includes(query)) ||
             (s.languageBName && s.languageBName.toLowerCase().includes(query));
    });

    el.setsContainer.innerHTML = '';
    if (filtered.length === 0) {
      el.setsEmpty.style.display = 'block';
      el.setsContainer.style.display = 'none';
      return;
    }

    el.setsEmpty.style.display = 'none';
    el.setsContainer.style.display = 'grid';

    filtered.forEach((set) => {
      const accent = ACCENTS[Math.abs(hashString(set.id)) % ACCENTS.length];
      const card = document.createElement('div');
      card.className = 'set-card';
      card.innerHTML = `
        <div class="set-card-stripe" style="background-color: ${accent}"></div>
        <div class="set-card-body">
          <h3 class="set-card-title">${escapeHtml(set.title)}</h3>
          <p class="set-card-desc">${escapeHtml(set.description || 'No description')}</p>
          <div class="set-card-meta">
            <span>${set.cardCount} cards · ${escapeHtml(set.languageAName)} ↔ ${escapeHtml(set.languageBName)}</span>
            ${set.bestMatchMillis > 0 ? `<span>🏆 ${(set.bestMatchMillis / 1000).toFixed(1)}s</span>` : ''}
          </div>
          <div class="set-card-actions">
            <button class="btn btn-primary btn-sm btn-open-study" data-id="${set.id}" data-mode="flashcards">🎴 Flashcards</button>
            <button class="btn btn-secondary btn-sm btn-open-study" data-id="${set.id}" data-mode="quiz">📝 Quiz / Test</button>
            <button class="btn btn-secondary btn-sm btn-open-study" data-id="${set.id}" data-mode="match">⚡ Match</button>
            <button class="btn btn-secondary btn-sm btn-open-study" data-id="${set.id}" data-mode="learn">🎓 Learn</button>
          </div>
          <div class="set-card-subactions">
            <button class="btn btn-ghost btn-sm btn-view-history" data-id="${set.id}">📊 History</button>
            <button class="btn btn-ghost btn-sm btn-edit-set" data-id="${set.id}">Edit</button>
            <button class="btn btn-ghost btn-sm btn-export-set" data-id="${set.id}">Export</button>
            <button class="btn btn-ghost btn-sm btn-delete-set" data-id="${set.id}" style="color:var(--error);">Delete</button>
          </div>
        </div>
      `;

      card.querySelectorAll('.btn-open-study').forEach(b => {
        b.addEventListener('click', (e) => {
          e.stopPropagation();
          openStudy(set.id, b.dataset.mode);
        });
      });

      card.querySelector('.btn-view-history').addEventListener('click', (e) => {
        e.stopPropagation();
        el.historyFilterSet.value = set.id;
        state.historyFilterSet = set.id;
        showView('history');
      });

      card.querySelector('.btn-edit-set').addEventListener('click', (e) => {
        e.stopPropagation();
        openEditModal(set.id);
      });

      card.querySelector('.btn-export-set').addEventListener('click', (e) => {
        e.stopPropagation();
        exportSet(set.id);
      });

      card.querySelector('.btn-delete-set').addEventListener('click', (e) => {
        e.stopPropagation();
        deleteSet(set.id, set.title);
      });

      el.setsContainer.appendChild(card);
    });
  }

  // --- STUDY VIEW CONTROLLER ---
  async function openStudy(setId, mode = 'flashcards') {
    try {
      const fullSet = await api(`/api/sets/${setId}`);
      state.activeSet = fullSet;
      state.activeCards = fullSet.cards || [];

      el.studySetTitle.textContent = fullSet.title;
      el.studySetMeta.textContent = `${escapeHtml(fullSet.languageAName || 'A')} ↔ ${escapeHtml(fullSet.languageBName || 'B')} · ${state.activeCards.length} cards`;

      showView('study');
      setStudyMode(mode);
    } catch (e) {
      showToast('Could not load set details.');
    }
  }

  function setStudyMode(mode) {
    state.currentStudyMode = mode;
    el.modeTabs.forEach(t => t.classList.toggle('active', t.dataset.mode === mode));
    Object.keys(el.modePanels).forEach(key => {
      el.modePanels[key].classList.toggle('active', key === mode);
    });

    if (mode === 'flashcards') initFlashcards();
    else if (mode === 'quiz') initQuiz();
    else if (mode === 'match') initMatch();
    else if (mode === 'learn') initLearn();
    else if (mode === 'list') renderVocabList();
  }

  // --- 1. FLASHCARDS MODE (with Right / Wrong grading) ---
  function initFlashcards() {
    state.fcCards = [...state.activeCards];
    state.fcIndex = 0;
    state.fcFlipped = false;
    state.fcCorrectIds = new Set();
    state.fcIncorrectIds = new Set();
    el.flashcardResults.style.display = 'none';
    el.flashcardContainer.style.display = 'flex';
    document.querySelector('.flashcard-grade-buttons').style.display = 'flex';
    document.querySelector('.flashcard-controls').style.display = 'flex';
    updateFlashcardUI();
  }

  function updateFlashcardUI() {
    if (state.fcCards.length === 0) {
      el.fcFrontText.textContent = 'No cards in this set.';
      el.fcBackText.textContent = 'Add cards in the Vocabulary List or editor.';
      el.fcCounter.textContent = '0 / 0';
      el.fcProgressFill.style.width = '0%';
      return;
    }

    if (state.fcIndex < 0) state.fcIndex = 0;
    if (state.fcIndex >= state.fcCards.length) state.fcIndex = state.fcCards.length - 1;

    const card = state.fcCards[state.fcIndex];
    const isRev = state.fcReversed;
    const langA = state.activeSet.languageAName || 'Language A';
    const langB = state.activeSet.languageBName || 'Language B';

    el.fcFrontLang.textContent = isRev ? langB : langA;
    el.fcFrontText.textContent = isRev ? card.languageB : card.languageA;

    el.fcBackLang.textContent = isRev ? langA : langB;
    el.fcBackText.textContent = isRev ? card.languageA : card.languageB;

    if (card.notes && card.notes.trim()) {
      el.fcBackNotes.textContent = card.notes;
      el.fcBackNotes.style.display = 'block';
    } else {
      el.fcBackNotes.style.display = 'none';
    }

    const correctCount = state.fcCorrectIds.size;
    const incorrectCount = state.fcIncorrectIds.size;
    let tally = '';
    if (correctCount > 0 || incorrectCount > 0) {
      tally = ` (${correctCount} right · ${incorrectCount} wrong)`;
    }
    el.fcCounter.textContent = `Card ${state.fcIndex + 1} of ${state.fcCards.length}${tally}`;
    const pct = ((state.fcIndex + 1) / state.fcCards.length) * 100;
    el.fcProgressFill.style.width = `${pct}%`;

    el.fcStarIcon.textContent = card.starred ? '★' : '☆';
    el.btnFcStar.style.color = card.starred ? 'var(--primary)' : 'inherit';

    state.fcFlipped = false;
    el.flashcard.classList.remove('flipped');
  }

  function flipFlashcard() {
    state.fcFlipped = !state.fcFlipped;
    el.flashcard.classList.toggle('flipped', state.fcFlipped);
  }

  function prevFlashcard() {
    if (state.fcIndex > 0) {
      state.fcIndex--;
      updateFlashcardUI();
    }
  }

  function nextFlashcard() {
    if (state.fcIndex < state.fcCards.length - 1) {
      state.fcIndex++;
      updateFlashcardUI();
    }
  }

  function gradeFlashcard(isRight) {
    if (state.fcCards.length === 0) return;
    const card = state.fcCards[state.fcIndex];
    if (!card) return;

    if (isRight) {
      state.fcCorrectIds.add(card.id);
      state.fcIncorrectIds.delete(card.id);
    } else {
      state.fcIncorrectIds.add(card.id);
      state.fcCorrectIds.delete(card.id);
    }

    if (state.fcIndex < state.fcCards.length - 1) {
      state.fcIndex++;
      updateFlashcardUI();
    } else {
      finishFlashcards();
    }
  }

  function finishFlashcards() {
    el.flashcardContainer.style.display = 'none';
    document.querySelector('.flashcard-grade-buttons').style.display = 'none';
    document.querySelector('.flashcard-controls').style.display = 'none';
    el.flashcardResults.style.display = 'block';

    const total = state.fcCards.length;
    const correct = state.fcCorrectIds.size;
    const pct = total > 0 ? Math.round((correct / total) * 100) : 0;

    el.fcScorePct.textContent = `${pct}%`;
    el.fcScoreSummary.textContent = `You got ${correct} right and ${total - correct} wrong out of ${total} cards.`;

    const missed = state.fcCards.filter(c => state.fcIncorrectIds.has(c.id));
    if (missed.length > 0) {
      el.btnFcRetryMissed.style.display = 'inline-flex';
      el.btnFcRetryMissed.textContent = `Practice Missed Cards (${missed.length})`;
    } else {
      el.btnFcRetryMissed.style.display = 'none';
    }

    el.fcBreakdownList.innerHTML = '';
    missed.forEach(card => {
      const row = document.createElement('div');
      row.className = 'breakdown-row missed';
      row.innerHTML = `
        <div>
          <strong>${escapeHtml(card.languageA)}</strong> ↔ 
          <span style="color:var(--text-main); font-weight:600;">${escapeHtml(card.languageB)}</span>
          ${card.notes ? `<div style="font-size:0.8rem; color:var(--text-muted);">${escapeHtml(card.notes)}</div>` : ''}
        </div>
        <div style="text-align: right; color: var(--error); font-weight: 700;">✗ Wrong</div>
      `;
      el.fcBreakdownList.appendChild(row);
    });

    // Save session to backend
    api('/api/history', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        setId: state.activeSet.id,
        setTitle: state.activeSet.title,
        mode: 'flashcards',
        correctCount: correct,
        totalCount: total,
        scorePercent: pct,
        timestamp: Date.now(),
      }),
    }).catch(() => {});
  }

  function toggleStarFlashcard() {
    const card = state.fcCards[state.fcIndex];
    if (!card) return;
    card.starred = !card.starred;
    updateFlashcardUI();
    api(`/api/sets/${state.activeSet.id}/cards/${card.id}/star`, { method: 'POST' }).catch(() => {});
  }

  // --- 2. QUIZ / TEST MODE (with I was right override) ---
  function initQuiz() {
    el.quizSetup.style.display = 'block';
    el.quizActive.style.display = 'none';
    el.quizResults.style.display = 'none';

    const starredCount = state.activeCards.filter(c => c.starred).length;
    document.getElementById('quiz-scope-all-label').textContent = `All Cards (${state.activeCards.length})`;
    document.getElementById('quiz-scope-starred-label').textContent = `Starred Cards Only (${starredCount})`;

    if (starredCount === 0) {
      document.getElementById('quiz-scope-starred-wrap').style.opacity = '0.5';
      document.querySelector('input[name="quiz-scope"][value="all"]').checked = true;
    } else {
      document.getElementById('quiz-scope-starred-wrap').style.opacity = '1';
    }
  }

  function startQuiz(scope = 'all', type = 'mixed') {
    let pool = [...state.activeCards];
    if (scope === 'starred') {
      pool = pool.filter(c => c.starred);
    }
    if (pool.length === 0) {
      showToast('No cards available to quiz.');
      return;
    }

    state.quizQuestions = generateQuestions(pool, type);
    state.quizIndex = 0;
    state.quizScore = 0;
    state.quizHistory = [];
    state.quizWaitingNext = false;
    state.quizCurrentSessionId = 'quiz-' + Date.now();

    el.quizSetup.style.display = 'none';
    el.quizResults.style.display = 'none';
    el.quizActive.style.display = 'block';

    renderCurrentQuestion();
  }

  function generateQuestions(cards, type) {
    const shuffled = [...cards].sort(() => Math.random() - 0.5);
    const langA = state.activeSet.languageAName || 'Language A';
    const langB = state.activeSet.languageBName || 'Language B';

    return shuffled.map((card, idx) => {
      const isReverse = idx % 4 === 1 || idx % 4 === 3;
      const promptLang = isReverse ? langB : langA;
      const targetLang = isReverse ? langA : langB;
      const promptText = isReverse ? card.languageB : card.languageA;
      const correctAns = isReverse ? card.languageA : card.languageB;

      let qType = type;
      if (type === 'mixed') {
        qType = (idx % 2 === 0 && cards.length >= 4) ? 'choice' : 'written';
      }

      if (qType === 'choice' && cards.length >= 2) {
        const otherCards = cards.filter(c => c.id !== card.id);
        const distractors = otherCards
          .map(c => isReverse ? c.languageA : c.languageB)
          .filter(v => v !== correctAns && v.trim().length > 0)
          .sort(() => Math.random() - 0.5)
          .slice(0, 3);

        const options = [...distractors, correctAns].sort(() => Math.random() - 0.5);
        return {
          card,
          type: 'choice',
          promptText,
          promptLabel: `Which ${targetLang} matches?`,
          correctAns,
          options,
          notes: card.notes || '',
        };
      }

      return {
        card,
        type: 'written',
        promptText,
        promptLabel: `Type the ${targetLang}:`,
        correctAns,
        notes: card.notes || '',
      };
    });
  }

  function renderCurrentQuestion() {
    if (state.quizIndex >= state.quizQuestions.length) {
      finishQuiz();
      return;
    }

    state.quizWaitingNext = false;
    const q = state.quizQuestions[state.quizIndex];
    el.quizProgressLabel.textContent = `Question ${state.quizIndex + 1} of ${state.quizQuestions.length}`;
    el.quizScoreLabel.textContent = `Score: ${state.quizScore} / ${state.quizIndex}`;
    
    const pct = ((state.quizIndex) / state.quizQuestions.length) * 100;
    el.quizProgressFill.style.width = `${pct}%`;

    el.quizPromptLabel.textContent = q.promptLabel;
    el.quizPromptText.textContent = q.promptText;

    el.quizFeedback.style.display = 'none';

    if (q.type === 'choice') {
      el.quizWrittenContainer.style.display = 'none';
      el.quizOptionsContainer.style.display = 'grid';
      el.quizOptionsContainer.innerHTML = '';

      q.options.forEach((opt, idx) => {
        const btn = document.createElement('button');
        btn.className = 'quiz-option-btn';
        btn.innerHTML = `<span class="quiz-option-key">${idx + 1}</span> <span>${escapeHtml(opt)}</span>`;
        btn.addEventListener('click', () => checkQuizChoice(opt, btn));
        el.quizOptionsContainer.appendChild(btn);
      });
    } else {
      el.quizOptionsContainer.style.display = 'none';
      el.quizWrittenContainer.style.display = 'flex';
      el.quizWrittenInput.value = '';
      el.quizWrittenInput.disabled = false;
      el.btnQuizCheckWritten.disabled = false;
      setTimeout(() => el.quizWrittenInput.focus(), 50);
    }
  }

  function checkQuizChoice(selected, btnElement) {
    if (state.quizWaitingNext) return;
    const q = state.quizQuestions[state.quizIndex];
    const isCorrect = normalizeAnswer(selected) === normalizeAnswer(q.correctAns);
    
    document.querySelectorAll('.quiz-option-btn').forEach(b => b.disabled = true);
    if (btnElement) {
      btnElement.style.borderColor = isCorrect ? 'var(--success)' : 'var(--error)';
      btnElement.style.backgroundColor = isCorrect ? 'var(--success-bg)' : 'var(--error-bg)';
    }

    recordQuizAnswer(isCorrect, selected);
  }

  function checkQuizWritten() {
    if (state.quizWaitingNext) return;
    const q = state.quizQuestions[state.quizIndex];
    const inputVal = el.quizWrittenInput.value.trim();
    if (!inputVal) return;

    el.quizWrittenInput.disabled = true;
    el.btnQuizCheckWritten.disabled = true;

    const isCorrect = normalizeAnswer(inputVal) === normalizeAnswer(q.correctAns);
    recordQuizAnswer(isCorrect, inputVal);
  }

  function recordQuizAnswer(isCorrect, givenAnswer) {
    state.quizWaitingNext = true;
    const q = state.quizQuestions[state.quizIndex];
    if (isCorrect) state.quizScore++;

    state.quizHistory.push({
      question: q,
      isCorrect,
      givenAnswer,
    });

    el.quizFeedback.className = `quiz-feedback-box ${isCorrect ? 'correct' : 'incorrect'}` its;
    el.quizFeedbackTitle.textContent = isCorrect ? 'Correct! 🎉' : 'Incorrect';
    el.quizFeedbackDetail.innerHTML = isCorrect 
      ? `<strong>${escapeHtml(q.correctAns)}</strong>`
      : `Expected: <strong>${escapeHtml(q.correctAns)}</strong><br>You answered: <em>${escapeHtml(givenAnswer || '—')}</em>`;

    if (q.notes && q.notes.trim()) {
      el.quizFeedbackNotes.textContent = `Note: ${q.notes}`;
      el.quizFeedbackNotes.style.display = 'block';
    } else {
      el.quizFeedbackNotes.style.display = 'none';
    }

    el.quizFeedback.style.display = 'block';
    setTimeout(() => el.btnQuizNext.focus(), 50);
  }

  function advanceQuiz() {
    state.quizIndex++;
    renderCurrentQuestion();
  }

  function finishQuiz() {
    el.quizActive.style.display = 'none';
    el.quizResults.style.display = 'block';

    updateQuizScoreSummaryUI();
    renderQuizBreakdownList();

    // Log to backend
    saveQuizHistorySession();
  }

  function updateQuizScoreSummaryUI() {
    const total = state.quizQuestions.length;
    const pct = total > 0 ? Math.round((state.quizScore / total) * 100) : 0;
    el.quizScorePct.textContent = `${pct}%`;

    if (pct === 100) el.quizScoreMsg.textContent = 'Flawless! Perfect score! 🌟';
    else if (pct >= 80) el.quizScoreMsg.textContent = 'Great job! Almost got it all! 👍';
    else if (pct >= 60) el.quizScoreMsg.textContent = 'Good effort! Review the missed cards.';
    else el.quizScoreMsg.textContent = 'Keep practicing! Review below and try again.';

    el.quizScoreSummary.textContent = `You got ${state.quizScore} out of ${total} correct.`;

    const missed = state.quizHistory.filter(h => !h.isCorrect);
    if (missed.length > 0) {
      el.btnQuizRetryMissed.style.display = 'inline-flex';
    } else {
      el.btnQuizRetryMissed.style.display = 'none';
    }
  }

  function renderQuizBreakdownList() {
    el.quizBreakdownList.innerHTML = '';
    state.quizHistory.forEach((item, idx) => {
      const row = document.createElement('div');
      row.className = `breakdown-row ${item.isCorrect ? 'correct' : 'missed'}`;
      row.innerHTML = `
        <div>
          <strong>${escapeHtml(item.question.promptText)}</strong> → 
          <span style="color:var(--text-main); font-weight:600;">${escapeHtml(item.question.correctAns)}</span>
          ${item.question.notes ? `<div style="font-size:0.8rem; color:var(--text-muted);">${escapeHtml(item.question.notes)}</div>` : ''}
          <div style="font-size:0.85rem; color:var(--text-muted); margin-top:4px;">
            ${item.isCorrect ? '✓ Correct' : `✗ You answered: <em>${escapeHtml(item.givenAnswer || '—')}</em>`}
          </div>
        </div>
        <div style="display: flex; align-items: center; gap: 8px;">
          <button class="btn-override" data-idx="${idx}">
            ${item.isCorrect ? 'Mark wrong' : 'I was right'}
          </button>
        </div>
      `;

      row.querySelector('.btn-override').addEventListener('click', () => {
        item.isCorrect = !item.isCorrect;
        state.quizScore = state.quizHistory.filter(h => h.isCorrect).length;
        updateQuizScoreSummaryUI();
        renderQuizBreakdownList();
        saveQuizHistorySession();
      });

      el.quizBreakdownList.appendChild(row);
    });
  }

  function saveQuizHistorySession() {
    if (!state.activeSet) return;
    const total = state.quizQuestions.length;
    const pct = total > 0 ? Math.round((state.quizScore / total) * 100) : 0;
    api('/api/history', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        id: state.quizCurrentSessionId,
        setId: state.activeSet.id,
        setTitle: state.activeSet.title,
        mode: 'test',
        correctCount: state.quizScore,
        totalCount: total,
        scorePercent: pct,
        timestamp: Date.now(),
      }),
    }).catch(() => {});
  }

  // --- 3. MATCH GAME MODE ---
  function initMatch() {
    clearInterval(state.matchTimerInterval);
    state.matchSelected = null;
    state.matchMatchedCount = 0;
    el.matchWinModal.style.display = 'none';
    el.matchGrid.style.display = 'grid';

    state.matchBestMillis = state.activeSet.bestMatchMillis || 0;
    el.matchBestTime.textContent = state.matchBestMillis > 0 
      ? `${(state.matchBestMillis / 1000).toFixed(1)}s` 
      : '—';

    const cards = [...state.activeCards].filter(c => c.languageA.trim() && c.languageB.trim());
    if (cards.length < 2) {
      el.matchGrid.innerHTML = '<div style="grid-column: 1/-1; text-align:center; padding: 40px; color:var(--text-muted);">Match mode needs at least 2 vocabulary cards.</div>';
      return;
    }

    const selectedCards = cards.sort(() => Math.random() - 0.5).slice(0, 6);
    const tiles = [];
    selectedCards.forEach(c => {
      tiles.push({ id: `a-${c.id}`, cardId: c.id, text: c.languageA, type: 'A' });
      tiles.push({ id: `b-${c.id}`, cardId: c.id, text: c.languageB, type: 'B' });
    });
    tiles.sort(() => Math.random() - 0.5);
    state.matchTiles = tiles;

    el.matchGrid.innerHTML = '';
    tiles.forEach(tile => {
      const tileEl = document.createElement('div');
      tileEl.className = 'match-tile';
      tileEl.id = `tile-${tile.id}`;
      tileEl.textContent = tile.text;
      tileEl.addEventListener('click', () => onMatchTileClick(tile, tileEl));
      el.matchGrid.appendChild(tileEl);
    });

    state.matchStartTime = Date.now();
    el.matchTimer.textContent = '0.0s';
    state.matchTimerInterval = setInterval(() => {
      const elapsed = (Date.now() - state.matchStartTime) / 1000;
      el.matchTimer.textContent = `${elapsed.toFixed(1)}s`;
    }, 100);
  }

  function onMatchTileClick(tile, tileEl) {
    if (tileEl.classList.contains('matched') || tileEl.classList.contains('selected')) return;

    if (!state.matchSelected) {
      state.matchSelected = { tile, el: tileEl };
      tileEl.classList.add('selected');
      return;
    }

    const first = state.matchSelected;
    tileEl.classList.add('selected');

    if (first.tile.cardId === tile.cardId && first.tile.type !== tile.type) {
      setTimeout(() => {
        first.el.classList.add('matched');
        tileEl.classList.add('matched');
        state.matchSelected = null;
        state.matchMatchedCount += 2;

        if (state.matchMatchedCount === state.matchTiles.length) {
          finishMatch();
        }
      }, 150);
    } else {
      setTimeout(() => {
        first.el.classList.add('error');
        tileEl.classList.add('error');
        setTimeout(() => {
          first.el.classList.remove('selected', 'error');
          tileEl.classList.remove('selected', 'error');
          state.matchSelected = null;
        }, 300);
      }, 150);
    }
  }

  function finishMatch() {
    clearInterval(state.matchTimerInterval);
    const elapsedMillis = Date.now() - state.matchStartTime;
    const elapsedSecs = (elapsedMillis / 1000).toFixed(1);

    el.matchGrid.style.display = 'none';
    el.matchWinTime.textContent = `Time: ${elapsedSecs} seconds`;

    let isNewRecord = false;
    if (state.matchBestMillis === 0 || elapsedMillis < state.matchBestMillis) {
      isNewRecord = true;
      state.matchBestMillis = elapsedMillis;
      state.activeSet.bestMatchMillis = elapsedMillis;
      el.matchBestTime.textContent = `${elapsedSecs}s`;
      api(`/api/sets/${state.activeSet.id}/match-best`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ millis: elapsedMillis }),
      }).catch(() => {});
    }

    el.matchWinRecord.style.display = isNewRecord ? 'block' : 'none';
    el.matchWinModal.style.display = 'block';
  }

  // --- 4. LEARN MODE ---
  function initLearn() {
    state.learnQueue = [...state.activeCards].filter(c => c.languageA.trim() && c.languageB.trim());
    state.learnMasteredCount = 0;
    state.learnRound = 1;

    el.learnContainer.style.display = 'block';
    el.learnComplete.style.display = 'none';

    renderNextLearnCard();
  }

  function renderNextLearnCard() {
    if (state.learnQueue.length === 0) {
      el.learnContainer.style.display = 'none';
      el.learnComplete.style.display = 'block';

      // Log learn session
      api('/api/history', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          setId: state.activeSet.id,
          setTitle: state.activeSet.title,
          mode: 'learn',
          correctCount: state.activeCards.length,
          totalCount: state.activeCards.length,
          scorePercent: 100,
          timestamp: Date.now(),
        }),
      }).catch(() => {});
      return;
    }

    const card = state.learnQueue.shift();
    state.learnCurrentCard = card;

    const total = state.activeCards.length;
    el.learnRoundLabel.textContent = `Round ${state.learnRound}`;
    el.learnMasteryLabel.textContent = `Mastery: ${state.learnMasteredCount} / ${total}`;

    const pct = ((state.learnMasteredCount) / total) * 100;
    el.learnProgressFill.style.width = `${pct}%`;

    const langA = state.activeSet.languageAName || 'Language A';
    const langB = state.activeSet.languageBName || 'Language B';
    el.learnPromptLabel.textContent = `Select the ${langB}:`;
    el.learnPromptText.textContent = card.languageA;

    el.learnFeedback.style.display = 'none';
    el.learnOptionsContainer.style.display = 'grid';
    el.learnOptionsContainer.innerHTML = '';

    const otherCards = state.activeCards.filter(c => c.id !== card.id);
    const distractors = otherCards
      .map(c => c.languageB)
      .filter(v => v !== card.languageB && v.trim().length > 0)
      .sort(() => Math.random() - 0.5)
      .slice(0, 3);

    const options = [...distractors, card.languageB].sort(() => Math.random() - 0.5);

    options.forEach((opt, idx) => {
      const btn = document.createElement('button');
      btn.className = 'quiz-option-btn';
      btn.innerHTML = `<span class="quiz-option-key">${idx + 1}</span> <span>${escapeHtml(opt)}</span>`;
      btn.addEventListener('click', () => onLearnChoice(opt, btn));
      el.learnOptionsContainer.appendChild(btn);
    });
  }

  function onLearnChoice(selected, btnElement) {
    const card = state.learnCurrentCard;
    const isCorrect = normalizeAnswer(selected) === normalizeAnswer(card.languageB);

    document.querySelectorAll('#learn-options-container .quiz-option-btn').forEach(b => b.disabled = true);
    if (btnElement) {
      btnElement.style.borderColor = isCorrect ? 'var(--success)' : 'var(--error)';
      btnElement.style.backgroundColor = isCorrect ? 'var(--success-bg)' : 'var(--error-bg)';
    }

    if (isCorrect) {
      state.learnMasteredCount++;
    } else {
      state.learnQueue.push(card);
    }

    el.learnFeedback.className = `quiz-feedback-box ${isCorrect ? 'correct' : 'incorrect'}`;
    el.learnFeedbackTitle.textContent = isCorrect ? 'Correct! 🎉' : 'Needs review';
    el.learnFeedbackDetail.innerHTML = isCorrect 
      ? `<strong>${escapeHtml(card.languageB)}</strong>` 
      : `The card says: <strong>${escapeHtml(card.languageB)}</strong>`;

    if (card.notes && card.notes.trim()) {
      el.learnFeedbackNotes.textContent = `Note: ${card.notes}`;
      el.learnFeedbackNotes.style.display = 'block';
    } else {
      el.learnFeedbackNotes.style.display = 'none';
    }

    el.learnFeedback.style.display = 'block';
    setTimeout(() => el.btnLearnNext.focus(), 50);
  }

  // --- 5. VOCABULARY LIST ---
  function renderVocabList() {
    const langA = state.activeSet.languageAName || 'Language A';
    const langB = state.activeSet.languageBName || 'Language B';
    el.thLangA.textContent = langA;
    el.thLangB.textContent = langB;

    const query = el.vocabSearch.value.trim().toLowerCase();
    const filtered = state.activeCards.filter(c => {
      if (!query) return true;
      return (c.languageA && c.languageA.toLowerCase().includes(query)) ||
             (c.languageB && c.languageB.toLowerCase().includes(query)) ||
             (c.notes && c.notes.toLowerCase().includes(query));
    });

    el.vocabTableBody.innerHTML = '';
    if (filtered.length === 0) {
      el.vocabTableBody.innerHTML = '<tr><td colspan="5" style="text-align:center; padding:30px; color:var(--text-muted);">No cards found.</td></tr>';
      return;
    }

    filtered.forEach(card => {
      const tr = document.createElement('tr');
      tr.innerHTML = `
        <td class="star-cell"><button class="star-btn" data-id="${card.id}">${card.starred ? '★' : '☆'}</button></td>
        <td><strong>${escapeHtml(card.languageA)}</strong></td>
        <td>${escapeHtml(card.languageB)}</td>
        <td style="color:var(--text-muted); font-size:0.88rem;">${escapeHtml(card.notes || '—')}</td>
        <td>
          <button class="btn btn-ghost btn-sm btn-del-card" data-id="${card.id}" style="color:var(--error);">Delete</button>
        </td>
      `;

      tr.querySelector('.star-btn').addEventListener('click', async (e) => {
        card.starred = !card.starred;
        e.target.textContent = card.starred ? '★' : '☆';
        api(`/api/sets/${state.activeSet.id}/cards/${card.id}/star`, { method: 'POST' }).catch(() => {});
      });

      tr.querySelector('.btn-del-card').addEventListener('click', () => {
        deleteCardInline(card.id);
      });

      el.vocabTableBody.appendChild(tr);
    });
  }

  async function deleteCardInline(cardId) {
    state.activeCards = state.activeCards.filter(c => c.id !== cardId);
    renderVocabList();
    try {
      await api(`/api/sets/${state.activeSet.id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          cards: state.activeCards,
        }),
      });
      showToast('Card deleted.');
    } catch (e) {
      showToast('Failed to save card deletion.');
    }
  }

  // --- 6. HISTORY & STATS VIEW ---
  async function loadHistory() {
    try {
      const sessions = await api('/api/history');
      state.historySessions = sessions;
      renderHistoryView();
    } catch (e) {
      showToast('Could not load history.');
    }
  }

  function updateHistorySetDropdown(sets) {
    if (!el.historyFilterSet) return;
    const current = el.historyFilterSet.value;
    el.historyFilterSet.innerHTML = '<option value="">All Sets</option>';
    sets.forEach(s => {
      const opt = document.createElement('option');
      opt.value = s.id;
      opt.textContent = s.title;
      el.historyFilterSet.appendChild(opt);
    });
    el.historyFilterSet.value = current;
  }

  function renderHistoryView() {
    const setFilter = state.historyFilterSet;
    const modeFilter = state.historyFilterMode;

    const filtered = state.historySessions.filter(s => {
      if (setFilter && s.setId !== setFilter) return false;
      if (modeFilter && s.mode.toLowerCase() !== modeFilter.toLowerCase()) return false;
      return true;
    });

    const totalSessions = filtered.length;
    const totalCards = filtered.reduce((acc, s) => acc + s.totalCount, 0);
    const correctCards = filtered.reduce((acc, s) => acc + s.correctCount, 0);
    const incorrectCards = totalCards - correctCards;
    const overallAccuracy = totalCards > 0 ? Math.round((correctCards / totalCards) * 100) : 0;

    // Calculate streak
    const streakDays = calculateStreak(state.historySessions);

    el.historyAccuracyVal.textContent = `${overallAccuracy}%`;
    el.historyAccuracySub.textContent = `${correctCards} right of ${totalCards} cards`;
    el.historySessionsVal.textContent = `${totalSessions}`;
    el.historySessionsSub.textContent = `${totalCards} cards reviewed`;
    el.historyStreakVal.textContent = `${streakDays} day${streakDays === 1 ? '' : 's'}`;

    // Render Charts
    renderTrendChart(filtered);
    renderDonutChart(correctCards, incorrectCards, overallAccuracy);
    renderBarChart(state.historySessions);

    // Render History Log List
    renderHistoryTable(filtered);
  }

  function calculateStreak(sessions) {
    if (!sessions || sessions.length === 0) return 0;
    const dates = new Set(sessions.map(s => {
      const d = new Date(s.timestamp);
      return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
    }));

    let streak = 0;
    let curr = new Date();
    let currStr = `${curr.getFullYear()}-${String(curr.getMonth()+1).padStart(2,'0')}-${String(curr.getDate()).padStart(2,'0')}`;

    if (!dates.has(currStr)) {
      curr.setDate(curr.getDate() - 1);
      currStr = `${curr.getFullYear()}-${String(curr.getMonth()+1).padStart(2,'0')}-${String(curr.getDate()).padStart(2,'0')}`;
    }

    while (dates.has(currStr)) {
      streak++;
      curr.setDate(curr.getDate() - 1);
      currStr = `${curr.getFullYear()}-${String(curr.getMonth()+1).padStart(2,'0')}-${String(curr.getDate()).padStart(2,'0')}`;
    }
    return streak;
  }

  // --- SVG GRAPHS ---
  function renderTrendChart(sessions) {
    const container = el.chartTrendContainer;
    if (sessions.length < 2) {
      container.innerHTML = '<div style="color:var(--text-muted); font-size:0.9rem; text-align:center;">Need at least 2 sessions to render trend graph.</div>';
      return;
    }

    const recent = sessions.slice(0, 15).reverse();
    const width = 500;
    const height = 180;
    const pad = 24;
    const plotW = width - pad * 2;
    const plotH = height - pad * 2;

    const points = recent.map((s, idx) => {
      const x = pad + (idx / (recent.length - 1)) * plotW;
      const y = pad + plotH - ((s.scorePercent / 100) * plotH);
      return { x, y, score: s.scorePercent, date: new Date(s.timestamp).toLocaleDateString([], { month: 'short', day: 'numeric' }) };
    });

    const pathData = points.reduce((acc, p, idx) => {
      return idx === 0 ? `M ${p.x} ${p.y}` : `${acc} L ${p.x} ${p.y}`;
    }, '');

    const areaData = `${pathData} L ${points[points.length-1].x} ${pad + plotH} L ${points[0].x} ${pad + plotH} Z`;

    const isDark = document.body.classList.contains('theme-dark');
    const primary = isDark ? '#f97316' : '#c24e26';
    const gridColor = isDark ? '#334155' : '#e2e8f0';

    let svg = `
      <svg viewBox="0 0 ${width} ${height}" style="width:100%; height:100%; overflow:visible;">
        <defs>
          <linearGradient id="trendGrad" x1="0%" y1="0%" x2="0%" y2="100%">
            <stop offset="0%" stop-color="${primary}" stop-opacity="0.35"/>
            <stop offset="100%" stop-color="${primary}" stop-opacity="0.0"/>
          </linearGradient>
        </defs>

        <!-- Grid Lines -->
        <line x1="${pad}" y1="${pad}" x2="${pad+plotW}" y2="${pad}" stroke="${gridColor}" stroke-dasharray="4" />
        <line x1="${pad}" y1="${pad + plotH * 0.5}" x2="${pad+plotW}" y2="${pad + plotH * 0.5}" stroke="${gridColor}" stroke-dasharray="4" />
        <line x1="${pad}" y1="${pad+plotH}" x2="${pad+plotW}" y2="${pad+plotH}" stroke="${gridColor}" stroke-dasharray="4" />

        <text x="0" y="${pad + 4}" font-size="10" fill="var(--text-muted)">100%</text>
        <text x="0" y="${pad + plotH * 0.5 + 4}" font-size="10" fill="var(--text-muted)">50%</text>
        <text x="0" y="${pad + plotH + 4}" font-size="10" fill="var(--text-muted)">0%</text>

        <!-- Area Fill -->
        <path d="${areaData}" fill="url(#trendGrad)" />

        <!-- Line -->
        <path d="${pathData}" fill="none" stroke="${primary}" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" />

        <!-- Points -->
        ${points.map(p => `
          <circle cx="${p.x}" cy="${p.y}" r="4.5" fill="#ffffff" stroke="${primary}" stroke-width="2.5">
            <title>${p.score}% on ${p.date}</title>
          </circle>
        `).join('')}
      </svg>
    `;
    container.innerHTML = svg;
  }

  function renderDonutChart(correct, incorrect, accuracy) {
    const container = el.chartDonutContainer;
    const total = correct + incorrect;
    if (total === 0) {
      container.innerHTML = '<div style="color:var(--text-muted); font-size:0.9rem; text-align:center;">No answers logged yet.</div>';
      return;
    }

    const size = 160;
    const radius = 54;
    const circ = 2 * Math.PI * radius;
    const correctRatio = correct / total;
    const correctDash = circ * correctRatio;
    const incorrectDash = circ * (1 - correctRatio);

    const svg = `
      <div style="display:flex; align-items:center; justify-content:space-around; width:100%;">
        <svg viewBox="0 0 ${size} ${size}" width="${size}" height="${size}">
          <circle cx="${size/2}" cy="${size/2}" r="${radius}" fill="none" stroke="var(--bg-surface-variant)" stroke-width="16" />
          <circle cx="${size/2}" cy="${size/2}" r="${radius}" fill="none" stroke="var(--success)" stroke-width="16"
            stroke-dasharray="${correctDash} ${circ}" stroke-dashoffset="0" transform="rotate(-90 ${size/2} ${size/2})" stroke-linecap="round" />
          ${incorrect > 0 ? `
            <circle cx="${size/2}" cy="${size/2}" r="${radius}" fill="none" stroke="var(--error)" stroke-width="16"
              stroke-dasharray="${incorrectDash} ${circ}" stroke-dashoffset="-${correctDash}" transform="rotate(-90 ${size/2} ${size/2})" />
          ` : ''}
          <text x="${size/2}" y="${size/2 + 7}" text-anchor="middle" font-size="24" font-weight="700" font-family="var(--font-serif)" fill="var(--text-main)">${accuracy}%</text>
        </svg>

        <div style="display:flex; flex-direction:column; gap:12px;">
          <div style="display:flex; align-items:center; gap:8px;">
            <span style="width:12px; height:12px; border-radius:50%; background:var(--success);"></span>
            <div>
              <div style="font-weight:700;">${correct} Correct</div>
              <div style="font-size:0.8rem; color:var(--text-muted);">${Math.round(correctRatio * 100)}% of answers</div>
            </div>
          </div>
          <div style="display:flex; align-items:center; gap:8px;">
            <span style="width:12px; height:12px; border-radius:50%; background:var(--error);"></span>
            <div>
              <div style="font-weight:700;">${incorrect} Incorrect</div>
              <div style="font-size:0.8rem; color:var(--text-muted);">${Math.round((1 - correctRatio) * 100)}% of answers</div>
            </div>
          </div>
        </div>
      </div>
    `;
    container.innerHTML = svg;
  }

  function renderBarChart(sessions) {
    const container = el.chartBarContainer;
    const days = [];
    const today = new Date();

    for (let i = 6; i >= 0; i--) {
      const d = new Date(today);
      d.setDate(d.getDate() - i);
      const str = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
      const name = i === 0 ? 'Today' : d.toLocaleDateString([], { weekday: 'short' });
      const matching = sessions.filter(s => {
        const sd = new Date(s.timestamp);
        return `${sd.getFullYear()}-${String(sd.getMonth()+1).padStart(2,'0')}-${String(sd.getDate()).padStart(2,'0')}` === str;
      });
      days.push({
        name,
        count: matching.length,
        cards: matching.reduce((acc, m) => acc + m.totalCount, 0),
        isToday: i === 0,
      });
    }

    const maxCount = Math.max(...days.map(d => d.count), 4);
    const height = 120;

    let barsHtml = days.map(d => {
      const pct = Math.max(8, (d.count / maxCount) * 100);
      const barColor = d.isToday ? 'var(--primary)' : (d.count > 0 ? 'var(--secondary-bg)' : 'var(--bg-surface-variant)');
      return `
        <div style="flex:1; display:flex; flex-direction:column; align-items:center; height:100%; justify-content:flex-end;">
          ${d.count > 0 ? `<span style="font-size:0.75rem; font-weight:700; color:${d.isToday ? 'var(--primary)' : 'var(--text-muted)'}; margin-bottom:4px;">${d.count}</span>` : ''}
          <div style="width:70%; max-width:36px; height:${pct}%; background:${barColor}; border-radius:4px 4px 0 0; transition:height 0.3s ease;" title="${d.count} sessions (${d.cards} cards)"></div>
          <span style="font-size:0.8rem; font-weight:${d.isToday ? '700' : '500'}; color:${d.isToday ? 'var(--primary)' : 'var(--text-muted)'}; margin-top:6px;">${d.name}</span>
        </div>
      `;
    }).join('');

    container.innerHTML = `
      <div style="display:flex; width:100%; height:${height}px; align-items:flex-end; gap:8px;">
        ${barsHtml}
      </div>
    `;
  }

  function renderHistoryTable(sessions) {
    const container = el.historyTableContainer;
    if (sessions.length === 0) {
      container.innerHTML = '<div style="color:var(--text-muted); padding:30px 0; text-align:center;">No sessions found for this filter.</div>';
      return;
    }

    let html = '<div class="history-list">';
    sessions.forEach(s => {
      const dateStr = formatDateTime(s.timestamp);
      const scoreClass = s.scorePercent >= 80 ? 'high' : (s.scorePercent >= 60 ? 'mid' : 'low');
      html += `
        <div class="history-row" id="history-row-${s.id}">
          <div class="history-row-left">
            <div class="history-row-header">
              <span class="history-mode-tag">${escapeHtml(s.mode)}</span>
              <span class="history-row-title">${escapeHtml(s.setTitle || 'Study Set')}</span>
            </div>
            <div class="history-row-sub">
              ${dateStr} · ${s.correctCount} right, ${s.totalCount - s.correctCount} wrong (${s.totalCount} cards)
            </div>
          </div>
          <div class="history-row-right">
            <div class="history-score-pill ${scoreClass}">${s.scorePercent}%</div>
            <button class="btn btn-ghost btn-sm btn-delete-history" data-id="${s.id}" title="Delete session" style="color:var(--text-muted);">&times;</button>
          </div>
        </div>
      `;
    });
    html += '</div>';
    container.innerHTML = html;

    container.querySelectorAll('.btn-delete-history').forEach(b => {
      b.addEventListener('click', async () => {
        const id = b.dataset.id;
        try {
          await api(`/api/history/${id}`, { method: 'DELETE' });
          state.historySessions = state.historySessions.filter(s => s.id !== id);
          renderHistoryView();
          showToast('Session deleted.');
        } catch (e) {
          showToast('Failed to delete history record.');
        }
      });
    });
  }

  function formatDateTime(millis) {
    const d = new Date(millis);
    const now = new Date();
    const isToday = d.toDateString() === now.toDateString();
    const time = d.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
    if (isToday) return `Today at ${time}`;
    return `${d.toLocaleDateString([], { month: 'short', day: 'numeric' })} at ${time}`;
  }

  // --- IMPORT & FILE HANDLING ---
  function setupImportHandlers() {
    el.fileDropzone.addEventListener('click', () => el.fileInput.click());
    el.fileInput.addEventListener('change', (e) => {
      const file = e.target.files[0];
      if (file) handleFileImport(file);
    });

    el.fileDropzone.addEventListener('dragover', (e) => {
      e.preventDefault();
      el.fileDropzone.classList.add('dragover');
    });

    el.fileDropzone.addEventListener('dragleave', () => {
      el.fileDropzone.classList.remove('dragover');
    });

    el.fileDropzone.addEventListener('drop', (e) => {
      e.preventDefault();
      el.fileDropzone.classList.remove('dragover');
      const file = e.dataTransfer.files[0];
      if (file) handleFileImport(file);
    });

    el.btnImportPreview.addEventListener('click', () => {
      const text = el.importJsonPaste.value.trim();
      if (!text) {
        showToast('Please paste JSON or drop a file first.');
        return;
      }
      previewImportData(text);
    });

    el.btnImportCommit.addEventListener('click', commitImport);

    el.btnSuccessOpenSet.addEventListener('click', () => {
      if (lastImportedSetId) {
        openStudy(lastImportedSetId, 'flashcards');
      } else {
        showView('library');
      }
    });
  }

  function handleFileImport(file) {
    const reader = new FileReader();
    reader.onload = (e) => {
      const content = e.target.result;
      el.importJsonPaste.value = content;
      previewImportData(content, file.name.replace(/\.[^/.]+$/, ''));
    };
    reader.readAsText(file);
  }

  function previewImportData(rawJson, fileName = '') {
    try {
      const cleaned = extractJsonString(rawJson);
      const parsed = JSON.parse(cleaned);
      const fallback = el.importFallbackTitle.value.trim() || fileName || 'Imported vocabulary';
      const sets = normalizeParsedJson(parsed, fallback);

      if (sets.length === 0) throw new Error('No valid sets or cards recognized.');

      state.importParsedSets = sets;
      const totalCards = sets.reduce((acc, s) => acc + s.cards.length, 0);

      el.previewSummaryBadge.textContent = `${sets.length} Set(s) · ${totalCards} Total Cards`;
      el.previewSetsList.innerHTML = '';

      sets.forEach((set) => {
        const item = document.createElement('div');
        item.className = 'preview-set-item';
        item.innerHTML = `
          <div style="font-weight: 700; font-size: 1.05rem;">${escapeHtml(set.title)}</div>
          <div style="font-size: 0.85rem; color:var(--text-muted); margin-bottom: 6px;">
            ${set.cards.length} cards · ${escapeHtml(set.languageAName)} ↔ ${escapeHtml(set.languageBName)}
          </div>
          <div style="font-size: 0.85rem; color:var(--text-main);">
            Sample: <em>${escapeHtml((set.cards[0] && set.cards[0].languageA) || '')} = ${escapeHtml((set.cards[0] && set.cards[0].languageB) || '')}</em>
          </div>
        `;
        el.previewSetsList.appendChild(item);
      });

      el.importPreviewBox.style.display = 'block';
      el.importSuccessBanner.style.display = 'none';
      el.importPreviewBox.scrollIntoView({ behavior: 'smooth' });
    } catch (e) {
      showToast(`Invalid JSON: ${e.message}`);
    }
  }

  async function commitImport() {
    const raw = el.importJsonPaste.value.trim();
    if (!raw) return;

    el.btnImportCommit.disabled = true;
    el.btnImportCommit.textContent = 'Importing to phone...';

    try {
      const fallback = el.importFallbackTitle.value.trim() || 'Imported vocabulary';
      const result = await api(`/api/import?title=${encodeURIComponent(fallback)}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json; charset=UTF-8' },
        body: raw,
      });

      el.importPreviewBox.style.display = 'none';
      el.importSuccessBanner.style.display = 'flex';
      el.importSuccessTitle.textContent = `Imported ${result.importedCount} set(s) (${result.cardCount} cards)`;
      el.importSuccessDesc.textContent = 'All vocabulary has been saved to your phone and is ready to study.';
      
      lastImportedSetId = (result.setIds && result.setIds[0]) ? result.setIds[0] : null;
      showToast('Import successful!');
      loadSets();
    } catch (e) {
      showToast(`Import failed: ${e.message}`);
    } finally {
      el.btnImportCommit.disabled = false;
      el.btnImportCommit.textContent = 'Save & Import to Phone';
    }
  }

  // --- MODAL: CREATE / EDIT SET ---
  function openEditModal(setId = null) {
    modalEditingSetId = setId;
    el.modalCardsList.innerHTML = '';

    if (setId) {
      const s = state.sets.find(item => item.id === setId);
      el.modalSetTitle.textContent = 'Edit Study Set';
      el.modalSetInputTitle.value = s ? s.title : '';
      el.modalSetInputDesc.value = s ? s.description : '';
      el.modalSetInputLangA.value = s ? s.languageAName : 'Language A';
      el.modalSetInputLangB.value = s ? s.languageBName : 'Language B';

      api(`/api/sets/${setId}`).then(full => {
        (full.cards || []).forEach(c => addModalCardRow(c.languageA, c.languageB, c.notes, c.id));
        updateModalCardCount();
      });
    } else {
      el.modalSetTitle.textContent = 'Create Study Set';
      el.modalSetInputTitle.value = '';
      el.modalSetInputDesc.value = '';
      el.modalSetInputLangA.value = 'Language A';
      el.modalSetInputLangB.value = 'Language B';
      for (let i = 0; i < 3; i++) addModalCardRow();
      updateModalCardCount();
    }

    el.modalSet.style.display = 'flex';
  }

  function addModalCardRow(a = '', b = '', notes = '', id = '') {
    const row = document.createElement('div');
    row.className = 'modal-card-row';
    row.dataset.cardId = id;
    row.innerHTML = `
      <input type="text" placeholder="Language A" class="inp-a" value="${escapeHtml(a)}" style="flex:2;">
      <input type="text" placeholder="Language B" class="inp-b" value="${escapeHtml(b)}" style="flex:2;">
      <input type="text" placeholder="Notes (optional)" class="inp-notes" value="${escapeHtml(notes)}" style="flex:2;">
      <button class="btn btn-ghost btn-sm btn-del-row" style="color:var(--error); padding:6px 8px;">✕</button>
    `;
    row.querySelector('.btn-del-row').addEventListener('click', () => {
      row.remove();
      updateModalCardCount();
    });
    el.modalCardsList.appendChild(row);
    updateModalCardCount();
  }

  function updateModalCardCount() {
    el.modalCardsCount.textContent = el.modalCardsList.children.length;
  }

  async function saveModalSet() {
    const title = el.modalSetInputTitle.value.trim();
    if (!title) {
      showToast('Set title is required.');
      return;
    }

    const langA = el.modalSetInputLangA.value.trim() || 'Language A';
    const langB = el.modalSetInputLangB.value.trim() || 'Language B';
    const description = el.modalSetInputDesc.value.trim();

    const cards = [];
    document.querySelectorAll('.modal-card-row').forEach(row => {
      const a = row.querySelector('.inp-a').value.trim();
      const b = row.querySelector('.inp-b').value.trim();
      const notes = row.querySelector('.inp-notes').value.trim();
      const cardId = row.dataset.cardId || '';
      if (a && b) {
        cards.push({ id: cardId, languageA: a, languageB: b, notes });
      }
    });

    if (cards.length === 0) {
      showToast('At least one card with Language A and Language B is required.');
      return;
    }

    try {
      if (modalEditingSetId) {
        await api(`/api/sets/${modalEditingSetId}`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            title,
            description,
            languageAName: langA,
            languageBName: langB,
            cards,
          }),
        });
        showToast('Set updated.');
      } else {
        await api('/api/sets', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            title,
            description,
            languageAName: langA,
            languageBName: langB,
            cards,
          }),
        });
        showToast('Set created.');
      }

      el.modalSet.style.display = 'none';
      await loadSets();
      if (modalEditingSetId && state.activeSet && state.activeSet.id === modalEditingSetId) {
        openStudy(modalEditingSetId, state.currentStudyMode);
      }
    } catch (e) {
      showToast(`Save failed: ${e.message}`);
    }
  }

  function exportSet(setId) {
    window.location.href = `/api/sets/${setId}/export`;
  }

  async function deleteSet(setId, title) {
    if (confirm(`Are you sure you want to delete “${title}” from your phone?`)) {
      try {
        await api(`/api/sets/${setId}`, { method: 'DELETE' });
        showToast('Set deleted.');
        await loadSets();
        if (state.activeSet && state.activeSet.id === setId) {
          showView('library');
        }
      } catch (e) {
        showToast('Failed to delete set.');
      }
    }
  }

  function copyPromptToClipboard() {
    const text = el.llmPromptCode.textContent;
    navigator.clipboard.writeText(text).then(() => {
      showToast('LLM Prompt copied to clipboard!');
    }).catch(() => {
      showToast('Could not copy automatically. Please select text to copy.');
    });
  }

  // --- EVENT LISTENERS ---
  function setupEventListeners() {
    // Search
    el.librarySearch.addEventListener('input', () => {
      el.searchClear.style.display = el.librarySearch.value ? 'block' : 'none';
      renderLibrary(state.sets);
    });
    el.searchClear.addEventListener('click', () => {
      el.librarySearch.value = '';
      el.searchClear.style.display = 'none';
      renderLibrary(state.sets);
    });

    el.vocabSearch.addEventListener('input', () => renderVocabList());

    // Flashcard Buttons
    el.flashcard.addEventListener('click', flipFlashcard);
    el.btnFcFlip.addEventListener('click', flipFlashcard);
    el.btnFcPrev.addEventListener('click', prevFlashcard);
    el.btnFcNext.addEventListener('click', nextFlashcard);
    el.btnFcStar.addEventListener('click', toggleStarFlashcard);
    el.btnFcWrong.addEventListener('click', () => gradeFlashcard(false));
    el.btnFcRight.addEventListener('click', () => gradeFlashcard(true));
    el.btnFcRetryAll.addEventListener('click', initFlashcards);
    el.btnFcRetryMissed.addEventListener('click', () => {
      const missed = state.fcCards.filter(c => state.fcIncorrectIds.has(c.id));
      if (missed.length > 0) {
        state.fcCards = missed;
        state.fcIndex = 0;
        state.fcCorrectIds = new Set();
        state.fcIncorrectIds = new Set();
        el.flashcardResults.style.display = 'none';
        el.flashcardContainer.style.display = 'flex';
        document.querySelector('.flashcard-grade-buttons').style.display = 'flex';
        document.querySelector('.flashcard-controls').style.display = 'flex';
        updateFlashcardUI();
      }
    });

    el.btnFcReverse.addEventListener('click', () => {
      state.fcReversed = !state.fcReversed;
      el.fcReverseLabel.textContent = state.fcReversed ? 'B → A' : 'A → B';
      updateFlashcardUI();
    });
    el.btnFcShuffle.addEventListener('click', () => {
      state.fcCards.sort(() => Math.random() - 0.5);
      state.fcIndex = 0;
      updateFlashcardUI();
      showToast('Cards shuffled!');
    });

    // Quiz Buttons
    el.btnStartQuiz.addEventListener('click', () => {
      const type = document.querySelector('input[name="quiz-type"]:checked').value;
      const scope = document.querySelector('input[name="quiz-scope"]:checked').value;
      startQuiz(scope, type);
    });
    el.btnQuizCheckWritten.addEventListener('click', checkQuizWritten);
    el.quizWrittenInput.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') checkQuizWritten();
    });
    el.btnQuizNext.addEventListener('click', advanceQuiz);
    el.btnQuizRetryAll.addEventListener('click', () => {
      const type = document.querySelector('input[name="quiz-type"]:checked').value;
      startQuiz('all', type);
    });
    el.btnQuizRetryMissed.addEventListener('click', () => {
      const missedCards = state.quizHistory.filter(h => !h.isCorrect).map(h => h.question.card);
      state.quizQuestions = generateQuestions(missedCards, 'mixed');
      state.quizIndex = 0;
      state.quizScore = 0;
      state.quizHistory = [];
      el.quizResults.style.display = 'none';
      el.quizActive.style.display = 'block';
      renderCurrentQuestion();
    });

    // Match Buttons
    el.btnMatchRestart.addEventListener('click', initMatch);
    el.btnMatchPlayAgain.addEventListener('click', initMatch);

    // Learn Buttons
    el.btnLearnNext.addEventListener('click', () => renderNextLearnCard());
    el.btnLearnRestart.addEventListener('click', initLearn);

    // History Filters & Clear
    el.historyFilterSet.addEventListener('change', () => {
      state.historyFilterSet = el.historyFilterSet.value;
      renderHistoryView();
    });
    el.historyFilterMode.addEventListener('change', () => {
      state.historyFilterMode = el.historyFilterMode.value;
      renderHistoryView();
    });
    el.btnClearHistory.addEventListener('click', async () => {
      if (confirm('Clear all study history and reset stats?')) {
        try {
          await api('/api/history', { method: 'DELETE' });
          state.historySessions = [];
          renderHistoryView();
          showToast('History cleared.');
        } catch (e) {
          showToast('Failed to clear history.');
        }
      }
    });

    // Inline Card / Export
    el.btnAddCardInline.addEventListener('click', () => openEditModal(state.activeSet.id));
    el.btnExportSetInline.addEventListener('click', () => exportSet(state.activeSet.id));

    // Modals
    el.btnCreateSet.addEventListener('click', () => openEditModal(null));
    el.btnEmptyCreate.addEventListener('click', () => openEditModal(null));
    el.btnGoImport.addEventListener('click', () => showView('import'));
    el.btnEmptyImport.addEventListener('click', () => showView('import'));

    el.btnModalAddRow.addEventListener('click', () => addModalCardRow());
    el.btnModalSetClose.addEventListener('click', () => el.modalSet.style.display = 'none');
    el.btnModalSetCancel.addEventListener('click', () => el.modalSet.style.display = 'none');
    el.btnModalSetSave.addEventListener('click', saveModalSet);

    // Prompt copy buttons
    el.btnCopyPromptQuick.addEventListener('click', copyPromptToClipboard);
    el.btnCopyPromptMain.addEventListener('click', copyPromptToClipboard);

    setupImportHandlers();

    // Keyboard Shortcuts
    window.addEventListener('keydown', (e) => {
      if (['INPUT', 'TEXTAREA'].includes(e.target.tagName)) {
        if (e.key === 'Escape') e.target.blur();
        return;
      }

      if (e.key === 'Escape') {
        el.modalSet.style.display = 'none';
        return;
      }

      // Flashcards
      if (state.currentView === 'study' && state.currentStudyMode === 'flashcards') {
        if (e.code === 'Space') {
          e.preventDefault();
          flipFlashcard();
        } else if (e.key === '1') {
          gradeFlashcard(false);
        } else if (e.key === '2') {
          gradeFlashcard(true);
        } else if (e.key === 'ArrowLeft') {
          prevFlashcard();
        } else if (e.key === 'ArrowRight') {
          nextFlashcard();
        } else if (e.key.toLowerCase() === 's') {
          toggleStarFlashcard();
        } else if (e.key.toLowerCase() === 'r') {
          el.btnFcShuffle.click();
        } else if (e.key.toLowerCase() === 'f') {
          el.btnFcReverse.click();
        }
      }

      // Quiz
      if (state.currentView === 'study' && state.currentStudyMode === 'quiz') {
        if (state.quizWaitingNext && (e.key === 'Enter' || e.code === 'Space')) {
          e.preventDefault();
          advanceQuiz();
        } else if (!state.quizWaitingNext && ['1', '2', '3', '4'].includes(e.key)) {
          const idx = parseInt(e.key, 10) - 1;
          const btns = el.quizOptionsContainer.querySelectorAll('.quiz-option-btn');
          if (btns[idx]) btns[idx].click();
        }
      }

      // Learn
      if (state.currentView === 'study' && state.currentStudyMode === 'learn') {
        if (el.learnFeedback.style.display !== 'none' && (e.key === 'Enter' || e.code === 'Space')) {
          e.preventDefault();
          renderNextLearnCard();
        } else if (['1', '2', '3', '4'].includes(e.key)) {
          const idx = parseInt(e.key, 10) - 1;
          const btns = el.learnOptionsContainer.querySelectorAll('.quiz-option-btn');
          if (btns[idx]) btns[idx].click();
        }
      }
    });
  }

  // --- HELPERS ---
  function showToast(msg) {
    const toast = document.createElement('div');
    toast.className = 'toast';
    toast.textContent = msg;
    document.getElementById('toast-container').appendChild(toast);
    setTimeout(() => toast.remove(), 3500);
  }

  function normalizeAnswer(str) {
    if (!str) return '';
    return str
      .toLowerCase()
      .trim()
      .normalize('NFD').replace(/[\u0300-\u036f]/g, '')
      .replace(/["'“”‘’]/g, '')
      .replace(/\s+/g, ' ');
  }

  function escapeHtml(text) {
    if (!text) return '';
    const map = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;' };
    return text.toString().replace(/[&<>"']/g, m => map[m]);
  }

  function hashString(str) {
    let hash = 0;
    for (let i = 0; i < str.length; i++) {
      hash = (hash << 5) - hash + str.charCodeAt(i);
      hash |= 0;
    }
    return hash;
  }

  function extractJsonString(raw) {
    let source = raw.trim().replace(/^\uFEFF/, '');
    const fenceMatch = source.match(/^```(?:json|JSON)?\s*\n([\s\S]*?)\n?```\s*$/);
    if (fenceMatch) source = fenceMatch[1].trim();

    const start = source.search(/[\{\[]/);
    if (start === -1) throw new Error('No JSON object or array found');
    return source.slice(start);
  }

  function normalizeParsedJson(data, fallbackTitle) {
    const sets = [];
    if (Array.isArray(data)) {
      sets.push({
        title: fallbackTitle,
        description: '',
        languageAName: 'Language A',
        languageBName: 'Language B',
        cards: data.map(item => parseCardObject(item)),
      });
    } else if (data && typeof data === 'object') {
      const cardsArray = data.cards || data.vocabularies || data.vocabulary || data.terms || data.words || data.items || [];
      sets.push({
        title: data.title || data.name || data.topic || fallbackTitle,
        description: data.description || data.desc || '',
        languageAName: data.languageAName || data.sideAName || 'Language A',
        languageBName: data.languageBName || data.sideBName || 'Language B',
        cards: cardsArray.map(item => parseCardObject(item)),
      });
    }
    return sets;
  }

  function parseCardObject(item) {
    if (Array.isArray(item)) {
      return { languageA: item[0] || '', languageB: item[1] || '', notes: item[2] || '' };
    }
    return {
      languageA: item.languageA || item.term || item.front || item.word || item.a || '',
      languageB: item.languageB || item.definition || item.back || item.meaning || item.b || '',
      notes: item.notes || item.note || item.comment || item.hint || '',
    };
  }

  // Launch!
  document.addEventListener('DOMContentLoaded', init);
})();
