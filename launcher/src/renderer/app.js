const $ = (id) => document.getElementById(id);

let currentSettings = {};
let installedCache = { mod: [], resourcepack: [], shader: [] };
let catalogMode = { mod: 'catalog', resourcepack: 'catalog', shader: 'catalog' };
let loadedTabs = {};

function startSnow() {
  const canvas = $('snowCanvas');
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const resize = () => { canvas.width = canvas.offsetWidth; canvas.height = canvas.offsetHeight; };
  resize();
  window.addEventListener('resize', resize);
  const flakes = Array.from({ length: 24 }, () => ({
    x: Math.random() * canvas.width, y: Math.random() * canvas.height,
    r: 1 + Math.random() * 1.8, vy: 0.35 + Math.random() * 0.65,
    vx: (Math.random() - 0.5) * 0.25, a: 0.2 + Math.random() * 0.45
  }));
  function tick() {
    if (document.hidden) { setTimeout(() => requestAnimationFrame(tick), 300); return; }
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    for (const f of flakes) {
      f.y += f.vy; f.x += f.vx;
      if (f.y > canvas.height) { f.y = -4; f.x = Math.random() * canvas.width; }
      if (f.x < 0) f.x = canvas.width; if (f.x > canvas.width) f.x = 0;
      ctx.beginPath(); ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
      ctx.fillStyle = `rgba(224, 242, 254, ${f.a})`; ctx.fill();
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
  document.querySelectorAll('.nav-item').forEach((btn) => btn.classList.toggle('active', btn.dataset.tab === tabName));
  document.querySelectorAll('.tab-page').forEach((page) => page.classList.toggle('active', page.id === `tab-${tabName}`));
  if (tabName === 'mods' && !loadedTabs.mods) { loadedTabs.mods = true; loadList('mod', ''); }
  if (tabName === 'resourcepacks' && !loadedTabs.rp) { loadedTabs.rp = true; loadList('resourcepack', ''); }
  if (tabName === 'shaders' && !loadedTabs.sh) { loadedTabs.sh = true; loadList('shader', ''); }
}

function applySettingsToUI(s, info = {}) {
  currentSettings = s || {};
  const nick = s.nickname || 'Player';
  $('quickNickInput').value = nick;
  $('nicknameInput').value = nick;
  const ram = s.ramMb || 4096;
  $('ramSlider').value = ram;
  $('ramValueLabel').textContent = `${ram} MB`;
  $('mcDirLabel').textContent = s.mcDir || '~/.minecraft';
  $('javaPathInput').value = s.javaPath || '';
  $('jvmArgsInput').value = s.jvmArgs || '';
  $('mcVersionBadge').textContent = s.minecraftVersion || '1.21.11';
  if (info.installed) installedCache = info.installed;
}

async function init() {
  startSnow();
  const info = await window.metelApi.getAppInfo();
  applySettingsToUI(info.settings, info);
  switchView(info.session && info.session.key ? 'dashboard' : 'login');
}

$('minBtn').addEventListener('click', () => window.metelApi.minimize());
$('closeBtn').addEventListener('click', () => window.metelApi.close());
$('toggleApiBtn').addEventListener('click', () => $('apiFieldWrap').classList.toggle('hidden'));
document.querySelectorAll('.nav-item').forEach((b) => b.addEventListener('click', () => switchTab(b.dataset.tab)));

async function handleLogin(demoMode) {
  $('loginError').classList.add('hidden');
  const res = await window.metelApi.verifyLicense({
    key: $('licenseKeyInput').value.trim(),
    apiUrl: $('apiUrlInput').value.trim(),
    demoMode
  });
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
$('logoutBtn').addEventListener('click', async () => { await window.metelApi.logout(); switchView('login'); });

$('quickNickInput').addEventListener('input', (e) => { $('nicknameInput').value = e.target.value; });
$('nicknameInput').addEventListener('input', (e) => { $('quickNickInput').value = e.target.value; });
$('ramSlider').addEventListener('input', (e) => { $('ramValueLabel').textContent = `${e.target.value} MB`; });

async function doLaunch() {
  const btn = $('launchBtn');
  btn.disabled = true;
  $('launchStatusWrap').classList.remove('hidden');
  $('launchStatusText').textContent = 'Запуск Minecraft 1.21.11...';
  $('launchProgressFill').style.width = '18%';
  const nickname = ($('quickNickInput').value || 'Player').trim();
  const ramMb = Number($('ramSlider').value || 4096);
  await window.metelApi.saveSettings({ nickname, ramMb });
  const res = await window.metelApi.launchClient({ nickname, ramMb });
  if (!res.ok) {
    $('launchStatusText').textContent = res.error || 'Ошибка запуска';
    btn.disabled = false;
  }
}

$('launchBtn').addEventListener('click', doLaunch);
$('homeOpenFolderBtn').addEventListener('click', () => window.metelApi.openFolder(''));
$('openMcFolderBtn').addEventListener('click', () => window.metelApi.openFolder(''));
document.querySelectorAll('.open-folder-btn').forEach((b) =>
  b.addEventListener('click', () => window.metelApi.openFolder(b.dataset.sub || ''))
);

window.metelApi.onLaunchProgress((d) => {
  $('launchStatusWrap').classList.remove('hidden');
  if (d.text) $('launchStatusText').textContent = d.text;
  if (typeof d.percent === 'number') $('launchProgressFill').style.width = `${d.percent}%`;
});
window.metelApi.onGameExit(() => {
  $('launchBtn').disabled = false;
  $('launchStatusWrap').classList.add('hidden');
});

$('browseDirBtn').addEventListener('click', async () => {
  const dir = await window.metelApi.selectMcDir();
  if (dir) $('mcDirLabel').textContent = dir;
});
$('browseJavaBtn').addEventListener('click', async () => {
  const j = await window.metelApi.selectJavaBin();
  if (j) $('javaPathInput').value = j;
});
$('checkUpdateBtn').addEventListener('click', () => window.metelApi.checkUpdates());
$('saveSettingsBtn').addEventListener('click', async () => {
  const nickname = ($('nicknameInput').value || 'Player').trim();
  const ramMb = Number($('ramSlider').value || 4096);
  await window.metelApi.saveSettings({
    nickname, ramMb,
    javaPath: $('javaPathInput').value.trim(),
    jvmArgs: $('jvmArgsInput').value.trim()
  });
  $('quickNickInput').value = nickname;
  $('settingsSavedNotice').classList.remove('hidden');
  setTimeout(() => $('settingsSavedNotice').classList.add('hidden'), 1600);
});

function listEl(type) {
  return type === 'mod' ? $('modsCatalogList') : (type === 'resourcepack' ? $('rpCatalogList') : $('shCatalogList'));
}

function fmtDl(n) {
  if (!n) return '';
  if (n >= 1e6) return (n / 1e6).toFixed(1).replace('.', ',') + ' млн';
  if (n >= 1e3) return Math.round(n / 1e3) + ' тыс.';
  return String(n);
}

async function loadList(type, query) {
  const el = listEl(type);
  if (catalogMode[type] === 'installed') {
    const info = await window.metelApi.getAppInfo();
    const files = (info.installedFiles && info.installedFiles[type]) || [];
    el.innerHTML = '';
    if (!files.length) {
      el.innerHTML = '<div class="catalog-item"><div class="item-info"><div class="item-title">Пусто</div><div class="item-desc">Установленные файлы не найдены</div></div></div>';
      return;
    }
    files.forEach((f) => {
      const row = document.createElement('div');
      row.className = 'catalog-item';
      row.innerHTML = `<div class="item-icon">✓</div><div class="item-info"><div class="item-title">${f}</div></div><button class="btn-ghost sm danger" type="button">Удалить</button>`;
      row.querySelector('button').addEventListener('click', async () => {
        await window.metelApi.removeInstalledItem({ type, fileName: f });
        loadList(type, query);
      });
      el.appendChild(row);
    });
    return;
  }

  el.innerHTML = '<div class="catalog-item"><div class="item-info"><div class="item-title">Загрузка...</div></div></div>';
  const res = await window.metelApi.searchModrinth({ type, query });
  if (!res.ok) {
    el.innerHTML = `<div class="catalog-item"><div class="item-info"><div class="item-title">${res.error || 'Ошибка загрузки'}</div></div></div>`;
    return;
  }
  el.innerHTML = '';
  (res.items || []).forEach((item) => {
    const row = document.createElement('div');
    row.className = 'catalog-item';
    const iconHtml = item.iconUrl ? `<img class="item-icon" src="${item.iconUrl}" alt="" />` : `<div class="item-icon">${(item.title || 'M')[0]}</div>`;
    row.innerHTML = `
      ${iconHtml}
      <div class="item-info">
        <div class="item-title">${item.title}<span>${item.author || ''}</span></div>
        <div class="item-desc">${item.description || ''}</div>
      </div>
      <div class="item-dl">${fmtDl(item.downloads)}</div>
      <button class="btn-ghost sm" type="button">${item.installed ? 'Установлено' : 'Установить'}</button>
    `;
    const btn = row.querySelector('button');
    if (item.installed) btn.disabled = true;
    btn.addEventListener('click', async () => {
      btn.disabled = true; btn.textContent = '...';
      const ins = await window.metelApi.installModrinthItem({ projectId: item.projectId, type });
      btn.textContent = ins.ok ? 'Установлено' : 'Ошибка';
    });
    el.appendChild(row);
  });
}

document.querySelectorAll('.seg-btn').forEach((b) => {
  b.addEventListener('click', () => {
    const type = b.dataset.type;
    catalogMode[type] = b.dataset.mode;
    b.parentElement.querySelectorAll('.seg-btn').forEach((x) => x.classList.toggle('active', x === b));
    const q = type === 'mod' ? $('modSearchInput').value.trim() : (type === 'resourcepack' ? $('rpSearchInput').value.trim() : $('shSearchInput').value.trim());
    loadList(type, q);
  });
});

$('modSearchInput').addEventListener('keydown', (e) => { if (e.key === 'Enter') loadList('mod', e.target.value.trim()); });
$('rpSearchInput').addEventListener('keydown', (e) => { if (e.key === 'Enter') loadList('resourcepack', e.target.value.trim()); });
$('shSearchInput').addEventListener('keydown', (e) => { if (e.key === 'Enter') loadList('shader', e.target.value.trim()); });

$('installIrisBtn').addEventListener('click', async () => {
  const btn = $('installIrisBtn');
  btn.disabled = true; btn.textContent = 'Установка...';
  const res = await window.metelApi.installModrinthItem({ projectId: 'YL57xq9U', type: 'mod' });
  btn.textContent = res.ok ? 'Iris установлен ✓' : 'Ошибка';
});

init();
