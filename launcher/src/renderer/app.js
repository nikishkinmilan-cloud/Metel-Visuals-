const $ = (id) => document.getElementById(id);

let currentSettings = {};
let catalogLoaded = { mods: false };
let selectedSkinId = localStorage.getItem('metel_selected_skin') || 'metel_purple';
let heroSlideIndex = 0;

const HERO_SLIDES = [
  { title: 'Metel <span>Visuals</span>', desc: 'Погружайся в мир с комфортом' },
  { title: 'Target <span>ESP</span>', desc: 'Уголки, Сюрикен, Кольцо, Цепи и Призраки' },
  { title: 'Примерочная <span>3D</span>', desc: 'Меняй скины и эффекты прямо в игре' }
];

const DEFAULT_SKINS = [
  { id: 'metel_purple', name: 'Metel Violet', hair: '#121024', skin: '#f1c29b', eyes: '#a855f7', hoodie: '#0d0b1a', accent: '#9333ea', pants: '#0a0914', crown: false },
  { id: 'frost_white', name: 'Frost Hoodie', hair: '#4a3525', skin: '#f5ccb0', eyes: '#38bdf8', hoodie: '#f8fafc', accent: '#64748b', pants: '#1e293b', crown: false },
  { id: 'crimson_night', name: 'Crimson', hair: '#1e1b24', skin: '#ecc09d', eyes: '#ef4444', hoodie: '#18141c', accent: '#dc2626', pants: '#110f14', crown: false },
  { id: 'royal_king', name: 'Royal', hair: '#20182b', skin: '#eab996', eyes: '#c084fc', hoodie: '#14111c', accent: '#eab308', pants: '#0e0c14', crown: true },
  { id: 'winter_scarf', name: 'Winter Scarf', hair: '#2d1e17', skin: '#f0c4a0', eyes: '#60a5fa', hoodie: '#161b2e', accent: '#6366f1', pants: '#0f1320', crown: false },
  { id: 'shadow_ice', name: 'Shadow Ice', hair: '#0f172a', skin: '#ebd0b9', eyes: '#e2e8f0', hoodie: '#111118', accent: '#e2e8f0', pants: '#09090d', crown: false }
];

function getSkinsList() {
  try {
    const custom = JSON.parse(localStorage.getItem('metel_custom_skins') || '[]');
    return [...DEFAULT_SKINS, ...custom];
  } catch {
    return DEFAULT_SKINS;
  }
}

function drawSkinPreview(canvas, skinObj) {
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, canvas.width, canvas.height);

  if (skinObj.dataUrl) {
    const img = new Image();
    img.onload = () => {
      ctx.imageSmoothingEnabled = false;
      const w = canvas.width;
      const h = canvas.height;
      // Draw front head, torso, arms, legs from 64x64 Minecraft skin
      ctx.drawImage(img, 8, 8, 8, 8, w * 0.3, h * 0.06, w * 0.4, h * 0.28);
      ctx.drawImage(img, 20, 20, 8, 12, w * 0.3, h * 0.34, w * 0.4, h * 0.34);
      ctx.drawImage(img, 44, 20, 4, 12, w * 0.14, h * 0.34, w * 0.16, h * 0.34);
      ctx.drawImage(img, 36, 52, 4, 12, w * 0.7, h * 0.34, w * 0.16, h * 0.34);
      ctx.drawImage(img, 4, 20, 4, 12, w * 0.3, h * 0.68, w * 0.2, h * 0.28);
      ctx.drawImage(img, 20, 52, 4, 12, w * 0.5, h * 0.68, w * 0.2, h * 0.28);
    };
    img.src = skinObj.dataUrl;
    return;
  }

  const w = canvas.width;
  const h = canvas.height;
  // Crown if present
  if (skinObj.crown) {
    ctx.fillStyle = '#facc15';
    ctx.fillRect(w * 0.28, h * 0.02, w * 0.44, h * 0.06);
  }
  // Head
  ctx.fillStyle = skinObj.skin;
  ctx.fillRect(w * 0.28, h * 0.08, w * 0.44, h * 0.26);
  // Hair top & bangs
  ctx.fillStyle = skinObj.hair;
  ctx.fillRect(w * 0.28, h * 0.08, w * 0.44, h * 0.09);
  ctx.fillRect(w * 0.28, h * 0.14, w * 0.09, h * 0.08);
  ctx.fillRect(w * 0.63, h * 0.14, w * 0.09, h * 0.08);
  // Eyes
  ctx.fillStyle = '#ffffff';
  ctx.fillRect(w * 0.35, h * 0.21, w * 0.09, h * 0.05);
  ctx.fillRect(w * 0.56, h * 0.21, w * 0.09, h * 0.05);
  ctx.fillStyle = skinObj.eyes;
  ctx.fillRect(w * 0.39, h * 0.21, w * 0.05, h * 0.05);
  ctx.fillRect(w * 0.56, h * 0.21, w * 0.05, h * 0.05);
  // Torso
  ctx.fillStyle = skinObj.hoodie;
  ctx.fillRect(w * 0.28, h * 0.35, w * 0.44, h * 0.33);
  // Accent emblem
  ctx.fillStyle = skinObj.accent;
  ctx.fillRect(w * 0.43, h * 0.44, w * 0.14, h * 0.10);
  // Arms
  ctx.fillStyle = skinObj.hoodie;
  ctx.fillRect(w * 0.12, h * 0.35, w * 0.15, h * 0.31);
  ctx.fillRect(w * 0.73, h * 0.35, w * 0.15, h * 0.31);
  ctx.fillStyle = skinObj.skin;
  ctx.fillRect(w * 0.12, h * 0.62, w * 0.15, h * 0.06);
  ctx.fillRect(w * 0.73, h * 0.62, w * 0.15, h * 0.06);
  // Legs
  ctx.fillStyle = skinObj.pants;
  ctx.fillRect(w * 0.28, h * 0.69, w * 0.21, h * 0.27);
  ctx.fillRect(w * 0.51, h * 0.69, w * 0.21, h * 0.27);
  // Shoes
  ctx.fillStyle = '#e2e8f0';
  ctx.fillRect(w * 0.28, h * 0.91, w * 0.21, h * 0.05);
  ctx.fillRect(w * 0.51, h * 0.91, w * 0.21, h * 0.05);
}

function drawAvatarHead(skinObj) {
  const head = $('avatarHeadCanvas');
  if (!head) return;
  const ctx = head.getContext('2d');
  ctx.clearRect(0, 0, head.width, head.height);
  if (skinObj.dataUrl) {
    const img = new Image();
    img.onload = () => {
      ctx.imageSmoothingEnabled = false;
      ctx.drawImage(img, 8, 8, 8, 8, 0, 0, head.width, head.height);
    };
    img.src = skinObj.dataUrl;
  } else {
    ctx.fillStyle = skinObj.skin;
    ctx.fillRect(0, 0, 44, 44);
    ctx.fillStyle = skinObj.hair;
    ctx.fillRect(0, 0, 44, 15);
    ctx.fillRect(0, 15, 8, 12);
    ctx.fillRect(36, 15, 8, 12);
    ctx.fillStyle = '#fff';
    ctx.fillRect(9, 22, 9, 6);
    ctx.fillRect(26, 22, 9, 6);
    ctx.fillStyle = skinObj.eyes;
    ctx.fillRect(13, 22, 5, 6);
    ctx.fillRect(26, 22, 5, 6);
  }
  const heroChar = $('heroCharCanvas');
  if (heroChar) drawSkinPreview(heroChar, skinObj);
}

function renderSkins() {
  const skins = getSkinsList();
  const activeSkin = skins.find((s) => s.id === selectedSkinId) || skins[0];
  drawAvatarHead(activeSkin);

  const fillGrid = (container, limit) => {
    if (!container) return;
    container.innerHTML = '';
    skins.slice(0, limit).forEach((s) => {
      const card = document.createElement('div');
      card.className = `skin-card${s.id === selectedSkinId ? ' selected' : ''}`;
      card.title = s.name;
      const c = document.createElement('canvas');
      c.width = 62;
      c.height = 86;
      drawSkinPreview(c, s);
      const chk = document.createElement('div');
      chk.className = 'skin-check';
      chk.textContent = '✓';
      card.appendChild(c);
      card.appendChild(chk);
      card.addEventListener('click', () => {
        selectedSkinId = s.id;
        localStorage.setItem('metel_selected_skin', selectedSkinId);
        renderSkins();
      });
      container.appendChild(card);
    });
  };

  fillGrid($('skinsGrid'), 6);
  fillGrid($('skinsLargeGrid'), 12);
}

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

  const flakes = Array.from({ length: 28 }, () => ({
    x: Math.random() * canvas.width,
    y: Math.random() * canvas.height,
    r: 1 + Math.random() * 2.1,
    vy: 0.4 + Math.random() * 0.9,
    vx: (Math.random() - 0.5) * 0.35,
    a: 0.25 + Math.random() * 0.55
  }));

  function tick() {
    if (document.hidden) {
      setTimeout(() => requestAnimationFrame(tick), 250);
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
  if (tabName === 'mods' && !catalogLoaded.mods) {
    catalogLoaded.mods = true;
    loadCatalog('');
  }
}

function applySettingsToUI(s, info = {}) {
  currentSettings = s || {};
  const nick = s.nickname || 'milan4ck';
  $('userName').textContent = nick;
  $('nicknameInput').value = nick;
  $('ramSlider').value = s.ramMb || 4096;
  $('ramValueLabel').textContent = `${s.ramMb || 4096} MB`;
  $('ramQuickBadge').textContent = `${s.ramMb || 4096} MB`;
  $('mcDirLabel').textContent = s.mcDir || '~/.minecraft';
  $('javaPathInput').value = s.javaPath || '';
  $('jvmArgsInput').value = s.jvmArgs || '';
  $('mcVersionBadge').textContent = `${s.minecraftVersion || '1.21.11'} Fabric`;
  if (typeof info.modsCount === 'number') $('modsCountLabel').textContent = String(info.modsCount);
  if (typeof info.packsCount === 'number') $('packsCountLabel').textContent = String(info.packsCount);
  if ($('modStatusBadge')) $('modStatusBadge').textContent = info.embeddedModExists ? 'Активен' : 'Не найден';
  if ($('javaStatusBadge')) $('javaStatusBadge').textContent = info.javaDetected || 'Java 21';
}

async function init() {
  startSnow();
  renderSkins();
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

// Hero carousel
document.querySelectorAll('.hero-dots .dot').forEach((d) => {
  d.addEventListener('click', () => {
    heroSlideIndex = Number(d.dataset.slide);
    document.querySelectorAll('.hero-dots .dot').forEach((x) => x.classList.toggle('active', x === d));
    $('heroTitle').innerHTML = HERO_SLIDES[heroSlideIndex].title;
    $('heroDesc').textContent = HERO_SLIDES[heroSlideIndex].desc;
  });
});

// Skin upload
$('addSkinBtn').addEventListener('click', () => $('skinFileInput').click());
$('skinFileInput').addEventListener('change', (e) => {
  const file = e.target.files[0];
  if (!file) return;
  const reader = new FileReader();
  reader.onload = () => {
    const custom = JSON.parse(localStorage.getItem('metel_custom_skins') || '[]');
    const id = 'custom_' + Date.now();
    custom.unshift({ id, name: file.name.replace(/\.png$/i, ''), dataUrl: reader.result });
    localStorage.setItem('metel_custom_skins', JSON.stringify(custom.slice(0, 8)));
    selectedSkinId = id;
    localStorage.setItem('metel_selected_skin', selectedSkinId);
    renderSkins();
  };
  reader.readAsDataURL(file);
});

$('selectSkinBtn').addEventListener('click', async () => {
  localStorage.setItem('metel_selected_skin', selectedSkinId);
  const btn = $('selectSkinBtn');
  btn.textContent = 'Скин выбран ✓';
  setTimeout(() => { btn.textContent = 'Выбрать скин'; }, 1400);
});

// Launch
async function doLaunch() {
  const btn = $('launchBtn');
  const heroBtn = $('heroPlayBtn');
  btn.disabled = true;
  heroBtn.disabled = true;
  $('launchStatusWrap').classList.remove('hidden');
  $('launchStatusText').textContent = 'Запуск Minecraft 1.21.11...';
  $('launchProgressFill').style.width = '18%';

  const nickname = ($('nicknameInput').value || 'milan4ck').trim();
  const ramMb = Number($('ramSlider').value || 4096);
  await window.metelApi.saveSettings({ nickname, ramMb });
  const res = await window.metelApi.launchClient({ nickname, ramMb });
  if (!res.ok) {
    $('launchStatusText').textContent = res.error || 'Ошибка запуска';
    btn.disabled = false;
    heroBtn.disabled = false;
  }
}

$('launchBtn').addEventListener('click', doLaunch);
$('heroPlayBtn').addEventListener('click', doLaunch);
$('quickModsBtn').addEventListener('click', () => switchTab('mods'));
$('launchSettingsToggle').addEventListener('click', () => switchTab('settings'));
$('allNewsBtn').addEventListener('click', () => switchTab('about'));

window.metelApi.onLaunchProgress((data) => {
  $('launchStatusWrap').classList.remove('hidden');
  if (data.text) $('launchStatusText').textContent = data.text;
  if (typeof data.percent === 'number') $('launchProgressFill').style.width = `${data.percent}%`;
});

window.metelApi.onGameExit(() => {
  $('launchBtn').disabled = false;
  $('heroPlayBtn').disabled = false;
  $('launchStatusWrap').classList.add('hidden');
});

// Settings
$('ramSlider').addEventListener('input', (e) => {
  $('ramValueLabel').textContent = `${e.target.value} MB`;
});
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
  $('userName').textContent = nickname;
  $('ramQuickBadge').textContent = `${ramMb} MB`;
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
      <button class="btn-purple sm">${item.installed ? 'Установлено' : 'Установить'}</button>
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

init();
