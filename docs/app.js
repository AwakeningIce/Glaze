(function () {
  const TOTAL_SECONDS = 25 * 60;
  let remainingSeconds = 24 * 60 + 48;
  let isRunning = true;
  let timerStarted = false;

  const phone = document.getElementById('app-phone');
  const focusOverlay = document.getElementById('focus-overlay');
  const breatheOverlay = document.getElementById('breathe-overlay');
  const miniFloatingBar = document.getElementById('mini-floating-bar');
  const focusTodoTitle = document.getElementById('focus-todo-title');
  const miniBarTitle = document.getElementById('mini-bar-title');
  const miniBarTime = document.getElementById('mini-bar-time');
  const focusPhaseTag = document.getElementById('focus-phase-tag');

  const btnPause = document.getElementById('btn-focus-pause');
  const btnFinish = document.getElementById('btn-focus-finish');
  const btnAbandon = document.getElementById('btn-focus-abandon');
  const btnMinimize = document.getElementById('btn-minimize-timer');
  const btnCycleClock = document.getElementById('btn-cycle-clock');
  const btnToggleImmerse = document.getElementById('btn-toggle-immerse');
  const btnExitImmerse = document.getElementById('btn-exit-immerse');
  const btnOpenBreathe = document.getElementById('btn-open-breathe');
  const btnCloseBreathe = document.getElementById('btn-close-breathe');
  const btnCloseBreathe2 = document.getElementById('btn-close-breathe-2');
  const btnToggleDark = document.getElementById('btn-toggle-dark');
  const todayClockonStrip = document.getElementById('today-clockon-strip');

  const haloArc = document.getElementById('halo-arc');
  const dialMinHand = document.getElementById('real-dial-min');
  const dialSecHand = document.getElementById('real-dial-sec');
  const orbitStar = document.getElementById('orbit-star');
  const HALO_CIRC = 2 * Math.PI * 94;

  const CLOCK_META = [
    { key: 'modern', label: '柔光光环' },
    { key: 'flip', label: '液态翻页' },
    { key: 'dial', label: '琉璃表盘' },
    { key: 'digital', label: '烟熏辉光' },
    { key: 'orbit', label: '星轨日晷' },
    { key: 'typo', label: '海报大字' },
    { key: 'capsule', label: '液态胶囊' },
    { key: 'stacked', label: '双行堆叠' },
    { key: 'dot', label: '点阵像素' },
    { key: 'tiles', label: '分体晶块' }
  ];
  const MATERIAL_LABELS = { Soft: '柔光', Liquid: '液态', Frosted: '磨砂', None: '纯色' };
  let activeClockIndex = 0;

  function pad2(n) {
    return String(n).padStart(2, '0');
  }

  function renderTimeUI() {
    const mm = pad2(Math.floor(remainingSeconds / 60));
    const ss = pad2(remainingSeconds % 60);
    const str = mm + ':' + ss;
    const progress = Math.max(0, Math.min(1, 1 - remainingSeconds / TOTAL_SECONDS));
    const pct = Math.round((remainingSeconds / TOTAL_SECONDS) * 100);

    document.querySelectorAll('[data-time-text]').forEach(function (el) { el.textContent = str; });
    document.querySelectorAll('[data-mm]').forEach(function (el) { el.textContent = mm; });
    document.querySelectorAll('[data-ss]').forEach(function (el) { el.textContent = ss; });
    document.querySelectorAll('[data-pct-text]').forEach(function (el) { el.textContent = pct + '%'; });
    document.querySelectorAll('[data-pct-prefix]').forEach(function (el) { el.textContent = '剩余 ' + pct + '%'; });
    document.querySelectorAll('[data-bar]').forEach(function (el) { el.style.width = pct + '%'; });
    document.querySelectorAll('[data-liquid-fill]').forEach(function (el) { el.style.width = pct + '%'; });

    const digits = [mm[0], mm[1], ss[0], ss[1]];
    document.querySelectorAll('[data-d]').forEach(function (el) {
      const idx = Number(el.getAttribute('data-d'));
      if (digits[idx] !== undefined) el.textContent = digits[idx];
    });

    if (miniBarTime) miniBarTime.textContent = str;
    if (haloArc) {
      haloArc.style.strokeDasharray = String(HALO_CIRC);
      haloArc.style.strokeDashoffset = String(HALO_CIRC * (1 - pct / 100));
    }

    const elapsed = TOTAL_SECONDS - remainingSeconds;
    const secDeg = ((elapsed % 60) / 60) * 360;
    const minDeg = ((elapsed / 60) / 60) * 360;
    if (dialSecHand) dialSecHand.setAttribute('transform', 'rotate(' + secDeg + ' 110 110)');
    if (dialMinHand) dialMinHand.setAttribute('transform', 'rotate(' + minDeg + ' 110 110)');
    if (orbitStar) orbitStar.setAttribute('transform', 'rotate(' + (progress * 360) + ' 110 110)');

    const dotStrip = document.getElementById('dot-progress-strip');
    if (dotStrip) {
      if (!dotStrip.children.length) {
        for (let i = 0; i < 16; i++) {
          dotStrip.appendChild(document.createElement('span'));
        }
      }
      const activeDots = Math.round((pct / 100) * 16);
      Array.from(dotStrip.children).forEach(function (dot, i) {
        dot.classList.toggle('on', i < activeDots);
      });
    }
  }

  setInterval(function () {
    if (!isRunning) return;
    remainingSeconds = remainingSeconds > 0 ? remainingSeconds - 1 : TOTAL_SECONDS;
    renderTimeUI();
  }, 1000);

  // 切换主 4 Tab（待办 / 时间轴 / 统计 / 我的）
  function switchMainTab(tabIdx) {
    if (focusOverlay) focusOverlay.classList.add('is-hidden');
    if (breatheOverlay) breatheOverlay.classList.add('is-hidden');

    document.querySelectorAll('.app-tab-page').forEach(function (page) {
      page.classList.toggle('is-active', page.getAttribute('data-tab') === String(tabIdx));
    });
    document.querySelectorAll('.bbar-item').forEach(function (btn) {
      btn.classList.toggle('is-active', btn.getAttribute('data-bbar') === String(tabIdx));
    });
    updateViewChips('tab-' + tabIdx);
  }

  function updateViewChips(viewKey) {
    document.querySelectorAll('[data-view]').forEach(function (btn) {
      btn.classList.toggle('is-active', btn.getAttribute('data-view') === viewKey);
    });
  }

  function openFocusTimer(taskTitle) {
    if (taskTitle) {
      if (focusTodoTitle) focusTodoTitle.textContent = taskTitle;
      if (miniBarTitle) miniBarTitle.textContent = taskTitle;
    }
    timerStarted = true;
    isRunning = true;
    if (btnPause) btnPause.textContent = '暂停';
    if (focusPhaseTag) focusPhaseTag.textContent = '专注中';
    if (miniFloatingBar) miniFloatingBar.classList.add('is-hidden');
    if (breatheOverlay) breatheOverlay.classList.add('is-hidden');
    if (focusOverlay) {
      focusOverlay.setAttribute('data-immersed', 'off');
      focusOverlay.classList.remove('is-hidden');
    }
    updateViewChips('timer');
  }

  function minimizeFocusTimer() {
    if (focusOverlay) focusOverlay.classList.add('is-hidden');
    if (timerStarted && miniFloatingBar) {
      miniFloatingBar.classList.remove('is-hidden');
    }
    const activeTab = document.querySelector('.app-tab-page.is-active');
    const idx = activeTab ? activeTab.getAttribute('data-tab') : '0';
    updateViewChips('tab-' + idx);
  }

  function stopFocusTimer() {
    timerStarted = false;
    remainingSeconds = TOTAL_SECONDS;
    renderTimeUI();
    if (focusOverlay) focusOverlay.classList.add('is-hidden');
    if (miniFloatingBar) miniFloatingBar.classList.add('is-hidden');
    const activeTab = document.querySelector('.app-tab-page.is-active');
    const idx = activeTab ? activeTab.getAttribute('data-tab') : '0';
    updateViewChips('tab-' + idx);
  }

  // BottomBar 点击切换
  document.querySelectorAll('.bbar-item').forEach(function (btn) {
    btn.addEventListener('click', function () {
      switchMainTab(btn.getAttribute('data-bbar'));
    });
  });

  // 快捷视图切换按钮
  document.querySelectorAll('[data-view]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      const view = btn.getAttribute('data-view');
      if (view === 'timer') {
        openFocusTimer();
      } else if (view === 'breathe') {
        if (focusOverlay) focusOverlay.classList.add('is-hidden');
        if (breatheOverlay) breatheOverlay.classList.remove('is-hidden');
        updateViewChips('breathe');
      } else if (view && view.indexOf('tab-') === 0) {
        switchMainTab(view.replace('tab-', ''));
      }
    });
  });

  // 待办卡片上的播放按钮 -> 进入全屏专注计时
  document.querySelectorAll('[data-launch-timer]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      openFocusTimer(btn.getAttribute('data-launch-timer'));
    });
  });

  if (miniFloatingBar) {
    miniFloatingBar.addEventListener('click', function () { openFocusTimer(); });
  }
  if (btnMinimize) {
    btnMinimize.addEventListener('click', minimizeFocusTimer);
  }
  if (btnPause) {
    btnPause.addEventListener('click', function () {
      isRunning = !isRunning;
      btnPause.textContent = isRunning ? '暂停' : '继续专注';
      if (focusPhaseTag) focusPhaseTag.textContent = isRunning ? '专注中' : '已暂停';
    });
  }
  if (btnFinish) btnFinish.addEventListener('click', stopFocusTimer);
  if (btnAbandon) btnAbandon.addEventListener('click', stopFocusTimer);

  // 小憩呼吸与全黑沉浸
  if (btnOpenBreathe) {
    btnOpenBreathe.addEventListener('click', function () {
      if (breatheOverlay) breatheOverlay.classList.remove('is-hidden');
      updateViewChips('breathe');
    });
  }
  [btnCloseBreathe, btnCloseBreathe2].forEach(function (b) {
    if (b) {
      b.addEventListener('click', function () {
        if (breatheOverlay) breatheOverlay.classList.add('is-hidden');
        updateViewChips('tab-0');
      });
    }
  });
  if (btnToggleImmerse && focusOverlay) {
    btnToggleImmerse.addEventListener('click', function () {
      focusOverlay.setAttribute('data-immersed', 'on');
    });
  }
  if (btnExitImmerse && focusOverlay) {
    btnExitImmerse.addEventListener('click', function () {
      focusOverlay.setAttribute('data-immersed', 'off');
    });
  }

  // 待办 SegmentedControl（今天 | 待办 | 待办集 | 倒数日）
  document.querySelectorAll('[data-seg]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      const idx = btn.getAttribute('data-seg');
      document.querySelectorAll('[data-seg]').forEach(function (b) { b.classList.remove('is-active'); });
      btn.classList.add('is-active');
      document.querySelectorAll('.todo-subpage').forEach(function (sub) {
        sub.classList.toggle('is-active', sub.getAttribute('data-sub') === idx);
      });
      if (btnToggleSearch) {
        btnToggleSearch.classList.toggle('is-hidden', idx !== '1');
      }
    });
  });

  if (todayClockonStrip) {
    todayClockonStrip.addEventListener('click', function () { switchMainTab(1); });
  }

  // 时间轴 SegmentedControl（时间轴 | 周纵览）
  document.querySelectorAll('[data-tseg]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      const idx = btn.getAttribute('data-tseg');
      document.querySelectorAll('[data-tseg]').forEach(function (b) { b.classList.remove('is-active'); });
      btn.classList.add('is-active');
      document.querySelectorAll('.tl-subpage').forEach(function (sub) {
        sub.classList.toggle('is-active', sub.getAttribute('data-tsub') === idx);
      });
    });
  });

  // 待办筛选 + 搜索展开
  const todoFilterBtns = document.querySelectorAll('[data-filter]');
  const todoSearchBox = document.getElementById('todo-search-inline');
  const todoSearchInput = document.getElementById('todo-search-input');
  const btnToggleSearch = document.getElementById('btn-toggle-search');
  let activeFilter = 'all';

  function applyTodoFilters() {
    const q = todoSearchInput ? todoSearchInput.value.trim().toLowerCase() : '';
    document.querySelectorAll('.todo-card').forEach(function (card) {
      const t = card.getAttribute('data-type');
      const title = (card.getAttribute('data-title') || '').toLowerCase();
      const matchType = activeFilter === 'all' || t === activeFilter;
      const matchQuery = !q || title.indexOf(q) !== -1;
      card.classList.toggle('is-hidden', !(matchType && matchQuery));
    });
  }

  todoFilterBtns.forEach(function (btn) {
    btn.addEventListener('click', function () {
      activeFilter = btn.getAttribute('data-filter');
      todoFilterBtns.forEach(function (b) { b.classList.remove('is-active'); });
      btn.classList.add('is-active');
      applyTodoFilters();
    });
  });

  if (btnToggleSearch && todoSearchBox) {
    btnToggleSearch.addEventListener('click', function () {
      todoSearchBox.classList.toggle('is-hidden');
      if (!todoSearchBox.classList.contains('is-hidden') && todoSearchInput) {
        todoSearchInput.focus();
      } else if (todoSearchInput) {
        todoSearchInput.value = '';
        applyTodoFilters();
      }
    });
  }
  if (todoSearchInput) {
    todoSearchInput.addEventListener('input', applyTodoFilters);
  }

  // 习惯 Checkbox 切换
  document.querySelectorAll('.nexio-checkbox').forEach(function (cb) {
    cb.addEventListener('click', function () {
      const checked = cb.classList.toggle('is-checked');
      cb.setAttribute('aria-pressed', String(checked));
      const card = cb.closest('.todo-card');
      const titleEl = card ? card.querySelector('.todo-title-row strong') : null;
      if (titleEl) titleEl.classList.toggle('is-done-text', checked);
    });
  });

  // 10 套时钟风格切换（控制台 & 计时页右上角按钮联动）
  function setClockStyle(key) {
    const idx = CLOCK_META.findIndex(function (c) { return c.key === key; });
    if (idx >= 0) activeClockIndex = idx;

    document.querySelectorAll('[data-clock]').forEach(function (b) {
      b.classList.toggle('is-active', b.getAttribute('data-clock') === key);
    });
    document.querySelectorAll('.cface').forEach(function (face) {
      face.classList.toggle('is-active', face.classList.contains('cface-' + key));
    });
    const meClockLabel = document.getElementById('me-clock-label');
    if (meClockLabel && idx >= 0) {
      meClockLabel.textContent = CLOCK_META[idx].label + ' ›';
    }
  }

  document.querySelectorAll('[data-clock]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      setClockStyle(btn.getAttribute('data-clock'));
      openFocusTimer();
    });
  });

  if (btnCycleClock) {
    btnCycleClock.addEventListener('click', function () {
      activeClockIndex = (activeClockIndex + 1) % CLOCK_META.length;
      setClockStyle(CLOCK_META[activeClockIndex].key);
    });
  }

  // 4 档材质、深浅色、静态极光、7 套主题色联动
  document.querySelectorAll('[data-material]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      const level = btn.getAttribute('data-material');
      document.querySelectorAll('[data-material]').forEach(function (b) { b.classList.remove('is-active'); });
      btn.classList.add('is-active');
      if (phone) phone.setAttribute('data-material', level);
      const meMat = document.getElementById('me-material-label');
      if (meMat) meMat.textContent = (MATERIAL_LABELS[level] || level) + ' ›';
    });
  });

  if (btnToggleDark && phone) {
    btnToggleDark.addEventListener('click', function () {
      const isDark = phone.getAttribute('data-theme') === 'dark';
      phone.setAttribute('data-theme', isDark ? 'light' : 'dark');
      btnToggleDark.classList.toggle('is-active', !isDark);
    });
  }

  document.querySelectorAll('[data-accent]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      const primary = btn.getAttribute('data-accent');
      const soft = btn.getAttribute('data-accent-soft') || '#EAF2FF';
      document.querySelectorAll('[data-accent]').forEach(function (b) { b.classList.remove('is-active'); });
      btn.classList.add('is-active');
      document.documentElement.style.setProperty('--glaze-primary', primary);
      document.documentElement.style.setProperty('--glaze-primary-soft', soft);
    });
  });

  // 白噪音切换 & 作息快捷提示
  document.querySelectorAll('.sound-chip').forEach(function (chip) {
    chip.addEventListener('click', function () {
      document.querySelectorAll('.sound-chip').forEach(function (c) { c.classList.remove('is-active'); });
      chip.classList.add('is-active');
    });
  });

  const btnClockOn = document.getElementById('btn-open-clockon');
  if (btnClockOn) {
    btnClockOn.addEventListener('click', function () { switchMainTab(1); });
  }

  // 生成时间轴「周纵览」7×24 热力块
  const phoneWeekGrid = document.getElementById('phone-week-grid');
  if (phoneWeekGrid) {
    const days = ['一', '二', '三', '四', '五', '六', '日'];
    const pattern = [
      [0, 1, 1, 0, 2, 2, 0, 3],
      [0, 1, 0, 2, 2, 0, 1, 4],
      [1, 1, 0, 0, 3, 3, 0, 1],
      [0, 2, 2, 1, 0, 4, 4, 0],
      [0, 1, 1, 1, 0, 2, 0, 3],
      [0, 0, 2, 2, 0, 1, 1, 0],
      [0, 4, 4, 0, 1, 0, 3, 0]
    ];
    const palette = ['', '#3482FF', '#10B981', '#F59E0B', '#8B5CF6'];
    days.forEach(function (day, dIdx) {
      const col = document.createElement('div');
      col.className = 'week-col';
      const lbl = document.createElement('span');
      lbl.className = 'week-col-label';
      lbl.textContent = day;
      col.appendChild(lbl);
      pattern[dIdx].forEach(function (cell) {
        const blk = document.createElement('span');
        blk.className = 'week-block';
        if (cell > 0) blk.style.backgroundColor = palette[cell];
        col.appendChild(blk);
      });
      phoneWeekGrid.appendChild(col);
    });
  }

  // 自动同步 GitHub / Gitee Releases 最新版本号与 APK 下载链接（同源 version.json + 双渠道实时兜底）
  function extractVcFromRelease(rel) {
    if (!rel) return null;
    const sources = [];
    if (Array.isArray(rel.assets)) {
      rel.assets.forEach(function (a) {
        if (a && a.name) sources.push(String(a.name));
      });
    }
    if (rel.name) sources.push(String(rel.name));
    if (rel.body) sources.push(String(rel.body));
    for (let i = 0; i < sources.length; i++) {
      const m = sources[i].match(/(?:vc|code|versionCode)\s*[-_:=：]?\s*(\d{1,6})/i) ||
        sources[i].match(/(?:re|beta)-[\d.]+\s*[(\（]\s*(\d{1,6})\s*[)\）]/i);
      if (m && m[1]) return Number(m[1]);
    }
    return null;
  }

  function parseTagScore(tag) {
    const clean = String(tag || '').trim().toLowerCase();
    const isRe = clean.indexOf('re-') === 0 ? 1 : 0;
    const nums = (clean.match(/\d+/g) || []).map(Number);
    return [isRe].concat(nums);
  }

  function compareTags(a, b) {
    const sa = parseTagScore(a);
    const sb = parseTagScore(b);
    const len = Math.max(sa.length, sb.length);
    for (let i = 0; i < len; i++) {
      const va = sa[i] || 0;
      const vb = sb[i] || 0;
      if (va !== vb) return va - vb;
    }
    return 0;
  }

  function pickStableRelease(list) {
    if (!Array.isArray(list) || !list.length) return null;
    const nonDraft = list.filter(function (r) { return r && !r.draft; });
    const stable = nonDraft.filter(function (r) {
      const tag = String(r.tag_name || '').toLowerCase();
      return !r.prerelease && tag.indexOf('beta') === -1;
    });
    return stable[0] || nonDraft[0] || null;
  }

  function extractApkUrl(rel) {
    if (!rel || !Array.isArray(rel.assets)) return '';
    const apk = rel.assets.find(function (a) {
      return a && typeof a.name === 'string' && a.name.toLowerCase().endsWith('.apk') && a.browser_download_url;
    });
    return (apk && apk.browser_download_url) || '';
  }

  function applyReleaseInfo(info) {
    if (!info || !info.tag) return;
    document.querySelectorAll('[data-glaze-version]').forEach(function (el) {
      el.textContent = info.tag;
    });
    const factEl = document.querySelector('[data-glaze-version-fact]');
    if (factEl) {
      factEl.textContent = info.versionCode ? info.tag + ' (v' + info.versionCode + ')' : info.tag;
    }
    document.querySelectorAll('[data-glaze-download]').forEach(function (link) {
      const channel = link.getAttribute('data-glaze-download');
      if (channel === 'gitee' && info.giteeDownloadUrl) {
        link.setAttribute('href', info.giteeDownloadUrl);
      } else if (channel !== 'gitee' && info.downloadUrl) {
        link.setAttribute('href', info.downloadUrl);
      }
    });
  }

  function syncLatestRelease() {
    if (typeof fetch !== 'function') return;

    const state = {
      tag: '',
      versionCode: null,
      downloadUrl: '',
      giteeDownloadUrl: ''
    };

    function mergeCandidate(cand) {
      if (!cand || !cand.tag) return;
      const cmp = state.tag ? compareTags(cand.tag, state.tag) : 1;
      if (cmp > 0) {
        state.tag = cand.tag;
        state.versionCode = cand.versionCode || null;
        state.downloadUrl = cand.downloadUrl || ('https://github.com/AwakeningIce/Glaze/releases/tag/' + cand.tag);
        state.giteeDownloadUrl = cand.giteeDownloadUrl || ('https://gitee.com/AwakeningIce/Glaze/releases/tag/' + cand.tag);
        applyReleaseInfo(state);
      } else if (cmp === 0) {
        if (!state.versionCode && cand.versionCode) state.versionCode = cand.versionCode;
        if (cand.downloadUrl && state.downloadUrl.indexOf('/releases/download/') === -1) {
          state.downloadUrl = cand.downloadUrl;
        }
        if (cand.giteeDownloadUrl && state.giteeDownloadUrl.indexOf('/releases/download/') === -1) {
          state.giteeDownloadUrl = cand.giteeDownloadUrl;
        }
        applyReleaseInfo(state);
      }
    }

    fetch('version.json?t=' + Date.now(), { cache: 'no-store' })
      .then(function (res) {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.json();
      })
      .then(function (localInfo) {
        if (localInfo && localInfo.tag) {
          mergeCandidate({
            tag: String(localInfo.tag).trim(),
            versionCode: localInfo.versionCode || null,
            downloadUrl: localInfo.downloadUrl || '',
            giteeDownloadUrl: localInfo.giteeDownloadUrl || ''
          });
        }
      })
      .catch(function () {})
      .finally(function () {
        const CACHE_KEY = 'glaze_latest_release_v4';
        const CACHE_TTL = 60 * 1000;
        try {
          const cached = sessionStorage.getItem(CACHE_KEY);
          if (cached) {
            const parsed = JSON.parse(cached);
            if (parsed && Date.now() - parsed.ts < CACHE_TTL && parsed.data) {
              mergeCandidate(parsed.data);
              return;
            }
          }
        } catch (_) {}

        const ghReq = fetch('https://api.github.com/repos/AwakeningIce/Glaze/releases?per_page=5', {
          headers: { Accept: 'application/vnd.github+json' }
        })
          .then(function (res) {
            if (!res.ok) throw new Error('GH ' + res.status);
            return res.json();
          })
          .then(function (list) {
            const rel = pickStableRelease(list);
            if (!rel || !rel.tag_name) return null;
            return {
              tag: String(rel.tag_name).trim(),
              versionCode: extractVcFromRelease(rel),
              downloadUrl: extractApkUrl(rel) || rel.html_url || ''
            };
          })
          .catch(function () { return null; });

        const giteeReq = fetch('https://gitee.com/api/v5/repos/AwakeningIce/Glaze/releases?per_page=5&direction=desc')
          .then(function (res) {
            if (!res.ok) throw new Error('Gitee ' + res.status);
            return res.json();
          })
          .then(function (list) {
            const rel = pickStableRelease(list);
            if (!rel || !rel.tag_name) return null;
            const tag = String(rel.tag_name).trim();
            return {
              tag: tag,
              versionCode: extractVcFromRelease(rel),
              giteeDownloadUrl: extractApkUrl(rel) || ('https://gitee.com/AwakeningIce/Glaze/releases/tag/' + tag)
            };
          })
          .catch(function () { return null; });

        Promise.all([ghReq, giteeReq]).then(function (results) {
          results.forEach(function (cand) { mergeCandidate(cand); });
          if (state.tag) {
            try {
              sessionStorage.setItem(CACHE_KEY, JSON.stringify({ ts: Date.now(), data: state }));
            } catch (_) {}
          }
        });
      });
  }

  renderTimeUI();
  syncLatestRelease();
})();
