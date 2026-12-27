/* ToolVerse Web — SPA Router, Explorer, Productivity Hub, Admin Console & Theme Persistence */
(() => {
  const CATS = window.TOOLVERSE_CATEGORIES || [];
  const TOOLS = window.TOOLVERSE_TOOLS || [];
  const { el, renderWorkspace, infoBox } = window.TvWorkspaces;
  const catById = Object.fromEntries(CATS.map((c) => [c.id, c]));
  const toolById = Object.fromEntries(TOOLS.map((t) => [t.id, t]));

  const LS = {
    get: (k, d) => { try { const v = localStorage.getItem(k); return v ? JSON.parse(v) : d; } catch { return d; } },
    set: (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch {} }
  };

  const state = {
    route: 'home',
    activeToolId: null,
    categoryId: null,
    filter: 'ALL',
    sort: 'POPULAR',
    query: '',
    favs: new Set(LS.get('tv_favs', [])),
    disabled: new Set(LS.get('tv_disabled', [])),
    notes: LS.get('tv_notes', [{ id: 1, text: 'Welcome to ToolVerse Web + Android! Notes persist in your browser.' }]),
    tasks: LS.get('tv_tasks', [{ id: 1, text: 'Explore 250 smart tools', done: false }]),
    habits: LS.get('tv_habits', [{ id: 1, text: 'Daily deep work session', streak: 1 }]),
    theme: localStorage.getItem('tv_theme') || 'light'
  };

  const viewRoot = document.getElementById('viewRoot');
  const globalSearch = document.getElementById('globalSearch');
  const toastEl = document.getElementById('toast');
  let toastTimer;

  function toast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove('show'), 2400);
  }

  function applyTheme(t) {
    state.theme = t;
    document.documentElement.setAttribute('data-theme', t);
    localStorage.setItem('tv_theme', t);
    const ico = t === 'dark' ? '☀' : '☾';
    const lbl = t === 'dark' ? 'Light Mode' : 'Dark Mode';
    document.getElementById('themeIconSidebar').textContent = ico;
    document.getElementById('themeLabelSidebar').textContent = lbl;
    document.getElementById('themeToggleTop').textContent = ico;
  }

  function syncBadges() {
    document.getElementById('favCountBadge').textContent = String(state.favs.size);
    document.querySelectorAll('.nav-item[data-route], .bnav-item[data-route]').forEach((b) => {
      b.classList.toggle('active', b.dataset.route === state.route);
    });
  }

  function toggleFav(id, e) {
    e?.stopPropagation();
    if (state.favs.has(id)) { state.favs.delete(id); toast('Removed from Favorites'); }
    else { state.favs.add(id); toast('Added to Favorites'); }
    LS.set('tv_favs', [...state.favs]);
    syncBadges();
    render();
  }

  function go(route, opts = {}) {
    state.route = route;
    if (opts.toolId !== undefined) state.activeToolId = opts.toolId;
    if (opts.categoryId !== undefined) state.categoryId = opts.categoryId;
    if (opts.filter !== undefined) state.filter = opts.filter;
    syncBadges();
    render();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  function iconGlyph(key) {
    const map = {
      picture_as_pdf: 'PDF', compress: '⇣', image: '▣', videocam: '▶', calculate: '∑',
      account_balance: '$', receipt_long: 'US', store: '◈', favorite: '♥', schedule: '◷',
      swap_horiz: '⇄', text_fields: 'Aa', code: '</>', security: '🛡', check_box: '✓',
      auto_awesome: '✦', public: '◎', qr_code_2: '▦', lock: '🔒', vpn_key: '🔑',
      password: '•••', terminal: '>_', analytics: '▤', speed: '⚡', link: '∞'
    };
    return map[key] || '◆';
  }

  function toolCard(t) {
    const cat = catById[t.categoryId];
    const isFav = state.favs.has(t.id);
    return el('div', { class: 'card card-click', onClick: () => go('tool', { toolId: t.id }) }, [
      el('div', { class: 'card-row' }, [
        el('div', { class: 'icon-3d', style: { background: `linear-gradient(135deg, ${cat?.accent || '#6C4DFF'}, #3B82F6)` }, text: iconGlyph(t.iconKey) }),
        el('div', { style: { flex: 1, minWidth: 0 } }, [
          el('h3', { class: 'card-title', text: t.name }),
          el('span', { class: 'badge badge-cat', text: cat?.shortName || 'Tool', style: { marginTop: '4px' } })
        ]),
        el('button', {
          class: `fav-btn ${isFav ? 'is-fav' : ''}`,
          text: isFav ? '♥' : '♡',
          'aria-label': isFav ? 'Remove favorite' : 'Add favorite',
          onClick: (e) => toggleFav(t.id, e)
        })
      ]),
      el('p', { class: 'card-desc', text: t.description }),
      el('div', { class: 'card-meta' }, [
        el('span', { class: `badge ${t.processingType === 'AI_CLOUD' ? 'badge-ai' : 'badge-ready'}`, text: t.processingType === 'AI_CLOUD' ? 'AI Studio' : 'Live' }),
        el('span', { style: { fontSize: '12px', color: 'var(--text-muted)' }, text: 'Open →' })
      ])
    ]);
  }

  function renderHome() {
    const popular = [...TOOLS].filter((t) => t.popular && !state.disabled.has(t.id)).sort((a, b) => b.popularityScore - a.popularityScore).slice(0, 8);
    viewRoot.replaceChildren(
      el('section', { class: 'hero' }, [
        el('div', { class: 'hero-copy' }, [
          el('span', { class: 'hero-kicker', text: '✦ Everything You Need. One Smart Space.' }),
          el('h1', { text: 'ToolVerse Web + Android' }),
          el('p', { text: 'Run 250 smart utilities, US 2025 tax & mortgage calculators, live DNS/WHOIS/FX APIs, client-side image studio, QR codes, and productivity hub right in your browser or Android app.' }),
          el('div', { class: 'hero-cta-row' }, [
            el('button', { class: 'btn hero-btn-white', text: 'Explore All 250 Tools', onClick: () => go('explore', { categoryId: null, filter: 'ALL' }) }),
            el('button', { class: 'btn hero-btn-glass', text: 'Open Productivity Hub', onClick: () => go('productivity') })
          ])
        ]),
        el('div', { class: 'hero-stats' }, [
          el('div', { class: 'stat-glass' }, [el('strong', { text: '250' }), el('span', { text: 'Registered Tools' })]),
          el('div', { class: 'stat-glass' }, [el('strong', { text: '16' }), el('span', { text: 'Categories' })]),
          el('div', { class: 'stat-glass' }, [el('strong', { text: '100%' }), el('span', { text: 'Responsive PWA' })]),
          el('div', { class: 'stat-glass' }, [el('strong', { text: '0 Keys' }), el('span', { text: 'Bundled in Client' })])
        ])
      ]),
      el('div', { class: 'section-head' }, [
        el('div', {}, [el('h2', { text: 'Browse Categories' }), el('p', { text: 'All 16 suites synced with the Android app' })]),
        el('button', { class: 'btn btn-sm', text: 'View All →', onClick: () => go('explore', { categoryId: null }) })
      ]),
      el('div', { class: 'grid-cats' }, CATS.map((c) => el('button', { class: 'card card-click', onClick: () => go('explore', { categoryId: c.id }) }, [
        el('div', { class: 'card-row' }, [
          el('div', { class: 'icon-3d', style: { background: `linear-gradient(135deg, ${c.accent}, #3B82F6)`, width: '40px', height: '40px', fontSize: '15px' }, text: c.code }),
          el('div', {}, [
            el('strong', { style: { display: 'block', fontSize: '14px' }, text: c.shortName }),
            el('small', { style: { color: 'var(--text-2)' }, text: `${TOOLS.filter((t) => t.categoryId === c.id).length} tools` })
          ])
        ])
      ]))),
      el('div', { class: 'section-head' }, [
        el('div', {}, [el('h2', { text: 'Most Popular Tools' }), el('p', { text: 'Instant browser-native execution' })])
      ]),
      el('div', { class: 'grid-tools' }, popular.map(toolCard))
    );
  }

  function renderExplore(favOnly = false) {
    const q = state.query.trim().toLowerCase();
    const list = TOOLS.filter((t) => {
      if (state.disabled.has(t.id)) return false;
      if (favOnly && !state.favs.has(t.id)) return false;
      if (!favOnly && state.categoryId && t.categoryId !== state.categoryId) return false;
      if (state.filter === 'AI' && t.processingType !== 'AI_CLOUD') return false;
      if (state.filter === 'POPULAR' && !t.popular) return false;
      if (!q) return true;
      return t.name.toLowerCase().includes(q) || t.description.toLowerCase().includes(q) || (catById[t.categoryId]?.name || '').toLowerCase().includes(q);
    }).sort((a, b) => state.sort === 'NAME' ? a.name.localeCompare(b.name) : b.popularityScore - a.popularityScore);

    viewRoot.replaceChildren(
      el('div', { class: 'section-head' }, [
        el('div', {}, [
          el('h2', { text: favOnly ? `Saved Favorites (${list.length})` : state.categoryId ? catById[state.categoryId]?.name : `All Tools (${list.length})` }),
          el('p', { text: q ? `Filtered by "${state.query}"` : 'Select any tool to launch its live workspace' })
        ]),
        el('select', { class: 'input', style: { width: 'auto' }, onChange: (e) => { state.sort = e.target.value; render(); } }, [
          el('option', { value: 'POPULAR', text: 'Sort: Popular', selected: state.sort === 'POPULAR' }),
          el('option', { value: 'NAME', text: 'Sort: A–Z', selected: state.sort === 'NAME' })
        ])
      ]),
      !favOnly ? el('div', { class: 'chip-row' }, [
        el('button', { class: `chip ${!state.categoryId ? 'active' : ''}`, text: 'All', onClick: () => { state.categoryId = null; render(); } }),
        ...CATS.map((c) => el('button', { class: `chip ${state.categoryId === c.id ? 'active' : ''}`, text: c.shortName, onClick: () => { state.categoryId = c.id; render(); } }))
      ]) : null,
      list.length ? el('div', { class: 'grid-tools' }, list.map(toolCard)) : infoBox(favOnly ? 'Tap the ♥ icon on any tool to save it here.' : 'No matching tools found. Try clearing your search.')
    );
  }

  function renderToolView() {
    const tool = toolById[state.activeToolId] || TOOLS[0];
    const cat = catById[tool.categoryId];
    const isFav = state.favs.has(tool.id);
    const body = el('div', { class: 'ws-card' });
    renderWorkspace(body, tool, toast);
    const related = TOOLS.filter((t) => t.categoryId === tool.categoryId && t.id !== tool.id).slice(0, 4);

    viewRoot.replaceChildren(
      el('div', { class: 'chip-row' }, [
        el('button', { class: 'btn btn-sm', text: '← Back', onClick: () => go('explore') }),
        el('span', { style: { fontSize: '13px', color: 'var(--text-2)' }, text: `${cat?.shortName || 'Tools'} / ${tool.name}` })
      ]),
      el('div', { class: 'card', style: { display: 'flex', alignItems: 'center', gap: '16px', flexWrap: 'wrap' } }, [
        el('div', { class: 'icon-3d', style: { width: '56px', height: '56px', background: `linear-gradient(135deg, ${cat?.accent || '#6C4DFF'}, #3B82F6)` }, text: iconGlyph(tool.iconKey) }),
        el('div', { style: { flex: 1, minWidth: '200px' } }, [
          el('h1', { style: { margin: 0, fontSize: '22px' }, text: tool.name }),
          el('p', { class: 'card-desc', style: { marginTop: '4px' }, text: tool.description })
        ]),
        el('button', { class: `fav-btn ${isFav ? 'is-fav' : ''}`, text: isFav ? '♥' : '♡', onClick: (e) => toggleFav(tool.id, e) })
      ]),
      body,
      el('div', { class: 'section-head' }, [el('h2', { text: 'Related Tools' })]),
      el('div', { class: 'grid-tools' }, related.map(toolCard))
    );
  }

  function renderProductivity() {
    const save = () => { LS.set('tv_notes', state.notes); LS.set('tv_tasks', state.tasks); LS.set('tv_habits', state.habits); };
    const noteIn = el('input', { class: 'input', type: 'text', placeholder: 'Add a quick note...' });
    const taskIn = el('input', { class: 'input', type: 'text', placeholder: 'Add a to-do task...' });
    const habitIn = el('input', { class: 'input', type: 'text', placeholder: 'Add a daily habit...' });

    let secs = 25 * 60, timerId = null;
    const timerTxt = el('strong', { class: 'mono', text: '25:00' });
    const startBtn = el('button', { class: 'btn btn-primary btn-sm', text: 'Start 25m Focus', onClick: () => {
      if (timerId) { clearInterval(timerId); timerId = null; startBtn.textContent = 'Resume'; return; }
      startBtn.textContent = 'Pause';
      timerId = setInterval(() => {
        secs--;
        if (secs <= 0) { clearInterval(timerId); timerId = null; secs = 25 * 60; startBtn.textContent = 'Start 25m Focus'; toast('Focus session complete! Take a 5m break.'); }
        timerTxt.textContent = `${String(Math.floor(secs / 60)).padStart(2, '0')}:${String(secs % 60).padStart(2, '0')}`;
      }, 1000);
    } });

    viewRoot.replaceChildren(
      el('div', { class: 'section-head' }, [el('div', {}, [el('h2', { text: 'Productivity Hub' }), el('p', { text: 'Saved locally in your browser via localStorage' })])]),
      el('div', { class: 'ws-card' }, [
        el('div', { class: 'result-hero', style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' } }, [
          el('div', {}, [el('small', { text: 'Pomodoro Focus Timer' }), timerTxt]),
          el('div', { class: 'chip-row' }, [startBtn, el('button', { class: 'btn btn-sm hero-btn-glass', text: 'Reset', onClick: () => { clearInterval(timerId); timerId = null; secs = 25 * 60; timerTxt.textContent = '25:00'; startBtn.textContent = 'Start 25m Focus'; } })])
        ])
      ]),
      el('div', { class: 'ws-card' }, [
        el('h3', { style: { margin: 0 }, text: 'Tasks / To-Do' }),
        el('div', { style: { display: 'flex', gap: '8px' } }, [taskIn, el('button', { class: 'btn btn-primary', text: 'Add', onClick: () => { if (!taskIn.value.trim()) return; state.tasks.unshift({ id: Date.now(), text: taskIn.value.trim(), done: false }); save(); render(); } })]),
        ...state.tasks.map((t) => el('div', { class: 'list-item' }, [
          el('label', { style: { display: 'flex', gap: '10px', alignItems: 'center', cursor: 'pointer', flex: 1 } }, [
            el('input', { type: 'checkbox', checked: t.done, onChange: () => { t.done = !t.done; save(); render(); } }),
            el('span', { text: t.text, style: { textDecoration: t.done ? 'line-through' : 'none', opacity: t.done ? 0.6 : 1 } })
          ]),
          el('button', { class: 'btn btn-sm btn-danger', text: 'Delete', onClick: () => { state.tasks = state.tasks.filter((x) => x.id !== t.id); save(); render(); } })
        ]))
      ]),
      el('div', { class: 'ws-card' }, [
        el('h3', { style: { margin: 0 }, text: 'Quick Notes' }),
        el('div', { style: { display: 'flex', gap: '8px' } }, [noteIn, el('button', { class: 'btn btn-primary', text: 'Save', onClick: () => { if (!noteIn.value.trim()) return; state.notes.unshift({ id: Date.now(), text: noteIn.value.trim() }); save(); render(); } })]),
        ...state.notes.map((n) => el('div', { class: 'list-item' }, [
          el('span', { text: n.text }),
          el('button', { class: 'btn btn-sm btn-danger', text: 'Delete', onClick: () => { state.notes = state.notes.filter((x) => x.id !== n.id); save(); render(); } })
        ]))
      ]),
      el('div', { class: 'ws-card' }, [
        el('h3', { style: { margin: 0 }, text: 'Habit Streaks' }),
        el('div', { style: { display: 'flex', gap: '8px' } }, [habitIn, el('button', { class: 'btn btn-primary', text: 'Add', onClick: () => { if (!habitIn.value.trim()) return; state.habits.push({ id: Date.now(), text: habitIn.value.trim(), streak: 0 }); save(); render(); } })]),
        ...state.habits.map((h) => el('div', { class: 'list-item' }, [
          el('span', { text: `${h.text}  •  🔥 ${h.streak} day(s)` }),
          el('button', { class: 'btn btn-sm btn-primary', text: '+1 Check-in', onClick: () => { h.streak++; save(); render(); toast('Streak updated!'); } })
        ]))
      ])
    );
  }

  function renderAdmin() {
    const filterIn = el('input', { class: 'input', type: 'search', placeholder: 'Filter all 250 tools...' });
    const listBox = el('div', { class: 'ws-card' });
    const drawList = () => {
      const q = filterIn.value.trim().toLowerCase();
      const items = TOOLS.filter((t) => !q || t.name.toLowerCase().includes(q) || String(t.num).includes(q) || (catById[t.categoryId]?.shortName || '').toLowerCase().includes(q));
      listBox.replaceChildren(...items.map((t) => el('div', { class: 'list-item' }, [
        el('div', {}, [el('strong', { text: `#${t.num} ${t.name}` }), el('div', { style: { fontSize: '12px', color: 'var(--text-2)' }, text: catById[t.categoryId]?.shortName })]),
        el('button', {
          class: `btn btn-sm ${state.disabled.has(t.id) ? '' : 'btn-primary'}`,
          text: state.disabled.has(t.id) ? 'Hidden' : 'Visible',
          onClick: () => {
            if (state.disabled.has(t.id)) state.disabled.delete(t.id); else state.disabled.add(t.id);
            LS.set('tv_disabled', [...state.disabled]); drawList();
          }
        })
      ])));
    };
    filterIn.addEventListener('input', drawList);
    drawList();
    viewRoot.replaceChildren(
      el('div', { class: 'section-head' }, [
        el('div', {}, [el('h2', { text: 'Registry Console (250 Tools)' }), el('p', { text: 'Toggle tool visibility — persists across refreshes in localStorage' })]),
        el('button', { class: 'btn btn-sm', text: 'Enable All', onClick: () => { state.disabled.clear(); LS.set('tv_disabled', []); drawList(); toast('All 250 tools enabled'); } })
      ]),
      el('div', { style: { marginBottom: '12px' } }, [filterIn]),
      listBox
    );
  }

  function render() {
    if (state.route === 'home') renderHome();
    else if (state.route === 'explore') renderExplore(false);
    else if (state.route === 'favorites') renderExplore(true);
    else if (state.route === 'ai') { state.filter = 'AI'; state.categoryId = null; renderExplore(false); }
    else if (state.route === 'tool') renderToolView();
    else if (state.route === 'productivity') renderProductivity();
    else if (state.route === 'admin') renderAdmin();
  }

  /* Event Bindings */
  document.getElementById('brandHomeBtn').addEventListener('click', () => go('home'));
  document.getElementById('openExploreTop').addEventListener('click', () => go('explore', { categoryId: null, filter: 'ALL' }));
  document.getElementById('sidebarToggle').addEventListener('click', () => document.getElementById('sidebar').classList.toggle('collapsed'));
  document.getElementById('themeToggleSidebar').addEventListener('click', () => applyTheme(state.theme === 'dark' ? 'light' : 'dark'));
  document.getElementById('themeToggleTop').addEventListener('click', () => applyTheme(state.theme === 'dark' ? 'light' : 'dark'));
  document.querySelectorAll('[data-route]').forEach((b) => b.addEventListener('click', () => go(b.dataset.route, { filter: b.dataset.route === 'ai' ? 'AI' : 'ALL' })));
  globalSearch.addEventListener('input', (e) => {
    state.query = e.target.value;
    if (state.route !== 'explore') state.route = 'explore';
    syncBadges(); render();
  });
  window.addEventListener('keydown', (e) => {
    if (e.key === '/' && document.activeElement !== globalSearch && document.activeElement?.tagName !== 'TEXTAREA' && document.activeElement?.tagName !== 'INPUT') {
      e.preventDefault(); globalSearch.focus();
    }
  });

  /* PWA Service Worker & Install Prompt */
  let deferredPrompt = null;
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault(); deferredPrompt = e;
    document.getElementById('installPwaBtn').classList.remove('hidden');
  });
  document.getElementById('installPwaBtn').addEventListener('click', async () => {
    if (!deferredPrompt) return;
    deferredPrompt.prompt(); await deferredPrompt.userChoice;
    deferredPrompt = null; document.getElementById('installPwaBtn').classList.add('hidden');
  });
  if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => navigator.serviceWorker.register('sw.js').catch(() => {}));
  }

  applyTheme(state.theme);
  syncBadges();
  render();
})();
