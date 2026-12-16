const $ = (id) => document.getElementById(id);

let currentSettings = {};
let catalogLoaded = false;

function startSnow() {
  const canvas = $('snowCanvas');
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const resize = () => {
    canvas.width = canvas.offsetWidth;
    canvas.height = canvas.offsetHeight;
  };
  resize();
  window.addEventListener('resize', resize);

  const flakes = Array.from({ length: 18 }, () => ({
    x: Math.random() * canvas.width,
    y: Math.random() * canvas.height,
    r: 1 + Math.random() * 1.6,
    vy: 0.35 + Math.random() * 0.6,
    vx: (Math.random() - 0.5) * 0.25,
    a: 0.2 + Math.random() * 0.4
  }));

  function tick() {
    if (document.hidden) {
      setTimeout(() => requestAnimationFrame(tick), 300);
      return;
    }
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    for (const f of flakes) {
      f.y += f.vy;
      f.x += f.vx;
      if (f.y > canvas.height) { f.y = -4; f.x = Math.random() * canvas.width; }
      if (f.x < 0) f.x = canvas.width;
      if (f.x > canvas.width) f.x = 0;
      ctx.beginPath();
      ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
      ctx.fillStyle = `rgba(224, 242, 254, ${f.a})`;
      ctx.fill();
    }
    requestAnimationFrame(tick);
  }
  tick();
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
  if (tabName === 'mods' && !catalogLoaded) {
    catalogLoaded = true;
    loadCatalog('');
  }
}

function syncNick(nick) {
  const clean = (nick || 'milan4ck').trim() || 'milan4ck';
  $('userName').textContent = clean;
  $('userAvatarLetter').textContent = clean[0].toUpperCase();
  $('nicknameInput').value = clean;
  $('quickNickInput').value = clean;
}

function syncRam(ramMb) {
  const val = Number(ramMb) || 4096;
  $('ramSlider').value = val;
  $('quickRamSlider').value = val;
  $('ramValueLabel').textContent = `${val} MB`;
  $('quickRamLabel').textContent = `${val} MB`;
  $('ramQuickBadge').textContent = `${val} MB`;
}

function applySettingsToUI(s, info = {}) {
  currentSettings = s || {};
  syncNick(s.nickname || 'milan4ck');
  syncRam(s.ramMb || 4096);
  $('mcDirLabel').textContent = s.mcDir || '~/.minecraft';
  $('javaPathInput').value = s.javaPath || '';
  $('jvmArgsInput').value = s.jvmArgs || '';
  $('mcVersionBadge').textContent = `${s.minecraftVersion || '1.21.11'} Fabric`;
  if (typeof info.modsCount === 'number') $('modsCountLabel').textContent = String(info.modsCount);
  if (typeof info.packsCount === 'number') $('packsCountLabel').textContent = String(info.packsCount);
  if ($('modStatusBadge')) $('modStatusBadge').textContent = info.embeddedModExists ? 'Готов к запуску' : 'Не найден';
  if ($('javaStatusBadge')) $('javaStatusBadge').textContent = info.javaDetected || 'Java 21';
}

async function init() {
  startSnow();
  const info = await window.metelApi.getAppInfo();
  $('updateStatusLabel').textContent = `v${info.version}`;
  applySettingsToUI(info.settings, info);
  if (info.session && info.session.key) {
    switchView('dashboard');
  } else {
    switchView('login');
  }
}

$('minBtn').addEventListener('click', () => window.metelApi.minimize());
$('closeBtn').addEventListener('click', () => window.metelApi.close());
$('toggleApiBtn').addEventListener('click', () => $('apiFieldWrap').classList.toggle('hidden'));

document.querySelectorAll('.nav-item').forEach((btn) => {
  btn.addEventListener('click', () => switchTab(btn.dataset.tab));
});

async function handleLogin(demoMode = false) {
  $('loginError').classList.add('hidden');
  const key = $('licenseKeyInput').value.trim();
  const apiUrl = $('apiUrlInput').value.trim();
  const res = await window.metelApi.verifyLicense({ key, apiUrl, demoMode });
  if (!res.ok) {
    $('loginError').textContent = res.error || 'Ошибка входа';
    $('loginError').classList.remove('hidden');
    return;
  }
  const info = await window.metelApi.getAppInfo();
  applySettingsToUI(info.settings, info);
  switchView('dashboard');
}

$('loginBtn').addEventListener('click', () => handleLogin(false));
$('demoLoginBtn').addEventListener('click', () => handleLogin(true));
$('logoutBtn').addEventListener('click', async () => {
  await window.metelApi.logout();
  switchView('login');
});

// Sync quick controls on Home tab with Settings tab
$('quickNickInput').addEventListener('input', (e) => {
  const val = e.target.value;
  $('nicknameInput').value = val;
  const clean = val.trim() || 'milan4ck';
  $('userName').textContent = clean;
  $('userAvatarLetter').textContent = clean[0].toUpperCase();
});

$('nicknameInput').addEventListener('input', (e) => {
  const val = e.target.value;
  $('quickNickInput').value = val;
  const clean = val.trim() || 'milan4ck';
  $('userName').textContent = clean;
  $('userAvatarLetter').textContent = clean[0].toUpperCase();
});

$('quickRamSlider').addEventListener('input', (e) => syncRam(e.target.value));
$('ramSlider').addEventListener('input', (e) => syncRam(e.target.value));

// Launch
async function doLaunch() {
  const btn = $('launchBtn');
  btn.disabled = true;
  $('launchStatusWrap').classList.remove('hidden');
  $('launchStatusText').textContent = 'Запуск Minecraft 1.21.11...';
  $('launchProgressFill').style.width = '18%';

  const nickname = ($('quickNickInput').value || $('nicknameInput').value || 'milan4ck').trim();
  const ramMb = Number($('quickRamSlider').value || $('ramSlider').value || 4096);
  await window.metelApi.saveSettings({ nickname, ramMb });
  const res = await window.metelApi.launchClient({ nickname, ramMb });
  if (!res.ok) {
    $('launchStatusText').textContent = res.error || 'Ошибка запуска';
    btn.disabled = false;
  }
}

$('launchBtn').addEventListener('click', doLaunch);
$('homeOpenFolderBtn').addEventListener('click', () => window.metelApi.openFolder(''));

window.metelApi.onLaunchProgress((data) => {
  $('launchStatusWrap').classList.remove('hidden');
  if (data.text) $('launchStatusText').textContent = data.text;
  if (typeof data.percent === 'number') $('launchProgressFill').style.width = `${data.percent}%`;
});

window.metelApi.onGameExit(() => {
  $('launchBtn').disabled = false;
  $('launchStatusWrap').classList.add('hidden');
});

// Settings
$('browseDirBtn').addEventListener('click', async () => {
  const dir = await window.metelApi.selectMcDir();
  if (dir) $('mcDirLabel').textContent = dir;
});
$('browseJavaBtn').addEventListener('click', async () => {
  const j = await window.metelApi.selectJavaBin();
  if (j) $('javaPathInput').value = j;
});
$('openMcFolderBtn').addEventListener('click', () => window.metelApi.openFolder(''));
$('checkUpdateBtn').addEventListener('click', () => window.metelApi.checkUpdates());

$('saveSettingsBtn').addEventListener('click', async () => {
  const nickname = ($('nicknameInput').value || 'milan4ck').trim();
  const ramMb = Number($('ramSlider').value || 4096);
  const javaPath = $('javaPathInput').value.trim();
  const jvmArgs = $('jvmArgsInput').value.trim();
  await window.metelApi.saveSettings({ nickname, ramMb, javaPath, jvmArgs });
  syncNick(nickname);
  syncRam(ramMb);
  $('settingsSavedNotice').classList.remove('hidden');
  setTimeout(() => $('settingsSavedNotice').classList.add('hidden'), 1800);
});

// Mods catalog
async function loadCatalog(query) {
  const list = $('modsCatalogList');
  list.innerHTML = '<div class="catalog-item"><div class="catalog-item-title">Загрузка...</div></div>';
  const res = await window.metelApi.searchModrinth({ type: 'mod', query });
  if (!res.ok) {
    list.innerHTML = `<div class="catalog-item"><div class="catalog-item-title">${res.error || 'Ошибка загрузки'}</div></div>`;
    return;
  }
  list.innerHTML = '';
  (res.items || []).forEach((item) => {
    const row = document.createElement('div');
    row.className = 'catalog-item';
    row.innerHTML = `
      <div>
        <div class="catalog-item-title">${item.title}</div>
        <div class="catalog-item-desc">${item.description || ''}</div>
      </div>
      <button class="btn-accent sm" type="button">${item.installed ? 'Установлено' : 'Установить'}</button>
    `;
    const b = row.querySelector('button');
    if (item.installed) b.disabled = true;
    b.addEventListener('click', async () => {
      b.disabled = true;
      b.textContent = '...';
      const ins = await window.metelApi.installModrinthItem({ projectId: item.projectId, type: 'mod' });
      b.textContent = ins.ok ? 'Установлено' : 'Ошибка';
    });
    list.appendChild(row);
  });
}

$('modSearchBtn').addEventListener('click', () => loadCatalog($('modSearchInput').value.trim()));
$('modSearchInput').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') loadCatalog($('modSearchInput').value.trim());
});

init();
