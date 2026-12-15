const $ = (id) => document.getElementById(id);

let currentSettings = {};
let catalogLoaded = { mods: false, resourcepacks: false };

function showNotice(el, text, type = 'info') {
  el.textContent = text;
  el.className = `notice ${type}`;
  el.classList.remove('hidden');
}

function hideEl(el) {
  el.classList.add('hidden');
}

function formatDownloads(n) {
  if (!n) return '0';
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(1)}M`;
  if (n >= 1_000) return `${(n / 1_000).toFixed(0)}K`;
  return String(n);
}

function switchView(name) {
  $('loginView').classList.toggle('active', name === 'login');
  $('dashboardView').classList.toggle('active', name === 'dashboard');
}

function switchTab(tabName) {
  document.querySelectorAll('.nav-item').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.tab === tabName);
  });
  document.querySelectorAll('.tab-page').forEach((page) => {
    page.classList.toggle('active', page.id === `tab-${tabName}`);
  });
  if (tabName === 'mods' && !catalogLoaded.mods) {
    catalogLoaded.mods = true;
    loadCatalog('mod', '');
  }
  if (tabName === 'resourcepacks' && !catalogLoaded.resourcepacks) {
    catalogLoaded.resourcepacks = true;
    loadCatalog('resourcepack', '');
  }
}

function applySettingsToUI(s, info = {}) {
  currentSettings = s;
  $('mcVersionBadge').textContent = `${s.minecraftVersion || '1.21.11'} Fabric`;
  $('mcDirLabel').textContent = s.mcDir || '~/.minecraft';
  $('homeNickname').textContent = s.nickname || 'MetelPlayer';
  if ($('homeNicknameInput')) $('homeNicknameInput').value = s.nickname || 'MetelPlayer';
  $('ramQuickBadge').textContent = `${s.ramMb || 4096} MB`;
  $('ramSlider').value = s.ramMb || 4096;
  $('ramValueLabel').textContent = `${s.ramMb || 4096} MB`;
  $('nicknameInput').value = s.nickname || 'MetelPlayer';
  $('jvmArgsInput').value = s.jvmArgs || '';
  $('javaPathInput').value = s.javaPath || '';
  $('settingsApiUrlInput').value = s.authApiUrl || '';
  $('apiUrlInput').value = s.authApiUrl && !s.authApiUrl.includes('metel-visuals.example') ? s.authApiUrl : '';

  if (typeof info.modsCount === 'number') {
    $('modsCountLabel').textContent = String(info.modsCount);
  }
  if (typeof info.packsCount === 'number') {
    $('packsCountLabel').textContent = String(info.packsCount);
  }
  if (info.javaDetected !== undefined) {
    const jBadge = $('javaStatusBadge');
    if (info.javaDetected) {
      jBadge.textContent = info.javaDetected;
      jBadge.className = 'chip ok';
    } else {
      jBadge.textContent = 'Нет Java 21';
      jBadge.className = 'chip warn';
    }
  }
}

function showDashboard(session, info) {
  $('userName').textContent = currentSettings.nickname || session.user || 'MetelPlayer';
  $('userLicense').textContent = session.expiresAt || 'Active';
  $('modStatusBadge').textContent = info.embeddedModExists ? 'Защита: активна' : 'Мод не найден';
  $('modStatusBadge').className = info.embeddedModExists ? 'chip ok' : 'chip warn';
  switchView('dashboard');
}

async function init() {
  const info = await window.metelApi.getAppInfo();
  $('updateStatusLabel').textContent = `v${info.version}`;
  applySettingsToUI(info.settings, info);

  if (info.session && info.session.key) {
    showDashboard(info.session, info);
  } else {
    switchView('login');
  }
}

$('minBtn').addEventListener('click', () => window.metelApi.minimize());
$('closeBtn').addEventListener('click', () => window.metelApi.close());

$('toggleApiBtn').addEventListener('click', () => {
  $('apiFieldWrap').classList.toggle('hidden');
});

document.querySelectorAll('.nav-item').forEach((btn) => {
  btn.addEventListener('click', () => switchTab(btn.dataset.tab));
});

async function handleLogin(demoMode = false) {
  hideEl($('loginError'));
  const key = $('licenseKeyInput').value.trim();
  const apiUrl = $('apiUrlInput').value.trim();
  if (apiUrl) {
    await window.metelApi.saveSettings({ authApiUrl: apiUrl });
  }
  const btn = demoMode ? $('demoLoginBtn') : $('loginBtn');
  btn.disabled = true;
  const res = await window.metelApi.verifyLicense({ key, apiUrl, demoMode });
  btn.disabled = false;

  if (!res.ok) {
    showNotice($('loginError'), res.error || 'Ошибка авторизации', 'error');
    return;
  }
  const info = await window.metelApi.getAppInfo();
  applySettingsToUI(info.settings, info);
  showDashboard(res.session, info);
}

$('loginBtn').addEventListener('click', () => handleLogin(false));
$('demoLoginBtn').addEventListener('click', () => handleLogin(true));

$('logoutBtn').addEventListener('click', async () => {
  await window.metelApi.logout();
  switchView('login');
});

$('browseDirBtn').addEventListener('click', async () => {
  const chosen = await window.metelApi.selectMcDir();
  if (chosen) {
    const info = await window.metelApi.getAppInfo();
    applySettingsToUI(info.settings, info);
    catalogLoaded = { mods: false, resourcepacks: false };
  }
});

$('browseJavaBtn').addEventListener('click', async () => {
  const chosen = await window.metelApi.selectJavaBin();
  if (chosen) {
    $('javaPathInput').value = chosen;
    const info = await window.metelApi.getAppInfo();
    applySettingsToUI(info.settings, info);
  }
});

$('openModsFolderBtn').addEventListener('click', () => window.metelApi.openFolder('mods'));
$('openPacksFolderBtn').addEventListener('click', () => window.metelApi.openFolder('resourcepacks'));

$('ramSlider').addEventListener('input', (e) => {
  $('ramValueLabel').textContent = `${e.target.value} MB`;
});

$('saveSettingsBtn').addEventListener('click', async () => {
  const patch = {
    ramMb: Number($('ramSlider').value),
    nickname: $('nicknameInput').value.trim() || 'MetelPlayer',
    javaPath: $('javaPathInput').value.trim(),
    jvmArgs: $('jvmArgsInput').value.trim(),
    authApiUrl: $('settingsApiUrlInput').value.trim()
  };
  const next = await window.metelApi.saveSettings(patch);
  const info = await window.metelApi.getAppInfo();
  applySettingsToUI(next, info);
  $('userName').textContent = next.nickname;
  $('settingsSavedMsg').classList.remove('hidden');
  setTimeout(() => $('settingsSavedMsg').classList.add('hidden'), 2000);
});

$('launchBtn').addEventListener('click', async () => {
  const btn = $('launchBtn');
  btn.disabled = true;
  btn.textContent = 'Запуск...';
  hideEl($('launchStatus'));
  $('progressWrap').classList.remove('hidden');
  $('progressStage').textContent = 'Подготовка...';
  $('progressPercent').textContent = '0%';
  $('progressFill').style.width = '0%';
  $('progressDetail').textContent = '';

  const res = await window.metelApi.launchClient({ mcDir: currentSettings.mcDir });
  if (!res.ok) {
    btn.disabled = false;
    btn.textContent = 'Играть';
    $('progressWrap').classList.add('hidden');
    showNotice($('launchStatus'), res.error || 'Не удалось запустить клиент', 'error');
  } else {
    btn.textContent = 'Игра запущена';
    showNotice($('launchStatus'), 'Minecraft 1.21.11 запущен. Не закрывайте лаунчер во время игры.', 'success');
  }
});

window.metelApi.onLaunchProgress((prog) => {
  $('progressWrap').classList.remove('hidden');
  $('progressStage').textContent = prog.stage || 'Подготовка';
  $('progressPercent').textContent = `${prog.percent || 0}%`;
  $('progressFill').style.width = `${prog.percent || 0}%`;
  $('progressDetail').textContent = prog.detail || '';
});

window.metelApi.onGameExit(({ code, error }) => {
  const btn = $('launchBtn');
  btn.disabled = false;
  btn.textContent = 'Играть';
  $('progressWrap').classList.add('hidden');
  if (error) {
    showNotice($('launchStatus'), `Ошибка процесса: ${error}`, 'error');
  } else if (code !== 0) {
    showNotice($('launchStatus'), `Игра завершилась с кодом ${code}`, 'error');
  } else {
    hideEl($('launchStatus'));
  }
});

// Modrinth Catalog
async function loadCatalog(projectType, query) {
  const grid = projectType === 'resourcepack' ? $('packsGrid') : $('modsGrid');
  grid.innerHTML = '<div class="muted">Загрузка...</div>';

  const res = await window.metelApi.searchModrinth({ query, projectType });
  if (!res.ok) {
    grid.innerHTML = `<div class="notice error">Ошибка Modrinth: ${res.error}</div>`;
    return;
  }
  if (!res.hits || res.hits.length === 0) {
    grid.innerHTML = '<div class="muted">Ничего не найдено для 1.21.11</div>';
    return;
  }

  grid.innerHTML = '';
  for (const item of res.hits) {
    const card = document.createElement('div');
    card.className = 'mod-card';

    const icon = document.createElement('img');
    icon.className = 'mod-icon';
    icon.src = item.iconUrl || '';
    icon.alt = '';

    const body = document.createElement('div');
    body.className = 'mod-body';

    const title = document.createElement('div');
    title.className = 'mod-title';
    title.textContent = item.title;

    const desc = document.createElement('div');
    desc.className = 'mod-desc';
    desc.textContent = item.description || '';

    const foot = document.createElement('div');
    foot.className = 'mod-foot';

    const meta = document.createElement('span');
    meta.className = 'mod-meta';
    meta.textContent = `${item.author || 'Modrinth'} • ${formatDownloads(item.downloads)}`;

    const btn = document.createElement('button');
    btn.className = item.installedFile ? 'install-btn installed' : 'install-btn';
    btn.textContent = item.installedFile ? 'Удалить' : 'Установить';

    btn.addEventListener('click', async () => {
      btn.disabled = true;
      if (item.installedFile) {
        btn.textContent = '...';
        const r = await window.metelApi.removeInstalledItem({
          projectType,
          filename: item.installedFile
        });
        if (r.ok) {
          item.installedFile = null;
          btn.className = 'install-btn';
          btn.textContent = 'Установить';
        } else {
          btn.textContent = 'Ошибка';
        }
      } else {
        btn.textContent = 'Загрузка...';
        const r = await window.metelApi.installModrinthItem({
          projectId: item.id,
          projectType,
          slug: item.slug
        });
        if (r.ok) {
          item.installedFile = r.filename;
          btn.className = 'install-btn installed';
          btn.textContent = 'Удалить';
        } else {
          btn.textContent = 'Нет 1.21.11';
        }
      }
      btn.disabled = false;
      const info = await window.metelApi.getAppInfo();
      applySettingsToUI(info.settings, info);
    });

    foot.append(meta, btn);
    body.append(title, desc, foot);
    card.append(icon, body);
    grid.appendChild(card);
  }
}

$('modsSearchBtn').addEventListener('click', () => loadCatalog('mod', $('modsSearchInput').value.trim()));
$('modsSearchInput').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') loadCatalog('mod', $('modsSearchInput').value.trim());
});

$('packsSearchBtn').addEventListener('click', () => loadCatalog('resourcepack', $('packsSearchInput').value.trim()));
$('packsSearchInput').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') loadCatalog('resourcepack', $('packsSearchInput').value.trim());
});

$('checkUpdateBtn').addEventListener('click', async () => {
  $('updateStatusLabel').textContent = 'Проверка...';
  await window.metelApi.checkUpdates();
});

window.metelApi.onUpdateStatus((data) => {
  $('updateStatusLabel').textContent = data.message || '';
  if (data.state === 'available') {
    window.metelApi.downloadUpdate();
  } else if (data.state === 'ready') {
    if (confirm('Обновление загружено. Перезапустить?')) {
      window.metelApi.installUpdate();
    }
  }
});

init();

if ($('homeNicknameInput')) {
  $('homeNicknameInput').addEventListener('change', async () => {
    const val = $('homeNicknameInput').value.trim() || 'MetelPlayer';
    $('nicknameInput').value = val;
    $('homeNickname').textContent = val;
    $('userName').textContent = val;
    const next = await window.metelApi.saveSettings({
      ...currentSettings,
      nickname: val,
    });
    currentSettings = next;
  });
}

// Lightweight winter snow particles on background canvas
(function initSnow() {
  const canvas = document.getElementById('snowCanvas');
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  let w = 0, h = 0;
  const COUNT = 42;
  const flakes = [];

  function resize() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    w = canvas.clientWidth || window.innerWidth;
    h = canvas.clientHeight || window.innerHeight;
    canvas.width = Math.floor(w * dpr);
    canvas.height = Math.floor(h * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function resetFlake(f, randomY = false) {
    f.x = Math.random() * (w || 960);
    f.y = randomY ? Math.random() * (h || 620) : -8 - Math.random() * 20;
    f.r = 1.0 + Math.random() * 1.9;
    f.vy = 0.35 + Math.random() * 0.65;
    f.vx = (Math.random() - 0.5) * 0.25;
    f.phase = Math.random() * Math.PI * 2;
    f.alpha = 0.18 + Math.random() * 0.42;
  }

  resize();
  window.addEventListener('resize', resize);

  for (let i = 0; i < COUNT; i++) {
    const f = {};
    resetFlake(f, true);
    flakes.push(f);
  }

  function frame() {
    if (!document.hidden) {
      ctx.clearRect(0, 0, w, h);
      for (let i = 0; i < flakes.length; i++) {
        const f = flakes[i];
        f.phase += 0.015;
        f.y += f.vy;
        f.x += f.vx + Math.sin(f.phase) * 0.22;
        if (f.y > h + 10 || f.x < -15 || f.x > w + 15) {
          resetFlake(f, false);
        }
        ctx.beginPath();
        ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(214, 240, 255, ${f.alpha})`;
        ctx.fill();
      }
    }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
})();
