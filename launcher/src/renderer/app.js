const loginView = document.getElementById('loginView');
const dashboardView = document.getElementById('dashboardView');
const licenseKeyInput = document.getElementById('licenseKeyInput');
const apiUrlInput = document.getElementById('apiUrlInput');
const loginError = document.getElementById('loginError');
const loginBtn = document.getElementById('loginBtn');
const demoLoginBtn = document.getElementById('demoLoginBtn');
const logoutBtn = document.getElementById('logoutBtn');
const userName = document.getElementById('userName');
const userLicense = document.getElementById('userLicense');
const mcDirLabel = document.getElementById('mcDirLabel');
const modStatusBadge = document.getElementById('modStatusBadge');
const ramQuickBadge = document.getElementById('ramQuickBadge');
const homeNickname = document.getElementById('homeNickname');
const updateStatusLabel = document.getElementById('updateStatusLabel');
const browseDirBtn = document.getElementById('browseDirBtn');
const checkUpdateBtn = document.getElementById('checkUpdateBtn');
const launchBtn = document.getElementById('launchBtn');
const launchStatus = document.getElementById('launchStatus');

// Settings elements
const ramSlider = document.getElementById('ramSlider');
const ramValueLabel = document.getElementById('ramValueLabel');
const nicknameInput = document.getElementById('nicknameInput');
const jvmArgsInput = document.getElementById('jvmArgsInput');
const settingsApiUrlInput = document.getElementById('settingsApiUrlInput');
const saveSettingsBtn = document.getElementById('saveSettingsBtn');
const settingsSavedMsg = document.getElementById('settingsSavedMsg');

// Catalog elements
const modsSearchInput = document.getElementById('modsSearchInput');
const modsSearchBtn = document.getElementById('modsSearchBtn');
const modsGrid = document.getElementById('modsGrid');
const packsSearchInput = document.getElementById('packsSearchInput');
const packsSearchBtn = document.getElementById('packsSearchBtn');
const packsGrid = document.getElementById('packsGrid');

let currentSettings = {};
let modsLoaded = false;
let packsLoaded = false;

document.getElementById('minBtn').addEventListener('click', () => window.metelApi.minimize());
document.getElementById('closeBtn').addEventListener('click', () => window.metelApi.close());
document.getElementById('openModsFolderBtn').addEventListener('click', () => window.metelApi.openFolder('mods'));
document.getElementById('openPacksFolderBtn').addEventListener('click', () => window.metelApi.openFolder('resourcepacks'));

// Navigation tabs
document.querySelectorAll('.nav-item').forEach((btn) => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.nav-item').forEach((b) => b.classList.remove('active'));
    document.querySelectorAll('.tab-page').forEach((p) => p.classList.remove('active'));
    btn.classList.add('active');
    const tab = btn.dataset.tab;
    document.getElementById(`tab-${tab}`).classList.add('active');

    if (tab === 'mods' && !modsLoaded) {
      modsLoaded = true;
      loadCatalog('mod', '');
    } else if (tab === 'resourcepacks' && !packsLoaded) {
      packsLoaded = true;
      loadCatalog('resourcepack', '');
    }
  });
});

async function init() {
  const info = await window.metelApi.getAppInfo();
  currentSettings = info.settings || {};
  document.getElementById('mcVersionBadge').textContent = `Fabric ${currentSettings.minecraftVersion || '1.21.11'}`;
  apiUrlInput.value = currentSettings.authApiUrl || '';
  applySettingsToUI(currentSettings);

  modStatusBadge.textContent = info.embeddedModExists
    ? 'Встроенный мод: готов'
    : 'Встроенный мод: не найден';
  updateStatusLabel.textContent = `Версия ${info.version}`;

  if (info.session) {
    showDashboard(info.session);
  }
}

function applySettingsToUI(s) {
  mcDirLabel.textContent = s.mcDir || '~/.minecraft';
  ramSlider.value = s.ramMb || 4096;
  ramValueLabel.textContent = `${s.ramMb || 4096} MB`;
  ramQuickBadge.textContent = `RAM: ${s.ramMb || 4096} MB`;
  nicknameInput.value = s.nickname || 'MetelPlayer';
  homeNickname.textContent = s.nickname || 'MetelPlayer';
  jvmArgsInput.value = s.jvmArgs || '';
  settingsApiUrlInput.value = s.authApiUrl || '';
}

function showDashboard(session) {
  userName.textContent = session.user || currentSettings.nickname || 'Metel User';
  userLicense.textContent = session.expiresAt || 'Active';
  loginView.classList.remove('active');
  dashboardView.classList.add('active');
}

function showLogin() {
  dashboardView.classList.remove('active');
  loginView.classList.add('active');
}

loginBtn.addEventListener('click', async () => {
  loginError.classList.add('hidden');
  loginBtn.disabled = true;
  loginBtn.textContent = 'Проверка ключа...';

  const res = await window.metelApi.verifyLicense({
    key: licenseKeyInput.value,
    apiUrl: apiUrlInput.value,
    demoMode: false
  });

  loginBtn.disabled = false;
  loginBtn.textContent = 'Войти по ключу';

  if (!res.ok) {
    loginError.textContent = res.error;
    loginError.classList.remove('hidden');
    return;
  }
  showDashboard(res.session);
});

demoLoginBtn.addEventListener('click', async () => {
  loginError.classList.add('hidden');
  const res = await window.metelApi.verifyLicense({
    key: licenseKeyInput.value || 'METEL-DEMO-2026',
    apiUrl: apiUrlInput.value,
    demoMode: true
  });
  if (res.ok) {
    showDashboard(res.session);
  }
});

logoutBtn.addEventListener('click', async () => {
  await window.metelApi.logout();
  showLogin();
});

browseDirBtn.addEventListener('click', async () => {
  const chosen = await window.metelApi.selectMcDir();
  if (chosen) {
    currentSettings.mcDir = chosen;
    mcDirLabel.textContent = chosen;
  }
});

ramSlider.addEventListener('input', () => {
  ramValueLabel.textContent = `${ramSlider.value} MB`;
});

saveSettingsBtn.addEventListener('click', async () => {
  const updated = await window.metelApi.saveSettings({
    ramMb: Number(ramSlider.value),
    nickname: nicknameInput.value.trim() || 'MetelPlayer',
    jvmArgs: jvmArgsInput.value.trim(),
    authApiUrl: settingsApiUrlInput.value.trim()
  });
  currentSettings = updated;
  applySettingsToUI(updated);
  settingsSavedMsg.classList.remove('hidden');
  setTimeout(() => settingsSavedMsg.classList.add('hidden'), 2000);
});

checkUpdateBtn.addEventListener('click', async () => {
  updateStatusLabel.textContent = 'Проверка...';
  await window.metelApi.checkUpdates();
});

window.metelApi.onUpdateStatus((data) => {
  updateStatusLabel.textContent = data.message;
  if (data.state === 'available') {
    window.metelApi.downloadUpdate();
  } else if (data.state === 'ready') {
    checkUpdateBtn.textContent = 'Установить';
    checkUpdateBtn.onclick = () => window.metelApi.installUpdate();
  }
});

launchBtn.addEventListener('click', async () => {
  launchStatus.classList.remove('hidden', 'error');
  launchStatus.textContent = 'Синхронизация Metel Visuals...';
  const res = await window.metelApi.launchClient({ mcDir: currentSettings.mcDir });
  if (!res.ok) {
    launchStatus.classList.add('error');
    launchStatus.textContent = res.error;
    return;
  }
  launchStatus.textContent = res.message;
});

// Modrinth Catalog logic
async function loadCatalog(projectType, query) {
  const grid = projectType === 'resourcepack' ? packsGrid : modsGrid;
  grid.innerHTML = '<div style="color:#94a3b8;font-size:13px;">Загрузка каталога Modrinth для 1.21.11...</div>';
  const res = await window.metelApi.searchModrinth({ query, projectType });

  if (!res.ok) {
    grid.innerHTML = `<div class="status-msg error">Ошибка загрузки: ${res.error}</div>`;
    return;
  }
  if (!res.hits.length) {
    grid.innerHTML = '<div style="color:#94a3b8;font-size:13px;">Ничего не найдено для 1.21.11</div>';
    return;
  }

  grid.innerHTML = '';
  for (const item of res.hits) {
    const card = document.createElement('div');
    card.className = 'mod-card';

    const icon = document.createElement('img');
    icon.className = 'mod-icon';
    icon.src = item.iconUrl || '../../build/icon.png';
    icon.onerror = () => { icon.style.display = 'none'; };

    const info = document.createElement('div');
    info.className = 'mod-info';
    info.innerHTML = `
      <div class="mod-title">${escapeHtml(item.title)}</div>
      <div class="mod-desc">${escapeHtml(item.description || '')}</div>
      <div class="mod-meta">${escapeHtml(item.author || '')} • ${formatDownloads(item.downloads)} скач.</div>
    `;

    const btn = document.createElement('button');
    btn.className = item.installedFile ? 'install-btn installed' : 'install-btn';
    btn.textContent = item.installedFile ? 'Удалить' : 'Скачать';
    btn.addEventListener('click', async () => {
      btn.disabled = true;
      if (item.installedFile) {
        btn.textContent = '...';
        const r = await window.metelApi.removeInstalledItem({ projectType, filename: item.installedFile });
        if (r.ok) {
          item.installedFile = null;
          btn.className = 'install-btn';
          btn.textContent = 'Скачать';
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
          btn.textContent = 'Ошибка';
        }
      }
      btn.disabled = false;
    });

    card.appendChild(icon);
    card.appendChild(info);
    card.appendChild(btn);
    grid.appendChild(card);
  }
}

modsSearchBtn.addEventListener('click', () => loadCatalog('mod', modsSearchInput.value));
modsSearchInput.addEventListener('keydown', (e) => { if (e.key === 'Enter') loadCatalog('mod', modsSearchInput.value); });

packsSearchBtn.addEventListener('click', () => loadCatalog('resourcepack', packsSearchInput.value));
packsSearchInput.addEventListener('keydown', (e) => { if (e.key === 'Enter') loadCatalog('resourcepack', packsSearchInput.value); });

function formatDownloads(n) {
  if (!n) return '0';
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(1)}M`;
  if (n >= 1_000) return `${(n / 1_000).toFixed(1)}K`;
  return String(n);
}

function escapeHtml(str) {
  return String(str).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

// Snowfall animation
const canvas = document.getElementById('snowCanvas');
const ctx = canvas.getContext('2d');
let flakes = [];

function resizeCanvas() {
  canvas.width = window.innerWidth;
  canvas.height = window.innerHeight;
}
window.addEventListener('resize', resizeCanvas);
resizeCanvas();

for (let i = 0; i < 55; i++) {
  flakes.push({
    x: Math.random() * canvas.width,
    y: Math.random() * canvas.height,
    r: 1 + Math.random() * 2,
    vy: 0.35 + Math.random() * 0.85,
    vx: (Math.random() - 0.5) * 0.35
  });
}

function drawSnow() {
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  ctx.fillStyle = 'rgba(224, 242, 254, 0.5)';
  for (const f of flakes) {
    f.y += f.vy;
    f.x += f.vx;
    if (f.y > canvas.height + 4) { f.y = -4; f.x = Math.random() * canvas.width; }
    if (f.x < 0) f.x = canvas.width;
    if (f.x > canvas.width) f.x = 0;
    ctx.beginPath();
    ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
    ctx.fill();
  }
  requestAnimationFrame(drawSnow);
}

drawSnow();
init();
