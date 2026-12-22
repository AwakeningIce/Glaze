(function () {
  document.documentElement.classList.add('js-ready');

  const TOTAL_SECONDS = 25 * 60;
  let remainingSeconds = 24 * 60 + 48;
  let isRunning = true;
  let timerInterval = null;

  const phoneShell = document.querySelector('.phone-shell');
  const modernRing = document.getElementById('modern-progress-ring');
  const modernDigits = document.getElementById('timer-readout-modern');
  const flipMin = document.getElementById('flip-min');
  const flipSec = document.getElementById('flip-sec');
  const dialDigits = document.getElementById('timer-readout-dial');
  const dialMinHand = document.getElementById('dial-min-hand');
  const dialSecHand = document.getElementById('dial-sec-hand');
  const segmentDigits = document.getElementById('timer-readout-segment');
  const toggleBtn = document.getElementById('timer-toggle-btn');
  const resetBtn = document.getElementById('timer-reset-btn');

  const RING_CIRCUMFERENCE = 2 * Math.PI * 92;

  function formatTime(totalSec) {
    const mins = Math.floor(totalSec / 60);
    const secs = totalSec % 60;
    return {
      mm: String(mins).padStart(2, '0'),
      ss: String(secs).padStart(2, '0')
    };
  }

  function renderClock() {
    const { mm, ss } = formatTime(remainingSeconds);
    const text = mm + ':' + ss;

    if (modernDigits) modernDigits.textContent = text;
    if (flipMin) flipMin.textContent = mm;
    if (flipSec) flipSec.textContent = ss;
    if (dialDigits) dialDigits.textContent = text;
    if (segmentDigits) segmentDigits.textContent = text;

    if (modernRing) {
      const progress = 1 - remainingSeconds / TOTAL_SECONDS;
      const offset = RING_CIRCUMFERENCE * (1 - progress);
      modernRing.style.strokeDasharray = String(RING_CIRCUMFERENCE);
      modernRing.style.strokeDashoffset = String(offset);
    }

    if (dialMinHand && dialSecHand) {
      const elapsed = TOTAL_SECONDS - remainingSeconds;
      const secAngle = ((elapsed % 60) / 60) * 360;
      const minAngle = ((elapsed / 60) / 60) * 360;
      dialSecHand.setAttribute('transform', 'rotate(' + secAngle + ' 110 110)');
      dialMinHand.setAttribute('transform', 'rotate(' + minAngle + ' 110 110)');
    }
  }

  function startTicking() {
    if (timerInterval) clearInterval(timerInterval);
    timerInterval = setInterval(function () {
      if (!isRunning) return;
      remainingSeconds = remainingSeconds > 0 ? remainingSeconds - 1 : TOTAL_SECONDS;
      renderClock();
    }, 1000);
  }

  if (toggleBtn) {
    toggleBtn.addEventListener('click', function () {
      isRunning = !isRunning;
      toggleBtn.textContent = isRunning ? '暂停计时' : '继续计时';
    });
  }

  if (resetBtn) {
    resetBtn.addEventListener('click', function () {
      remainingSeconds = TOTAL_SECONDS;
      renderClock();
    });
  }

  // 4 套时钟风格切换
  const clockButtons = document.querySelectorAll('[data-clock]');
  const clockFaces = {
    modern: document.querySelector('.clock-modern'),
    flip: document.querySelector('.clock-flip'),
    dial: document.querySelector('.clock-dial'),
    segment: document.querySelector('.clock-segment')
  };

  clockButtons.forEach(function (btn) {
    btn.addEventListener('click', function () {
      const target = btn.getAttribute('data-clock');
      clockButtons.forEach(function (b) { b.classList.remove('is-active'); });
      btn.classList.add('is-active');
      Object.keys(clockFaces).forEach(function (key) {
        if (clockFaces[key]) {
          clockFaces[key].classList.toggle('is-active', key === target);
        }
      });
    });
  });

  // 4 档 SoftGlass 材质切换
  const materialButtons = document.querySelectorAll('[data-material]');
  materialButtons.forEach(function (btn) {
    btn.addEventListener('click', function () {
      const level = btn.getAttribute('data-material');
      if (!btn.classList.contains('pill-btn')) return;
      materialButtons.forEach(function (b) {
        if (b.classList.contains('pill-btn')) b.classList.remove('is-active');
      });
      btn.classList.add('is-active');
      if (phoneShell) phoneShell.setAttribute('data-material', level);
    });
  });

  // 7 套主题色联动全站极光与强调色
  const swatchButtons = document.querySelectorAll('[data-accent]');
  swatchButtons.forEach(function (btn) {
    btn.addEventListener('click', function () {
      const color = btn.getAttribute('data-accent');
      const color2 = btn.getAttribute('data-accent-2') || color;
      swatchButtons.forEach(function (b) { b.classList.remove('is-active'); });
      btn.classList.add('is-active');
      document.documentElement.style.setProperty('--accent', color);
      document.documentElement.style.setProperty('--accent-2', color2);
    });
  });

  // 白噪音芯片切换交互
  const soundChips = document.querySelectorAll('.sound-chip');
  soundChips.forEach(function (chip) {
    chip.addEventListener('click', function () {
      soundChips.forEach(function (c) { c.classList.remove('is-active'); });
      chip.classList.add('is-active');
    });
  });

  // 生成 7×24 一周纵览热力块
  const weekGrid = document.getElementById('week-grid');
  if (weekGrid) {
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

    days.forEach(function (day, dayIdx) {
      const col = document.createElement('div');
      col.className = 'week-col';

      const label = document.createElement('span');
      label.className = 'week-col-label';
      label.textContent = day;
      col.appendChild(label);

      pattern[dayIdx].forEach(function (cell) {
        const block = document.createElement('span');
        block.className = 'week-block';
        if (cell > 0) {
          block.style.backgroundColor = palette[cell];
          block.style.opacity = '0.88';
        }
        col.appendChild(block);
      });

      weekGrid.appendChild(col);
    });
  }

  // 滚动进入视口渐显
  const revealItems = document.querySelectorAll('.reveal-item');
  if ('IntersectionObserver' in window) {
    const observer = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add('is-visible');
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12 });

    revealItems.forEach(function (el) {
      observer.observe(el);
    });
  } else {
    revealItems.forEach(function (el) {
      el.classList.add('is-visible');
    });
  }

  // 自动同步 GitHub Releases 最新版本号与 APK 下载链接
  function applyReleaseInfo(info) {
    if (!info || !info.tag) return;
    document.querySelectorAll('[data-glaze-version]').forEach(function (el) {
      el.textContent = info.tag;
    });
    const factEl = document.querySelector('[data-glaze-version-fact]');
    if (factEl && info.tag !== 're-0.1.0') {
      factEl.textContent = info.tag;
    }
    if (info.downloadUrl) {
      document.querySelectorAll('[data-glaze-download]').forEach(function (link) {
        link.setAttribute('href', info.downloadUrl);
      });
    }
  }

  function syncLatestRelease() {
    const CACHE_KEY = 'glaze_latest_release_v1';
    const CACHE_TTL = 10 * 60 * 1000;
    try {
      const cached = sessionStorage.getItem(CACHE_KEY);
      if (cached) {
        const parsed = JSON.parse(cached);
        if (parsed && Date.now() - parsed.ts < CACHE_TTL) {
          applyReleaseInfo(parsed.data);
          return;
        }
      }
    } catch (_) {}

    if (typeof fetch !== 'function') return;
    fetch('https://api.github.com/repos/AwakeningIce/Glaze/releases/latest', {
      headers: { Accept: 'application/vnd.github+json' }
    })
      .then(function (res) {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.json();
      })
      .then(function (release) {
        const tag = release && release.tag_name ? String(release.tag_name).trim() : '';
        if (!tag) return;
        const assets = Array.isArray(release.assets) ? release.assets : [];
        const apkAsset = assets.find(function (a) {
          return a && typeof a.name === 'string' && a.name.toLowerCase().endsWith('.apk') && a.browser_download_url;
        });
        const info = {
          tag: tag,
          downloadUrl: (apkAsset && apkAsset.browser_download_url) || release.html_url || ''
        };
        applyReleaseInfo(info);
        try {
          sessionStorage.setItem(CACHE_KEY, JSON.stringify({ ts: Date.now(), data: info }));
        } catch (_) {}
      })
      .catch(function () {});
  }

  renderClock();
  startTicking();
  syncLatestRelease();
})();
